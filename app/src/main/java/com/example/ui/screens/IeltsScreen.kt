package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.IeltsBandEval
import com.example.ai.IeltsListeningSet
import com.example.ai.IeltsMockTestSet
import com.example.ai.IeltsReadingSet
import com.example.ai.IeltsSpeakingSet
import com.example.ai.IeltsVocabWord
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.ui.components.AnswerScaffoldCard
import com.example.ui.components.HighlightedIeltsText
import com.example.ui.components.LikelyTopicsBanner
import com.example.ui.components.SpeechEvalFeedbackCard
import com.example.ui.components.TargetWordsRow
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnListenRed
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun IeltsScreen(
    currentLevel: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    readingState: AsyncState<IeltsReadingSet>,
    listeningState: AsyncState<IeltsListeningSet>,
    ieltsSpeakingSetState: AsyncState<IeltsSpeakingSet>,
    dailyMockSetState: AsyncState<IeltsMockTestSet>,
    speechEvalState: AsyncState<SpeechEvalResult>,
    ieltsBandEvalState: AsyncState<IeltsBandEval>,
    initialSection: String = "listening",
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onLoadListening: () -> Unit,
    onEvaluateListenRepeat: (String, ByteArray?, List<IeltsVocabWord>, ((Int) -> Unit)?) -> Unit,
    onLoadReading: () -> Unit,
    onEvaluateReadAloud: (String, ByteArray?, String, List<IeltsVocabWord>, ((Int) -> Unit)?) -> Unit,
    onLoadSpeakingSet: () -> Unit,
    onEvaluateSpeaking: (String, ByteArray?, List<IeltsVocabWord>) -> Unit,
    onLoadDailyMock: (Boolean) -> Unit,
    onClearEval: () -> Unit,
    onRecordMockTest: (Double, Double, Double, String) -> Unit
) {
    val safeInitial = if (initialSection in listOf("listening", "reading", "speaking", "mock")) initialSection else "listening"
    var activeTab by remember(safeInitial) { mutableStateOf(safeInitial) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("IELTS Voice Prep", style = MaterialTheme.typography.headlineMedium)

        val tabs = listOf(
            "listening" to "Listening",
            "reading" to "Reading",
            "speaking" to "Speaking",
            "mock" to "Mock Test"
        )
        ScrollableTabRow(
            selectedTabIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0),
            edgePadding = 0.dp
        ) {
            tabs.forEach { (key, title) ->
                Tab(
                    selected = activeTab == key,
                    onClick = {
                        onClearEval()
                        activeTab = key
                    },
                    text = { Text(title) }
                )
            }
        }

        when (activeTab) {
            "listening" -> ListeningRepeatSection(
                state = listeningState,
                evalState = speechEvalState,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                onTapVocabWord = onTapVocabWord,
                onGenerate = {
                    onClearEval()
                    onLoadListening()
                },
                onClearEval = onClearEval,
                onEvaluateRepeat = { expected, bytes, vocab -> onEvaluateListenRepeat(expected, bytes, vocab, null) }
            )
            "reading" -> ReadingAloudSection(
                state = readingState,
                evalState = speechEvalState,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                onTapVocabWord = onTapVocabWord,
                onGenerate = {
                    onClearEval()
                    onLoadReading()
                },
                onClearEval = onClearEval,
                onEvaluateReadAloud = { text, bytes, title, vocab -> onEvaluateReadAloud(text, bytes, title, vocab, null) }
            )
            "speaking" -> IeltsSpeakingSection(
                currentLevel = currentLevel,
                setState = ieltsSpeakingSetState,
                evalState = ieltsBandEvalState,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                onTapVocabWord = onTapVocabWord,
                onGenerate = {
                    onClearEval()
                    onLoadSpeakingSet()
                },
                onClearEval = onClearEval,
                onEvaluate = onEvaluateSpeaking
            )
            "mock" -> VoiceMockTestSection(
                mockSetState = dailyMockSetState,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                ieltsBandEvalState = ieltsBandEvalState,
                isMalayalamEnabled = isMalayalamEnabled,
                onTapVocabWord = onTapVocabWord,
                onLoadMock = onLoadDailyMock,
                onEvaluateListenRepeat = onEvaluateListenRepeat,
                onEvaluateReadAloud = onEvaluateReadAloud,
                onEvaluateSpeaking = onEvaluateSpeaking,
                onClearEval = onClearEval,
                onRecordMockTest = onRecordMockTest
            )
        }
    }
}

