package com.example.data

import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppRepository(private val dao: AppDao) {
    val progressFlow: Flow<UserProgressEntity?> = dao.getProgress()
    val historyFlow: Flow<List<SessionHistoryEntity>> = dao.getSessionHistory()
    val flashcardsFlow: Flow<List<FlashcardEntity>> = dao.getAllFlashcards()
    val recentDailyCallsFlow: Flow<List<DailyCallMemoryEntity>> = dao.getRecentDailyCalls()

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun ensureInitialized() {
        if (dao.getProgressSync() == null) {
            dao.upsertProgress(UserProgressEntity())
        }
        if (dao.getFlashcardCount() == 0) {
            dao.upsertFlashcards(LearningContent.defaultFlashcards())
        }
    }

    suspend fun getProgressSync(): UserProgressEntity {
        return dao.getProgressSync() ?: UserProgressEntity().also { dao.upsertProgress(it) }
    }

    suspend fun updateProgress(progress: UserProgressEntity) {
        dao.upsertProgress(progress)
    }

    suspend fun addHistory(entry: SessionHistoryEntity) {
        dao.insertHistory(entry)
    }

    suspend fun getRecentInterviewTitles(): List<String> {
        return dao.getRecentInterviews().map { it.summary }
    }

    suspend fun getRecentTopicsLast30Days(category: String): List<String> {
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        val cutoff = System.currentTimeMillis() - thirtyDaysMs
        return dao.getUsedTopicsSince(category, cutoff).distinct()
    }

    suspend fun getAllUsedTopicsLast30Days(): List<String> {
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        val cutoff = System.currentTimeMillis() - thirtyDaysMs
        return dao.getAllUsedTopicsSince(cutoff).distinct()
    }

    suspend fun recordUsedTopic(topic: String, category: String) {
        val clean = topic.trim()
        if (clean.isNotBlank()) {
            dao.insertUsedTopic(
                UsedTopicEntity(
                    topic = clean,
                    category = category,
                    dateIso = todayIso()
                )
            )
        }
    }

    suspend fun getDailyCache(contentType: String, level: String): DailyContentCacheEntity? {
        val key = "${todayIso()}_${contentType}_$level"
        return dao.getDailyCache(key)
    }

    suspend fun getLatestDailyCache(contentType: String): DailyContentCacheEntity? {
        return dao.getLatestDailyCache(contentType)
    }

    suspend fun saveDailyCache(contentType: String, level: String, topic: String, payloadJson: String) {
        val date = todayIso()
        val key = "${date}_${contentType}_$level"
        dao.upsertDailyCache(
            DailyContentCacheEntity(
                cacheKey = key,
                dateIso = date,
                contentType = contentType,
                topic = topic,
                payloadJson = payloadJson
            )
        )
    }

    suspend fun saveVocabToBank(
        word: String,
        level: String,
        category: String = "IELTS",
        meaning: String = "",
        exampleSentence: String = "",
        malayalamHint: String = "",
        source: String = "tapped"
    ) {
        val clean = word.trim()
        if (clean.isBlank()) return
        val id = "bank_${clean.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}"
        val existing = dao.getFlashcardById(id)
        if (existing != null) {
            dao.upsertFlashcard(
                existing.copy(
                    meaning = meaning.ifBlank { existing.meaning },
                    exampleSentence = exampleSentence.ifBlank { existing.exampleSentence },
                    malayalamMeaning = malayalamHint.ifBlank { existing.malayalamMeaning },
                    category = category.ifBlank { existing.category },
                    nextReviewTimestamp = 0L // bring to review queue
                )
            )
        } else {
            dao.upsertFlashcard(
                FlashcardEntity(
                    id = id,
                    word = clean,
                    emoji = if (source == "missed") "🎯" else "📘",
                    level = level,
                    exampleSentence = exampleSentence.ifBlank { "Use \"$clean\" clearly in a spoken sentence." },
                    malayalamMeaning = malayalamHint,
                    category = category,
                    meaning = meaning,
                    source = source,
                    intervalDays = 1,
                    nextReviewTimestamp = 0L,
                    repetitions = 0
                )
            )
        }
    }

    suspend fun getRecentDailyCallsSync(): List<DailyCallMemoryEntity> = dao.getRecentDailyCallsSync()

    suspend fun saveDailyCallMemory(
        topic: String,
        score: Int,
        newWords: List<String>,
        mistakesSummary: String,
        tomorrowFocus: String
    ) {
        dao.insertDailyCallMemory(
            DailyCallMemoryEntity(
                dateIso = todayIso(),
                topic = topic,
                score = score.coerceIn(0, 100),
                newWords = newWords.joinToString(", "),
                mistakesSummary = mistakesSummary,
                tomorrowFocus = tomorrowFocus
            )
        )
    }

    suspend fun reviewFlashcard(card: FlashcardEntity, quality: Int) {
        val nextInterval = when (quality) {
            0 -> 1
            1 -> (card.intervalDays * 2).coerceAtLeast(2)
            else -> (card.intervalDays * 3).coerceAtLeast(4)
        }
        val nextReview = System.currentTimeMillis() + nextInterval * 24L * 60L * 60L * 1000L
        dao.upsertFlashcard(
            card.copy(
                intervalDays = nextInterval,
                nextReviewTimestamp = nextReview,
                repetitions = card.repetitions + 1
            )
        )
    }

    suspend fun exportProgressJson(): String {
        val progress = getProgressSync()
        val history = dao.getAllHistorySync()
        val cards = dao.getAllFlashcardsSync()

        val root = JSONObject().apply {
            put("app", "LinguaBand")
            put("schemaVersion", 4)
            put("exportedAt", System.currentTimeMillis())
            put("progress", JSONObject().apply {
                put("level", progress.level)
                put("unlockedLevels", progress.unlockedLevels)
                put("streak", progress.streak)
                put("xp", progress.xp)
                put("todayMinutes", progress.todayMinutes)
                put("dailyTasksDone", progress.dailyTasksDone)
                put("completedLessons", progress.completedLessons)
                put("badges", progress.badges)
                put("speakingScore", progress.speakingScore)
                put("listeningScore", progress.listeningScore)
                put("readingScore", progress.readingScore)
                put("vocabScore", progress.vocabScore)
                put("grammarScore", progress.grammarScore)
                put("unlockedHardInterviews", progress.unlockedHardInterviews)
                put("placementCompleted", progress.placementCompleted)
            })
            put("history", JSONArray().apply {
                history.forEach { h ->
                    put(JSONObject().apply {
                        put("type", h.type)
                        put("title", h.title)
                        put("scoreText", h.scoreText)
                        put("numericScore", h.numericScore)
                        put("summary", h.summary)
                        put("timestamp", h.timestamp)
                    })
                }
            })
            put("flashcards", JSONArray().apply {
                cards.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("word", c.word)
                        put("emoji", c.emoji)
                        put("level", c.level)
                        put("exampleSentence", c.exampleSentence)
                        put("malayalamMeaning", c.malayalamMeaning)
                        put("category", c.category)
                        put("meaning", c.meaning)
                        put("source", c.source)
                        put("intervalDays", c.intervalDays)
                        put("nextReviewTimestamp", c.nextReviewTimestamp)
                        put("repetitions", c.repetitions)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importProgressJson(rawJson: String): Result<Unit> {
        return try {
            require(rawJson.length <= 2 * 1024 * 1024) { "Backup file is too large." }
            val root = JSONObject(rawJson)
            require(root.optString("app") == "LinguaBand") { "Not a valid LinguaBand backup file." }

            val pObj = root.getJSONObject("progress")
            val validLevels = LearningContent.levels.toSet()
            val importedLevel = pObj.optString("level", "A1").takeIf { it in validLevels } ?: "A1"
            val importedProgress = UserProgressEntity(
                id = 1,
                level = importedLevel,
                unlockedLevels = pObj.optString("unlockedLevels", "A1").ifBlank { "A1" },
                streak = pObj.optInt("streak", 1).coerceAtLeast(0),
                xp = pObj.optInt("xp", 0).coerceAtLeast(0),
                todayMinutes = pObj.optInt("todayMinutes", 0).coerceIn(0, 60),
                dailyTasksDone = pObj.optString("dailyTasksDone", ""),
                completedLessons = pObj.optString("completedLessons", ""),
                badges = pObj.optString("badges", "First Step"),
                speakingScore = pObj.optInt("speakingScore", 65).coerceIn(0, 100),
                listeningScore = pObj.optInt("listeningScore", 68).coerceIn(0, 100),
                readingScore = pObj.optInt("readingScore", 70).coerceIn(0, 100),
                vocabScore = pObj.optInt("vocabScore", 72).coerceIn(0, 100),
                grammarScore = pObj.optInt("grammarScore", 64).coerceIn(0, 100),
                unlockedHardInterviews = pObj.optBoolean("unlockedHardInterviews", false),
                placementCompleted = pObj.optBoolean("placementCompleted", false)
            )

            val hArr = root.optJSONArray("history")
            val importedHistory = buildList {
                if (hArr != null) {
                    for (i in 0 until hArr.length().coerceAtMost(200)) {
                        val o = hArr.getJSONObject(i)
                        add(
                            SessionHistoryEntity(
                                type = o.optString("type", "Practice"),
                                title = o.optString("title", "Session"),
                                scoreText = o.optString("scoreText", ""),
                                numericScore = o.optInt("numericScore", 0).coerceIn(0, 100),
                                summary = o.optString("summary", ""),
                                timestamp = o.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val cArr = root.optJSONArray("flashcards")
            val importedCards = buildList {
                if (cArr != null) {
                    for (i in 0 until cArr.length().coerceAtMost(500)) {
                        val o = cArr.getJSONObject(i)
                        val id = o.optString("id").trim()
                        val word = o.optString("word").trim()
                        if (id.isNotBlank() && word.isNotBlank()) {
                            add(
                                FlashcardEntity(
                                    id = id,
                                    word = word,
                                    emoji = o.optString("emoji", "📘"),
                                    level = o.optString("level", "A1"),
                                    exampleSentence = o.optString("exampleSentence", ""),
                                    malayalamMeaning = o.optString("malayalamMeaning", ""),
                                    category = o.optString("category", "Core"),
                                    meaning = o.optString("meaning", ""),
                                    source = o.optString("source", "curriculum"),
                                    intervalDays = o.optInt("intervalDays", 1).coerceAtLeast(1),
                                    nextReviewTimestamp = o.optLong("nextReviewTimestamp", 0L),
                                    repetitions = o.optInt("repetitions", 0).coerceAtLeast(0)
                                )
                            )
                        }
                    }
                }
            }

            dao.upsertProgress(importedProgress)
            dao.clearHistory()
            importedHistory.forEach { dao.insertHistory(it) }
            if (importedCards.isNotEmpty()) {
                dao.clearFlashcards()
                dao.upsertFlashcards(importedCards)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.localizedMessage ?: "Invalid backup JSON format."))
        }
    }

    suspend fun resetAllProgress() {
        dao.upsertProgress(UserProgressEntity())
        dao.clearHistory()
        dao.clearDailyCache()
        dao.clearUsedTopics()
        dao.clearDailyCallMemory()
        dao.clearFlashcards()
        dao.upsertFlashcards(LearningContent.defaultFlashcards())
    }
}
