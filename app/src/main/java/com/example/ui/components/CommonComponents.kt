package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.IeltsVocabWord
import com.example.ai.PREDICTED_PRACTICE_NOTE
import com.example.ai.ScaffoldedQuestion
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.ui.theme.TurnListenRed
import com.example.ui.theme.TurnSpeakGreen

@Composable
fun LinguaBandBrandHeader(
    isOffline: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_linguaband_logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(40.dp)
            )
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        if (isOffline) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "Offline Cache",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun MascotCoachCard(
    message: String,
    malayalamHint: String? = null,
    showMalayalam: Boolean = false
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_mascot_coach_1796299130889),
                contentDescription = "Pip the English coach mascot",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (showMalayalam && !malayalamHint.isNullOrBlank()) {
                    Text(
                        text = malayalamHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun TurnStatusBadge(isSpeakTurn: Boolean, labelOverride: String? = null) {
    val bgColor = if (isSpeakTurn) TurnSpeakGreen else TurnListenRed
    val text = labelOverride ?: if (isSpeakTurn) "● SPEAK NOW — Mic Open" else "● LISTEN — Mic Off"
    Surface(shape = MaterialTheme.shapes.small, color = bgColor) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun LikelyTopicsBanner(
    tag: String,
    note: String = PREDICTED_PRACTICE_NOTE
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Public,
                    contentDescription = "Researched with Google Search",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                val label = if (tag.startsWith("Likely", ignoreCase = true)) tag else "Likely topics: $tag"
                Text(
                    text = label.ifBlank { "Likely topics: Current researched themes" },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
fun HighlightedIeltsText(
    text: String,
    vocabWords: List<IeltsVocabWord>,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    onTapWord: (IeltsVocabWord) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val linkStyle = remember(primaryColor) {
        TextLinkStyles(
            style = SpanStyle(
                color = primaryColor,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline
            )
        )
    }

    val annotated = remember(text, vocabWords, linkStyle) {
        if (vocabWords.isEmpty() || text.isBlank()) {
            buildAnnotatedString { append(text) }
        } else {
            val matches = mutableListOf<Triple<Int, Int, IeltsVocabWord>>()
            vocabWords.sortedByDescending { it.word.length }.forEach { vw ->
                val clean = vw.word.trim()
                if (clean.isNotBlank()) {
                    val regex = Regex("\\b" + Regex.escape(clean) + "\\b", RegexOption.IGNORE_CASE)
                    regex.findAll(text).forEach { m ->
                        val start = m.range.first
                        val end = m.range.last + 1
                        val overlaps = matches.any { (s, e, _) -> start < e && end > s }
                        if (!overlaps) {
                            matches.add(Triple(start, end, vw))
                        }
                    }
                }
            }
            matches.sortBy { it.first }
            buildAnnotatedString {
                var cursor = 0
                matches.forEach { (start, end, vw) ->
                    if (start > cursor) append(text.substring(cursor, start))
                    val spanText = text.substring(start, end)
                    val link = LinkAnnotation.Clickable(
                        tag = vw.word,
                        styles = linkStyle,
                        linkInteractionListener = { onTapWord(vw) }
                    )
                    pushLink(link)
                    append(spanText)
                    pop()
                    cursor = end
                }
                if (cursor < text.length) append(text.substring(cursor))
            }
        }
    }

    Text(text = annotated, style = style)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TargetWordsRow(
    words: List<IeltsVocabWord>,
    title: String = "Target IELTS Words (tap any word to hear & save):",
    onTapWord: (IeltsVocabWord) -> Unit
) {
    if (words.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            words.forEach { vw ->
                AssistChip(
                    onClick = { onTapWord(vw) },
                    label = { Text("${vw.word} · ${vw.category}") },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Hear ${vw.word}",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun VocabWordDetailDialog(
    word: IeltsVocabWord,
    showMalayalam: Boolean,
    onPlayAudio: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(word.word, style = MaterialTheme.typography.headlineSmall)
                    Text(word.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onPlayAudio(word.word) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear pronunciation")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (word.meaning.isNotBlank()) {
                    Text("Meaning: ${word.meaning}", style = MaterialTheme.typography.bodyLarge)
                }
                if (word.example.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("\"${word.example}\"", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onPlayAudio(word.example) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear example")
                            }
                        }
                    }
                }
                if (showMalayalam && word.malayalamHint.isNotBlank()) {
                    Text("💡 ${word.malayalamHint}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.BookmarkAdded, contentDescription = null, tint = TurnSpeakGreen, modifier = Modifier.size(16.dp))
                    Text("Saved to Vocabulary Bank & Flashcards", style = MaterialTheme.typography.labelMedium, color = TurnSpeakGreen)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnswerScaffoldCard(
    level: String,
    scaffold: ScaffoldedQuestion,
    showMalayalam: Boolean,
    onListenSample: (String) -> Unit
) {
    if (level == "C1") return // C1: no hints

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (level) {
                "A1" -> {
                    Text("Sample Answer (Read or say aloud):", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (scaffold.sampleAnswer.isNotBlank()) {
                        Text("\"${scaffold.sampleAnswer}\"", style = MaterialTheme.typography.bodyLarge)
                        OutlinedButton(onClick = { onListenSample(scaffold.sampleAnswer) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear sample answer")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hear Sample Answer")
                        }
                    }
                    if (showMalayalam && scaffold.sampleMalayalam.isNotBlank()) {
                        Text("💡 ${scaffold.sampleMalayalam}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                "A2" -> {
                    Text("A2 Helper", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (scaffold.sentenceStarter.isNotBlank()) {
                        Text("Start with: \"${scaffold.sentenceStarter}...\"", style = MaterialTheme.typography.bodyLarge)
                    }
                    if (scaffold.keyWords.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scaffold.keyWords.forEach { kw ->
                                SuggestionChip(onClick = { onListenSample(kw) }, label = { Text(kw) })
                            }
                        }
                    }
                }
                "B1" -> {
                    Text("B1 Key Words", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (scaffold.keyWords.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scaffold.keyWords.forEach { kw ->
                                SuggestionChip(onClick = { onListenSample(kw) }, label = { Text(kw) })
                            }
                        }
                    }
                }
                "B2" -> {
                    if (scaffold.topicHint.isNotBlank()) {
                        Text("Topic hint: ${scaffold.topicHint}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun DailyProgressRing(
    minutesDone: Int,
    goalMinutes: Int = 25,
    modifier: Modifier = Modifier
) {
    val targetProgress = (minutesDone.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 700),
        label = "ring"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val accentColor = MaterialTheme.colorScheme.primary

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(110.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 11.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "${minutesDone}m", style = MaterialTheme.typography.titleLarge)
            Text(text = "of ${goalMinutes}m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun VoiceCaptureControl(
    audioManager: AudioSpeechManager,
    buttonLabel: String = "Tap to Speak",
    autoStart: Boolean = false,
    maxSeconds: Int = 60,
    onAudioReady: (audioBytes: ByteArray?) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isRecording by audioManager.isRecording.collectAsState()
    val amplitude by audioManager.amplitude.collectAsState()
    val seconds by audioManager.recordingSeconds.collectAsState()
    val ttsAvailable by audioManager.ttsAvailable.collectAsState()
    val lastSpokenText by audioManager.lastSpokenText.collectAsState()
    val recorderError by audioManager.recorderError.collectAsState()

    var permissionDeniedNote by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            audioManager.startRecording(autoStopOnSilence = true, maxSeconds = maxSeconds) { bytes ->
                onAudioReady(bytes)
            }
        } else {
            permissionDeniedNote = true
        }
    }

    LaunchedEffect(autoStart) {
        if (autoStart && !isRecording) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                audioManager.startRecording(autoStopOnSilence = true, maxSeconds = maxSeconds) { bytes ->
                    onAudioReady(bytes)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isRecording) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = TurnSpeakGreen.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val mins = seconds / 60
                    val secs = seconds % 60
                    TurnStatusBadge(isSpeakTurn = true, labelOverride = "● SPEAK NOW · %02d:%02d".format(mins, secs))
                    WaveformBars(amplitude = amplitude, color = TurnSpeakGreen)
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val bytes = audioManager.stopRecording()
                            onAudioReady(bytes)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TurnSpeakGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("done_speaking_btn")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Done speaking")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Done Speaking", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            Button(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        audioManager.startRecording(autoStopOnSilence = true, maxSeconds = maxSeconds) { bytes ->
                            onAudioReady(bytes)
                        }
                    } else {
                        launcher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TurnSpeakGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("mic_speak_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = buttonLabel)
                Spacer(modifier = Modifier.width(10.dp))
                Text(buttonLabel, style = MaterialTheme.typography.titleMedium)
            }
        }

        if (!ttsAvailable && !lastSpokenText.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Voice playback unavailable on this device — Read prompt: \"${lastSpokenText}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        recorderError?.let { errMsg ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = TurnListenRed.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = TurnListenRed,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { audioManager.clearRecorderError() }) {
                        Text("Dismiss")
                    }
                }
            }
        }

        if (permissionDeniedNote) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Microphone permission is required for voice practice. Allow mic access to record.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Open App Settings")
                }
            }
        }
    }
}

@Composable
fun WaveformBars(amplitude: Float, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(36.dp)
    ) {
        val factors = listOf(0.4f, 0.7f, 1.0f, 0.85f, 0.5f, 0.9f, 0.6f)
        factors.forEach { f ->
            val h = (10f + 26f * (amplitude * f).coerceIn(0.1f, 1f)).dp
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(h)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeechEvalFeedbackCard(
    eval: SpeechEvalResult,
    showMalayalam: Boolean,
    onListenModelAnswer: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Voice Score", style = MaterialTheme.typography.titleMedium)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (eval.score >= 70) TurnSpeakGreen.copy(alpha = 0.15f) else TurnListenRed.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "${eval.score} / 100",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (eval.score >= 70) TurnSpeakGreen else TurnListenRed,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = "Pronunciation ${eval.pronunciation}% · Fluency ${eval.fluency}% · Pace/Rhythm ${eval.paceOrRhythm}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline
            )

            if (eval.transcript.isNotBlank()) {
                Text("You said: \"${eval.transcript}\"", style = MaterialTheme.typography.bodyMedium)
            }

            if (eval.wordScores.isNotEmpty()) {
                Text("Word accuracy (Green = clear, Red = missed/unclear):", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    eval.wordScores.forEach { (word, score) ->
                        val chipColor = if (score >= 75) TurnSpeakGreen else TurnListenRed
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = chipColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$word · $score%",
                                style = MaterialTheme.typography.labelMedium,
                                color = chipColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (eval.usedTargetWords.isNotEmpty()) {
                Text(
                    text = "✅ Target IELTS words used well: ${eval.usedTargetWords.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TurnSpeakGreen
                )
            }

            if (eval.missedTargetWords.isNotEmpty()) {
                Text(
                    text = "🎯 Practice next (saved to Vocab Bank): ${eval.missedTargetWords.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (eval.missedWords.isNotEmpty()) {
                Text(
                    text = "Missed/Mispronounced (saved to Vocab Bank): ${eval.missedWords.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TurnListenRed
                )
            }

            if (eval.corrections.isNotBlank()) {
                Text("Tip: ${eval.corrections}", style = MaterialTheme.typography.bodyMedium)
            }

            if (eval.modelAnswer.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Model Answer", style = MaterialTheme.typography.labelLarge)
                            IconButton(onClick = { onListenModelAnswer(eval.modelAnswer) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen to model answer")
                            }
                        }
                        Text(eval.modelAnswer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (showMalayalam && eval.malayalamHint.isNotBlank()) {
                Text(
                    text = "💡 ${eval.malayalamHint}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun SkillChartCanvas(skills: List<Pair<String, Int>>) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        skills.forEach { (label, value) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                    Text("$value%", style = MaterialTheme.typography.labelLarge, color = barColor)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    drawRoundRect(
                        color = trackColor,
                        size = size,
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width * (value.coerceIn(0, 100) / 100f), size.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }
    }
}