@Composable
private fun ListeningRepeatSection(
    state: AsyncState<IeltsListeningSet>,
    evalState: AsyncState<SpeechEvalResult>,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onGenerate: () -> Unit,
    onClearEval: () -> Unit,
    onEvaluateRepeat: (String, ByteArray?, List<IeltsVocabWord>) -> Unit
) {
    val isSpeaking by audioManager.isSpeaking.collectAsState()
    var selectedSectionIdx by remember { mutableIntStateOf(0) }
    var showTranscriptHint by remember { mutableStateOf(false) }

    Button(
        onClick = {
            selectedSectionIdx = 0
            showTranscriptHint = false
            onGenerate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("generate_listening_btn")
    ) {
        Text("Generate Fresh Predicted Listening Set")
    }

    when (state) {
        is AsyncState.Idle -> Text(
            "Tap above to analyze recent IELTS Listening trends and load 4 Listen-and-Repeat sections.",
            color = MaterialTheme.colorScheme.outline
        )
        is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        is AsyncState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
        is AsyncState.Success -> {
            val data = state.data
            LikelyTopicsBanner(data.likelyTopicsTag, data.predictionNote)
            Text(data.title, style = MaterialTheme.typography.titleLarge)

            TargetWordsRow(words = data.targetWords, onTapWord = onTapVocabWord)

            if (data.sections.isNotEmpty()) {
                val safeIdx = selectedSectionIdx.coerceIn(0, data.sections.lastIndex)
                val section = data.sections[safeIdx]

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.sections.forEachIndexed { idx, s ->
                        FilterChip(
                            selected = safeIdx == idx,
                            onClick = {
                                selectedSectionIdx = idx
                                showTranscriptHint = false
                                onClearEval()
                            },
                            label = { Text("Sec ${s.sectionNumber}") }
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TurnStatusBadge(isSpeakTurn = !isSpeaking)
                        Text(section.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Listen carefully, then repeat word-for-word in your own voice.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (isSpeaking) audioManager.stopSpeaking()
                                    else audioManager.speak(section.audioScript, 0.92f)
                                },
                                modifier = Modifier.weight(1f).height(54.dp)
                            ) {
                                Icon(
                                    if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Play listening audio"
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSpeaking) "Stop" else "Listen")
                            }
                            OutlinedButton(
                                onClick = { audioManager.speak(section.audioScript, 0.75f) },
                                modifier = Modifier.height(54.dp)
                            ) {
                                Text("Slow")
                            }
                        }

                        TextButton(onClick = { showTranscriptHint = !showTranscriptHint }) {
                            Text(if (showTranscriptHint) "Hide Spoken Text" else "Show Spoken Text & Tap IELTS Words")
                        }
                        if (showTranscriptHint || evalState is AsyncState.Success) {
                            HighlightedIeltsText(
                                text = section.audioScript,
                                vocabWords = data.targetWords,
                                style = MaterialTheme.typography.bodyMedium,
                                onTapWord = onTapVocabWord
                            )
                        }
                    }
                }

                VoiceCaptureControl(
                    audioManager = audioManager,
                    buttonLabel = "Repeat Section Aloud"
                ) { bytes ->
                    onEvaluateRepeat(section.audioScript, bytes, data.targetWords)
                }

                when (evalState) {
                    is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is AsyncState.Error -> Text(evalState.message, color = MaterialTheme.colorScheme.error)
                    is AsyncState.Success -> SpeechEvalFeedbackCard(
                        eval = evalState.data,
                        showMalayalam = isMalayalamEnabled,
                        onListenModelAnswer = { audioManager.speak(it) }
                    )
                    AsyncState.Idle -> {}
                }
            }
        }
    }
}

