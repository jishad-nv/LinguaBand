package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.notifications.DailyCallReminderScheduler
import com.example.ui.components.BottomNavBar
import com.example.ui.components.Screen
import com.example.ui.components.VocabWordDetailDialog
import com.example.ui.screens.DailyCallOverlay
import com.example.ui.screens.IeltsScreen
import com.example.ui.screens.LearnScreen
import com.example.ui.screens.MeScreen
import com.example.ui.screens.PlacementTestDialog
import com.example.ui.screens.TalkScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.LinguaBandViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: LinguaBandViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(Unit) {
                viewModel.ensureDailyContentLoaded()
                if (intent?.getBooleanExtra(DailyCallReminderScheduler.EXTRA_OPEN_DAILY_CALL, false) == true) {
                    viewModel.startDailyCall()
                }
            }

            MyApplicationTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Today.route

                val progress by viewModel.userProgress.collectAsState()
                val history by viewModel.sessionHistory.collectAsState()
                val flashcards by viewModel.flashcards.collectAsState()
                val isMalayalamEnabled by viewModel.isMalayalamEnabled.collectAsState()
                val onboardingCompleted by viewModel.onboardingCompleted.collectAsState()
                val isOfflineMode by viewModel.isOfflineMode.collectAsState()
                val celebration by viewModel.celebrationMessage.collectAsState()

                val dailyTopicState by viewModel.dailyTopicState.collectAsState()
                val dailyMockSetState by viewModel.dailyMockSetState.collectAsState()
                val selectedVocabWord by viewModel.selectedVocabWord.collectAsState()

                val speechEvalState by viewModel.speechEvalState.collectAsState()
                val aiLessonState by viewModel.aiLessonState.collectAsState()
                val c1SayItDrillsState by viewModel.c1SayItDrillsState.collectAsState()
                val dailyReminder by viewModel.dailyReminder.collectAsState()
                val recentDailyCalls by viewModel.recentDailyCalls.collectAsState()
                val dailyCallState by viewModel.dailyCallState.collectAsState()
                val dailyCallLoading by viewModel.dailyCallLoading.collectAsState()
                val dailyCallError by viewModel.dailyCallError.collectAsState()
                val readingState by viewModel.readingState.collectAsState()
                val listeningState by viewModel.listeningState.collectAsState()
                val ieltsSpeakingSetState by viewModel.ieltsSpeakingSetState.collectAsState()
                val ieltsBandEvalState by viewModel.ieltsBandEvalState.collectAsState()

                val interviewSession by viewModel.interviewState.collectAsState()
                val interviewLoading by viewModel.interviewLoading.collectAsState()
                val interviewError by viewModel.interviewError.collectAsState()

                val chatMessages by viewModel.chatMessages.collectAsState()
                val chatLoading by viewModel.chatLoading.collectAsState()
                val chatError by viewModel.chatError.collectAsState()

                var learnSection by remember { mutableStateOf("micro") }
                var talkSection by remember { mutableStateOf("interview") }
                var ieltsSection by remember { mutableStateOf("listening") }
                var showLaunchSplash by remember { mutableStateOf(true) }
                var showFirstLaunchPlacement by remember { mutableStateOf(false) }

                val reduceMotion = remember {
                    runCatching {
                        Settings.Global.getFloat(
                            contentResolver,
                            Settings.Global.ANIMATOR_DURATION_SCALE,
                            1f
                        ) == 0f
                    }.getOrDefault(false)
                }

                LaunchedEffect(Unit) {
                    delay(if (reduceMotion) 150L else 850L)
                    showLaunchSplash = false
                }

                val unlockedLevels = remember(progress?.unlockedLevels) {
                    progress?.unlockedLevels.orEmpty().split(",").filter { it.isNotBlank() }.toSet()
                        .ifEmpty { setOf("A1") }
                }

                fun navigateTab(route: String) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        bottomBar = {
                            BottomNavBar(currentRoute = currentRoute) { route -> navigateTab(route) }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxSize()
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = Screen.Today.route
                                ) {
                                    composable(Screen.Today.route) {
                                        TodayScreen(
                                            progress = progress,
                                            isMalayalamEnabled = isMalayalamEnabled,
                                            isOfflineMode = isOfflineMode,
                                            celebrationMessage = celebration,
                                            dailyTopicState = dailyTopicState,
                                            dailyMockState = dailyMockSetState,
                                            dailyReminder = dailyReminder,
                                            recentDailyCalls = recentDailyCalls,
                                            dailyCallLoading = dailyCallLoading,
                                            audioManager = viewModel.audioManager,
                                            onDismissCelebration = { viewModel.dismissCelebration() },
                                            onToggleMalayalam = { viewModel.toggleMalayalam(it) },
                                            onTapVocabWord = { viewModel.tapVocabWord(it) },
                                            onRefreshDailyTopic = { viewModel.loadDailyTopic(forceRefresh = true) },
                                            onOpenTodaysMockTest = {
                                                ieltsSection = "mock"
                                                navigateTab(Screen.Ielts.route)
                                            },
                                            onStartDailySession = {
                                                learnSection = "micro"
                                                navigateTab(Screen.Learn.route)
                                            },
                                            onAnswerDailyCall = { viewModel.startDailyCall() },
                                            onUpdateDailyReminder = { enabled, hour, minute ->
                                                viewModel.setDailyReminder(enabled, hour, minute)
                                            },
                                            onOpenTask = { taskId ->
                                                when (taskId) {
                                                    "daily_call" -> viewModel.startDailyCall()
                                                    "say_it_en" -> { learnSection = "say_it_en"; navigateTab(Screen.Learn.route) }
                                                    "micro_lesson" -> { learnSection = "micro"; navigateTab(Screen.Learn.route) }
                                                    "interview" -> { talkSection = "interview"; navigateTab(Screen.Talk.route) }
                                                    "dialogue_chat" -> { talkSection = "dialogue"; navigateTab(Screen.Talk.route) }
                                                    "shadowing" -> { talkSection = "shadowing"; navigateTab(Screen.Talk.route) }
                                                    "reading" -> { ieltsSection = "reading"; navigateTab(Screen.Ielts.route) }
                                                    "game" -> { learnSection = "games"; navigateTab(Screen.Learn.route) }
                                                }
                                            },
                                            onCompletePlacement = { viewModel.completePlacementTest(it) }
                                        )
                                    }
                        composable(Screen.Learn.route) {
                            LearnScreen(
                                currentLevel = progress?.level ?: "A1",
                                unlockedLevels = unlockedLevels,
                                isMalayalamEnabled = isMalayalamEnabled,
                                audioManager = viewModel.audioManager,
                                speechEvalState = speechEvalState,
                                aiLessonState = aiLessonState,
                                c1SayItDrillsState = c1SayItDrillsState,
                                flashcards = flashcards,
                                initialSection = learnSection,
                                onSelectLevel = { viewModel.selectLevel(it) },
                                onOpenCheckpoint = { navigateTab(Screen.Me.route) },
                                onLoadAiLesson = { cat -> viewModel.loadAiLesson(cat) },
                                onEvaluateSpeech = { prompt, bytes, skill ->
                                    viewModel.evaluateSpeechPractice(prompt, bytes, skill)
                                },
                                onSpeakMalayalam = { text, onDone ->
                                    viewModel.speakMalayalam(text, onDone)
                                },
                                onLoadC1SayItDrills = { viewModel.loadC1SayItDrills() },
                                onEvaluateSayIt = { drill, bytes ->
                                    viewModel.evaluateSayItDrill(drill, bytes)
                                },
                                onWrongSayItBlank = { drill ->
                                    viewModel.recordSayItWrongOption(drill)
                                },
                                onClearSpeechEval = { viewModel.clearSpeechEval() },
                                onReviewFlashcard = { card, q -> viewModel.reviewFlashcard(card, q) },
                                onRecordTask = { id, mins, xp -> viewModel.recordDailyTaskDone(id, mins, xp) },
                                onGameWon = { name, score -> viewModel.recordGameWin(name, score) }
                            )
                        }
                        composable(Screen.Talk.route) {
                            TalkScreen(
                                currentLevel = progress?.level ?: "A1",
                                unlockedHardInterviews = progress?.unlockedHardInterviews ?: false,
                                isMalayalamEnabled = isMalayalamEnabled,
                                audioManager = viewModel.audioManager,
                                interviewSession = interviewSession,
                                interviewLoading = interviewLoading,
                                interviewError = interviewError,
                                speechEvalState = speechEvalState,
                                chatMessages = chatMessages,
                                chatLoading = chatLoading,
                                chatError = chatError,
                                initialSection = talkSection,
                                onTapVocabWord = { viewModel.tapVocabWord(it) },
                                onStartInterview = { title, count -> viewModel.startInterview(title, count) },
                                onReadyInterviewSpeak = { viewModel.transitionInterviewToSpeak() },
                                onSubmitInterviewAudio = { bytes -> viewModel.submitInterviewAudio(bytes) },
                                onRetryInterview = { viewModel.retryInterviewQuestion() },
                                onAskFollowUp = { viewModel.askInterviewFollowUp() },
                                onNextInterviewQ = { viewModel.nextInterviewQuestion() },
                                onFinishInterview = { viewModel.finishInterviewSession() },
                                onExitInterview = { viewModel.exitInterview() },
                                onEvaluateSpeech = { prompt, bytes, skill ->
                                    viewModel.evaluateSpeechPractice(prompt, bytes, skill)
                                },
                                onClearSpeechEval = { viewModel.clearSpeechEval() },
                                onSendVoiceChat = { role, bytes, speakReply ->
                                    viewModel.sendVoiceChatTurn(role, bytes, speakReply)
                                },
                                onResetChat = { viewModel.resetChat(it) }
                            )
                        }
                        composable(Screen.Ielts.route) {
                            IeltsScreen(
                                currentLevel = progress?.level ?: "B1",
                                isMalayalamEnabled = isMalayalamEnabled,
                                audioManager = viewModel.audioManager,
                                readingState = readingState,
                                listeningState = listeningState,
                                ieltsSpeakingSetState = ieltsSpeakingSetState,
                                dailyMockSetState = dailyMockSetState,
                                speechEvalState = speechEvalState,
                                ieltsBandEvalState = ieltsBandEvalState,
                                initialSection = ieltsSection,
                                onTapVocabWord = { viewModel.tapVocabWord(it) },
                                onLoadListening = { viewModel.loadIeltsListening(forceRefresh = true) },
                                onEvaluateListenRepeat = { expected, bytes, vocab, onScore ->
                                    viewModel.evaluateListenRepeat(expected, bytes, vocab, onScore)
                                },
                                onLoadReading = { viewModel.loadIeltsReading(forceRefresh = true) },
                                onEvaluateReadAloud = { text, bytes, title, vocab, onScore ->
                                    viewModel.evaluateReadAloud(text, bytes, title, vocab, onScore)
                                },
                                onLoadSpeakingSet = { viewModel.loadIeltsSpeakingSet(forceRefresh = true) },
                                onEvaluateSpeaking = { prompt, bytes, vocab ->
                                    viewModel.evaluateIeltsSpeaking(prompt, bytes, vocab)
                                },
                                onLoadDailyMock = { fresh -> viewModel.loadDailyMockTest(forceRefresh = fresh) },
                                onClearEval = { viewModel.clearIeltsEval() },
                                onRecordMockTest = { listenB, readB, speakB, overall ->
                                    viewModel.recordMockTestResult(listenB, readB, speakB, overall)
                                }
                            )
                        }
                                    composable(Screen.Me.route) {
                                        MeScreen(
                                            progress = progress,
                                            history = history,
                                            themeMode = themeMode,
                                            isMalayalamEnabled = isMalayalamEnabled,
                                            audioManager = viewModel.audioManager,
                                            speechEvalState = speechEvalState,
                                            onSetThemeMode = { viewModel.setThemeMode(it) },
                                            onToggleMalayalam = { viewModel.toggleMalayalam(it) },
                                            onEvaluateCheckpointSpeak = { prompt, bytes ->
                                                viewModel.evaluateSpeechPractice(prompt, bytes, "speaking", 15)
                                            },
                                            onEvaluateCheckpointListen = { expected, bytes ->
                                                viewModel.evaluateListenRepeat(expected, bytes, emptyList(), null)
                                            },
                                            onEvaluateCheckpointRead = { text, bytes ->
                                                viewModel.evaluateReadAloud(text, bytes, "Checkpoint Read-Aloud", emptyList(), null)
                                            },
                                            onClearSpeechEval = { viewModel.clearSpeechEval() },
                                            onCompleteThreeSkillCheckpoint = { speak, listen, read ->
                                                viewModel.completeThreeSkillCheckpoint(speak, listen, read)
                                            },
                                            onCompletePlacement = { viewModel.completePlacementTest(it) },
                                            onExportBackup = { viewModel.exportBackupJson() },
                                            onImportBackup = { json -> viewModel.importBackupJson(json) },
                                            onResetProgress = { viewModel.resetAllProgress() }
                                        )
                                    }
                                }
                            }
                        }

                        selectedVocabWord?.let { vocab ->
                            VocabWordDetailDialog(
                                word = vocab,
                                showMalayalam = isMalayalamEnabled,
                                onPlayAudio = { viewModel.audioManager.speak(it, 0.9f) },
                                onDismiss = { viewModel.dismissVocabWord() }
                            )
                        }
                    }

                    // First-launch onboarding & voice privacy notice + adaptive placement test
                    if (!showLaunchSplash && onboardingCompleted == false && progress?.placementCompleted == false && !showFirstLaunchPlacement) {
                        AlertDialog(
                            onDismissRequest = { viewModel.skipOnboarding() },
                            icon = {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_linguaband_logo),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier.size(52.dp)
                                )
                            },
                            title = {
                                Text(
                                    text = "Welcome to LinguaBand",
                                    textAlign = TextAlign.Center
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = stringResource(R.string.app_tagline),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Learn English by listening and speaking aloud — no boring theory or login required.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "Privacy Notice: Your voice recordings are sent securely to Gemini AI for instant pronunciation & IELTS scoring and deleted immediately — never stored.",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = { showFirstLaunchPlacement = true }
                                ) { Text("Start 1-Min Level Check") }
                            },
                            dismissButton = {
                                TextButton(onClick = { viewModel.skipOnboarding() }) {
                                    Text("Skip for Now")
                                }
                            }
                        )
                    }

                    if (showFirstLaunchPlacement) {
                        PlacementTestDialog(
                            audioManager = viewModel.audioManager,
                            onDismiss = {
                                showFirstLaunchPlacement = false
                                viewModel.skipOnboarding()
                            },
                            onComplete = { pct ->
                                showFirstLaunchPlacement = false
                                viewModel.completePlacementTest(pct)
                            }
                        )
                    }

                    dailyCallState?.let { activeCall ->
                        DailyCallOverlay(
                            callState = activeCall,
                            level = progress?.level ?: "A1",
                            isMalayalamEnabled = isMalayalamEnabled,
                            callError = dailyCallError,
                            audioManager = viewModel.audioManager,
                            onReadyToSpeak = { viewModel.transitionDailyCallToSpeak() },
                            onSubmitAudio = { bytes -> viewModel.submitDailyCallAudio(bytes) },
                            onFinishCall = { viewModel.finishDailyCall() },
                            onExitCall = { viewModel.exitDailyCall() }
                        )
                    }

                    // Branded launch splash overlay (respects reduced motion)
                    AnimatedVisibility(
                        visible = showLaunchSplash,
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_linguaband_logo),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier.size(84.dp)
                                )
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.app_tagline),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }

        if (app != null) {
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                if (!debugToken.isNullOrEmpty()) {
                    val persistenceKey = app.persistenceKey
                    val prefs = context.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured successfully.")
                }
                FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            } else {
                val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
                if (resId != 0) {
                    val siteKey = context.getString(resId)
                    if (siteKey.isNotBlank()) {
                        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    }
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
