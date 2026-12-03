package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.GeneratedLesson
import com.example.ai.ScaffoldedQuestion
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.data.FlashcardEntity
import com.example.data.LearningContent
import com.example.data.SayItDrillItem
import com.example.ui.components.AnswerScaffoldCard
import com.example.ui.components.SpeechEvalFeedbackCard
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState

@Composable
fun LearnScreen(
    currentLevel: String,
    unlockedLevels: Set<String>,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    aiLessonState: AsyncState<GeneratedLesson>,
    c1SayItDrillsState: AsyncState<List<SayItDrillItem>>,
    flashcards: List<FlashcardEntity>,
    initialSection: String = "micro",
    onSelectLevel: (String) -> Unit,
    onOpenCheckpoint: () -> Unit,
    onLoadAiLesson: (String) -> Unit,
    onEvaluateSpeech: (String, ByteArray?, String) -> Unit,
    onSpeakMalayalam: (String, (() -> Unit)?) -> Unit,
    onLoadC1SayItDrills: () -> Unit,
    onEvaluateSayIt: (SayItDrillItem, ByteArray?) -> Unit,
    onWrongSayItBlank: (SayItDrillItem) -> Unit,
    onClearSpeechEval: () -> Unit,
    onReviewFlashcard: (FlashcardEntity, Int) -> Unit,
    onRecordTask: (String, Int, Int) -> Unit,
    onGameWon: (String, Int) -> Unit
) {
    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Learn by Speaking", style = MaterialTheme.typography.headlineMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            LearningContent.levels.forEach { lvl ->
                val isUnlocked = lvl in unlockedLevels
                FilterChip(
                    selected = currentLevel == lvl,
                    onClick = {
                        if (isUnlocked) onSelectLevel(lvl) else onOpenCheckpoint()
                    },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!isUnlocked) Icon(Icons.Default.Lock, contentDescription = "Locked", modifier = Modifier.size(14.dp))
                            Text(lvl)
                        }
                    },
                    modifier = Modifier.testTag("level_chip_$lvl")
                )
            }
        }

        val sections = listOf(
            "micro" to "Micro-Lesson",
            "say_it_en" to "Say It (ML→EN)",
            "ai_lessons" to "AI Lessons",
            "pictures" to "Pictures",
            "patterns" to "Patterns",
            "flashcards" to "Flashcards",
            "games" to "Games"
        )
        ScrollableTabRow(
            selectedTabIndex = sections.indexOfFirst { it.first == activeSection }.coerceAtLeast(0),
            edgePadding = 0.dp
        ) {
            sections.forEach { (key, title) ->
                Tab(
                    selected = activeSection == key,
                    onClick = {
                        onClearSpeechEval()
                        activeSection = key
                    },
                    text = { Text(title) }
                )
            }
        }

        val missedDrillCards = remember(flashcards) {
            flashcards.filter { it.source == "ml_en_missed" || it.source == "missed" }
                .sortedBy { it.nextReviewTimestamp }
        }

        when (activeSection) {
            "micro" -> MicroLessonFlow(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                onEvaluate = { prompt, bytes -> onEvaluateSpeech(prompt, bytes, "speaking") },
                onClearEval = onClearSpeechEval,
                onCompleteLesson = { onRecordTask("micro_lesson", 5, 30) }
            )
            "say_it_en" -> SayItInEnglishSection(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                c1DrillsState = c1SayItDrillsState,
                missedCards = missedDrillCards,
                onSpeakMalayalam = onSpeakMalayalam,
                onLoadC1Drills = onLoadC1SayItDrills,
                onEvaluateSayIt = onEvaluateSayIt,
                onWrongBlankOption = onWrongSayItBlank,
                onClearEval = onClearSpeechEval
            )
            "ai_lessons" -> AiLessonsSection(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                state = aiLessonState,
                onGenerate = onLoadAiLesson,
                onQuizComplete = { cat, score ->
                    onRecordTask("ai_lesson_$cat", 5, if (score >= 70) 35 else 15)
                }
            )
            "pictures" -> PictureVocabularySection(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager
            )
            "patterns" -> GrammarPatternsSection(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                onEvaluate = { prompt, bytes -> onEvaluateSpeech(prompt, bytes, "grammar") }
            )
            "flashcards" -> FlashcardsSection(
                flashcards = flashcards,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                onReview = onReviewFlashcard
            )
            "games" -> GamesSection(
                currentLevel = currentLevel,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                showMalayalam = isMalayalamEnabled,
                onSpeakCheck = { prompt, bytes -> onEvaluateSpeech(prompt, bytes, "vocab") },
                onGameWon = onGameWon
            )
        }
    }
}