@Composable
private fun ReadingAloudSection(
    state: AsyncState<IeltsReadingSet>,
    evalState: AsyncState<SpeechEvalResult>,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onGenerate: () -> Unit,
    onClearEval: () -> Unit,
    onEvaluateReadAloud: (String, ByteArray?, String, List<IeltsVocabWord>) -> Unit
) {
    var selectedPassageIdx by remember { mutableIntStateOf(0) }

    Button(
        onClick = {
            selectedPassageIdx = 0
            onGenerate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("generate_reading_btn")
    ) {
        Text("Generate Fresh Predicted Reading Set")
    }

    when (state) {
        is AsyncState.Idle -> Text(
            "Tap above to research IELTS Reading trends and generate 3 vocabulary-rich passages.",
            color = MaterialTheme.colorScheme.outline
        )
        is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        is AsyncState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
        is AsyncState.Success -> {
            val data = state.data
            LikelyTopicsBanner(data.likelyTopicsTag, data.predictionNote)
            Text(data.title, style = MaterialTheme.typography.titleLarge)

            TargetWordsRow(words = data.targetWords, onTapWord = onTapVocabWord)

            if (data.passages.isNotEmpty()) {
                val safeIdx = selectedPassageIdx.coerceIn(0, data.passages.lastIndex)
                val passage = data.passages[safeIdx]

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.passages.forEachIndexed { idx, p ->
                        FilterChip(
                            selected = safeIdx == idx,
                            onClick = {
                                selectedPassageIdx = idx
                                onClearEval()
                            },
                            label = { Text("Passage ${p.passageNumber}") }
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TurnStatusBadge(isSpeakTurn = true, labelOverride = "● READ ALOUD — Tap Underlined Words to Hear")
                        Text(passage.title, style = MaterialTheme.typography.titleMedium)
                        HighlightedIeltsText(
                            text = passage.text,
                            vocabWords = data.targetWords,
                            style = MaterialTheme.typography.bodyLarge,
                            onTapWord = onTapVocabWord
                        )
                    }
                }

                VoiceCaptureControl(
                    audioManager = audioManager,
                    buttonLabel = "Read Passage Aloud",
                    maxSeconds = 90
                ) { bytes ->
                    onEvaluateReadAloud(passage.text, bytes, passage.title, data.targetWords)
                }

                when (evalState) {
                    is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is AsyncState.Error -> Text(evalState.message, color = MaterialTheme.colorScheme.error)
                    is AsyncState.Success -> SpeechEvalFeedbackCard(
                        eval = evalState.data,
                        showMalayalam = isMalayalamEnabled,
                        onListenModelAnswer = { audioManager.speak(it) }
                    )
                    AsyncState.Idle -> {}
                }
            }
        }
    }
}

@Composable
private fun IeltsSpeakingSection(
    currentLevel: String,
    setState: AsyncState<IeltsSpeakingSet>,
    evalState: AsyncState<IeltsBandEval>,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onGenerate: () -> Unit,
    onClearEval: () -> Unit,
    onEvaluate: (String, ByteArray?, List<IeltsVocabWord>) -> Unit
) {
    val isSpeaking by audioManager.isSpeaking.collectAsState()
    var selectedPart by remember { mutableIntStateOf(0) }
    var prepSeconds by remember { mutableIntStateOf(0) }
    var prepRunning by remember { mutableStateOf(false) }

    LaunchedEffect(prepRunning) {
        while (prepRunning && prepSeconds > 0) {
            delay(1000L)
            prepSeconds--
        }
        if (prepRunning && prepSeconds == 0) {
            prepRunning = false
        }
    }

    Button(
        onClick = {
            prepRunning = false
            onGenerate()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("generate_speaking_btn")
    ) {
        Text("Generate Fresh Predicted Speaking Parts 1–3")
    }

    when (setState) {
        is AsyncState.Idle -> Text(
            "Tap above to analyze IELTS Speaking trends and generate Parts 1, 2 (Cue Card), and 3.",
            color = MaterialTheme.colorScheme.outline
        )
        is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        is AsyncState.Error -> Text(setState.message, color = MaterialTheme.colorScheme.error)
        is AsyncState.Success -> {
            val set = setState.data
            LikelyTopicsBanner(set.likelyTopicsTag, set.predictionNote)
            TargetWordsRow(
                words = set.targetWords,
                title = "Target IELTS Words (try using them when you speak!):",
                onTapWord = onTapVocabWord
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Part 1", "Part 2 (Cue Card)", "Part 3").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedPart == idx,
                        onClick = {
                            selectedPart = idx
                            prepRunning = false
                            onClearEval()
                        },
                        label = { Text(label) }
                    )
                }
            }

            val activeQ = when (selectedPart) {
                0 -> set.part1
                1 -> set.part2CueCard
                else -> set.part3
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TurnStatusBadge(isSpeakTurn = !isSpeaking)
                    HighlightedIeltsText(
                        text = activeQ.question,
                        vocabWords = set.targetWords,
                        style = MaterialTheme.typography.titleMedium,
                        onTapWord = onTapVocabWord
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { audioManager.speak(activeQ.question) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear prompt")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hear Question")
                        }
                        if (selectedPart == 1) {
                            OutlinedButton(
                                onClick = {
                                    prepSeconds = 60
                                    prepRunning = true
                                }
                            ) {
                                Icon(Icons.Default.Timer, contentDescription = "1-minute prep timer")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (prepRunning) "Prep ${prepSeconds}s" else "1-Min Prep Timer")
                            }
                        }
                    }

                    AnswerScaffoldCard(
                        level = currentLevel,
                        scaffold = activeQ,
                        showMalayalam = isMalayalamEnabled,
                        onListenSample = { audioManager.speak(it) }
                    )
                }
            }

            VoiceCaptureControl(
                audioManager = audioManager,
                buttonLabel = if (selectedPart == 1) "Speak 1–2 Min Talk" else "Record IELTS Speaking Answer",
                maxSeconds = if (selectedPart == 1) 120 else 60
            ) { bytes ->
                prepRunning = false
                onEvaluate(activeQ.question, bytes, set.targetWords)
            }

            when (evalState) {
                is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                is AsyncState.Error -> Text(evalState.message, color = MaterialTheme.colorScheme.error)
                is AsyncState.Success -> IeltsBandEvalCard(evalState.data, isMalayalamEnabled)
                AsyncState.Idle -> {}
            }
        }
    }
}

