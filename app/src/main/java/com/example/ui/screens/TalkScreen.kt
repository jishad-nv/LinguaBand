package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ai.IeltsVocabWord
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.data.LearningContent
import com.example.ui.components.SpeechEvalFeedbackCard
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState
import com.example.ui.viewmodel.ChatMessage
import com.example.ui.viewmodel.InterviewSessionState

@Composable
fun TalkScreen(
    currentLevel: String,
    unlockedHardInterviews: Boolean,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    interviewSession: InterviewSessionState?,
    interviewLoading: Boolean,
    interviewError: String?,
    speechEvalState: AsyncState<SpeechEvalResult>,
    chatMessages: List<ChatMessage>,
    chatLoading: Boolean,
    chatError: String?,
    initialSection: String = "interview",
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onStartInterview: (String, Int) -> Unit,
    onReadyInterviewSpeak: () -> Unit,
    onSubmitInterviewAudio: (ByteArray?) -> Unit,
    onRetryInterview: () -> Unit,
    onAskFollowUp: () -> Unit,
    onNextInterviewQ: () -> Unit,
    onFinishInterview: () -> Unit,
    onExitInterview: () -> Unit,
    onEvaluateSpeech: (String, ByteArray?, String) -> Unit,
    onClearSpeechEval: () -> Unit,
    onSendVoiceChat: (String, ByteArray?, Boolean) -> Unit,
    onResetChat: (String) -> Unit
) {
    var activeTab by remember(initialSection) { mutableStateOf(initialSection) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Speak & Practice", style = MaterialTheme.typography.headlineMedium)

        val tabs = listOf(
            "interview" to "Interview",
            "dialogue" to "Stories",
            "shadowing" to "Shadowing",
            "roleplay" to "Role-Play & Chat"
        )
        ScrollableTabRow(
            selectedTabIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0),
            edgePadding = 0.dp
        ) {
            tabs.forEach { (key, title) ->
                Tab(
                    selected = activeTab == key,
                    onClick = {
                        onClearSpeechEval()
                        activeTab = key
                    },
                    text = { Text(title) }
                )
            }
        }

        when (activeTab) {
            "interview" -> InterviewSubScreen(
                currentLevel = currentLevel,
                session = interviewSession,
                loading = interviewLoading,
                error = interviewError,
                unlockedHardScenarios = unlockedHardInterviews,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                onTapVocabWord = onTapVocabWord,
                onStartScenario = onStartInterview,
                onReadyToSpeak = onReadyInterviewSpeak,
                onSubmitAudio = onSubmitInterviewAudio,
                onRetryQuestion = onRetryInterview,
                onAskFollowUp = onAskFollowUp,
                onNextQuestion = onNextInterviewQ,
                onFinishEarly = onFinishInterview,
                onExit = onExitInterview
            )
            "dialogue" -> StoryDialogueSection(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                onEvaluate = { prompt, bytes -> onEvaluateSpeech(prompt, bytes, "speaking") },
                onClearEval = onClearSpeechEval
            )
            "shadowing" -> ShadowingSection(
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                speechEvalState = speechEvalState,
                onEvaluate = { prompt, bytes -> onEvaluateSpeech(prompt, bytes, "speaking") },
                onClearEval = onClearSpeechEval
            )
            "roleplay" -> RolePlayChatSection(
                level = currentLevel,
                isMalayalamEnabled = isMalayalamEnabled,
                audioManager = audioManager,
                messages = chatMessages,
                loading = chatLoading,
                error = chatError,
                onSendVoice = onSendVoiceChat,
                onResetChat = onResetChat
            )
        }
    }
}