@Composable
private fun AiLessonsSection(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    state: AsyncState<GeneratedLesson>,
    onGenerate: (String) -> Unit,
    onQuizComplete: (String, Int) -> Unit
) {
    val categories = listOf("Grammar", "Vocabulary", "Pronunciation")
    var selectedCategory by remember { mutableStateOf("Grammar") }
    var selectedAnswers by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var submitted by remember { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { cat ->
            FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat) })
        }
    }

    Button(
        onClick = {
            selectedAnswers = emptyMap()
            submitted = false
            onGenerate(selectedCategory)
        },
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("generate_ai_lesson_btn")
    ) {
        Text("Generate $level $selectedCategory Lesson & Quiz")
    }

    when (state) {
        is AsyncState.Idle -> Text("Pick Grammar, Vocabulary, or Pronunciation above to generate a fresh AI lesson.", color = MaterialTheme.colorScheme.outline)
        is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        is AsyncState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
        is AsyncState.Success -> {
            val lesson = state.data
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(lesson.title, style = MaterialTheme.typography.titleLarge)
                    Text(lesson.explanation, style = MaterialTheme.typography.bodyLarge)
                    if (isMalayalamEnabled && lesson.malayalamExplanation.isNotBlank()) {
                        Text("💡 ${lesson.malayalamExplanation}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("Examples (tap to hear):", style = MaterialTheme.typography.labelLarge)
                    lesson.examples.forEach { ex ->
                        Surface(
                            onClick = { audioManager.speak(ex) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ex, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen")
                            }
                        }
                    }
                }
            }

            if (lesson.quiz.isNotEmpty()) {
                Text("Short Quiz", style = MaterialTheme.typography.titleMedium)
                lesson.quiz.forEachIndexed { qIdx, q ->
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${qIdx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall)
                            q.options.forEachIndexed { optIdx, opt ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selectedAnswers[qIdx] == optIdx,
                                        onClick = { if (!submitted) selectedAnswers = selectedAnswers + (qIdx to optIdx) }
                                    )
                                    Text(opt, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (submitted) {
                                val right = selectedAnswers[qIdx] == q.correctIndex
                                Text(
                                    text = if (right) "✅ ${q.explanation}" else "❌ Answer: ${q.options.getOrNull(q.correctIndex)}. ${q.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (right) TurnSpeakGreen else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                if (!submitted) {
                    Button(
                        onClick = {
                            submitted = true
                            val rightCount = lesson.quiz.indices.count { selectedAnswers[it] == lesson.quiz[it].correctIndex }
                            val pct = (rightCount * 100) / lesson.quiz.size
                            onQuizComplete(selectedCategory, pct)
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text("Check Quiz Answers") }
                }
            }
        }
    }
}

@Composable
private fun MicroLessonFlow(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    onEvaluate: (String, ByteArray?) -> Unit,
    onClearEval: () -> Unit,
    onCompleteLesson: () -> Unit
) {
    val lesson = remember(level) {
        LearningContent.microLessons.find { it.level == level } ?: LearningContent.microLessons.first()
    }
    var step by remember(lesson.id) { mutableIntStateOf(0) }
    var gameFeedback by remember { mutableStateOf<String?>(null) }
    val isSpeaking by audioManager.isSpeaking.collectAsState()
    val stepNames = listOf("1. LISTEN", "2. REPEAT", "3. USE", "4. PLAY")

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${lesson.emoji} ${lesson.title}", style = MaterialTheme.typography.titleLarge)
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(stepNames[step], style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }

            when (step) {
                0 -> {
                    TurnStatusBadge(isSpeakTurn = false)
                    Text("Tap below to hear this phrase clearly.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                    Text("\"${lesson.phraseToHear}\"", style = MaterialTheme.typography.headlineSmall)
                    if (isMalayalamEnabled) {
                        Text(lesson.malayalamHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                        onClick = { audioManager.speak(lesson.phraseToHear, 0.9f) },
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("micro_listen_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Listen Now")
                    }
                    OutlinedButton(
                        onClick = { onClearEval(); step = 1 },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("micro_next_repeat")
                    ) { Text("Next: Repeat Aloud →") }
                }
                1 -> {
                    TurnStatusBadge(isSpeakTurn = !isSpeaking)
                    Text("Repeat this phrase aloud:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                    Text("\"${lesson.phraseToHear}\"", style = MaterialTheme.typography.titleLarge)
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Repeat Aloud") { bytes ->
                        onEvaluate("Repeat phrase: '${lesson.phraseToHear}'", bytes)
                    }
                    when (speechEvalState) {
                        is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                        is AsyncState.Success -> SpeechEvalFeedbackCard(speechEvalState.data, isMalayalamEnabled) { audioManager.speak(it) }
                        AsyncState.Idle -> {}
                    }
                    OutlinedButton(
                        onClick = { onClearEval(); step = 2 },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text("Next: Use It Real-Life →") }
                }
                2 -> {
                    TurnStatusBadge(isSpeakTurn = true)
                    Text(lesson.usePrompt, style = MaterialTheme.typography.titleMedium)
                    val scaffold = remember(lesson.id) {
                        ScaffoldedQuestion(
                            question = lesson.usePrompt,
                            sampleAnswer = lesson.phraseToHear,
                            sampleMalayalam = lesson.malayalamHint,
                            sentenceStarter = "Could I have",
                            keyWords = listOf("please", "could I", "thank you"),
                            topicHint = "Polite everyday request"
                        )
                    }
                    AnswerScaffoldCard(level, scaffold, isMalayalamEnabled) { audioManager.speak(it) }
                    VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Speak Your Answer") { bytes ->
                        onEvaluate("Use prompt: '${lesson.usePrompt}'", bytes)
                    }
                    when (speechEvalState) {
                        is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                        is AsyncState.Success -> SpeechEvalFeedbackCard(speechEvalState.data, isMalayalamEnabled) { audioManager.speak(it) }
                        AsyncState.Idle -> {}
                    }
                    OutlinedButton(
                        onClick = { onClearEval(); step = 3 },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text("Next: Quick Win Game →") }
                }
                3 -> {
                    Text(lesson.gameQuestion, style = MaterialTheme.typography.titleMedium)
                    lesson.gameOptions.forEachIndexed { idx, opt ->
                        Button(
                            onClick = {
                                if (idx == lesson.gameAnswerIndex) {
                                    gameFeedback = "🎉 Spot on! Micro-lesson complete! +30 XP"
                                    onCompleteLesson()
                                } else {
                                    gameFeedback = "Almost! Try the polite choice."
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) { Text(opt) }
                    }
                    gameFeedback?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, color = TurnSpeakGreen)
                        OutlinedButton(onClick = { step = 0; gameFeedback = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("Practice Again")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PictureVocabularySection(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager
) {
    val words = remember(level) {
        LearningContent.pictureVocabulary.filter { it.level == level }
            .ifEmpty { LearningContent.pictureVocabulary }
    }
    var revealedWord by remember { mutableStateOf<String?>(null) }

    Text("Tap any card to hear it and see its Malayalam meaning.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)

    words.forEach { item ->
        val showMl = isMalayalamEnabled || revealedWord == item.word
        Surface(
            onClick = {
                revealedWord = item.word
                audioManager.speak("${item.word}. ${item.example}")
            },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().testTag("vocab_card_${item.word}")
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(item.emoji, fontSize = 40.sp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.word, style = MaterialTheme.typography.titleLarge)
                    Text(item.example, style = MaterialTheme.typography.bodyMedium)
                    AnimatedVisibility(visible = showMl) {
                        Text(item.malayalam, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear ${item.word}", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun GrammarPatternsSection(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    onEvaluate: (String, ByteArray?) -> Unit
) {
    val pattern = remember(level) {
        LearningContent.grammarPatterns.find { it.level == level } ?: LearningContent.grammarPatterns.first()
    }

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(pattern.title, style = MaterialTheme.typography.titleLarge)
            Text(pattern.oneLineTip, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
            if (isMalayalamEnabled) {
                Text(pattern.malayalamTip, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            }
            Text("Tap any example to hear:", style = MaterialTheme.typography.labelLarge)
            pattern.examples.forEach { ex ->
                Surface(
                    onClick = { audioManager.speak(ex) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(ex, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak example")
                    }
                }
            }
            TurnStatusBadge(isSpeakTurn = true)
            Text(pattern.promptToCreate, style = MaterialTheme.typography.titleMedium)
            VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Speak Your Sentence") { bytes ->
                onEvaluate("Grammar pattern '${pattern.title}': learner makes their own sentence.", bytes)
            }
            when (speechEvalState) {
                is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                is AsyncState.Success -> SpeechEvalFeedbackCard(speechEvalState.data, isMalayalamEnabled) { audioManager.speak(it) }
                AsyncState.Idle -> {}
            }
        }
    }
}

@Composable
private fun FlashcardsSection(
    flashcards: List<FlashcardEntity>,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    onReview: (FlashcardEntity, Int) -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    val savedSources = remember { setOf("tapped", "missed", "ml_en_missed", "daily_call") }
    val filtered = remember(flashcards, filter) {
        val base = when (filter) {
            "Saved & Missed" -> flashcards.filter { it.source in savedSources }
            else -> flashcards
        }.ifEmpty { flashcards }
        base.sortedBy { it.nextReviewTimestamp }
    }

    Text("Vocabulary Bank & Spaced-Repetition Cards", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("All", "Saved & Missed").forEach { label ->
            val count = if (label == "All") flashcards.size else flashcards.count { it.source in savedSources }
            FilterChip(
                selected = filter == label,
                onClick = { filter = label },
                label = { Text("$label ($count)") }
            )
        }
    }

    if (filtered.isEmpty()) {
        Text("Tap or practice IELTS words to fill your Vocabulary Bank.", style = MaterialTheme.typography.bodyLarge)
        return
    }
    var index by remember(filter) { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val card = filtered[index % filtered.size]

    Surface(
        onClick = {
            flipped = !flipped
            audioManager.speak("${card.word}. ${card.exampleSentence}")
        },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp).testTag("flashcard_surface")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = "${card.category} · ${card.source}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(card.emoji, fontSize = 48.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(card.word, style = MaterialTheme.typography.headlineMedium)
            if (card.meaning.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(card.meaning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (flipped || isMalayalamEnabled) "${card.exampleSentence}\n${card.malayalamMeaning}".trim() else "Tap card to hear & flip",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { onReview(card, 0); flipped = false; index++ },
            modifier = Modifier.weight(1f).height(52.dp)
        ) { Text("Hard") }
        Button(
            onClick = { onReview(card, 1); flipped = false; index++ },
            modifier = Modifier.weight(1f).height(52.dp)
        ) { Text("Good") }
        FilledTonalButton(
            onClick = { onReview(card, 2); flipped = false; index++ },
            modifier = Modifier.weight(1f).height(52.dp)
        ) { Text("Easy") }
    }
}