@Composable
private fun IeltsBandEvalCard(eval: IeltsBandEval, showMalayalam: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Estimated Speaking Band", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = String.format(Locale.US, "Band %.1f", eval.overallBand),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TurnSpeakGreen
                )
            }
            Text(
                text = String.format(
                    Locale.US,
                    "Fluency %.1f · Vocabulary %.1f · Grammar %.1f · Pronunciation %.1f",
                    eval.fluencyBand, eval.vocabularyBand, eval.grammarBand, eval.pronunciationBand
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline
            )
            if (eval.transcript.isNotBlank()) {
                Text("Transcript: \"${eval.transcript}\"", style = MaterialTheme.typography.bodyMedium)
            }
            if (eval.usedTargetWords.isNotEmpty()) {
                Text(
                    "✅ Target words used well: ${eval.usedTargetWords.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TurnSpeakGreen
                )
            }
            if (eval.missedTargetWords.isNotEmpty()) {
                Text(
                    "🎯 Target words missed (saved to Vocab Bank): ${eval.missedTargetWords.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (eval.feedback.isNotBlank()) {
                Text("Feedback: ${eval.feedback}", style = MaterialTheme.typography.bodyMedium)
            }
            if (eval.corrections.isNotBlank()) {
                Text("Corrections: ${eval.corrections}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (showMalayalam && eval.malayalamHint.isNotBlank()) {
                Text("💡 ${eval.malayalamHint}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "AI practice estimate only — not an official IELTS test result.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun VoiceMockTestSection(
    mockSetState: AsyncState<IeltsMockTestSet>,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    ieltsBandEvalState: AsyncState<IeltsBandEval>,
    isMalayalamEnabled: Boolean,
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onLoadMock: (Boolean) -> Unit,
    onEvaluateListenRepeat: (String, ByteArray?, List<IeltsVocabWord>, ((Int) -> Unit)?) -> Unit,
    onEvaluateReadAloud: (String, ByteArray?, String, List<IeltsVocabWord>, ((Int) -> Unit)?) -> Unit,
    onEvaluateSpeaking: (String, ByteArray?, List<IeltsVocabWord>) -> Unit,
    onClearEval: () -> Unit,
    onRecordMockTest: (Double, Double, Double, String) -> Unit
) {
    // stage: 0=Ready, 1=Listening Repeat, 2=Reading Aloud, 3=Speaking Part1, 4=Part2 Prep, 5=Part2 Talk, 6=Speaking Part3, 7=Summary
    var stage by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(90) }
    var listenScore by remember { mutableIntStateOf(0) }
    var readScore by remember { mutableIntStateOf(0) }
    var part1Band by remember { mutableDoubleStateOf(0.0) }
    var part2Band by remember { mutableDoubleStateOf(0.0) }
    var part3Band by remember { mutableDoubleStateOf(0.0) }
    var usedTargetAccum by remember { mutableStateOf<List<String>>(emptyList()) }
    var awaitingSpeakingStage by remember { mutableIntStateOf(-1) }
    var waitingAudioScore by remember { mutableStateOf(false) }

    val isSpeaking by audioManager.isSpeaking.collectAsState()

    when (mockSetState) {
        is AsyncState.Idle -> {
            Button(onClick = { onLoadMock(false) }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text("Load Today's Predicted Mock Test")
            }
            return
        }
        is AsyncState.Loading -> {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator()
                Text("Analyzing IELTS past papers & building fresh Mock Test...", style = MaterialTheme.typography.bodyLarge)
            }
            return
        }
        is AsyncState.Error -> {
            Text(mockSetState.message, color = MaterialTheme.colorScheme.error)
            Button(onClick = { onLoadMock(true) }, modifier = Modifier.fillMaxWidth()) { Text("Retry Generation") }
            return
        }
        is AsyncState.Success -> {}
    }

    val mock = mockSetState.data

    LaunchedEffect(stage, mock.topic) {
        when (stage) {
            1 -> {
                secondsLeft = 90
                audioManager.speak(mock.listeningPrompt, 0.92f)
                while (secondsLeft > 0) {
                    delay(1000L)
                    secondsLeft--
                }
            }
            2 -> {
                secondsLeft = 120
                while (secondsLeft > 0) {
                    delay(1000L)
                    secondsLeft--
                }
            }
            3 -> {
                secondsLeft = 45
                audioManager.speak(mock.part1)
                while (secondsLeft > 0) {
                    delay(1000L)
                    secondsLeft--
                }
            }
            4 -> {
                secondsLeft = 60
                audioManager.speak("You have one minute to prepare your Part 2 cue card talk.")
                while (secondsLeft > 0 && stage == 4) {
                    delay(1000L)
                    secondsLeft--
                }
                if (stage == 4) stage = 5
            }
            5 -> {
                secondsLeft = 120
                audioManager.speak("Please speak for one to two minutes on your cue card.")
                while (secondsLeft > 0) {
                    delay(1000L)
                    secondsLeft--
                }
            }
            6 -> {
                secondsLeft = 60
                audioManager.speak(mock.part3)
                while (secondsLeft > 0) {
                    delay(1000L)
                    secondsLeft--
                }
            }
        }
    }

    LaunchedEffect(ieltsBandEvalState, awaitingSpeakingStage) {
        if (awaitingSpeakingStage in listOf(3, 5, 6) && ieltsBandEvalState is AsyncState.Success) {
            val res = ieltsBandEvalState.data
            usedTargetAccum = (usedTargetAccum + res.usedTargetWords).distinct()
            when (awaitingSpeakingStage) {
                3 -> {
                    part1Band = res.overallBand
                    awaitingSpeakingStage = -1
                    onClearEval()
                    stage = 4
                }
                5 -> {
                    part2Band = res.overallBand
                    awaitingSpeakingStage = -1
                    onClearEval()
                    stage = 6
                }
                6 -> {
                    part3Band = res.overallBand
                    awaitingSpeakingStage = -1
                    val listenBand = toBand(listenScore)
                    val readBand = toBand(readScore)
                    val speakBand = ((part1Band + part2Band + part3Band) / 3.0).roundHalfBand()
                    val overall = ((listenBand + readBand + speakBand) / 3.0).roundHalfBand()
                    onRecordMockTest(listenBand, readBand, speakBand, String.format(Locale.US, "%.1f", overall))
                    stage = 7
                }
            }
        } else if (awaitingSpeakingStage in listOf(3, 5, 6) && ieltsBandEvalState is AsyncState.Error) {
            awaitingSpeakingStage = -1
        }
    }

    LikelyTopicsBanner(mock.likelyTopicsTag, mock.predictionNote)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (stage) {
                0 -> {
                    Text("Today's Mock Test: ${mock.topic}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Voice-only simulation: Listening Repeat, Reading Aloud, and Speaking Parts 1–3 (Part 2 includes 1-min prep + 1–2 min talk). Hints are OFF during the mock test.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                    TargetWordsRow(
                        words = mock.targetWords,
                        title = "Session Target IELTS Words (try using them while speaking!):",
                        onTapWord = onTapVocabWord
                    )
                    Button(
                        onClick = {
                            onClearEval()
                            listenScore = 0
                            readScore = 0
                            part1Band = 0.0
                            part2Band = 0.0
                            part3Band = 0.0
                            usedTargetAccum = emptyList()
                            awaitingSpeakingStage = -1
                            waitingAudioScore = false
                            stage = 1
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("start_mock_btn")
                    ) {
                        Text("Start Voice Mock Test")
                    }
                    OutlinedButton(
                        onClick = {
                            stage = 0
                            onClearEval()
                            onLoadMock(true)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("retake_fresh_mock_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Fresh mock set")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Fresh Topic Mock Test")
                    }
                }
                1 -> {
                    Text("Stage 1/3: Listening Repeat · ${secondsLeft}s", style = MaterialTheme.typography.titleMedium)
                    TurnStatusBadge(isSpeakTurn = !isSpeaking)
                    OutlinedButton(onClick = { audioManager.speak(mock.listeningPrompt, 0.92f) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Replay")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Replay Audio")
                    }
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Repeat Exact Sentence") { bytes ->
                        waitingAudioScore = true
                        onEvaluateListenRepeat(mock.listeningPrompt, bytes, mock.targetWords) { s ->
                            listenScore = s
                            waitingAudioScore = false
                            onClearEval()
                            stage = 2
                        }
                    }
                    if (waitingAudioScore || speechEvalState is AsyncState.Loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (speechEvalState is AsyncState.Error) {
                        waitingAudioScore = false
                        Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                2 -> {
                    Text("Stage 2/3: Reading Aloud · ${secondsLeft}s", style = MaterialTheme.typography.titleMedium)
                    TurnStatusBadge(isSpeakTurn = true, labelOverride = "● SPEAK — Read Passage Aloud")
                    Text(mock.readingTitle, style = MaterialTheme.typography.titleSmall)
                    Text(mock.readingPassage, style = MaterialTheme.typography.bodyLarge)
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Read Passage Aloud") { bytes ->
                        waitingAudioScore = true
                        onEvaluateReadAloud(mock.readingPassage, bytes, mock.readingTitle, mock.targetWords) { s ->
                            readScore = s
                            waitingAudioScore = false
                            onClearEval()
                            stage = 3
                        }
                    }
                    if (waitingAudioScore || speechEvalState is AsyncState.Loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (speechEvalState is AsyncState.Error) {
                        waitingAudioScore = false
                        Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                3 -> {
                    Text("Stage 3a: Speaking Part 1 · ${secondsLeft}s", style = MaterialTheme.typography.titleMedium)
                    TurnStatusBadge(isSpeakTurn = !isSpeaking)
                    Text(mock.part1, style = MaterialTheme.typography.bodyLarge)
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Answer Part 1", maxSeconds = 45) { bytes ->
                        awaitingSpeakingStage = 3
                        onEvaluateSpeaking(mock.part1, bytes, mock.targetWords)
                    }
                    if (ieltsBandEvalState is AsyncState.Loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (ieltsBandEvalState is AsyncState.Error) Text(ieltsBandEvalState.message, color = MaterialTheme.colorScheme.error)
                }
                4 -> {
                    Text("Stage 3b: Part 2 Prep Timer · ${secondsLeft}s", style = MaterialTheme.typography.titleMedium)
                    TurnStatusBadge(isSpeakTurn = false, labelOverride = "● PREPARE — Read Cue Card")
                    Text(mock.part2CueCard, style = MaterialTheme.typography.bodyLarge)
                    Button(
                        onClick = { stage = 5 },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("I'm Ready — Start Talk Now")
                    }
                }
                5 -> {
                    Text("Stage 3b: Speaking Part 2 Talk · ${secondsLeft}s", style = MaterialTheme.typography.titleMedium)
                    TurnStatusBadge(isSpeakTurn = !isSpeaking)
                    Text(mock.part2CueCard, style = MaterialTheme.typography.bodyLarge)
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Record Part 2 Talk (1–2 min)", maxSeconds = 120) { bytes ->
                        awaitingSpeakingStage = 5
                        onEvaluateSpeaking(mock.part2CueCard, bytes, mock.targetWords)
                    }
                    if (ieltsBandEvalState is AsyncState.Loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (ieltsBandEvalState is AsyncState.Error) Text(ieltsBandEvalState.message, color = MaterialTheme.colorScheme.error)
                }
                6 -> {
                    Text("Stage 3c: Speaking Part 3 · ${secondsLeft}s", style = MaterialTheme.typography.titleMedium)
                    TurnStatusBadge(isSpeakTurn = !isSpeaking)
                    Text(mock.part3, style = MaterialTheme.typography.bodyLarge)
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Answer Final Part 3", maxSeconds = 60) { bytes ->
                        awaitingSpeakingStage = 6
                        onEvaluateSpeaking(mock.part3, bytes, mock.targetWords)
                    }
                    if (ieltsBandEvalState is AsyncState.Loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (ieltsBandEvalState is AsyncState.Error) Text(ieltsBandEvalState.message, color = MaterialTheme.colorScheme.error)
                }
                7 -> {
                    val listenBand = toBand(listenScore)
                    val readBand = toBand(readScore)
                    val speakBand = ((part1Band + part2Band + part3Band) / 3.0).roundHalfBand()
                    val overall = ((listenBand + readBand + speakBand) / 3.0).roundHalfBand()
                    Text("Voice Mock Test Complete!", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = String.format(Locale.US, "Estimated Overall Band: %.1f", overall),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TurnSpeakGreen
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Listening: %.1f (%d%%) · Reading: %.1f (%d%%) · Speaking: %.1f",
                            listenBand, listenScore, readBand, readScore, speakBand
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    if (usedTargetAccum.isNotEmpty()) {
                        Text(
                            "✅ Target IELTS words used accurately: ${usedTargetAccum.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TurnSpeakGreen
                        )
                    }
                    Text(
                        "Disclaimer: These scores are AI-estimated practice bands, not official IELTS certification scores.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TurnListenRed
                    )
                    if (isMalayalamEnabled) {
                        Text(
                            "💡 ഇവ പരിശീലനത്തിനായുള്ള AI ഏകദേശ സ്കോറുകളാണ് (ഔദ്യോഗിക IELTS സ്കോറല്ല).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { stage = 0 },
                            modifier = Modifier.weight(1f)
                        ) { Text("Review") }
                        Button(
                            onClick = {
                                stage = 0
                                onClearEval()
                                onLoadMock(true)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Fresh Retake") }
                    }
                }
            }
        }
    }
}

private fun toBand(scorePct: Int): Double {
    val raw = 4.0 + (scorePct.coerceIn(0, 100) / 100.0) * 5.0
    return raw.roundHalfBand()
}

private fun Double.roundHalfBand(): Double = ((this * 2.0).roundToInt() / 2.0).coerceIn(4.0, 9.0)
