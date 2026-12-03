package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AudioSpeechManager
import com.example.ui.components.MascotCoachCard
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnListenRed
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.DailyCallSessionState

@Composable
fun DailyCallOverlay(
    callState: DailyCallSessionState,
    level: String,
    isMalayalamEnabled: Boolean,
    callError: String?,
    audioManager: AudioSpeechManager,
    onReadyToSpeak: () -> Unit,
    onSubmitAudio: (ByteArray?) -> Unit,
    onFinishCall: () -> Unit,
    onExitCall: () -> Unit
) {
    BackHandler { onExitCall() }

    val isSpeaking by audioManager.isSpeaking.collectAsState()
    val scrollState = rememberScrollState()

    // B2 and C1 are strictly English-only; A1-A2 always get Malayalam support; B1 optional
    val showMalayalamSupport = when (level) {
        "A1", "A2" -> true
        "B1" -> isMalayalamEnabled
        else -> false
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Call Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.PhoneInTalk, contentDescription = "Active Teacher Call", tint = TurnSpeakGreen)
                    Column {
                        Text("Daily Call with Pip", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${callState.topic} · Level $level (${if (showMalayalamSupport) "ML+EN" else "English Only"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onExitCall,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = TurnListenRed.copy(alpha = 0.14f),
                        contentColor = TurnListenRed
                    ),
                    modifier = Modifier.height(48.dp).testTag("daily_call_hangup_btn")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "Hang up", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("End")
                }
            }

            if (!callState.isFinished) {
                LinearProgressIndicator(
                    progress = { (callState.turnNumber.toFloat() / callState.maxTurns.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Turn ${callState.turnNumber.coerceAtMost(callState.maxTurns)} of ${callState.minTurns}–${callState.maxTurns}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                val isSpeakTurn = callState.turnPhase == "GREEN_SPEAK" && !isSpeaking
                TurnStatusBadge(
                    isSpeakTurn = isSpeakTurn,
                    labelOverride = when (callState.turnPhase) {
                        "EVALUATING" -> "Thinking about your reply..."
                        "GREEN_SPEAK" -> "● GREEN — Speak Your Reply!"
                        else -> "● RED — Teacher Pip Is Speaking"
                    }
                )

                // Teacher's prompt bubble
                MascotCoachCard(
                    message = callState.teacherMessage,
                    malayalamHint = callState.malayalamHint,
                    showMalayalam = showMalayalamSupport && callState.malayalamHint.isNotBlank()
                )

                OutlinedButton(
                    onClick = {
                        audioManager.speak(callState.teacherMessage, 0.94f) {
                            onReadyToSpeak()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Replay teacher voice")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hear Teacher Again")
                }

                if (callState.latestCorrection.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (callState.latestTranscript.isNotBlank()) {
                                Text("You said: \"${callState.latestTranscript}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                            }
                            Text("Gentle Tip: ${callState.latestCorrection}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                callError?.let { err ->
                    Text(err, color = TurnListenRed, style = MaterialTheme.typography.bodyMedium)
                }

                when (callState.turnPhase) {
                    "RED_LISTEN" -> {
                        Button(
                            onClick = {
                                audioManager.stopSpeaking()
                                onReadyToSpeak()
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("daily_call_ready_speak_btn")
                        ) {
                            Text("I'm Ready to Answer →")
                        }
                    }
                    "GREEN_SPEAK" -> {
                        VoiceCaptureControl(
                            audioManager = audioManager,
                            buttonLabel = "Reply to Teacher Pip",
                            autoStart = false,
                            maxSeconds = 45,
                            onAudioReady = onSubmitAudio
                        )
                        if (callState.turnNumber > callState.minTurns) {
                            TextButton(
                                onClick = onFinishCall,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Wrap Up Call & See Summary")
                            }
                        }
                    }
                    "EVALUATING" -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            } else {
                // Summary Card
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth().testTag("daily_call_summary_card")
                ) {
                    Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Call Complete! Great Job", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = TurnSpeakGreen.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Overall Call Score", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${callState.overallScore}%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TurnSpeakGreen
                                )
                            }
                        }

                        if (callState.newWords.isNotEmpty()) {
                            Text("New Words (saved to Vocab Bank):", style = MaterialTheme.typography.titleSmall)
                            Text(callState.newWords.joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }

                        Text("Mistakes to Watch:", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (callState.mistakes.isEmpty()) "Clean and natural speaking — no major errors!" else callState.mistakes.joinToString("\n• ", prefix = "• "),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("One Thing to Practice Tomorrow", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(callState.tomorrowFocus, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            }
                        }

                        Button(
                            onClick = onExitCall,
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("daily_call_done_btn")
                        ) {
                            Text("Back to Today")
                        }
                    }
                }
            }
        }
    }
}
