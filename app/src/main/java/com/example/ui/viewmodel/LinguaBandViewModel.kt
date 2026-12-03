package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ChatTurnResult
import com.example.ai.DailyTopicHighlight
import com.example.ai.GeminiService
import com.example.ai.GeneratedLesson
import com.example.ai.IeltsBandEval
import com.example.ai.IeltsListeningSet
import com.example.ai.IeltsMockTestSet
import com.example.ai.IeltsReadingSet
import com.example.ai.IeltsSpeakingSet
import com.example.ai.IeltsVocabWord
import com.example.ai.PREDICTED_PRACTICE_NOTE
import com.example.ai.ScaffoldedQuestion
import com.example.ai.SpeechEvalResult
import com.example.audio.AudioSpeechManager
import com.example.data.AppDatabase
import com.example.data.AppRepository
import com.example.data.DailyCallMemoryEntity
import com.example.data.DailyReminderSettings
import com.example.data.FlashcardEntity
import com.example.data.LearningContent
import com.example.data.PreferencesManager
import com.example.data.SayItDrillItem
import com.example.data.SessionHistoryEntity
import com.example.data.UserProgressEntity
import com.example.notifications.DailyCallReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AsyncState<out T> {
    data object Idle : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

data class InterviewSessionState(
    val scenarioTitle: String = "",
    val likelyTopicsTag: String = "",
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val targetWords: List<IeltsVocabWord> = emptyList(),
    val questions: List<ScaffoldedQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val turnPhase: String = "RED_LISTEN", // RED_LISTEN, GREEN_SPEAK, EVALUATING, FEEDBACK, SUMMARY
    val isFollowUp: Boolean = false,
    val activeQuestion: ScaffoldedQuestion = ScaffoldedQuestion(""),
    val latestEval: SpeechEvalResult? = null,
    val scores: List<Int> = emptyList(),
    val collectedVocab: List<String> = emptyList(),
    val usedTargetWords: List<String> = emptyList(),
    val strongestArea: String = "Confidence",
    val weakestArea: String = "Grammar"
)

data class ChatMessage(
    val isUser: Boolean,
    val text: String,
    val correction: String = "",
    val malayalamHint: String = ""
)

data class DailyCallSessionState(
    val topic: String = "",
    val turnNumber: Int = 1,
    val minTurns: Int = 5,
    val maxTurns: Int = 8,
    val turnPhase: String = "RED_LISTEN", // RED_LISTEN, GREEN_SPEAK, EVALUATING, SUMMARY
    val teacherMessage: String = "",
    val malayalamHint: String = "",
    val latestCorrection: String = "",
    val latestTranscript: String = "",
    val transcriptHistory: List<Pair<String, String>> = emptyList(),
    val newWords: List<String> = emptyList(),
    val mistakes: List<String> = emptyList(),
    val scores: List<Int> = emptyList(),
    val tomorrowFocus: String = "Keep speaking in full, clear sentences.",
    val overallScore: Int = 0,
    val isFinished: Boolean = false
)

class LinguaBandViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AppRepository
    private val prefsManager = PreferencesManager(application)
    val audioManager = AudioSpeechManager(application)

    init {
        val dao = AppDatabase.getDatabase(application).appDao()
        repository = AppRepository(dao)
        viewModelScope.launch { repository.ensureInitialized() }
    }

    val userProgress: StateFlow<UserProgressEntity?> = repository.progressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProgressEntity())

    val sessionHistory: StateFlow<List<SessionHistoryEntity>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = repository.flashcardsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<String> = prefsManager.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    val isMalayalamEnabled: StateFlow<Boolean> = prefsManager.malayalamHintsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val onboardingCompleted: StateFlow<Boolean?> = prefsManager.onboardingCompletedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dailyReminder: StateFlow<DailyReminderSettings> = prefsManager.dailyReminderFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyReminderSettings())

    val recentDailyCalls: StateFlow<List<DailyCallMemoryEntity>> = repository.recentDailyCallsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private val _dailyTopicState = MutableStateFlow<AsyncState<DailyTopicHighlight>>(AsyncState.Idle)
    val dailyTopicState: StateFlow<AsyncState<DailyTopicHighlight>> = _dailyTopicState.asStateFlow()

    private val _dailyMockSetState = MutableStateFlow<AsyncState<IeltsMockTestSet>>(AsyncState.Idle)
    val dailyMockSetState: StateFlow<AsyncState<IeltsMockTestSet>> = _dailyMockSetState.asStateFlow()

    private val _selectedVocabWord = MutableStateFlow<IeltsVocabWord?>(null)
    val selectedVocabWord: StateFlow<IeltsVocabWord?> = _selectedVocabWord.asStateFlow()

    private val _speechEvalState = MutableStateFlow<AsyncState<SpeechEvalResult>>(AsyncState.Idle)
    val speechEvalState: StateFlow<AsyncState<SpeechEvalResult>> = _speechEvalState.asStateFlow()

    private val _c1SayItDrillsState = MutableStateFlow<AsyncState<List<SayItDrillItem>>>(AsyncState.Idle)
    val c1SayItDrillsState: StateFlow<AsyncState<List<SayItDrillItem>>> = _c1SayItDrillsState.asStateFlow()

    private val _dailyCallState = MutableStateFlow<DailyCallSessionState?>(null)
    val dailyCallState: StateFlow<DailyCallSessionState?> = _dailyCallState.asStateFlow()

    private val _dailyCallLoading = MutableStateFlow(false)
    val dailyCallLoading: StateFlow<Boolean> = _dailyCallLoading.asStateFlow()

    private val _dailyCallError = MutableStateFlow<String?>(null)
    val dailyCallError: StateFlow<String?> = _dailyCallError.asStateFlow()

    private val _readingState = MutableStateFlow<AsyncState<IeltsReadingSet>>(AsyncState.Idle)
    val readingState: StateFlow<AsyncState<IeltsReadingSet>> = _readingState.asStateFlow()

    private val _listeningState = MutableStateFlow<AsyncState<IeltsListeningSet>>(AsyncState.Idle)
    val listeningState: StateFlow<AsyncState<IeltsListeningSet>> = _listeningState.asStateFlow()

    private val _ieltsSpeakingSetState = MutableStateFlow<AsyncState<IeltsSpeakingSet>>(AsyncState.Idle)
    val ieltsSpeakingSetState: StateFlow<AsyncState<IeltsSpeakingSet>> = _ieltsSpeakingSetState.asStateFlow()

    private val _ieltsBandEvalState = MutableStateFlow<AsyncState<IeltsBandEval>>(AsyncState.Idle)
    val ieltsBandEvalState: StateFlow<AsyncState<IeltsBandEval>> = _ieltsBandEvalState.asStateFlow()

    private val _aiLessonState = MutableStateFlow<AsyncState<GeneratedLesson>>(AsyncState.Idle)
    val aiLessonState: StateFlow<AsyncState<GeneratedLesson>> = _aiLessonState.asStateFlow()

    private val _interviewState = MutableStateFlow<InterviewSessionState?>(null)
    val interviewState: StateFlow<InterviewSessionState?> = _interviewState.asStateFlow()

    private val _interviewLoading = MutableStateFlow(false)
    val interviewLoading: StateFlow<Boolean> = _interviewLoading.asStateFlow()

    private val _interviewError = MutableStateFlow<String?>(null)
    val interviewError: StateFlow<String?> = _interviewError.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(ChatMessage(false, "Hi! I am Pip, your voice English partner. Tap the green mic to talk with me!"))
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _celebrationMessage = MutableStateFlow<String?>(null)
    val celebrationMessage: StateFlow<String?> = _celebrationMessage.asStateFlow()

    fun dismissCelebration() {
        _celebrationMessage.value = null
    }

    private fun isNetworkAvailable(): Boolean {
        return runCatching {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            prefsManager.setOnboardingCompleted(true)
        }
    }

    fun ensureDailyContentLoaded() {
        viewModelScope.launch {
            _isOfflineMode.value = !isNetworkAvailable()
            if (_dailyTopicState.value is AsyncState.Idle) {
                loadDailyTopicInternal(forceRefresh = false)
            }
            if (_dailyMockSetState.value is AsyncState.Idle) {
                loadDailyMockTestInternal(forceRefresh = false)
            }
        }
    }

    fun tapVocabWord(word: IeltsVocabWord) {
        audioManager.speak(word.word, 0.9f)
        _selectedVocabWord.value = word
        viewModelScope.launch {
            val level = repository.getProgressSync().level
            repository.saveVocabToBank(
                word = word.word,
                level = level,
                category = word.category,
                meaning = word.meaning,
                exampleSentence = word.example,
                malayalamHint = word.malayalamHint,
                source = "tapped"
            )
        }
    }

    fun dismissVocabWord() {
        _selectedVocabWord.value = null
    }

    private fun saveMissedWordsToBank(words: List<String>, targetVocab: List<IeltsVocabWord> = emptyList()) {
        if (words.isEmpty()) return
        viewModelScope.launch {
            val level = repository.getProgressSync().level
            words.distinct().forEach { w ->
                val matched = targetVocab.find { it.word.equals(w, ignoreCase = true) }
                repository.saveVocabToBank(
                    word = w,
                    level = level,
                    category = matched?.category ?: "Missed",
                    meaning = matched?.meaning.orEmpty(),
                    exampleSentence = matched?.example.orEmpty(),
                    malayalamHint = matched?.malayalamHint.orEmpty(),
                    source = "missed"
                )
            }
        }
    }

    fun loadDailyTopic(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            loadDailyTopicInternal(forceRefresh)
        }
    }

    private suspend fun loadDailyTopicInternal(forceRefresh: Boolean) {
        _dailyTopicState.value = AsyncState.Loading
        val level = repository.getProgressSync().level
        if (!forceRefresh) {
            val cached = repository.getDailyCache("daily_topic", level)
            if (cached != null) {
                runCatching { GeminiService.deserializeDailyTopic(cached.payloadJson) }.getOrNull()?.let {
                    _dailyTopicState.value = AsyncState.Success(it)
                    return
                }
            }
        }
        val online = isNetworkAvailable()
        _isOfflineMode.value = !online
        if (!online) {
            val latest = repository.getLatestDailyCache("daily_topic")
            val fallback = latest?.let { runCatching { GeminiService.deserializeDailyTopic(it.payloadJson) }.getOrNull() }
                ?: GeminiService.offlineFallbackDailyTopic(level)
            _dailyTopicState.value = AsyncState.Success(fallback)
            return
        }
        val recent = repository.getAllUsedTopicsLast30Days()
        GeminiService.generateDailyTopicHighlight(level, recent).fold(
            onSuccess = { topicHighlight ->
                repository.recordUsedTopic(topicHighlight.topic, "daily")
                repository.saveDailyCache(
                    contentType = "daily_topic",
                    level = level,
                    topic = topicHighlight.topic,
                    payloadJson = GeminiService.serializeDailyTopic(topicHighlight)
                )
                _dailyTopicState.value = AsyncState.Success(topicHighlight)
            },
            onFailure = {
                val latest = repository.getLatestDailyCache("daily_topic")
                val fallback = latest?.let { runCatching { GeminiService.deserializeDailyTopic(it.payloadJson) }.getOrNull() }
                    ?: GeminiService.offlineFallbackDailyTopic(level)
                _dailyTopicState.value = AsyncState.Success(fallback)
            }
        )
    }

    fun loadDailyMockTest(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            loadDailyMockTestInternal(forceRefresh)
        }
    }

    private suspend fun loadDailyMockTestInternal(forceRefresh: Boolean) {
        _dailyMockSetState.value = AsyncState.Loading
        val level = repository.getProgressSync().level
        if (!forceRefresh) {
            val cached = repository.getDailyCache("daily_mock", level)
            if (cached != null) {
                runCatching { GeminiService.deserializeMockTest(cached.payloadJson) }.getOrNull()?.let {
                    _dailyMockSetState.value = AsyncState.Success(it)
                    return
                }
            }
        }
        val online = isNetworkAvailable()
        _isOfflineMode.value = !online
        if (!online) {
            val latest = repository.getLatestDailyCache("daily_mock")
            val fallback = latest?.let { runCatching { GeminiService.deserializeMockTest(it.payloadJson) }.getOrNull() }
                ?: GeminiService.offlineFallbackMockTest(level)
            _dailyMockSetState.value = AsyncState.Success(fallback)
            return
        }
        val recent = repository.getAllUsedTopicsLast30Days()
        GeminiService.generateDailyMockTest(level, recent).fold(
            onSuccess = { mockSet ->
                repository.recordUsedTopic(mockSet.topic, "ielts")
                repository.saveDailyCache(
                    contentType = "daily_mock",
                    level = level,
                    topic = mockSet.topic,
                    payloadJson = GeminiService.serializeMockTest(mockSet)
                )
                _dailyMockSetState.value = AsyncState.Success(mockSet)
            },
            onFailure = {
                val latest = repository.getLatestDailyCache("daily_mock")
                val fallback = latest?.let { runCatching { GeminiService.deserializeMockTest(it.payloadJson) }.getOrNull() }
                    ?: GeminiService.offlineFallbackMockTest(level)
                _dailyMockSetState.value = AsyncState.Success(fallback)
            }
        )
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun toggleMalayalam(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setMalayalamHints(enabled) }
    }

    fun selectLevel(level: String) {
        viewModelScope.launch {
            val current = repository.getProgressSync()
            if (level in current.unlockedLevels.split(",")) {
                repository.updateProgress(current.copy(level = level))
                loadDailyTopicInternal(forceRefresh = false)
                loadDailyMockTestInternal(forceRefresh = false)
            }
        }
    }

    fun completePlacementTest(scorePercent: Int) {
        viewModelScope.launch {
            val assigned = when {
                scorePercent >= 90 -> "C1"
                scorePercent >= 75 -> "B2"
                scorePercent >= 55 -> "B1"
                scorePercent >= 35 -> "A2"
                else -> "A1"
            }
            val unlocked = LearningContent.levels
                .take(LearningContent.levels.indexOf(assigned) + 1)
                .joinToString(",")
            val current = repository.getProgressSync()
            repository.updateProgress(
                current.copy(
                    level = assigned,
                    unlockedLevels = unlocked,
                    placementCompleted = true,
                    xp = current.xp + 50
                )
            )
            repository.addHistory(
                SessionHistoryEntity(
                    type = "Placement",
                    title = "Voice Placement",
                    scoreText = "$scorePercent% ($assigned)",
                    numericScore = scorePercent,
                    summary = "Placed at CEFR $assigned"
                )
            )
            prefsManager.setOnboardingCompleted(true)
            _celebrationMessage.value = "Level $assigned unlocked! +50 XP"
            loadDailyTopicInternal(forceRefresh = false)
            loadDailyMockTestInternal(forceRefresh = false)
        }
    }

    fun completeThreeSkillCheckpoint(speakingPct: Int, listeningPct: Int, readingPct: Int) {
        viewModelScope.launch {
            val current = repository.getProgressSync()
            val next = LearningContent.nextLevel(current.level)
            val passed = speakingPct >= 70 && listeningPct >= 70 && readingPct >= 70
            val avg = (speakingPct + listeningPct + readingPct) / 3
            if (passed && next != null) {
                val unlockedSet = current.unlockedLevels.split(",").filter { it.isNotBlank() }.toMutableSet()
                unlockedSet.add(next)
                repository.updateProgress(
                    current.copy(
                        level = next,
                        unlockedLevels = unlockedSet.joinToString(","),
                        xp = current.xp + 120,
                        speakingScore = (current.speakingScore + speakingPct) / 2,
                        listeningScore = (current.listeningScore + listeningPct) / 2,
                        readingScore = (current.readingScore + readingPct) / 2,
                        badges = addBadge(current.badges, "$next Voice Master")
                    )
                )
                _celebrationMessage.value = "Passed all 3 checkpoints! Unlocked Level $next!"
            } else {
                _celebrationMessage.value = "Scores: Speak $speakingPct%, Listen $listeningPct%, Read $readingPct%. Need 70%+ in all three!"
            }
            repository.addHistory(
                SessionHistoryEntity(
                    type = "Checkpoint",
                    title = "Level ${current.level} 3-Skill Checkpoint",
                    scoreText = "$avg%",
                    numericScore = avg,
                    summary = "Speak $speakingPct% • Listen $listeningPct% • Read $readingPct%"
                )
            )
        }
    }

    fun recordDailyTaskDone(taskId: String, minutesAdded: Int, xpGained: Int, skillKey: String? = null, skillScore: Int? = null) {
        viewModelScope.launch {
            val current = repository.getProgressSync()
            val doneSet = current.dailyTasksDone.split(",").filter { it.isNotBlank() }.toMutableSet()
            val isNewTask = doneSet.add(taskId)
            val newMinutes = (current.todayMinutes + minutesAdded).coerceAtMost(60)
            val newStreak = if (isNewTask && doneSet.size == 1) current.streak + 1 else current.streak
            val newBadges = if (newMinutes >= 20) addBadge(current.badges, "Daily Voice Hero") else current.badges

            var updated = current.copy(
                dailyTasksDone = doneSet.joinToString(","),
                todayMinutes = newMinutes,
                xp = current.xp + xpGained,
                streak = newStreak,
                badges = newBadges
            )
            if (skillKey != null && skillScore != null) {
                updated = when (skillKey) {
                    "speaking" -> updated.copy(speakingScore = (updated.speakingScore + skillScore) / 2)
                    "listening" -> updated.copy(listeningScore = (updated.listeningScore + skillScore) / 2)
                    "reading" -> updated.copy(readingScore = (updated.readingScore + skillScore) / 2)
                    "vocab" -> updated.copy(vocabScore = (updated.vocabScore + skillScore) / 2)
                    "grammar" -> updated.copy(grammarScore = (updated.grammarScore + skillScore) / 2)
                    else -> updated
                }
            }
            repository.updateProgress(updated)
            _celebrationMessage.value = "Great voice practice! +$xpGained XP"
        }
    }

    fun clearSpeechEval() {
        _speechEvalState.value = AsyncState.Idle
    }

    fun evaluateSpeechPractice(
        contextPrompt: String,
        audioBytes: ByteArray?,
        skillKey: String = "speaking",
        xpReward: Int = 25,
        targetWords: List<IeltsVocabWord> = emptyList()
    ) {
        viewModelScope.launch {
            _speechEvalState.value = AsyncState.Loading
            val level = userProgress.value?.level ?: "A1"
            GeminiService.evaluateSpokenResponse(
                contextPrompt = contextPrompt,
                targetLevel = level,
                audioBytes = audioBytes,
                includeMalayalam = isMalayalamEnabled.value,
                targetWords = targetWords.map { it.word }
            ).fold(
                onSuccess = { eval ->
                    _speechEvalState.value = AsyncState.Success(eval)
                    saveMissedWordsToBank(eval.missedWords + eval.missedTargetWords, targetWords)
                    recordDailyTaskDone("micro_lesson", 5, xpReward, skillKey, eval.score)
                },
                onFailure = { err ->
                    _speechEvalState.value = AsyncState.Error(err.localizedMessage ?: "Audio check failed.")
                }
            )
        }
    }

    fun evaluateListenRepeat(
        expectedSentence: String,
        audioBytes: ByteArray?,
        targetVocab: List<IeltsVocabWord> = emptyList(),
        onScore: ((Int) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _speechEvalState.value = AsyncState.Loading
            val level = userProgress.value?.level ?: "A1"
            GeminiService.evaluateListeningRepeat(expectedSentence, level, audioBytes, isMalayalamEnabled.value).fold(
                onSuccess = { eval ->
                    _speechEvalState.value = AsyncState.Success(eval)
                    saveMissedWordsToBank(eval.missedWords, targetVocab)
                    recordDailyTaskDone("listening", 5, 30, "listening", eval.score)
                    onScore?.invoke(eval.score)
                },
                onFailure = { err ->
                    _speechEvalState.value = AsyncState.Error(err.localizedMessage ?: "Listening check failed.")
                }
            )
        }
    }

    fun evaluateReadAloud(
        passageText: String,
        audioBytes: ByteArray?,
        title: String = "Read-Aloud",
        targetVocab: List<IeltsVocabWord> = emptyList(),
        onScore: ((Int) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _speechEvalState.value = AsyncState.Loading
            val level = userProgress.value?.level ?: "A1"
            GeminiService.evaluateReadingAloud(passageText, level, audioBytes, isMalayalamEnabled.value).fold(
                onSuccess = { eval ->
                    _speechEvalState.value = AsyncState.Success(eval)
                    saveMissedWordsToBank(eval.missedWords, targetVocab)
                    recordDailyTaskDone("reading", 6, 35, "reading", eval.score)
                    repository.addHistory(
                        SessionHistoryEntity(
                            type = "IELTS Reading",
                            title = title,
                            scoreText = "${eval.score}%",
                            numericScore = eval.score,
                            summary = "Pronunciation ${eval.pronunciation}% • Pace ${eval.paceOrRhythm}%"
                        )
                    )
                    onScore?.invoke(eval.score)
                },
                onFailure = { err ->
                    _speechEvalState.value = AsyncState.Error(err.localizedMessage ?: "Read-aloud check failed.")
                }
            )
        }
    }

    fun loadAiLesson(category: String) {
        viewModelScope.launch {
            _aiLessonState.value = AsyncState.Loading
            val level = userProgress.value?.level ?: "A1"
            GeminiService.generateAiLesson(category, level, isMalayalamEnabled.value).fold(
                onSuccess = { _aiLessonState.value = AsyncState.Success(it) },
                onFailure = { _aiLessonState.value = AsyncState.Error(it.localizedMessage ?: "Failed to generate lesson.") }
            )
        }
    }

    fun startInterview(scenarioTitle: String, questionCount: Int = 6) {
        viewModelScope.launch {
            _interviewLoading.value = true
            _interviewError.value = null
            val level = userProgress.value?.level ?: "A1"
            val recent = (repository.getRecentTopicsLast30Days("interview") + repository.getRecentInterviewTitles()).distinct()
            GeminiService.generateInterviewQuestions(scenarioTitle, level, recent, questionCount).fold(
                onSuccess = { grounded ->
                    repository.recordUsedTopic(grounded.topicName, "interview")
                    val firstQ = grounded.questions.first()
                    _interviewState.value = InterviewSessionState(
                        scenarioTitle = scenarioTitle,
                        likelyTopicsTag = grounded.likelyTopicsTag,
                        predictionNote = grounded.predictionNote,
                        targetWords = grounded.targetWords,
                        questions = grounded.questions,
                        currentIndex = 0,
                        turnPhase = "RED_LISTEN",
                        activeQuestion = firstQ
                    )
                    _interviewLoading.value = false
                    audioManager.speak(firstQ.question) {
                        transitionInterviewToSpeak()
                    }
                },
                onFailure = { err ->
                    _interviewLoading.value = false
                    _interviewError.value = err.localizedMessage ?: "Failed to load interview questions."
                }
            )
        }
    }

    fun transitionInterviewToSpeak() {
        val current = _interviewState.value ?: return
        if (current.turnPhase == "RED_LISTEN") {
            _interviewState.value = current.copy(turnPhase = "GREEN_SPEAK")
        }
    }

    fun retryInterviewQuestion() {
        val current = _interviewState.value ?: return
        _interviewState.value = current.copy(turnPhase = "GREEN_SPEAK", latestEval = null)
    }

    fun submitInterviewAudio(audioBytes: ByteArray?) {
        val current = _interviewState.value ?: return
        viewModelScope.launch {
            _interviewState.value = current.copy(turnPhase = "EVALUATING")
            val level = userProgress.value?.level ?: "A1"
            GeminiService.evaluateSpokenResponse(
                contextPrompt = "Interview Scenario: ${current.scenarioTitle}. Question: ${current.activeQuestion.question}",
                targetLevel = level,
                audioBytes = audioBytes,
                includeMalayalam = isMalayalamEnabled.value,
                targetWords = current.targetWords.map { it.word }
            ).fold(
                onSuccess = { eval ->
                    saveMissedWordsToBank(eval.missedWords + eval.missedTargetWords, current.targetWords)
                    val scoresMap = mapOf(
                        "Relevance" to eval.relevance,
                        "Grammar" to eval.grammar,
                        "Fluency" to eval.fluency,
                        "Vocabulary" to eval.vocabulary,
                        "Confidence" to eval.confidence
                    )
                    val best = scoresMap.maxByOrNull { it.value }?.key ?: "Confidence"
                    val weak = scoresMap.minByOrNull { it.value }?.key ?: "Grammar"
                    _interviewState.value = current.copy(
                        turnPhase = "FEEDBACK",
                        latestEval = eval,
                        scores = current.scores + eval.score,
                        collectedVocab = (current.collectedVocab + eval.newVocab).distinct(),
                        usedTargetWords = (current.usedTargetWords + eval.usedTargetWords).distinct(),
                        strongestArea = best,
                        weakestArea = weak
                    )
                },
                onFailure = { err ->
                    _interviewError.value = err.localizedMessage ?: "Evaluation failed."
                    _interviewState.value = current.copy(turnPhase = "GREEN_SPEAK")
                }
            )
        }
    }

    fun askInterviewFollowUp() {
        val current = _interviewState.value ?: return
        val followUpText = current.latestEval?.followUpQuestion?.takeIf { it.isNotBlank() }
            ?: "Could you give one concrete example from your experience?"
        val followQ = ScaffoldedQuestion(question = followUpText)
        _interviewState.value = current.copy(
            turnPhase = "RED_LISTEN",
            isFollowUp = true,
            activeQuestion = followQ,
            latestEval = null
        )
        audioManager.speak(followUpText) {
            transitionInterviewToSpeak()
        }
    }

    fun nextInterviewQuestion() {
        val current = _interviewState.value ?: return
        val nextIdx = current.currentIndex + 1
        if (nextIdx >= current.questions.size) {
            finishInterviewSession()
        } else {
            val q = current.questions[nextIdx]
            _interviewState.value = current.copy(
                currentIndex = nextIdx,
                turnPhase = "RED_LISTEN",
                isFollowUp = false,
                activeQuestion = q,
                latestEval = null
            )
            audioManager.speak(q.question) {
                transitionInterviewToSpeak()
            }
        }
    }

    fun finishInterviewSession() {
        val current = _interviewState.value ?: return
        val avg = if (current.scores.isEmpty()) 0 else current.scores.average().toInt()
        _interviewState.value = current.copy(turnPhase = "SUMMARY")
        viewModelScope.launch {
            val prog = repository.getProgressSync()
            val unlockedHard = prog.unlockedHardInterviews || avg >= 70
            repository.updateProgress(
                prog.copy(
                    unlockedHardInterviews = unlockedHard,
                    todayMinutes = (prog.todayMinutes + 15).coerceAtMost(60),
                    xp = prog.xp + 60,
                    streak = prog.streak + 1,
                    speakingScore = (prog.speakingScore + avg) / 2,
                    badges = if (avg >= 70) addBadge(prog.badges, "Interview Ready") else prog.badges
                )
            )
            repository.addHistory(
                SessionHistoryEntity(
                    type = "Interview",
                    title = current.scenarioTitle,
                    scoreText = "$avg%",
                    numericScore = avg,
                    summary = "Avg $avg% • Strong: ${current.strongestArea} • Focus: ${current.weakestArea}"
                )
            )
        }
    }

    fun exitInterview() {
        audioManager.stopSpeaking()
        audioManager.stopRecording()
        _interviewState.value = null
        _interviewError.value = null
    }

    fun sendVoiceChatTurn(roleContext: String, audioBytes: ByteArray?, speakReply: Boolean) {
        viewModelScope.launch {
            _chatLoading.value = true
            _chatError.value = null
            _chatMessages.value = _chatMessages.value + ChatMessage(isUser = true, text = "🎤 Spoken message")

            val level = userProgress.value?.level ?: "A1"
            GeminiService.chatTurn(roleContext, level, audioBytes, isMalayalamEnabled.value).fold(
                onSuccess = { turn: ChatTurnResult ->
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        isUser = false,
                        text = turn.reply,
                        correction = turn.gentleCorrection,
                        malayalamHint = turn.malayalamHint
                    )
                    _chatLoading.value = false
                    if (speakReply) audioManager.speak(turn.reply)
                    recordDailyTaskDone("dialogue_chat", 3, 15, "speaking", 80)
                },
                onFailure = { err ->
                    _chatLoading.value = false
                    _chatError.value = err.localizedMessage ?: "Voice chat failed."
                }
            )
        }
    }

    fun resetChat(introLine: String) {
        _chatMessages.value = listOf(ChatMessage(false, introLine))
        _chatError.value = null
    }

    fun loadIeltsReading(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _readingState.value = AsyncState.Loading
            val level = repository.getProgressSync().level
            if (!forceRefresh) {
                val cached = repository.getDailyCache("ielts_reading", level)
                if (cached != null) {
                    runCatching { GeminiService.deserializeReadingSet(cached.payloadJson) }.getOrNull()?.let {
                        _readingState.value = AsyncState.Success(it)
                        return@launch
                    }
                }
            }
            val recent = repository.getAllUsedTopicsLast30Days()
            GeminiService.generateIeltsReadingAloud(level, recent).fold(
                onSuccess = { set ->
                    repository.recordUsedTopic(set.topicName, "ielts")
                    repository.saveDailyCache("ielts_reading", level, set.topicName, GeminiService.serializeReadingSet(set))
                    _readingState.value = AsyncState.Success(set)
                },
                onFailure = { _readingState.value = AsyncState.Error(it.localizedMessage ?: "Failed to load passages.") }
            )
        }
    }

    fun loadIeltsListening(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _listeningState.value = AsyncState.Loading
            val level = repository.getProgressSync().level
            if (!forceRefresh) {
                val cached = repository.getDailyCache("ielts_listening", level)
                if (cached != null) {
                    runCatching { GeminiService.deserializeListeningSet(cached.payloadJson) }.getOrNull()?.let {
                        _listeningState.value = AsyncState.Success(it)
                        return@launch
                    }
                }
            }
            val recent = repository.getAllUsedTopicsLast30Days()
            GeminiService.generateIeltsListeningRepeat(level, recent).fold(
                onSuccess = { set ->
                    repository.recordUsedTopic(set.topicName, "ielts")
                    repository.saveDailyCache("ielts_listening", level, set.topicName, GeminiService.serializeListeningSet(set))
                    _listeningState.value = AsyncState.Success(set)
                },
                onFailure = { _listeningState.value = AsyncState.Error(it.localizedMessage ?: "Failed to load sections.") }
            )
        }
    }

    fun loadIeltsSpeakingSet(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _ieltsSpeakingSetState.value = AsyncState.Loading
            val level = repository.getProgressSync().level
            if (!forceRefresh) {
                val cached = repository.getDailyCache("ielts_speaking", level)
                if (cached != null) {
                    runCatching { GeminiService.deserializeSpeakingSet(cached.payloadJson) }.getOrNull()?.let {
                        _ieltsSpeakingSetState.value = AsyncState.Success(it)
                        return@launch
                    }
                }
            }
            val recent = repository.getAllUsedTopicsLast30Days()
            GeminiService.generateIeltsSpeakingSet(level, recent).fold(
                onSuccess = { set ->
                    repository.recordUsedTopic(set.topicName, "ielts")
                    repository.saveDailyCache("ielts_speaking", level, set.topicName, GeminiService.serializeSpeakingSet(set))
                    _ieltsSpeakingSetState.value = AsyncState.Success(set)
                },
                onFailure = { _ieltsSpeakingSetState.value = AsyncState.Error(it.localizedMessage ?: "Failed to load speaking prompts.") }
            )
        }
    }

    fun evaluateIeltsSpeaking(partPrompt: String, audioBytes: ByteArray?, targetVocab: List<IeltsVocabWord> = emptyList()) {
        viewModelScope.launch {
            _ieltsBandEvalState.value = AsyncState.Loading
            GeminiService.evaluateIeltsSpeakingAudio(
                partPrompt = partPrompt,
                audioBytes = audioBytes,
                includeMalayalam = isMalayalamEnabled.value,
                targetWords = targetVocab.map { it.word }
            ).fold(
                onSuccess = { eval ->
                    _ieltsBandEvalState.value = AsyncState.Success(eval)
                    saveMissedWordsToBank(eval.missedTargetWords, targetVocab)
                    val pct = ((eval.overallBand / 9.0) * 100).toInt().coerceIn(0, 100)
                    recordDailyTaskDone("ielts_speaking", 6, 40, "speaking", pct)
                    repository.addHistory(
                        SessionHistoryEntity(
                            type = "IELTS Speaking",
                            title = "Speaking Practice",
                            scoreText = "Band ${eval.overallBand}",
                            numericScore = pct,
                            summary = "Fluency ${eval.fluencyBand} • Vocab ${eval.vocabularyBand} • Grammar ${eval.grammarBand} • Pron ${eval.pronunciationBand}"
                        )
                    )
                },
                onFailure = { _ieltsBandEvalState.value = AsyncState.Error(it.localizedMessage ?: "Speaking evaluation failed.") }
            )
        }
    }

    fun clearIeltsEval() {
        _ieltsBandEvalState.value = AsyncState.Idle
        _speechEvalState.value = AsyncState.Idle
    }

    fun reviewFlashcard(card: FlashcardEntity, quality: Int) {
        viewModelScope.launch {
            repository.reviewFlashcard(card, quality)
            recordDailyTaskDone("flashcards", 2, 10, "vocab", if (quality >= 1) 85 else 60)
        }
    }

    fun recordGameWin(gameName: String, scorePercent: Int) {
        recordDailyTaskDone("game", 5, 30, "vocab", scorePercent)
        viewModelScope.launch {
            repository.addHistory(
                SessionHistoryEntity(
                    type = "Game",
                    title = gameName,
                    scoreText = "$scorePercent%",
                    numericScore = scorePercent,
                    summary = "Completed $gameName with $scorePercent%"
                )
            )
        }
    }

    fun recordMockTestResult(listenBand: Double, readBand: Double, speakBand: Double, overallBand: String) {
        val avgPct = (((listenBand + readBand + speakBand) / 3.0) / 9.0 * 100).toInt().coerceIn(0, 100)
        viewModelScope.launch {
            repository.addHistory(
                SessionHistoryEntity(
                    type = "IELTS Mock",
                    title = "Voice IELTS Mock",
                    scoreText = "Est. Band $overallBand",
                    numericScore = avgPct,
                    summary = "Listen $listenBand • Read $readBand • Speak $speakBand (Estimate)"
                )
            )
            recordDailyTaskDone("ielts_mock", 20, 100)
        }
    }

    suspend fun exportBackupJson(): String = repository.exportProgressJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            repository.importProgressJson(rawJson).fold(
                onSuccess = {
                    prefsManager.setOnboardingCompleted(true)
                    _celebrationMessage.value = "Progress backup restored successfully!"
                    loadDailyTopicInternal(forceRefresh = false)
                    loadDailyMockTestInternal(forceRefresh = false)
                },
                onFailure = { err ->
                    _celebrationMessage.value = err.localizedMessage ?: "Backup restore failed."
                }
            )
        }
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            audioManager.stopSpeaking()
            audioManager.stopRecording()
            repository.resetAllProgress()
            prefsManager.setOnboardingCompleted(false)
            _speechEvalState.value = AsyncState.Idle
            _c1SayItDrillsState.value = AsyncState.Idle
            _ieltsBandEvalState.value = AsyncState.Idle
            _aiLessonState.value = AsyncState.Idle
            _interviewState.value = null
            _dailyCallState.value = null
            _celebrationMessage.value = "All progress has been reset."
            loadDailyTopicInternal(forceRefresh = false)
            loadDailyMockTestInternal(forceRefresh = false)
        }
    }

    fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            prefsManager.setDailyReminder(enabled, hour, minute)
            val appCtx = getApplication<Application>()
            if (enabled) {
                DailyCallReminderScheduler.scheduleDailyReminder(appCtx, hour, minute)
                _celebrationMessage.value = String.format(
                    java.util.Locale.US,
                    "Daily teacher call reminder set for %02d:%02d",
                    hour,
                    minute
                )
            } else {
                DailyCallReminderScheduler.cancelDailyReminder(appCtx)
                _celebrationMessage.value = "Daily call reminder turned off."
            }
        }
    }

    fun speakMalayalam(text: String, onDone: (() -> Unit)? = null) {
        audioManager.speakMalayalam(
            text = text,
            speechRate = 0.9f,
            geminiFallbackAudio = { mlText -> GeminiService.synthesizeSpeechWav(mlText, "ml-IN") },
            onDone = onDone
        )
    }

    fun loadC1SayItDrills() {
        viewModelScope.launch {
            _c1SayItDrillsState.value = AsyncState.Loading
            if (!isNetworkAvailable()) {
                _c1SayItDrillsState.value = AsyncState.Success(GeminiService.offlineFallbackC1SayItDrills())
                return@launch
            }
            GeminiService.generateC1SayItDrills().fold(
                onSuccess = { _c1SayItDrillsState.value = AsyncState.Success(it) },
                onFailure = { _c1SayItDrillsState.value = AsyncState.Success(GeminiService.offlineFallbackC1SayItDrills()) }
            )
        }
    }

    fun recordSayItWrongOption(drill: SayItDrillItem) {
        viewModelScope.launch {
            repository.saveVocabToBank(
                word = drill.englishSentence,
                level = drill.level,
                category = drill.grammarPattern,
                meaning = drill.topicHint,
                exampleSentence = drill.englishSentence,
                malayalamHint = drill.malayalamSentence,
                source = "ml_en_missed"
            )
        }
    }

    fun evaluateSayItDrill(drill: SayItDrillItem, audioBytes: ByteArray?) {
        viewModelScope.launch {
            _speechEvalState.value = AsyncState.Loading
            val activeLevel = userProgress.value?.level ?: drill.level
            GeminiService.evaluateMalayalamToEnglish(
                malayalamSentence = drill.malayalamSentence,
                expectedEnglish = drill.englishSentence,
                grammarPattern = drill.grammarPattern,
                targetLevel = activeLevel,
                audioBytes = audioBytes,
                includeMalayalam = isMalayalamEnabled.value
            ).fold(
                onSuccess = { eval ->
                    _speechEvalState.value = AsyncState.Success(eval)
                    if (eval.score < 70 || eval.missedWords.isNotEmpty()) {
                        repository.saveVocabToBank(
                            word = drill.englishSentence,
                            level = activeLevel,
                            category = drill.grammarPattern,
                            meaning = drill.topicHint,
                            exampleSentence = eval.modelAnswer.ifBlank { drill.englishSentence },
                            malayalamHint = drill.malayalamSentence,
                            source = "ml_en_missed"
                        )
                        saveMissedWordsToBank(eval.missedWords)
                    }
                    recordDailyTaskDone("say_it_en", 4, if (eval.score >= 70) 30 else 15, "grammar", eval.score)
                    repository.addHistory(
                        SessionHistoryEntity(
                            type = "Say It (ML-EN)",
                            title = drill.grammarPattern,
                            scoreText = "${eval.score}%",
                            numericScore = eval.score,
                            summary = eval.transcript.ifBlank { drill.englishSentence }
                        )
                    )
                },
                onFailure = { err ->
                    _speechEvalState.value = AsyncState.Error(err.localizedMessage ?: "Audio check failed.")
                }
            )
        }
    }

    fun startDailyCall() {
        viewModelScope.launch {
            _dailyCallLoading.value = true
            _dailyCallError.value = null
            val level = repository.getProgressSync().level
            val dailyTopic = (_dailyTopicState.value as? AsyncState.Success)?.data?.topic
                ?: "Daily Life & Speaking Goals"
            val recentMemory = repository.getRecentDailyCallsSync()
            val lastFocus = recentMemory.firstOrNull()?.tomorrowFocus.orEmpty()
            val recentTopics = (repository.getRecentTopicsLast30Days("daily_call") + recentMemory.map { it.topic }).distinct()

            GeminiService.startDailyCall(
                level = level,
                dailyTopic = dailyTopic,
                recentTopics = recentTopics,
                lastTomorrowFocus = lastFocus
            ).fold(
                onSuccess = { opening ->
                    _dailyCallState.value = DailyCallSessionState(
                        topic = opening.topic,
                        turnNumber = 1,
                        minTurns = 5,
                        maxTurns = 8,
                        turnPhase = "RED_LISTEN",
                        teacherMessage = opening.greetingAndQuestion,
                        malayalamHint = opening.malayalamHint,
                        transcriptHistory = listOf("Teacher" to opening.greetingAndQuestion)
                    )
                    _dailyCallLoading.value = false
                    audioManager.speak(opening.greetingAndQuestion, 0.94f) {
                        transitionDailyCallToSpeak()
                    }
                },
                onFailure = { err ->
                    _dailyCallLoading.value = false
                    _dailyCallError.value = err.localizedMessage ?: "Could not start teacher call."
                }
            )
        }
    }

    fun transitionDailyCallToSpeak() {
        val current = _dailyCallState.value ?: return
        if (current.turnPhase == "RED_LISTEN" && !current.isFinished) {
            _dailyCallState.value = current.copy(turnPhase = "GREEN_SPEAK")
        }
    }

    fun submitDailyCallAudio(audioBytes: ByteArray?) {
        val current = _dailyCallState.value ?: return
        viewModelScope.launch {
            _dailyCallError.value = null
            _dailyCallState.value = current.copy(turnPhase = "EVALUATING")
            val level = repository.getProgressSync().level
            GeminiService.evaluateDailyCallTurn(
                level = level,
                topic = current.topic,
                turnNumber = current.turnNumber,
                maxTurns = current.maxTurns,
                conversationHistory = current.transcriptHistory,
                audioBytes = audioBytes
            ).fold(
                onSuccess = { res ->
                    val updatedHistory = current.transcriptHistory +
                        ("Learner" to res.learnerTranscript.ifBlank { "(spoken answer)" }) +
                        ("Teacher" to res.teacherReplyAndNextQuestion)
                    val updatedWords = (current.newWords + res.newWords).distinct()
                    val updatedMistakes = if (res.mistakeNote.isNotBlank()) {
                        (current.mistakes + res.mistakeNote).distinct()
                    } else {
                        current.mistakes
                    }
                    val updatedScores = current.scores + res.turnScore
                    val nextTurn = current.turnNumber + 1
                    res.newWords.forEach { w ->
                        repository.saveVocabToBank(
                            word = w,
                            level = level,
                            category = "Daily Call",
                            exampleSentence = res.teacherReplyAndNextQuestion,
                            source = "daily_call"
                        )
                    }

                    val updatedState = current.copy(
                        turnNumber = nextTurn,
                        teacherMessage = res.teacherReplyAndNextQuestion,
                        malayalamHint = res.malayalamHint,
                        latestCorrection = res.gentleCorrection,
                        latestTranscript = res.learnerTranscript,
                        transcriptHistory = updatedHistory,
                        newWords = updatedWords,
                        mistakes = updatedMistakes,
                        scores = updatedScores,
                        tomorrowFocus = res.tomorrowFocus.ifBlank { current.tomorrowFocus }
                    )

                    if (current.turnNumber >= current.maxTurns) {
                        _dailyCallState.value = updatedState
                        finishDailyCall()
                    } else {
                        _dailyCallState.value = updatedState.copy(turnPhase = "RED_LISTEN")
                        audioManager.speak(res.teacherReplyAndNextQuestion, 0.94f) {
                            transitionDailyCallToSpeak()
                        }
                    }
                },
                onFailure = { err ->
                    _dailyCallError.value = err.localizedMessage ?: "Could not process voice turn. Try again."
                    _dailyCallState.value = current.copy(turnPhase = "GREEN_SPEAK")
                }
            )
        }
    }

    fun finishDailyCall() {
        val current = _dailyCallState.value ?: return
        audioManager.stopSpeaking()
        audioManager.stopRecording()
        val overall = if (current.scores.isEmpty()) 0 else current.scores.average().toInt().coerceIn(0, 100)
        _dailyCallState.value = current.copy(
            turnPhase = "SUMMARY",
            overallScore = overall,
            isFinished = true
        )
        if (current.scores.isEmpty()) return

        viewModelScope.launch {
            val mistakesText = if (current.mistakes.isEmpty()) {
                "Great accuracy — no major errors!"
            } else {
                current.mistakes.joinToString(" · ")
            }
            repository.saveDailyCallMemory(
                topic = current.topic,
                score = overall,
                newWords = current.newWords,
                mistakesSummary = mistakesText,
                tomorrowFocus = current.tomorrowFocus
            )
            repository.recordUsedTopic(current.topic, "daily_call")
            recordDailyTaskDone("daily_call", 5, 40, "speaking", overall)
            repository.addHistory(
                SessionHistoryEntity(
                    type = "Daily Call",
                    title = current.topic,
                    scoreText = "$overall%",
                    numericScore = overall,
                    summary = "New words: ${current.newWords.joinToString(", ").ifBlank { "Conversation" }} · Tomorrow: ${current.tomorrowFocus}"
                )
            )
        }
    }

    fun exitDailyCall() {
        audioManager.stopSpeaking()
        audioManager.stopRecording()
        _dailyCallState.value = null
        _dailyCallError.value = null
    }

    private fun addBadge(existing: String, badge: String): String {
        val list = existing.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        list.add(badge)
        return list.joinToString(", ")
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.release()
    }
}