@Composable
private fun StoryDialogueSection(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    onEvaluate: (String, ByteArray?) -> Unit,
    onClearEval: () -> Unit
) {
    val story = remember(level) {
        LearningContent.storyDialogues.find { it.level == level } ?: LearningContent.storyDialogues.first()
    }
    var lineIdx by remember(story.id) { mutableIntStateOf(0) }
    val currentLine = story.lines[lineIdx]

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${story.emoji} ${story.title}", style = MaterialTheme.typography.titleLarge)
            Text("Line ${lineIdx + 1} of ${story.lines.size} • ${currentLine.speaker}", style = MaterialTheme.typography.labelLarge)

            TurnStatusBadge(
                isSpeakTurn = currentLine.isUserTurn,
                labelOverride = if (currentLine.isUserTurn) "● SPEAK — Your Turn" else "● LISTEN — ${story.partnerRole}"
            )

            Text(currentLine.text, style = MaterialTheme.typography.headlineSmall)
            if (isMalayalamEnabled) {
                Text(currentLine.malayalamHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }

            if (!currentLine.isUserTurn) {
                Button(
                    onClick = { audioManager.speak(currentLine.text) },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Play ${story.partnerRole}'s Line")
                }
            } else {
                OutlinedButton(onClick = { audioManager.speak(currentLine.text) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear hint")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hear Model Pronunciation")
                }
                VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Speak Your Line") { bytes ->
                    onEvaluate("Dialogue roleplay line: '${currentLine.text}'", bytes)
                }
                when (speechEvalState) {
                    is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                    is AsyncState.Success -> SpeechEvalFeedbackCard(speechEvalState.data, isMalayalamEnabled) { audioManager.speak(it) }
                    AsyncState.Idle -> {}
                }
            }

            OutlinedButton(
                onClick = {
                    onClearEval()
                    lineIdx = (lineIdx + 1) % story.lines.size
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (lineIdx + 1 >= story.lines.size) "Restart Story" else "Next Line →")
            }
        }
    }
}

@Composable
private fun ShadowingSection(
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    onEvaluate: (String, ByteArray?) -> Unit,
    onClearEval: () -> Unit
) {
    var idx by remember { mutableIntStateOf(0) }
    val sentence = LearningContent.shadowingSentences[idx]
    val isSpeaking by audioManager.isSpeaking.collectAsState()

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TurnStatusBadge(isSpeakTurn = !isSpeaking)
            Text("Shadowing Drill", style = MaterialTheme.typography.titleLarge)
            Text("Hear the sentence, then repeat it right away for red/green word scores.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            Text("\"$sentence\"", style = MaterialTheme.typography.headlineSmall)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { audioManager.speak(sentence, 0.95f) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Normal speed")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Normal")
                }
                OutlinedButton(onClick = { audioManager.speak(sentence, 0.72f) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("Slow (0.7x)")
                }
            }

            VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Repeat Sentence Now") { bytes ->
                onEvaluate("Shadowing pronunciation check for exact sentence: '$sentence'", bytes)
            }

            when (speechEvalState) {
                is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                is AsyncState.Error -> Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                is AsyncState.Success -> SpeechEvalFeedbackCard(speechEvalState.data, isMalayalamEnabled) { audioManager.speak(it) }
                AsyncState.Idle -> {}
            }

            TextButton(
                onClick = {
                    onClearEval()
                    idx = (idx + 1) % LearningContent.shadowingSentences.size
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Try Another Sentence →") }
        }
    }
}

@Composable
private fun RolePlayChatSection(
    level: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    messages: List<ChatMessage>,
    loading: Boolean,
    error: String?,
    onSendVoice: (String, ByteArray?, Boolean) -> Unit,
    onResetChat: (String) -> Unit
) {
    val roles = listOf(
        "Friendly English Partner" to "Hi! How is your day going so far?",
        "Family Doctor" to "Hello, please sit down. What symptoms are you having today?",
        "Shopkeeper" to "Welcome to our store! How can I help you find something?",
        "Job Interviewer" to "Thanks for coming in! Tell me briefly about your background."
    )
    var selectedRole by remember { mutableStateOf(roles.first().first) }
    var voiceReplyEnabled by remember { mutableStateOf(true) }
    val isSpeaking by audioManager.isSpeaking.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScrollableTabRow(
            selectedTabIndex = roles.indexOfFirst { it.first == selectedRole }.coerceAtLeast(0),
            edgePadding = 0.dp
        ) {
            roles.forEach { (role, intro) ->
                Tab(
                    selected = selectedRole == role,
                    onClick = {
                        selectedRole = role
                        onResetChat(intro)
                        audioManager.speak(intro)
                    },
                    text = { Text(role) }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TurnStatusBadge(isSpeakTurn = !isSpeaking)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Voice AI", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(checked = voiceReplyEnabled, onCheckedChange = { voiceReplyEnabled = it })
            }
        }

        messages.forEach { msg ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (msg.isUser) "You" else selectedRole, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                    Text(msg.text, style = MaterialTheme.typography.bodyLarge)
                    if (!msg.isUser && msg.correction.isNotBlank()) {
                        Text("✨ Tip: ${msg.correction}", style = MaterialTheme.typography.bodySmall, color = TurnSpeakGreen)
                    }
                    if (!msg.isUser && isMalayalamEnabled && msg.malayalamHint.isNotBlank()) {
                        Text("💡 ${msg.malayalamHint}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Tap Mic to Reply by Voice") { bytes ->
            onSendVoice("$selectedRole (level $level)", bytes, voiceReplyEnabled)
        }
    }
}
