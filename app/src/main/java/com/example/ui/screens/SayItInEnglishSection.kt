package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.data.FlashcardEntity
import com.example.data.LearningContent
import com.example.data.SayItDrillItem
import com.example.ui.components.SpeechEvalFeedbackCard
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnListenRed
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState

@Composable
fun SayItInEnglishSection(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    c1DrillsState: AsyncState<List<SayItDrillItem>>,
    missedCards: List<FlashcardEntity>,
    onSpeakMalayalam: (String, (() -> Unit)?) -> Unit,
    onLoadC1Drills: () -> Unit,
    onEvaluateSayIt: (SayItDrillItem, ByteArray?) -> Unit,
    onWrongBlankOption: (SayItDrillItem) -> Unit,
    onClearEval: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val malayalamVoiceMode by audioManager.malayalamVoiceMode.collectAsState()
    val isSpeaking by audioManager.isSpeaking.collectAsState()

    var mode by remember { mutableStateOf("fill_blank") } // "fill_blank" or "speak_only"
    var reviewMissedOnly by remember { mutableStateOf(false) }
    var currentIndex by remember(level, reviewMissedOnly) { mutableIntStateOf(0) }
    var selectedOptionIdx by remember { mutableStateOf<Int?>(null) }
    var blankSolved by remember { mutableStateOf(false) }
    var blankFeedback by remember { mutableStateOf<String?>(null) }
    var isGreenSpeakTurn by remember { mutableStateOf(false) }

    LaunchedEffect(level) {
        if (level == "C1" && c1DrillsState is AsyncState.Idle) {
            onLoadC1Drills()
        }
    }

    val c1Items = (c1DrillsState as? AsyncState.Success)?.data.orEmpty()
    val levelDrills = remember(level, c1Items, reviewMissedOnly, missedCards) {
        if (reviewMissedOnly && missedCards.isNotEmpty()) {
            missedCards.mapIndexed { idx, card ->
                val cleanSentence = card.word
                val words = cleanSentence.split(" ")
                val blankTarget = words.getOrElse(1.coerceAtMost(words.lastIndex)) { cleanSentence }
                val blanked = cleanSentence.replaceFirst(blankTarget, "___")
                SayItDrillItem(
                    id = "review_$idx",
                    level = card.level,
                    grammarPattern = card.category.ifBlank { "Spaced Repetition Review" },
                    malayalamSentence = card.malayalamMeaning.ifBlank { "Translate & say: ${card.word}" },
                    englishSentence = cleanSentence,
                    blankSentence = if (blanked == cleanSentence) "___ $cleanSentence" else blanked,
                    blankOptions = listOf(blankTarget, "does", "making", "always").distinct().take(4),
                    correctOptionIndex = 0,
                    topicHint = card.meaning.ifBlank { "Missed item review" }
                )
            }
        } else if (level == "C1") {
            c1Items.ifEmpty { LearningContent.sayItDrills.filter { it.level == "B2" } }
        } else {
            val idx = LearningContent.levels.indexOf(level).coerceAtLeast(0)
            val eligibleLevels = LearningContent.levels.take(idx + 1).toSet()
            val matched = LearningContent.sayItDrills.filter { it.level in eligibleLevels }
            val currentLvl = matched.filter { it.level == level }
            (currentLvl + matched.filter { it.level != level }).ifEmpty { LearningContent.sayItDrills }
        }
    }

    val activeDrill = levelDrills[currentIndex % levelDrills.size]

    fun resetTurnForIndex(nextIdx: Int) {
        currentIndex = nextIdx
        selectedOptionIdx = null
        blankSolved = false
        blankFeedback = null
        isGreenSpeakTurn = false
        onClearEval()
    }

    // Modes + Review Missed Queue
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        FilterChip(
            selected = mode == "fill_blank",
            onClick = { mode = "fill_blank"; blankFeedback = null },
            label = { Text("Fill Blank + Say") },
            modifier = Modifier.testTag("say_it_mode_blank")
        )
        FilterChip(
            selected = mode == "speak_only",
            onClick = { mode = "speak_only"; blankSolved = true; blankFeedback = null },
            label = { Text("Speak Only") },
            modifier = Modifier.testTag("say_it_mode_speak")
        )
        if (missedCards.isNotEmpty()) {
            FilterChip(
                selected = reviewMissedOnly,
                onClick = { reviewMissedOnly = !reviewMissedOnly },
                label = { Text("Review (${missedCards.size})") },
                modifier = Modifier.testTag("say_it_review_chip")
            )
        }
    }

    if (level == "C1") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("C1 Auto-Generated Drills", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            TextButton(onClick = onLoadC1Drills) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New C1 Set")
            }
        }
        if (c1DrillsState is AsyncState.Loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }

    // Main Drill Card
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("say_it_drill_card")
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = "${activeDrill.grammarPattern} · ${activeDrill.level}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${(currentIndex % levelDrills.size) + 1} / ${levelDrills.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            TurnStatusBadge(
                isSpeakTurn = isGreenSpeakTurn && !isSpeaking,
                labelOverride = if (isGreenSpeakTurn && !isSpeaking) {
                    "● GREEN — Say It in English!"
                } else {
                    "● RED — Listen in Malayalam"
                }
            )

            // RED: Malayalam sentence + voice playback (ml-IN TTS or Gemini WAV fallback)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = activeDrill.malayalamSentence,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val audioModeHint = when (malayalamVoiceMode) {
                        "device" -> "ml-IN voice ready"
                        "gemini_fallback" -> "Gemini Malayalam audio fallback"
                        else -> "Read Malayalam text above"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isGreenSpeakTurn = false
                                onSpeakMalayalam(activeDrill.malayalamSentence) {
                                    isGreenSpeakTurn = true
                                }
                            },
                            modifier = Modifier.height(50.dp).testTag("say_it_listen_ml_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear Malayalam")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSpeaking) "Playing..." else "Hear Malayalam")
                        }
                        Text(
                            text = audioModeHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            // Level Scaffolding Card (A1 full answer + options, A2 options/pattern, B1 first word, B2 topic, C1 zero hints)
            if (level != "C1") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        when (level) {
                            "A1" -> {
                                Text("A1 Helper — English Answer:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text("\"${activeDrill.englishSentence}\"", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            }
                            "A2" -> {
                                Text("A2 Helper — Pattern: ${activeDrill.grammarPattern}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            "B1" -> {
                                val firstWord = activeDrill.englishSentence.split(" ").firstOrNull().orEmpty()
                                Text("B1 Hint — Starts with: \"$firstWord...\"", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            "B2" -> {
                                Text("B2 Topic Hint: ${activeDrill.topicHint}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // Fill-in-the-blank interactive options (if mode == "fill_blank")
            if (mode == "fill_blank") {
                Text("Step 1: Tap the missing word", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (blankSolved) activeDrill.englishSentence else activeDrill.blankSentence,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (blankSolved) TurnSpeakGreen else MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeDrill.blankOptions.forEachIndexed { idx, opt ->
                        val isChosen = selectedOptionIdx == idx
                        val isRight = idx == activeDrill.correctOptionIndex
                        OutlinedButton(
                            onClick = {
                                selectedOptionIdx = idx
                                if (isRight) {
                                    blankSolved = true
                                    isGreenSpeakTurn = true
                                    blankFeedback = "✅ Right! Now SAY the full sentence aloud."
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else {
                                    blankSolved = false
                                    blankFeedback = "❌ Not quite — added to your review queue. Try another option."
                                    onWrongBlankOption(activeDrill)
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = when {
                                    isChosen && isRight -> TurnSpeakGreen.copy(alpha = 0.16f)
                                    isChosen && !isRight -> TurnListenRed.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(opt, maxLines = 1)
                        }
                    }
                }

                blankFeedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (blankSolved) TurnSpeakGreen else TurnListenRed
                    )
                }
            }

            // Step 2: Speak aloud in GREEN turn
            val readyToSpeak = mode == "speak_only" || blankSolved
            if (readyToSpeak) {
                Text(
                    text = if (mode == "fill_blank") "Step 2: Now say the full sentence aloud" else "Say the English sentence aloud",
                    style = MaterialTheme.typography.titleSmall
                )
                VoiceCaptureControl(
                    audioManager = audioManager,
                    buttonLabel = "Say It in English",
                    maxSeconds = 25
                ) { bytes ->
                    isGreenSpeakTurn = false
                    onEvaluateSayIt(activeDrill, bytes)
                }
            } else {
                Text(
                    text = "Pick the right word above to unlock the green mic.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            when (speechEvalState) {
                is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                is AsyncState.Success -> {
                    val eval = speechEvalState.data
                    SpeechEvalFeedbackCard(
                        eval = eval,
                        showMalayalam = isMalayalamEnabled,
                        onListenModelAnswer = { audioManager.speak(it, 0.92f) }
                    )
                    if (eval.score < 70) {
                        Text(
                            text = "Added to your spaced-repetition Review queue so you can master it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TurnSpeakGreen, modifier = Modifier.size(18.dp))
                            Text("Nice speaking! +30 XP earned", style = MaterialTheme.typography.labelLarge, color = TurnSpeakGreen)
                        }
                    }
                }
                AsyncState.Idle -> {}
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { resetTurnForIndex((currentIndex - 1 + levelDrills.size) % levelDrills.size) },
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Previous") }
                Button(
                    onClick = { resetTurnForIndex((currentIndex + 1) % levelDrills.size) },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("say_it_next_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Next Sentence")
                }
            }
        }
    }
}
