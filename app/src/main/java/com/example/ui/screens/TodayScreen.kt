package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.DailyTopicHighlight
import com.example.ai.IeltsMockTestSet
import com.example.ai.IeltsVocabWord
import com.example.audio.AudioSpeechManager
import com.example.data.DailyCallMemoryEntity
import com.example.data.DailyReminderSettings
import com.example.data.LearningContent
import com.example.data.UserProgressEntity
import com.example.ui.components.DailyProgressRing
import com.example.ui.components.LikelyTopicsBanner
import com.example.ui.components.LinguaBandBrandHeader
import com.example.ui.components.MascotCoachCard
import com.example.ui.components.TargetWordsRow
import com.example.ui.theme.TurnSpeakGreen
import com.example.ui.viewmodel.AsyncState
import java.util.Locale

@Composable
fun TodayScreen(
    progress: UserProgressEntity?,
    isMalayalamEnabled: Boolean,
    isOfflineMode: Boolean = false,
    celebrationMessage: String?,
    dailyTopicState: AsyncState<DailyTopicHighlight>,
    dailyMockState: AsyncState<IeltsMockTestSet>,
    dailyReminder: DailyReminderSettings = DailyReminderSettings(),
    recentDailyCalls: List<DailyCallMemoryEntity> = emptyList(),
    dailyCallLoading: Boolean = false,
    audioManager: AudioSpeechManager? = null,
    onDismissCelebration: () -> Unit,
    onToggleMalayalam: (Boolean) -> Unit,
    onTapVocabWord: (IeltsVocabWord) -> Unit,
    onRefreshDailyTopic: () -> Unit,
    onOpenTodaysMockTest: () -> Unit,
    onStartDailySession: () -> Unit,
    onAnswerDailyCall: () -> Unit,
    onUpdateDailyReminder: (Boolean, Int, Int) -> Unit,
    onOpenTask: (String) -> Unit,
    onCompletePlacement: (Int) -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    var showPlacementDialog by remember { mutableStateOf(false) }
    var notificationDeniedNote by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notificationDeniedNote = false
            onUpdateDailyReminder(true, dailyReminder.hour, dailyReminder.minute)
        } else {
            notificationDeniedNote = true
        }
    }

    val doneSet = remember(progress?.dailyTasksDone) {
        progress?.dailyTasksDone.orEmpty().split(",").filter { it.isNotBlank() }.toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        LinguaBandBrandHeader(isOffline = isOfflineMode)

        // Top minimal status bar: Streak, XP, Malayalam toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocalFireDepartment, contentDescription = "Streak", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${progress?.streak ?: 1}d", style = MaterialTheme.typography.titleSmall)
                    }
                }
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Star, contentDescription = "XP", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${progress?.xp ?: 120} XP", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            FilterChip(
                selected = isMalayalamEnabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMalayalam(!isMalayalamEnabled)
                },
                label = { Text(if (isMalayalamEnabled) "മലയാളം ON" else "മലയാളം") },
                modifier = Modifier.testTag("malayalam_toggle")
            )
        }

        AnimatedVisibility(visible = celebrationMessage != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = TurnSpeakGreen.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(celebrationMessage.orEmpty(), style = MaterialTheme.typography.titleSmall, color = TurnSpeakGreen, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismissCelebration) { Text("OK") }
                }
            }
        }

        // Mascot encouragement
        MascotCoachCard(
            message = "Speak a little every day. Listen first, then repeat aloud!",
            malayalamHint = "ദിവസവും അല്പം ഇംഗ്ലീഷ് സംസാരിക്കൂ. ആദ്യം കേൾക്കൂ, പിന്നെ ഉറക്കെ പറയൂ!",
            showMalayalam = isMalayalamEnabled
        )

        // Hero Progress Ring + Single Primary Action
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    DailyProgressRing(minutesDone = progress?.todayMinutes ?: 0, goalMinutes = 25)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Level ${progress?.level ?: "A1"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text("Today's 25-Min Plan", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${doneSet.size} of 5 daily steps done",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "🏅 ${progress?.badges ?: "First Step"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStartDailySession()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("start_session_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Today's Session", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        // "Your Teacher Is Calling" — Daily Call Card + Optional Daily Reminder
        val lastCall = recentDailyCalls.firstOrNull()
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = TurnSpeakGreen.copy(alpha = 0.11f),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().testTag("daily_call_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = TurnSpeakGreen)
                        Text("Your teacher is calling", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = MaterialTheme.shapes.small, color = TurnSpeakGreen.copy(alpha = 0.18f)) {
                        Text(
                            text = if ((progress?.level ?: "A1") in setOf("B2", "C1")) "English Only" else "ML+EN",
                            style = MaterialTheme.typography.labelMedium,
                            color = TurnSpeakGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = if (lastCall != null) {
                        "Yesterday's focus: ${lastCall.tomorrowFocus}"
                    } else {
                        "Pip starts the conversation with a personal question and gives gentle voice corrections."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAnswerDailyCall()
                    },
                    enabled = !dailyCallLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = TurnSpeakGreen),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_daily_call_btn")
                ) {
                    if (dailyCallLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connecting to Teacher Pip...")
                    } else {
                        Icon(Icons.Default.PhoneInTalk, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Answer Daily Call (5–10 Turns)")
                    }
                }

                // Optional Daily Call Reminder row + quick time chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = String.format(Locale.US, "Daily reminder (%02d:%02d)", dailyReminder.hour, dailyReminder.minute),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Switch(
                        checked = dailyReminder.enabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    notificationDeniedNote = false
                                    onUpdateDailyReminder(true, dailyReminder.hour, dailyReminder.minute)
                                } else {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onUpdateDailyReminder(wantEnabled, dailyReminder.hour, dailyReminder.minute)
                            }
                        },
                        modifier = Modifier.testTag("daily_call_reminder_switch")
                    )
                }

                if (dailyReminder.enabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(8 to 0, 13 to 0, 19 to 0, 20 to 30).forEach { (h, m) ->
                            val selected = dailyReminder.hour == h && dailyReminder.minute == m
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateDailyReminder(true, h, m) },
                                label = { Text(String.format(Locale.US, "%02d:%02d", h, m)) }
                            )
                        }
                    }
                }

                if (notificationDeniedNote) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Notifications blocked — enable in Settings to receive call reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                ).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        ) { Text("Settings") }
                    }
                }
            }
        }

        // Topic of the Day Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().testTag("topic_of_day_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Topic of the Day", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onRefreshDailyTopic) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh topic of the day")
                    }
                }
                when (dailyTopicState) {
                    is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is AsyncState.Error -> Text(dailyTopicState.message, color = MaterialTheme.colorScheme.error)
                    is AsyncState.Idle -> Text("Researching today's IELTS topic...", color = MaterialTheme.colorScheme.outline)
                    is AsyncState.Success -> {
                        val topicData = dailyTopicState.data
                        LikelyTopicsBanner(topicData.likelyTopicsTag, topicData.predictionNote)
                        Text(topicData.topic, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text(topicData.summary, style = MaterialTheme.typography.bodyMedium)
                        TargetWordsRow(
                            words = topicData.keyVocabulary,
                            title = "Key IELTS Vocabulary (tap to hear & save to Vocab Bank):",
                            onTapWord = onTapVocabWord
                        )
                    }
                }
            }
        }

        // Today's Mock Test Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().testTag("todays_mock_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Today's Mock Test", style = MaterialTheme.typography.titleLarge)
                when (dailyMockState) {
                    is AsyncState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is AsyncState.Error -> Text(dailyMockState.message, color = MaterialTheme.colorScheme.error)
                    is AsyncState.Idle -> Text("Preparing today's voice-only mock test...", color = MaterialTheme.colorScheme.outline)
                    is AsyncState.Success -> {
                        val mock = dailyMockState.data
                        LikelyTopicsBanner(mock.likelyTopicsTag, mock.predictionNote)
                        Text("Theme: ${mock.topic}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Voice-only Listening, Read-Aloud & Speaking Parts 1–3 · Hints OFF",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenTodaysMockTest,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("open_todays_mock_btn")
                ) {
                    Text("Open Today's Voice Mock Test")
                }
            }
        }

        if (progress?.placementCompleted == false) {
            OutlinedButton(
                onClick = { showPlacementDialog = true },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("placement_test_btn")
            ) {
                Text("New here? Take a 1-min Level Check")
            }
        }

        Text("Today's Daily Plan", style = MaterialTheme.typography.titleLarge)

        val tasks = listOf(
            Triple("daily_call", "1. Daily Teacher Call", "Teacher Pip calls & asks a personal question"),
            Triple("say_it_en", "2. Say It in English (ML→EN)", "Hear Malayalam, speak natural English"),
            Triple("micro_lesson", "3. 5-Min Micro-Lesson", "Listen, repeat & use one phrase"),
            Triple("interview", "4. Interview Practice", "Hands-free RED/GREEN voice interview"),
            Triple("reading", "5. Read-Aloud & Word Game", "Read IELTS passage aloud for word scoring")
        )

        tasks.forEach { (id, title, subtitle) ->
            val completed = id in doneSet
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenTask(id)
                },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().testTag("task_$id")
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                    }
                    Icon(
                        imageVector = if (completed) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (completed) "Completed" else "Open",
                        tint = if (completed) TurnSpeakGreen else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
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
}

