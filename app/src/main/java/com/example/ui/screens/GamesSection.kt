package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.data.LearningContent
import com.example.ui.components.SpeechEvalFeedbackCard
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState
import kotlinx.coroutines.delay

@Composable
fun GamesSection(
    currentLevel: String,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    showMalayalam: Boolean,
    onSpeakCheck: (String, ByteArray?) -> Unit,
    onGameWon: (String, Int) -> Unit
) {
    var activeGame by remember { mutableStateOf("menu") }

    when (activeGame) {
        "menu" -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Play & Speak ($currentLevel)", style = MaterialTheme.typography.titleLarge)
                GameMenuCard("🎙️ Say-It-To-Win", "Hear a phrase and speak it clearly to score 70%+") {
                    activeGame = "say_it"
                }
                GameMenuCard("🖼️ Listen & Pick Picture", "Hear the word and tap the matching picture") {
                    activeGame = "pick_pic"
                }
                GameMenuCard("🔗 Word Match", "Match English words with their meanings") {
                    activeGame = "word_match"
                }
                GameMenuCard("❓ Quick Quiz ($currentLevel)", "Short leveled spoken & listening quiz") {
                    activeGame = "quick_quiz"
                }
                GameMenuCard("⚡ Speed Words", "45-second rapid vocabulary challenge") {
                    activeGame = "speed_words"
                }
            }
        }
        "say_it" -> SayItToWinGame(
            audioManager = audioManager,
            speechEvalState = speechEvalState,
            showMalayalam = showMalayalam,
            onCheck = onSpeakCheck,
            onFinish = { score ->
                onGameWon("Say-It-To-Win", score)
                activeGame = "menu"
            },
            onBack = { activeGame = "menu" }
        )
        "word_match" -> WordMatchGame(
            onFinish = { score ->
                onGameWon("Word Match", score)
                activeGame = "menu"
            },
            onBack = { activeGame = "menu" }
        )
        "quick_quiz" -> QuickQuizGame(
            level = currentLevel,
            audioManager = audioManager,
            onFinish = { score ->
                onGameWon("Quick Quiz ($currentLevel)", score)
                activeGame = "menu"
            },
            onBack = { activeGame = "menu" }
        )
        "pick_pic" -> ListenPickPictureGame(
            audioManager = audioManager,
            onFinish = { score ->
                onGameWon("Listen & Pick Picture", score)
                activeGame = "menu"
            },
            onBack = { activeGame = "menu" }
        )
        "speed_words" -> SpeedWordsGame(
            onFinish = { score ->
                onGameWon("Speed Words", score)
                activeGame = "menu"
            },
            onBack = { activeGame = "menu" }
        )
    }
}

