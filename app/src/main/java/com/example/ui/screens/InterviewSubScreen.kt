package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.IeltsVocabWord
import com.example.audio.AudioSpeechManager
import com.example.data.LearningContent
import com.example.ui.components.AnswerScaffoldCard
import com.example.ui.components.HighlightedIeltsText
import com.example.ui.components.LikelyTopicsBanner
import com.example.ui.components.SpeechEvalFeedbackCard
import com.example.ui.components.TargetWordsRow
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnListenRed
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.InterviewSessionState

@Composable
fun InterviewSubScreen(
    currentLevel: String,
    session: InterviewSessionState?,
    loading: Boolean,
    error: String?,
    unlockedHardScenarios: Boolean,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onStartScenario: (String, Int) -> Unit,
    onReadyToSpeak: () -> Unit,
    onSubmitAudio: (ByteArray?) -> Unit,
    onRetryQuestion: () -> Unit,
    onAskFollowUp: () -> Unit,
    onNextQuestion: () -> Unit,
    onFinishEarly: () -> Unit,
    onExit: () -> Unit
) {
    var questionCount by remember { mutableIntStateOf(6) }

    if (loading) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator()
            Text("Researching recent interview trends & generating fresh questions...", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    if (error != null && session == null) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(error, color = MaterialTheme.colorScheme.onErrorContainer)
                Button(onClick = onExit) { Text("Back") }
            }
        }
        return
    }

    if (session == null) {
        Text("Pick a voice interview (10–20 min):", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Questions:", style = MaterialTheme.typography.labelLarge)
            listOf(6, 8, 10).forEach { cnt ->
                FilterChip(
                    selected = questionCount == cnt,
                    onClick = { questionCount = cnt },
                    label = { Text("$cnt Qs") }
                )
            }
        }
        LearningContent.interviewScenarios.forEach { scenario ->
            val isLocked = scenario.isHard && !unlockedHardScenarios
            Surface(
                onClick = { if (!isLocked) onStartScenario(scenario.title, questionCount) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().testTag("scenario_${scenario.id}")
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(scenario.emoji, fontSize = 32.sp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(scenario.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isLocked) "Score 70%+ in an easier interview to unlock" else scenario.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isLocked) WarmAmber else MaterialTheme.colorScheme.outline
                        )
                        if (isMalayalamEnabled) {
                            Text(scenario.malayalamHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (isLocked) {
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = WarmAmber)
                    }
                }
            }
        }
        return
    }

    if (session.turnPhase == "SUMMARY") {
        val avg = if (session.scores.isEmpty()) 0 else session.scores.average().toInt()
        val passed = avg >= 70
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (passed) "🎉 Interview Passed!" else "Good Effort!", style = MaterialTheme.typography.headlineSmall)
                Text("Average Score: $avg%", style = MaterialTheme.typography.titleLarge, color = if (passed) TurnSpeakGreen else WarmAmber)
                Text("Strongest Area: ${session.strongestArea}", style = MaterialTheme.typography.bodyLarge)
                Text("Focus Next: ${session.weakestArea}", style = MaterialTheme.typography.bodyLarge)
                if (session.usedTargetWords.isNotEmpty()) {
                    Text("✅ Target Words Used Correctly: ${session.usedTargetWords.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = TurnSpeakGreen)
                }
                if (session.collectedVocab.isNotEmpty()) {
                    Text("New Vocabulary: ${session.collectedVocab.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = if (passed) "70%+ achieved! Advanced interview scenarios are now unlocked." else "Tip: Try Everyday Situations or Micro-Lessons to build confidence toward 70%+.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Button(onClick = onExit, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    Text("Done")
                }
            }
        }
        return
    }

    val isRedListen = session.turnPhase == "RED_LISTEN"
    val isGreenSpeak = session.turnPhase == "GREEN_SPEAK"
    val turnBg = when {
        isRedListen -> TurnListenRed.copy(alpha = 0.10f)
        isGreenSpeak -> TurnSpeakGreen.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surface
    }

    LikelyTopicsBanner(session.likelyTopicsTag, session.predictionNote)
    TargetWordsRow(
        words = session.targetWords,
        title = "Target Interview/IELTS Words (try using them when speaking):",
        onTapWord = onTapVocabWord
    )

    Surface(shape = MaterialTheme.shapes.extraLarge, color = turnBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(session.scenarioTitle, style = MaterialTheme.typography.labelLarge)
                Text("Q${session.currentIndex + 1}/${session.questions.size}", style = MaterialTheme.typography.labelLarge)
            }

            when (session.turnPhase) {
                "RED_LISTEN" -> {
                    TurnStatusBadge(isSpeakTurn = false)
                    if (session.isFollowUp) {
                        Text("Follow-up Question:", style = MaterialTheme.typography.labelMedium, color = TurnListenRed)
                    }
                    HighlightedIeltsText(
                        text = session.activeQuestion.question,
                        vocabWords = session.targetWords,
                        style = MaterialTheme.typography.titleLarge,
                        onTapWord = onTapVocabWord
                    )
                    AnswerScaffoldCard(currentLevel, session.activeQuestion, isMalayalamEnabled) { audioManager.speak(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { audioManager.speak(session.activeQuestion.question) { onReadyToSpeak() } },
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Replay question")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Replay")
                        }
                        Button(
                            onClick = {
                                audioManager.stopSpeaking()
                                onReadyToSpeak()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TurnSpeakGreen),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("ready_speak_btn")
                        ) { Text("Speak Now") }
                    }
                }
                "GREEN_SPEAK" -> {
                    TurnStatusBadge(isSpeakTurn = true)
                    HighlightedIeltsText(
                        text = session.activeQuestion.question,
                        vocabWords = session.targetWords,
                        style = MaterialTheme.typography.titleMedium,
                        onTapWord = onTapVocabWord
                    )
                    AnswerScaffoldCard(currentLevel, session.activeQuestion, isMalayalamEnabled) { audioManager.speak(it) }
                    VoiceCaptureControl(
                        audioManager = audioManager,
                        buttonLabel = "Start Answering",
                        autoStart = true,
                        onAudioReady = onSubmitAudio
                    )
                }
                "EVALUATING" -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Listening & scoring your voice...", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                "FEEDBACK" -> {
                    val eval = session.latestEval
                    if (eval != null) {
                        Text(
                            text = "Relevance ${eval.relevance}% · Grammar ${eval.grammar}% · Fluency ${eval.fluency}% · Vocab ${eval.vocabulary}% · Confidence ${eval.confidence}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                        SpeechEvalFeedbackCard(eval, isMalayalamEnabled) { audioManager.speak(it) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onRetryQuestion,
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        if (!session.isFollowUp) {
                            FilledTonalButton(
                                onClick = onAskFollowUp,
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) { Text("Follow-Up") }
                        }
                    }
                    Button(
                        onClick = onNextQuestion,
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("next_interview_q_btn")
                    ) {
                        Text(if (session.currentIndex + 1 >= session.questions.size) "View Session Summary" else "Next Question →")
                    }
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (session.scores.isNotEmpty()) {
            TextButton(onClick = onFinishEarly, modifier = Modifier.weight(1f)) { Text("Finish & Summary") }
        }
        TextButton(onClick = onExit, modifier = Modifier.weight(1f)) { Text("Exit Interview") }
    }
}
