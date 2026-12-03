package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.data.LearningContent
import com.example.data.SessionHistoryEntity
import com.example.data.UserProgressEntity
import com.example.ui.components.MascotCoachCard
import com.example.ui.components.SkillChartCanvas
import com.example.ui.components.TurnStatusBadge
import com.example.ui.components.VoiceCaptureControl
import com.example.ui.theme.TurnListenRed
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState
import kotlinx.coroutines.launch

@Composable
fun MeScreen(
    progress: UserProgressEntity?,
    history: List<SessionHistoryEntity>,
    themeMode: String,
    isMalayalamEnabled: Boolean,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    onSetThemeMode: (String) -> Unit,
    onToggleMalayalam: (Boolean) -> Unit,
    onEvaluateCheckpointSpeak: (String, ByteArray?) -> Unit,
    onEvaluateCheckpointListen: (String, ByteArray?) -> Unit,
    onEvaluateCheckpointRead: (String, ByteArray?) -> Unit,
    onClearSpeechEval: () -> Unit,
    onCompleteThreeSkillCheckpoint: (Int, Int, Int) -> Unit,
    onCompletePlacement: (Int) -> Unit,
    onExportBackup: (suspend () -> String)? = null,
    onImportBackup: ((String) -> Unit)? = null,
    onResetProgress: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var showCheckpointDialog by remember { mutableStateOf(false) }
    var showPlacementDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && onExportBackup != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackup()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open file")
                }.fold(
                    onSuccess = { backupStatus = "Backup saved successfully." },
                    onFailure = { backupStatus = "Could not export backup." }
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onImportBackup != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Empty file")
            }.fold(
                onSuccess = { raw ->
                    onImportBackup(raw)
                    backupStatus = "Backup loaded."
                },
                onFailure = { backupStatus = "Could not read backup file." }
            )
        }
    }

    val skills = remember(progress) {
        listOf(
            "Speaking" to (progress?.speakingScore ?: 65),
            "Listening" to (progress?.listeningScore ?: 68),
            "Reading" to (progress?.readingScore ?: 70),
            "Vocabulary" to (progress?.vocabScore ?: 72),
            "Grammar" to (progress?.grammarScore ?: 64)
        )
    }
    val weakest = skills.minByOrNull { it.second }?.first ?: "Speaking"
    val nextLvl = LearningContent.nextLevel(progress?.level ?: "A1")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Me & Progress", style = MaterialTheme.typography.headlineMedium)

        MascotCoachCard(
            message = "Focus on $weakest next to boost your overall band!",
            malayalamHint = "$weakest കൂടുതൽ പരിശീലിച്ചാൽ നിങ്ങളുടെ സ്കോർ വേഗത്തിൽ ഉയരും!",
            showMalayalam = isMalayalamEnabled
        )

        // Level & 3-Skill Checkpoint Unlock Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current Level: ${progress?.level ?: "A1"}", style = MaterialTheme.typography.titleLarge)
                Text("Streak: ${progress?.streak ?: 1} Days • Total XP: ${progress?.xp ?: 120}", style = MaterialTheme.typography.bodyMedium)
                Text("Badges: ${progress?.badges ?: "First Step"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (nextLvl != null) {
                    Button(
                        onClick = {
                            onClearSpeechEval()
                            showCheckpointDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("checkpoint_btn")
                    ) {
                        Text("Unlock $nextLvl: 3-Skill Voice Check (70%+)")
                    }
                }
                OutlinedButton(
                    onClick = { showPlacementDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Retake Placement Test")
                }
            }
        }

        // Skill Chart
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Skill Breakdown", style = MaterialTheme.typography.titleLarge)
                SkillChartCanvas(skills = skills)
                Text("Recommended Next: 5-Min $weakest Voice Drill", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Settings: Light/Dark Mode & Malayalam Hints
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Appearance & Language", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "Auto", "light" to "Light", "dark" to "Dark").forEach { (mode, label) ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Malayalam Hints (മലയാളം)", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isMalayalamEnabled, onCheckedChange = onToggleMalayalam)
                }
            }
        }

        // Data, Backup & Reset
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Backup & Data", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Your streak, level, flashcards, and history are stored locally on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("linguaband_backup.json") },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Export JSON") }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Import JSON") }
                }
                backupStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (onResetProgress != null) {
                    TextButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Reset All Progress", color = TurnListenRed)
                    }
                }
            }
        }

        // Privacy & Legal
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Privacy & Legal", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Voice recordings are sent securely to Gemini AI for instant scoring and deleted immediately — never stored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Privacy Policy") }
                    OutlinedButton(
                        onClick = { showTermsDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Terms of Use") }
                }
            }
        }

        // Saved History
        Text("Recent Activity History", style = MaterialTheme.typography.titleLarge)
        if (history.isEmpty()) {
            Text("Complete an interview, game, or IELTS voice task to see your history here.", color = MaterialTheme.colorScheme.outline)
        } else {
            history.take(10).forEach { entry ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${entry.type} • ${entry.title}", style = MaterialTheme.typography.titleSmall)
                            Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                        }
                        Text(entry.scoreText, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showCheckpointDialog) {
        ThreeSkillCheckpointDialog(
            level = progress?.level ?: "A1",
            audioManager = audioManager,
            speechEvalState = speechEvalState,
            onEvaluateSpeak = onEvaluateCheckpointSpeak,
            onEvaluateListen = onEvaluateCheckpointListen,
            onEvaluateRead = onEvaluateCheckpointRead,
            onClearEval = onClearSpeechEval,
            onDismiss = {
                onClearSpeechEval()
                showCheckpointDialog = false
            },
            onComplete = { speakPct, listenPct, readPct ->
                onClearSpeechEval()
                showCheckpointDialog = false
                onCompleteThreeSkillCheckpoint(speakPct, listenPct, readPct)
            }
        )
    }

    if (showPlacementDialog) {
        PlacementTestDialog(
            audioManager = audioManager,
            onDismiss = { showPlacementDialog = false },
            onComplete = { pct ->
                showPlacementDialog = false
                onCompletePlacement(pct)
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Progress?") },
            text = {
                Text("This will clear your XP, streak, badges, Vocabulary Bank edits, and session history on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetProgress?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TurnListenRed)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    "1. Voice Audio: When you record a spoken answer, the temporary audio clip is sent over encrypted HTTPS via Firebase AI Logic & App Check solely to compute your feedback and score, and the local temporary file is deleted immediately after submission.\n\n" +
                        "2. Local Data: Your CEFR level, XP, streak, Vocabulary Bank, and session history stay on your device unless you manually export a JSON backup.\n\n" +
                        "3. No Account Required: LinguaBand does not require login or collect personal account profiles."
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms of Use") },
            text = {
                Text(
                    "LinguaBand is an educational English speaking and IELTS practice companion.\n\n" +
                        "• Predicted Practice Only: All IELTS passages, mock tests, and band estimates are AI-generated practice estimates—not official IELTS exam papers or official certification scores.\n\n" +
                        "• Fair Usage: Automated rate limits apply to prevent abuse and preserve service availability."
                )
            },
            confirmButton = {
                Button(onClick = { showTermsDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ThreeSkillCheckpointDialog(
    level: String,
    audioManager: AudioSpeechManager,
    speechEvalState: AsyncState<SpeechEvalResult>,
    onEvaluateSpeak: (String, ByteArray?) -> Unit,
    onEvaluateListen: (String, ByteArray?) -> Unit,
    onEvaluateRead: (String, ByteArray?) -> Unit,
    onClearEval: () -> Unit,
    onDismiss: () -> Unit,
    onComplete: (Int, Int, Int) -> Unit
) {
    // step 0: Speaking, step 1: Listening Repeat, step 2: Reading Aloud, step 3: Summary
    var step by remember { mutableIntStateOf(0) }
    var speakingPct by remember { mutableIntStateOf(0) }
    var listeningPct by remember { mutableIntStateOf(0) }
    var readingPct by remember { mutableIntStateOf(0) }
    var waitingStep by remember { mutableIntStateOf(-1) }

    val speakPrompt = when (level) {
        "A1" -> "Tell me your name, where you live, and one food you enjoy."
        "A2" -> "Describe your daily morning routine in three simple sentences."
        "B1" -> "Describe a useful skill you learned recently and how you use it."
        else -> "Explain one challenge in modern education and suggest a practical improvement."
    }
    val listenSentence = when (level) {
        "A1" -> "Could you please open the window because it is warm inside?"
        "A2" -> "The morning train leaves at eight fifteen from the main station."
        "B1" -> "Reading aloud every morning builds steady rhythm and clearer pronunciation."
        else -> "Effective communication depends on listening attentively before offering a thoughtful reply."
    }
    val readPassage = when (level) {
        "A1" -> "Community gardens bring neighbors together to grow fresh vegetables and share healthy meals."
        "A2" -> "Public libraries offer quiet study spaces, audio books, and free community workshops throughout the year."
        "B1" -> "Clear pronunciation helps listeners follow your ideas smoothly during interviews, meetings, and everyday conversations."
        else -> "Sustainable urban transport reduces traffic congestion while creating cleaner air and safer streets for pedestrians."
    }

    val isSpeaking by audioManager.isSpeaking.collectAsState()

    LaunchedEffect(step) {
        if (step == 1) audioManager.speak(listenSentence, 0.92f)
    }

    LaunchedEffect(speechEvalState, waitingStep) {
        if (waitingStep in 0..2 && speechEvalState is AsyncState.Success) {
            val score = speechEvalState.data.score
            when (waitingStep) {
                0 -> {
                    speakingPct = score
                    waitingStep = -1
                    onClearEval()
                    step = 1
                }
                1 -> {
                    listeningPct = score
                    waitingStep = -1
                    onClearEval()
                    step = 2
                }
                2 -> {
                    readingPct = score
                    waitingStep = -1
                    onClearEval()
                    step = 3
                }
            }
        } else if (speechEvalState is AsyncState.Error) {
            waitingStep = -1
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (step) {
                    0 -> "Checkpoint 1/3: Speaking ($level)"
                    1 -> "Checkpoint 2/3: Listening ($level)"
                    2 -> "Checkpoint 3/3: Reading ($level)"
                    else -> "Level $level Checkpoint Results"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    0 -> {
                        TurnStatusBadge(isSpeakTurn = true)
                        Text(speakPrompt, style = MaterialTheme.typography.bodyLarge)
                        VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Answer Aloud") { bytes ->
                            waitingStep = 0
                            onEvaluateSpeak("Checkpoint Speaking ($level): $speakPrompt", bytes)
                        }
                    }
                    1 -> {
                        TurnStatusBadge(isSpeakTurn = !isSpeaking)
                        Text("Listen to the sentence and repeat it word-for-word.", style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { audioManager.speak(listenSentence, 0.92f) }) {
                            Text("🔊 Replay Sentence")
                        }
                        VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Repeat Sentence Aloud") { bytes ->
                            waitingStep = 1
                            onEvaluateListen(listenSentence, bytes)
                        }
                    }
                    2 -> {
                        TurnStatusBadge(isSpeakTurn = true, labelOverride = "● READ ALOUD")
                        Text(readPassage, style = MaterialTheme.typography.bodyLarge)
                        VoiceCaptureControl(audioManager = audioManager, buttonLabel = "Read Passage Aloud") { bytes ->
                            waitingStep = 2
                            onEvaluateRead(readPassage, bytes)
                        }
                    }
                    3 -> {
                        val passed = speakingPct >= 70 && listeningPct >= 70 && readingPct >= 70
                        Text("Speaking: $speakingPct%", color = if (speakingPct >= 70) TurnSpeakGreen else TurnListenRed)
                        Text("Listening: $listeningPct%", color = if (listeningPct >= 70) TurnSpeakGreen else TurnListenRed)
                        Text("Reading: $readingPct%", color = if (readingPct >= 70) TurnSpeakGreen else TurnListenRed)
                        Text(
                            text = if (passed) "🎉 All 3 skills >= 70%! Tap Finish to unlock the next level." else "Score 70%+ in all three skills to unlock the next level.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                if (speechEvalState is AsyncState.Loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (speechEvalState is AsyncState.Error) {
                    Text(speechEvalState.message, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (step == 3) {
                Button(onClick = { onComplete(speakingPct, listeningPct, readingPct) }) {
                    Text("Finish")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