@Composable
fun PlacementTestDialog(
    audioManager: AudioSpeechManager? = null,
    onDismiss: () -> Unit,
    onComplete: (Int) -> Unit
) {
    val questions = LearningContent.placementQuestions
    // Adaptive state: start at A2 (idx 1) and adapt up/down up to 4 steps
    var currentIdx by remember { mutableIntStateOf(1.coerceIn(0, questions.lastIndex)) }
    var askedIndices by remember { mutableStateOf(setOf(1.coerceIn(0, questions.lastIndex))) }
    var stepCount by remember { mutableIntStateOf(1) }
    var estimatedAbility by remember { mutableIntStateOf(40) }
    val q = questions[currentIdx]
    val maxSteps = questions.size.coerceAtMost(4)

    LaunchedEffect(currentIdx) {
        audioManager?.speak(q.spokenAudio, 0.92f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adaptive Level Check ($stepCount/$maxSteps)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(q.prompt, style = MaterialTheme.typography.bodyLarge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "\"${q.spokenAudio}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (audioManager != null) {
                        IconButton(onClick = { audioManager.speak(q.spokenAudio, 0.92f) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear prompt")
                        }
                    }
                }
                q.options.forEachIndexed { optIdx, opt ->
                    OutlinedButton(
                        onClick = {
                            val isRight = optIdx == q.correctIndex
                            val nextAbility = (estimatedAbility + if (isRight) 18 else -14).coerceIn(10, 98)
                            if (stepCount >= maxSteps) {
                                onComplete(nextAbility)
                            } else {
                                val targetIdx = if (isRight) {
                                    (currentIdx + 1).coerceAtMost(questions.lastIndex)
                                } else {
                                    (currentIdx - 1).coerceAtLeast(0)
                                }
                                val nextPick = if (targetIdx !in askedIndices) {
                                    targetIdx
                                } else {
                                    questions.indices.firstOrNull { it !in askedIndices } ?: targetIdx
                                }
                                estimatedAbility = nextAbility
                                askedIndices = askedIndices + nextPick
                                currentIdx = nextPick
                                stepCount++
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(opt)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Skip") }
        }
    )
}
