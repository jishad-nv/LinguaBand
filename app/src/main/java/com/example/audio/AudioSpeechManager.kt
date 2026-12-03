package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

class AudioSpeechManager(private val context: Context) : TextToSpeech.OnInitListener {
    companion object {
        private const val TAG = "AudioSpeechManager"
        const val MAX_AUDIO_BYTES = 5 * 1024 * 1024 // 5 MB safety limit
        const val MAX_RECORD_SECONDS = 120
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var mlTtsAvailable = false
    private var pendingUtterance: Triple<String, Float, Locale>? = null
    private var onSpeechDoneCallback: (() -> Unit)? = null

    private var mediaPlayer: MediaPlayer? = null
    private var playbackJob: Job? = null

    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var meterJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _ttsAvailable = MutableStateFlow(true)
    val ttsAvailable: StateFlow<Boolean> = _ttsAvailable.asStateFlow()

    private val _malayalamVoiceMode = MutableStateFlow("device") // "device", "gemini_fallback", "text_only"
    val malayalamVoiceMode: StateFlow<String> = _malayalamVoiceMode.asStateFlow()

    private val _lastSpokenText = MutableStateFlow<String?>(null)
    val lastSpokenText: StateFlow<String?> = _lastSpokenText.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _recorderError = MutableStateFlow<String?>(null)
    val recorderError: StateFlow<String?> = _recorderError.asStateFlow()

    private val malayalamLocale = Locale.Builder().setLanguage("ml").setRegion("IN").build()

    init {
        // Clean up any leftover temporary speech/playback files from abrupt OS kills
        runCatching {
            context.cacheDir.listFiles()?.forEach { f ->
                if ((f.name.startsWith("speech_") && f.name.endsWith(".m4a")) ||
                    (f.name.startsWith("tts_ml_") && f.name.endsWith(".wav"))
                ) {
                    f.delete()
                }
            }
        }
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "TextToSpeech unavailable", e)
            _ttsAvailable.value = false
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val langResult = tts?.setLanguage(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
            val ukFallback = if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.UK) ?: TextToSpeech.LANG_NOT_SUPPORTED
            } else {
                langResult
            }
            if (ukFallback == TextToSpeech.LANG_MISSING_DATA || ukFallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                _ttsAvailable.value = false
                ttsReady = false
                pendingUtterance = null
                onSpeechDoneCallback?.invoke()
                onSpeechDoneCallback = null
                return
            }