@Composable
private fun GameMenuCard(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun WordMatchGame(
    onFinish: (Int) -> Unit,
    onBack: () -> Unit
) {
    val pairs = remember {
        listOf(
            "Delicious" to "Very tasty",
            "Reliable" to "Trustworthy",
            "Commute" to "Travel to work",
            "Resilient" to "Strong in tough times"
        )
    }
    val meanings = remember { pairs.map { it.second }.shuffled() }
    var selectedWord by remember { mutableStateOf<String?>(null) }
    var matchedWords by remember { mutableStateOf<Set<String>>(emptySet()) }
    var mistakes by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("← All Games") }
        Text("Tap a word, then tap its matching meaning.", style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pairs.forEach { (word, _) ->
                    val isMatched = word in matchedWords
                    val isSelected = selectedWord == word
                    OutlinedButton(
                        onClick = { if (!isMatched) selectedWord = word },
                        enabled = !isMatched,
                        colors = if (isSelected) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) { Text(word) }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                meanings.forEach { meaning ->
                    val ownerWord = pairs.first { it.second == meaning }.first
                    val isMatched = ownerWord in matchedWords
                    Button(
                        onClick = {
                            val sw = selectedWord
                            if (sw != null && !isMatched) {
                                if (sw == ownerWord) {
                                    val updated = matchedWords + sw
                                    matchedWords = updated
                                    selectedWord = null
                                    if (updated.size == pairs.size) {
                                        val score = (100 - mistakes * 15).coerceAtLeast(50)
                                        onFinish(score)
                                    }
                                } else {
                                    mistakes++
                                    selectedWord = null
                                }
                            }
                        },
                        enabled = !isMatched,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) { Text(meaning, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun QuickQuizGame(
    level: String,
    audioManager: AudioSpeechManager,
    onFinish: (Int) -> Unit,
    onBack: () -> Unit
) {
    val questions = remember(level) {
        when (level) {
            "A1", "A2" -> listOf(
                Triple("Polite coffee request:", listOf("Could I have a coffee?", "Give coffee now.", "I want coffee fast."), 0),
                Triple("Past tense of 'go':", listOf("goed", "went", "going"), 1),
                Triple("At the clinic: 'I ___ a fever.'", listOf("have", "am having been", "has"), 0)
            )
            else -> listOf(
                Triple("Best formal contrast connector:", listOf("However", "Also because", "And so"), 0),
                Triple("Meaning of 'resilient':", listOf("Quick to recover", "Very fragile", "Always late"), 0),
                Triple("Correct inversion:", listOf("Seldom have I seen this.", "Seldom I have seen this.", "Seldom did I saw this."), 0)
            )
        }
    }
    var idx by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    val q = questions[idx]

    LaunchedEffect(idx) { audioManager.speak(q.first) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("← All Games") }
        Text("Level $level Quiz (${idx + 1}/${questions.size})", style = MaterialTheme.typography.titleMedium)
        Text(q.first, style = MaterialTheme.typography.titleLarge)
        q.second.forEachIndexed { optIdx, opt ->
            Button(
                onClick = {
                    val nextCorrect = if (optIdx == q.third) correct + 1 else correct
                    if (idx < questions.lastIndex) {
                        correct = nextCorrect
                        idx++
                    } else {
                        onFinish((nextCorrect * 100) / questions.size)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(opt) }
        }
    }
}

@Composable
private fun SayItToWinGame(
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    showMalayalam: Boolean,
    onCheck: (String, ByteArray?) -> Unit,
    onFinish: (Int) -> Unit,
    onBack: () -> Unit
) {
    val target = remember { LearningContent.pictureVocabulary.random() }
    val isSpeaking by audioManager.isSpeaking.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = onBack) { Text("← All Games") }
        TurnStatusBadge(isSpeakTurn = !isSpeaking)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(target.emoji, fontSize = 52.sp)
                Text(target.word, style = MaterialTheme.typography.headlineMedium)
                Text(target.example, style = MaterialTheme.typography.bodyLarge)
                if (showMalayalam) Text(target.malayalam, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                FilledTonalButton(onClick = { audioManager.speak("${target.word}. ${target.example}") }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hear Word")
                }
            }
        }
        VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Say It Now") { bytes ->
            onCheck("Say-It-To-Win pronunciation target: '${target.word}' in sentence '${target.example}'", bytes)
        }
        when (speechEvalState) {
            is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
            is AsyncState.Success -> {
                SpeechEvalFeedbackCard(speechEvalState.data, showMalayalam) { audioManager.speak(it) }
                Button(onClick = { onFinish(speechEvalState.data.score) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Claim Game XP")
                }
            }
            AsyncState.Idle -> {}
        }
    }
}

@Composable
private fun ListenPickPictureGame(
    audioManager: AudioSpeechManager,
    onFinish: (Int) -> Unit,
    onBack: () -> Unit
) {
    val pool = remember { LearningContent.pictureVocabulary.shuffled().take(4) }
    var round by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val target = pool[round]

    LaunchedEffect(round) { audioManager.speak(target.word) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = onBack) { Text("← All Games") }
        TurnStatusBadge(isSpeakTurn = false, labelOverride = "● LISTEN & PICK")
        Text("Round ${round + 1} of ${pool.size}", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { audioManager.speak(target.word) }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Play word")
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tap to Hear Word Again")
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            pool.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { item ->
                        Surface(
                            onClick = {
                                val isRight = item.word == target.word
                                val nextCorrect = if (isRight) correct + 1 else correct
                                feedback = if (isRight) "Correct! ${item.word}" else "That was ${item.word}"
                                if (round < pool.lastIndex) {
                                    correct = nextCorrect
                                    round++
                                } else {
                                    onFinish((nextCorrect * 100) / pool.size)
                                }
                            },
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.weight(1f).height(110.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(item.emoji, fontSize = 44.sp)
                            }
                        }
                    }
                }
            }
        }
        feedback?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = TurnSpeakGreen) }
    }
}

@Composable
private fun SpeedWordsGame(
    onFinish: (Int) -> Unit,
    onBack: () -> Unit
) {
    val questions = remember {
        listOf(
            Triple("Delicious", listOf("Very tasty", "Very loud", "Very cold"), 0),
            Triple("Reliable", listOf("Lazy", "Trustworthy", "Expensive"), 1),
            Triple("Commute", listOf("Daily travel to work", "Cooking dinner", "Sleeping late"), 0),
            Triple("Sustainable", listOf("Short-lived", "Eco-friendly & lasting", "Broken"), 1),
            Triple("Eloquent", listOf("Clear & expressive", "Shy", "Angry"), 0)
        )
    }
    var secondsLeft by remember { mutableIntStateOf(45) }
    var index by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        onFinish((correct * 100) / questions.size)
    }

    val q = questions[index]
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = onBack) { Text("← All Games") }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Speed Words", style = MaterialTheme.typography.titleLarge)
            Text("${secondsLeft}s left", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("What does this mean?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(6.dp))
                Text(q.first, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("speed_word_prompt"))
            }
        }
        q.second.forEachIndexed { optIdx, opt ->
            OutlinedButton(
                onClick = {
                    val nextCorrect = if (optIdx == q.third) correct + 1 else correct
                    if (index < questions.lastIndex) {
                        correct = nextCorrect
                        index++
                    } else {
                        onFinish((nextCorrect * 100) / questions.size)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(opt, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