            val mlAvail = runCatching { tts?.isLanguageAvailable(malayalamLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            mlTtsAvailable = mlAvail >= TextToSpeech.LANG_AVAILABLE
            _malayalamVoiceMode.value = if (mlTtsAvailable) "device" else "gemini_fallback"

            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    scope.launch {
                        onSpeechDoneCallback?.invoke()
                        onSpeechDoneCallback = null
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    scope.launch {
                        onSpeechDoneCallback?.invoke()
                        onSpeechDoneCallback = null
                    }
                }
            })
            ttsReady = true
            _ttsAvailable.value = true
            pendingUtterance?.let { (text, rate, locale) ->
                pendingUtterance = null
                speakWithLocale(text, rate, locale, onSpeechDoneCallback)
            }
        } else {
            _ttsAvailable.value = false
            mlTtsAvailable = false
            _malayalamVoiceMode.value = "gemini_fallback"
            ttsReady = false
            pendingUtterance = null
            onSpeechDoneCallback?.invoke()
            onSpeechDoneCallback = null
        }
    }

    fun speak(text: String, speechRate: Float = 0.95f, onDone: (() -> Unit)? = null) {
        speakWithLocale(text, speechRate, Locale.US, onDone)
    }

    private fun speakWithLocale(text: String, speechRate: Float, locale: Locale, onDone: (() -> Unit)?) {
        if (text.isBlank()) {
            onDone?.invoke()
            return
        }
        stopWavPlayback()
        _lastSpokenText.value = text
        if (!_ttsAvailable.value) {
            _isSpeaking.value = false
            onDone?.invoke()
            return
        }
        onSpeechDoneCallback = onDone
        if (!ttsReady) {
            pendingUtterance = Triple(text, speechRate, locale)
            return
        }
        tts?.language = locale
        tts?.setSpeechRate(speechRate.coerceIn(0.5f, 1.5f))
        val id = UUID.randomUUID().toString()
        _isSpeaking.value = true
        val res = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) ?: TextToSpeech.ERROR
        if (res == TextToSpeech.ERROR) {
            _isSpeaking.value = false
            onDone?.invoke()
            onSpeechDoneCallback = null
        }
    }

    /**
     * Speaks a Malayalam sentence aloud using ml-IN device TTS if installed,
     * falling back to Gemini-generated WAV audio if no ml-IN voice is available on-device.
     */
    fun speakMalayalam(
        text: String,
        speechRate: Float = 0.9f,
        geminiFallbackAudio: (suspend (String) -> ByteArray?)? = null,
        onDone: (() -> Unit)? = null
    ) {
        if (text.isBlank()) {
            onDone?.invoke()
            return
        }
        stopSpeaking()
        _lastSpokenText.value = text

        if (ttsReady && mlTtsAvailable) {
            _malayalamVoiceMode.value = "device"
            speakWithLocale(text, speechRate, malayalamLocale, onDone)
            return
        }

        if (geminiFallbackAudio != null) {
            _malayalamVoiceMode.value = "gemini_fallback"
            playbackJob = scope.launch {
                _isSpeaking.value = true
                val wavBytes = withContext(Dispatchers.IO) {
                    runCatching { geminiFallbackAudio(text) }.getOrNull()
                }
                if (wavBytes != null && wavBytes.isNotEmpty()) {
                    playWavBytes(wavBytes, onDone)
                } else {
                    _malayalamVoiceMode.value = "text_only"
                    _isSpeaking.value = false
                    onDone?.invoke()
                }
            }
        } else {
            _malayalamVoiceMode.value = "text_only"
            _isSpeaking.value = false
            onDone?.invoke()
        }
    }

    private fun playWavBytes(wavBytes: ByteArray, onDone: (() -> Unit)?) {
        var tempWav: File? = null
        try {
            tempWav = File(context.cacheDir, "tts_ml_${System.currentTimeMillis()}.wav")
            tempWav.writeBytes(wavBytes)
            val player = MediaPlayer().apply {
                setDataSource(tempWav.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    mediaPlayer = null
                    runCatching { tempWav.delete() }
                    _isSpeaking.value = false
                    onDone?.invoke()
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    mediaPlayer = null
                    runCatching { tempWav.delete() }
                    _isSpeaking.value = false
                    onDone?.invoke()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Gemini WAV playback failed", e)
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            runCatching { tempWav?.delete() }
            _malayalamVoiceMode.value = "text_only"
            _isSpeaking.value = false
            onDone?.invoke()
        }
    }

    private fun stopWavPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    fun stopSpeaking() {
        stopWavPlayback()
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        onSpeechDoneCallback = null
    }

    fun clearRecorderError() {
        _recorderError.value = null
    }

    fun startRecording(
        autoStopOnSilence: Boolean = true,
        maxSeconds: Int = 60,
        onAutoStopped: ((ByteArray?) -> Unit)? = null
    ): Boolean {
        if (_isRecording.value) return true
        _recorderError.value = null
        stopSpeaking()
        val cappedSeconds = maxSeconds.coerceIn(5, MAX_RECORD_SECONDS)
        var createdFile: File? = null
        return try {
            val file = File(context.cacheDir, "speech_${System.currentTimeMillis()}.m4a")
            createdFile = file
            audioFile = file

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(16000)
                setMaxFileSize(MAX_AUDIO_BYTES.toLong())
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            _isRecording.value = true
            _recordingSeconds.value = 0
            _amplitude.value = 0.2f

            meterJob?.cancel()
            meterJob = scope.launch {
                var elapsedMs = 0L
                var silentMs = 0L
                var hadSpeech = false
                while (isActive && _isRecording.value) {
                    delay(100L)
                    elapsedMs += 100L
                    _recordingSeconds.value = (elapsedMs / 1000L).toInt()

                    val amp = try {
                        mediaRecorder?.maxAmplitude ?: 0
                    } catch (_: Exception) {
                        0
                    }
                    val normalized = (amp / 16000f).coerceIn(0.05f, 1f)
                    _amplitude.value = normalized

                    if (amp > 1200) {
                        hadSpeech = true
                        silentMs = 0L
                    } else if (hadSpeech) {
                        silentMs += 100L
                    }

                    if (autoStopOnSilence && hadSpeech && silentMs >= 2800L && elapsedMs >= 2500L) {
                        val bytes = stopRecording()
                        onAutoStopped?.invoke(bytes)
                        break
                    }
                    if (elapsedMs >= cappedSeconds * 1000L) {
                        val bytes = stopRecording()
                        onAutoStopped?.invoke(bytes)
                        break
                    }
                }
            }
            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Failed to start MediaRecorder", e)
            runCatching { mediaRecorder?.release() }
            mediaRecorder = null
            runCatching { createdFile?.delete() }
            audioFile = null
            _isRecording.value = false
            _recorderError.value = "Could not start the microphone. Please check permission and try again."
            false
        }
    }

    fun stopRecording(): ByteArray? {
        meterJob?.cancel()
        meterJob = null
        val wasRecording = _isRecording.value
        _isRecording.value = false
        _amplitude.value = 0f

        val file = audioFile
        if (!wasRecording) {
            runCatching { file?.delete() }
            audioFile = null
            return null
        }

        return try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            if (file != null && file.exists() && file.length() > 0L) {
                if (file.length() > MAX_AUDIO_BYTES) {
                    _recorderError.value = "Voice clip exceeded 5 MB limit. Please record a shorter answer."
                    null
                } else {
                    file.readBytes()
                }
            } else {
                _recorderError.value = "No voice detected. Please speak clearly into the mic and try again."
                null
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error stopping recorder", e)
            runCatching { mediaRecorder?.release() }
            mediaRecorder = null
            _recorderError.value = "Recording was too short or interrupted. Please try again."
            null
        } finally {
            runCatching { file?.delete() }
            audioFile = null
        }
    }

    fun release() {
        stopSpeaking()
        stopRecording()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
