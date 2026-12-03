package com.example.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.SayItDrillItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val PREDICTED_PRACTICE_NOTE = "Predicted practice, not actual exam questions."

data class IeltsVocabWord(
    val word: String,
    val category: String = "AWL", // AWL, Topic, Collocation, Idiom, Linking
    val meaning: String = "",
    val malayalamHint: String = "",
    val example: String = ""
)

data class SpeechEvalResult(
    val transcript: String,
    val score: Int,
    val relevance: Int,
    val grammar: Int,
    val fluency: Int,
    val vocabulary: Int,
    val confidence: Int,
    val pronunciation: Int,
    val paceOrRhythm: Int,
    val wordScores: List<Pair<String, Int>>, // >= 75 green, < 75 red
    val missedWords: List<String>,
    val usedTargetWords: List<String> = emptyList(),
    val missedTargetWords: List<String> = emptyList(),
    val corrections: String,
    val modelAnswer: String,
    val followUpQuestion: String,
    val malayalamHint: String,
    val newVocab: List<String>
)

data class ScaffoldedQuestion(
    val question: String,
    val sampleAnswer: String = "",
    val sampleMalayalam: String = "",
    val sentenceStarter: String = "",
    val keyWords: List<String> = emptyList(),
    val topicHint: String = ""
)

data class GroundedInterviewSet(
    val topicName: String,
    val likelyTopicsTag: String,
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val questions: List<ScaffoldedQuestion>,
    val targetWords: List<IeltsVocabWord>,
    val searchQueries: List<String>
)

data class IeltsListeningSection(
    val sectionNumber: Int,
    val label: String,
    val audioScript: String
)

data class IeltsListeningSet(
    val topicName: String,
    val title: String,
    val likelyTopicsTag: String,
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val sections: List<IeltsListeningSection>,
    val targetWords: List<IeltsVocabWord>,
    val searchQueries: List<String>
)

data class IeltsReadingPassage(
    val passageNumber: Int,
    val title: String,
    val text: String
)

data class IeltsReadingSet(
    val topicName: String,
    val title: String,
    val likelyTopicsTag: String,
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val passages: List<IeltsReadingPassage>,
    val targetWords: List<IeltsVocabWord>,
    val searchQueries: List<String>
)

data class IeltsSpeakingSet(
    val topicName: String,
    val likelyTopicsTag: String,
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val part1: ScaffoldedQuestion,
    val part2CueCard: ScaffoldedQuestion,
    val part3: ScaffoldedQuestion,
    val targetWords: List<IeltsVocabWord>,
    val searchQueries: List<String>
)

data class DailyTopicHighlight(
    val topic: String,
    val likelyTopicsTag: String,
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val summary: String,
    val keyVocabulary: List<IeltsVocabWord>,
    val searchQueries: List<String>
)

data class IeltsMockTestSet(
    val topic: String,
    val likelyTopicsTag: String,
    val predictionNote: String = PREDICTED_PRACTICE_NOTE,
    val listeningPrompt: String,
    val readingTitle: String,
    val readingPassage: String,
    val part1: String,
    val part2CueCard: String,
    val part3: String,
    val targetWords: List<IeltsVocabWord>,
    val searchQueries: List<String>
)

data class IeltsBandEval(
    val transcript: String,
    val overallBand: Double,
    val fluencyBand: Double,
    val vocabularyBand: Double,
    val grammarBand: Double,
    val pronunciationBand: Double,
    val usedTargetWords: List<String> = emptyList(),
    val missedTargetWords: List<String> = emptyList(),
    val feedback: String,
    val corrections: String,
    val malayalamHint: String
)

data class ChatTurnResult(
    val reply: String,
    val gentleCorrection: String,
    val malayalamHint: String
)

data class LessonQuizItem(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GeneratedLesson(
    val title: String,
    val explanation: String,
    val malayalamExplanation: String,
    val examples: List<String>,
    val quiz: List<LessonQuizItem>
)

data class DailyCallOpening(
    val topic: String,
    val greetingAndQuestion: String,
    val malayalamHint: String
)

data class DailyCallTurnResult(
    val learnerTranscript: String,
    val gentleCorrection: String,
    val teacherReplyAndNextQuestion: String,
    val malayalamHint: String,
    val newWords: List<String>,
    val turnScore: Int,
    val mistakeNote: String,
    val tomorrowFocus: String
)

object GeminiService {
    private const val TAG = "GeminiService"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_AUDIO_BYTES = 5 * 1024 * 1024 // 5 MB limit (~2 min AAC voice)
    private const val MIN_REQUEST_INTERVAL_MS = 850L
    private const val MAX_DAILY_REQUESTS = 150

    private val rateMutex = Mutex()
    private var lastRequestAtMs = 0L
    private var dailyDateKey = ""
    private var dailyRequestCount = 0

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private val groundedSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleSearch()),
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val groundedSearchFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            tools = listOf(Tool.googleSearch()),
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun createJsonModel(modelName: String, level: ThinkingLevel, schema: Schema, maxTokens: Int = 8192): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private suspend fun throttleAndCheckQuota() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        var waitMs = 0L
        rateMutex.withLock {
            if (dailyDateKey != today) {
                dailyDateKey = today
                dailyRequestCount = 0
            }
            if (dailyRequestCount >= MAX_DAILY_REQUESTS) {
                throw IllegalStateException("You've reached today's AI practice limit. Continue with cached & offline exercises!")
            }
            val now = System.currentTimeMillis()
            val elapsed = now - lastRequestAtMs
            if (elapsed < MIN_REQUEST_INTERVAL_MS) {
                waitMs = MIN_REQUEST_INTERVAL_MS - elapsed
            }
            lastRequestAtMs = now + waitMs
            dailyRequestCount++
        }
        if (waitMs > 0L) delay(waitMs)
    }

    private fun validateAudioBytes(audioBytes: ByteArray?): ByteArray {
        if (audioBytes == null || audioBytes.isEmpty()) {
            throw IllegalArgumentException("No voice recording detected. Please speak into the microphone.")
        }
        if (audioBytes.size > MAX_AUDIO_BYTES) {
            throw IllegalArgumentException("Voice recording exceeds the 5 MB (2-minute) limit. Please record a shorter clip.")
        }
        return audioBytes
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is IOException) return true
        val msg = (e.message.orEmpty() + " " + e.cause?.message.orEmpty()).lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return e is com.google.firebase.ai.type.UnknownException
    }

    fun toFriendlyError(e: Throwable): Exception {
        val raw = (e.message.orEmpty() + " " + e.cause?.message.orEmpty()).lowercase()
        val message = when {
            e is IllegalArgumentException || e is IllegalStateException -> e.message ?: "Please check your input and try again."
            e is QuotaExceededException || "429" in raw || "resource_exhausted" in raw || "quota" in raw ->
                "AI service is busy right now. Wait a moment and try again, or keep practicing with cached lessons."
            e is RequestTimeoutException || e is TimeoutCancellationException || "timeout" in raw ->
                "Request timed out. Check your internet connection and tap retry."
            e is IOException || "unable to resolve host" in raw || "network" in raw || "offline" in raw ->
                "You appear to be offline. Showing cached & local practice content."
            "app check" in raw ->
                "Security verification could not complete. Please ensure Google Play services are up to date."
            else -> "Could not reach the AI coach right now. Please try again in a moment."
        }
        return IllegalStateException(message, e)
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        throttleAndCheckQuota()
        val backoffMs = listOf(550L, 1200L)
        for (attempt in 0..backoffMs.size) {
            try {
                return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                if (BuildConfig.DEBUG) Log.w(TAG, "Primary model timed out (attempt $attempt)")
                if (attempt < backoffMs.size) delay(backoffMs[attempt])
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw toFriendlyError(e)
                if (BuildConfig.DEBUG) Log.w(TAG, "Primary transient error (${e::class.simpleName}, attempt $attempt)")
                if (attempt < backoffMs.size) delay(backoffMs[attempt])
            }
        }
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw toFriendlyError(e)
        }
    }

    private suspend fun streamJson(schema: Schema, promptContent: Content, maxTokens: Int = 8192): String {
        val primary = createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, schema, maxTokens)
        val fallback = createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema, maxTokens)
        return runWithFallback(primary, fallback) { model ->
            try {
                val sb = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                val result = sb.toString()
                if (result.isBlank()) model.generateContent(promptContent).text.orEmpty() else result
            } catch (e: CancellationException) {
                throw e
            } catch (e: com.google.firebase.ai.type.UnknownException) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Stream UnknownException; retrying unary generateContent")
                model.generateContent(promptContent).text.orEmpty()
            }
        }
    }

    private fun vocabTierGuidance(level: String): String = when (level) {
        "A1", "A2", "B1" -> "CEFR $level: naturally embed common foundational IELTS academic words, everyday collocations, and clear linking phrases (e.g., however, for instance, as a result, play a role)."
        "B2" -> "CEFR B2 (Band 6.0-7.0): naturally embed Band 6-7 Academic Word List (AWL) terms, strong collocations, natural idioms, and cohesive linking phrases."
        else -> "CEFR C1 (Band 7.5-9.0): naturally embed Band 7-9 sophisticated academic vocabulary, nuanced collocations, idiomatic phrases, and high-level discourse markers."
    }

    private fun vocabSchema(): Schema = Schema.obj(
        properties = mapOf(
            "word" to Schema.string("Exact IELTS word or collocation/idiom/linking phrase as used in the text"),
            "category" to Schema.string("One of: AWL, Topic, Collocation, Idiom, Linking"),
            "meaning" to Schema.string("Clear, simple English definition"),
            "malayalamHint" to Schema.string("Helpful Malayalam meaning in Malayalam script"),
            "example" to Schema.string("Natural spoken example sentence using this word")
        )
    )

    private fun parseVocabList(arr: JSONArray?): List<IeltsVocabWord> = buildList {
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val w = obj.optString("word").trim()
                if (w.isNotBlank()) {
                    add(
                        IeltsVocabWord(
                            word = w,
                            category = obj.optString("category", "AWL"),
                            meaning = obj.optString("meaning"),
                            malayalamHint = obj.optString("malayalamHint"),
                            example = obj.optString("example")
                        )
                    )
                }
            }
        }
    }

    private fun scaffoldQuestionSchema(): Schema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string("Original spoken question embedding IELTS-level vocabulary"),
            "sampleAnswer" to Schema.string("Complete natural sample answer sentence for A1 beginners"),
            "sampleMalayalam" to Schema.string("Malayalam meaning of the sample answer"),
            "sentenceStarter" to Schema.string("Short sentence starter for A2 learners"),
            "keyWords" to Schema.array(Schema.string(), "3-4 helpful key words for A2/B1"),
            "topicHint" to Schema.string("Short 3-5 word topic hint for B2 learners")
        )
    )

    private fun parseScaffoldQuestion(json: JSONObject): ScaffoldedQuestion {
        val kwArr = json.optJSONArray("keyWords")
        val kws = buildList {
            if (kwArr != null) {
                for (i in 0 until kwArr.length()) add(kwArr.getString(i))
            }
        }
        return ScaffoldedQuestion(
            question = json.optString("question"),
            sampleAnswer = json.optString("sampleAnswer"),
            sampleMalayalam = json.optString("sampleMalayalam"),
            sentenceStarter = json.optString("sentenceStarter"),
            keyWords = kws,
            topicHint = json.optString("topicHint")
        )
    }

    private fun ScaffoldedQuestion.toJson(): JSONObject = JSONObject().apply {
        put("question", question)
        put("sampleAnswer", sampleAnswer)
        put("sampleMalayalam", sampleMalayalam)
        put("sentenceStarter", sentenceStarter)
        put("keyWords", JSONArray(keyWords))
        put("topicHint", topicHint)
    }

    private fun List<IeltsVocabWord>.toJsonArray(): JSONArray = JSONArray().apply {
        forEach { w ->
            put(
                JSONObject().apply {
                    put("word", w.word)
                    put("category", w.category)
                    put("meaning", w.meaning)
                    put("malayalamHint", w.malayalamHint)
                    put("example", w.example)
                }
            )
        }
    }

    private suspend fun researchWithGoogleSearch(researchQuery: String): Pair<String, List<String>> {
        return try {
            val response = runWithFallback(groundedSearchModel, groundedSearchFallbackModel) { model ->
                model.generateContent(researchQuery)
            }
            val queries: List<String> = response.candidates.firstOrNull()?.groundingMetadata?.webSearchQueries.orEmpty()
            val summary = response.text.orEmpty().take(1200)
            Pair(summary, queries)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Google Search grounding research skipped")
            Pair("", emptyList())
        }
    }

    suspend fun generateDailyTopicHighlight(
        level: String,
        recentTopics30Days: List<String>
    ): Result<DailyTopicHighlight> {
        val schema = Schema.obj(
            properties = mapOf(
                "topic" to Schema.string("Specific high-probability IELTS topic chosen for today"),
                "likelyTopicsTag" to Schema.string("Concise 'Likely topics: ...' label referencing researched trends"),
                "summary" to Schema.string("2-sentence speaking overview explaining why this topic trends in IELTS"),
                "keyVocabulary" to Schema.array(vocabSchema(), "6 IELTS vocabulary items (AWL, collocations, idioms, linking phrases)")
            )
        )
        return try {
            val avoidText = if (recentTopics30Days.isEmpty()) "None" else recentTopics30Days.joinToString("; ")
            val (researchSummary, queries) = researchWithGoogleSearch(
                "Use Google Search to analyze recent IELTS Speaking, Reading, and Listening past papers, seasonal topic rotation, " +
                    "and latest 2025/2026 reported test trends. Identify high-probability upcoming IELTS themes."
            )
            val prompt = content {
                text(
                    "Past-paper & trend research:\n$researchSummary\n\n" +
                        "Select ONE fresh, high-probability IELTS Topic of the Day that has NOT appeared in the last 30 days ($avoidText). " +
                        "${vocabTierGuidance(level)} Provide 6 rich IELTS vocabulary items (mix of AWL, collocations, idioms, linking phrases) with Malayalam hints."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            Result.success(
                DailyTopicHighlight(
                    topic = json.optString("topic", "Sustainable Urban Mobility"),
                    likelyTopicsTag = json.optString("likelyTopicsTag", "Likely topics: Urban sustainability & daily transport"),
                    predictionNote = PREDICTED_PRACTICE_NOTE,
                    summary = json.optString("summary"),
                    keyVocabulary = parseVocabList(json.optJSONArray("keyVocabulary")),
                    searchQueries = queries
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Daily topic generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun generateDailyMockTest(
        level: String,
        recentTopics30Days: List<String>
    ): Result<IeltsMockTestSet> {
        val schema = Schema.obj(
            properties = mapOf(
                "topic" to Schema.string("Primary predicted topic chosen for this mock test"),
                "likelyTopicsTag" to Schema.string("Short 'Likely topics: ...' summary of researched IELTS trends"),
                "listeningPrompt" to Schema.string("18-26 word IELTS listening sentence/excerpt containing target IELTS vocabulary"),
                "readingTitle" to Schema.string("Title of original read-aloud passage"),
                "readingPassage" to Schema.string("55-75 word ORIGINAL IELTS read-aloud passage embedding target IELTS vocabulary"),
                "part1" to Schema.string("Original Part 1 speaking question using researched wording"),
                "part2CueCard" to Schema.string("Original Part 2 Cue Card with 3 bullet points (say who/what/why)"),
                "part3" to Schema.string("Original Part 3 abstract discussion question"),
                "targetWords" to Schema.array(vocabSchema(), "6-8 key IELTS words (AWL, collocations, idioms, linking phrases) embedded across the test")
            )
        )
        return try {
            val avoidText = if (recentTopics30Days.isEmpty()) "None" else recentTopics30Days.joinToString("; ")
            val (researchSummary, queries) = researchWithGoogleSearch(
                "Use Google Search to research past IELTS Speaking, Listening, and Reading papers: " +
                    "how questions are structured per part, how topics rotate across seasons, and latest 2025/2026 reported IELTS topics. " +
                    "Identify high-probability upcoming topics."
            )
            val prompt = content {
                text(
                    "Past-paper & trend analysis:\n$researchSummary\n\n" +
                        "Build a fresh, ORIGINAL voice-only IELTS Mock Test calibrated for $level. " +
                        "MUST choose a predicted topic NOT in this 30-day history: $avoidText. Never copy copyrighted exam papers. " +
                        "${vocabTierGuidance(level)} Naturally weave 6-8 targetWords (AWL, collocations, idioms, linking phrases) into listeningPrompt, readingPassage, and questions."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            Result.success(
                IeltsMockTestSet(
                    topic = json.optString("topic", "Digital Health & Community Care"),
                    likelyTopicsTag = json.optString("likelyTopicsTag", "Likely topics: Public health, digital skills & community"),
                    predictionNote = PREDICTED_PRACTICE_NOTE,
                    listeningPrompt = json.optString("listeningPrompt"),
                    readingTitle = json.optString("readingTitle"),
                    readingPassage = json.optString("readingPassage"),
                    part1 = json.optString("part1"),
                    part2CueCard = json.optString("part2CueCard"),
                    part3 = json.optString("part3"),
                    targetWords = parseVocabList(json.optJSONArray("targetWords")),
                    searchQueries = queries
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Daily mock test generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun generateInterviewQuestions(
        scenarioTitle: String,
        level: String,
        recentTopics30Days: List<String>,
        questionCount: Int = 6
    ): Result<GroundedInterviewSet> {
        val schema = Schema.obj(
            properties = mapOf(
                "topicName" to Schema.string("Primary interview theme chosen"),
                "likelyTopicsTag" to Schema.string("Short 'Likely topics: ...' label of researched interview trends"),
                "targetWords" to Schema.array(vocabSchema(), "6-8 IELTS/professional words (AWL, collocations, idioms, linking phrases)"),
                "questions" to Schema.array(scaffoldQuestionSchema())
            )
        )
        return try {
            val (researchSummary, queries) = researchWithGoogleSearch(
                "Use Google Search to research the most commonly asked real interview questions, wording patterns, and current 2025/2026 trends " +
                    "for: '$scenarioTitle' (including jobs abroad, hospital/nursing, visa/embassy, university admission, IT interviews)."
            )
            val avoidText = if (recentTopics30Days.isEmpty()) "None" else recentTopics30Days.joinToString("; ")
            val count = questionCount.coerceIn(6, 10)
            val prompt = content {
                text(
                    "Researched interview trends:\n$researchSummary\n\n" +
                        "Create $count ORIGINAL spoken interview questions for '$scenarioTitle' for CEFR $level, avoiding topics used in last 30 days ($avoidText). " +
                        "Never copy copyrighted test materials. ${vocabTierGuidance(level)} " +
                        "Embed targetWords naturally in questions/sampleAnswers, and provide A1 sampleAnswer+sampleMalayalam, A2 sentenceStarter, A2/B1 keyWords, B2 topicHint."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val arr = json.getJSONArray("questions")
            val list = (0 until arr.length()).map { parseScaffoldQuestion(arr.getJSONObject(it)) }
            if (list.isEmpty()) Result.failure(IllegalStateException("No questions generated."))
            else Result.success(
                GroundedInterviewSet(
                    topicName = json.optString("topicName", scenarioTitle),
                    likelyTopicsTag = json.optString("likelyTopicsTag", "Likely topics: $scenarioTitle core questions"),
                    predictionNote = PREDICTED_PRACTICE_NOTE,
                    questions = list,
                    targetWords = parseVocabList(json.optJSONArray("targetWords")),
                    searchQueries = queries
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Interview question generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun generateIeltsListeningRepeat(
        level: String,
        recentTopics30Days: List<String>
    ): Result<IeltsListeningSet> {
        val secSchema = Schema.obj(
            properties = mapOf(
                "sectionNumber" to Schema.integer(),
                "label" to Schema.string("Official section style label"),
                "audioScript" to Schema.string("16-28 word spoken sentence/short passage embedding target IELTS vocabulary")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "topicName" to Schema.string(),
                "title" to Schema.string(),
                "likelyTopicsTag" to Schema.string("Short 'Likely topics: ...' label based on past-paper analysis"),
                "targetWords" to Schema.array(vocabSchema(), "6-8 IELTS vocabulary items used inside the 4 audio scripts"),
                "sections" to Schema.array(secSchema, "4 sections matching official IELTS Listening structure")
            )
        )
        return try {
            val avoidText = if (recentTopics30Days.isEmpty()) "None" else recentTopics30Days.joinToString("; ")
            val (researchSummary, queries) = researchWithGoogleSearch(
                "Use Google Search to analyze past IELTS Listening tests: how Sections 1-4 are worded, how topics rotate across test seasons, " +
                    "and recently reported IELTS Listening topics."
            )
            val prompt = content {
                text(
                    "Past-paper Listening analysis:\n$researchSummary\n\n" +
                        "Create an ORIGINAL 4-section IELTS Listen-and-Repeat set for CEFR $level on a fresh predicted topic NOT in ($avoidText). " +
                        "Never copy copyrighted tests. ${vocabTierGuidance(level)} " +
                        "List the exact embedded AWL words, collocations, idioms, and linking phrases in targetWords."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val arr = json.getJSONArray("sections")
            val sections = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                IeltsListeningSection(
                    sectionNumber = obj.optInt("sectionNumber", i + 1),
                    label = obj.optString("label", "Section ${i + 1}"),
                    audioScript = obj.optString("audioScript")
                )
            }
            Result.success(
                IeltsListeningSet(
                    topicName = json.optString("topicName", json.optString("title", "IELTS Listening")),
                    title = json.optString("title", "IELTS Listening"),
                    likelyTopicsTag = json.optString("likelyTopicsTag", "Likely topics: Campus, workplace & lecture trends"),
                    predictionNote = PREDICTED_PRACTICE_NOTE,
                    sections = sections,
                    targetWords = parseVocabList(json.optJSONArray("targetWords")),
                    searchQueries = queries
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Listening generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun generateIeltsReadingAloud(
        level: String,
        recentTopics30Days: List<String>
    ): Result<IeltsReadingSet> {
        val pSchema = Schema.obj(
            properties = mapOf(
                "passageNumber" to Schema.integer(),
                "title" to Schema.string(),
                "text" to Schema.string("Original 55-80 word read-aloud passage embedding target IELTS vocabulary")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "topicName" to Schema.string(),
                "title" to Schema.string(),
                "likelyTopicsTag" to Schema.string("Short 'Likely topics: ...' label based on past-paper analysis"),
                "targetWords" to Schema.array(vocabSchema(), "6-8 key IELTS words (AWL, collocations, idioms, linking phrases) appearing in the passages"),
                "passages" to Schema.array(pSchema, "3 passages matching official IELTS Reading progression")
            )
        )
        return try {
            val avoidText = if (recentTopics30Days.isEmpty()) "None" else recentTopics30Days.joinToString("; ")
            val (researchSummary, queries) = researchWithGoogleSearch(
                "Use Google Search to analyze past IELTS Reading papers: passage topics, academic structure, seasonal rotation, " +
                    "and latest 2025/2026 reported IELTS Reading themes."
            )
            val prompt = content {
                text(
                    "Past-paper Reading analysis:\n$researchSummary\n\n" +
                        "Create an ORIGINAL 3-passage IELTS Read-Aloud set for CEFR $level on high-probability predicted topics NOT in ($avoidText). " +
                        "Never copy copyrighted papers. ${vocabTierGuidance(level)} " +
                        "Ensure every word in targetWords appears verbatim inside the passages so learners can tap them."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val arr = json.getJSONArray("passages")
            val passages = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                IeltsReadingPassage(
                    passageNumber = obj.optInt("passageNumber", i + 1),
                    title = obj.optString("title", "Passage ${i + 1}"),
                    text = obj.optString("text")
                )
            }
            Result.success(
                IeltsReadingSet(
                    topicName = json.optString("topicName", json.optString("title", "IELTS Reading")),
                    title = json.optString("title", "IELTS Reading"),
                    likelyTopicsTag = json.optString("likelyTopicsTag", "Likely topics: Environment, innovation & society"),
                    predictionNote = PREDICTED_PRACTICE_NOTE,
                    passages = passages,
                    targetWords = parseVocabList(json.optJSONArray("targetWords")),
                    searchQueries = queries
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Reading generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun generateIeltsSpeakingSet(
        level: String,
        recentTopics30Days: List<String>
    ): Result<IeltsSpeakingSet> {
        val schema = Schema.obj(
            properties = mapOf(
                "topicName" to Schema.string(),
                "likelyTopicsTag" to Schema.string("Short 'Likely topics: ...' label based on current cue card & speaking rotation"),
                "targetWords" to Schema.array(vocabSchema(), "6-8 target IELTS words for the user to try using while speaking"),
                "part1" to scaffoldQuestionSchema(),
                "part2CueCard" to scaffoldQuestionSchema(),
                "part3" to scaffoldQuestionSchema()
            )
        )
        return try {
            val avoidText = if (recentTopics30Days.isEmpty()) "None" else recentTopics30Days.joinToString("; ")
            val (researchSummary, queries) = researchWithGoogleSearch(
                "Use Google Search to analyze recent IELTS Speaking Part 1, Part 2 cue cards, and Part 3 questions, " +
                    "seasonal topic rotation, and latest 2025/2026 predicted IELTS Speaking topics."
            )
            val prompt = content {
                text(
                    "Past-paper Speaking trend analysis:\n$researchSummary\n\n" +
                        "Create ORIGINAL IELTS Speaking questions (Part 1, Part 2 Cue Card, Part 3) for CEFR $level on a predicted topic NOT in ($avoidText). " +
                        "Never copy copyrighted tests. ${vocabTierGuidance(level)} " +
                        "Include A1-B2 scaffolding hints and 6-8 targetWords for the user to speak with."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            Result.success(
                IeltsSpeakingSet(
                    topicName = json.optString("topicName", "IELTS Speaking"),
                    likelyTopicsTag = json.optString("likelyTopicsTag", "Likely topics: Current IELTS cue card rotation"),
                    predictionNote = PREDICTED_PRACTICE_NOTE,
                    part1 = parseScaffoldQuestion(json.getJSONObject("part1")),
                    part2CueCard = parseScaffoldQuestion(json.getJSONObject("part2CueCard")),
                    part3 = parseScaffoldQuestion(json.getJSONObject("part3")),
                    targetWords = parseVocabList(json.optJSONArray("targetWords")),
                    searchQueries = queries
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Speaking set generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun evaluateSpokenResponse(
        contextPrompt: String,
        targetLevel: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean,
        targetWords: List<String> = emptyList()
    ): Result<SpeechEvalResult> {
        val targetInstruction = if (targetWords.isEmpty()) "" else {
            " Target IELTS words for this session: ${targetWords.joinToString(", ")}. " +
                "Check which target words the user used accurately (usedTargetWords) and which they missed (missedTargetWords)."
        }
        return runAudioEval(
            instruction = "You are an encouraging English speaking coach. Context: $contextPrompt. Target level: $targetLevel. " +
                "Listen carefully to the user's audio recording. Transcribe what they said, score out of 100 for " +
                "relevance, grammar, fluency, vocabulary, confidence, pronunciation, and paceOrRhythm, " +
                "score every spoken word in wordScores (0-100), list any missedWords, give gentle corrections, " +
                "a modelAnswer at level $targetLevel, and one short adaptive followUpQuestion.$targetInstruction",
            audioBytes = audioBytes,
            includeMalayalam = includeMalayalam
        )
    }

    suspend fun evaluateListeningRepeat(
        expectedSentence: String,
        targetLevel: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean
    ): Result<SpeechEvalResult> {
        return runAudioEval(
            instruction = "Listening (Listen-and-Repeat) evaluator. Expected exact sentence: \"$expectedSentence\". " +
                "Target level: $targetLevel. Listen to the attached audio of the user repeating it. " +
                "Score accuracy, pronunciation, and rhythm per word in wordScores (every word of the expected sentence: >=75 if clear/accurate, <75 if missed or mispronounced), " +
                "list missedWords, and set score to overall accuracy+pronunciation+rhythm out of 100.",
            audioBytes = audioBytes,
            includeMalayalam = includeMalayalam
        )
    }

    suspend fun evaluateReadingAloud(
        passageText: String,
        targetLevel: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean
    ): Result<SpeechEvalResult> {
        return runAudioEval(
            instruction = "Reading (Read-Aloud) evaluator. Passage text: \"$passageText\". Target level: $targetLevel. " +
                "Listen to the user reading this passage aloud. Score pronunciation, fluency, and paceOrRhythm out of 100. " +
                "Evaluate EVERY word from the passage in wordScores (>=75 if read accurately, <75 if missed or mispronounced) and list missedWords.",
            audioBytes = audioBytes,
            includeMalayalam = includeMalayalam
        )
    }

    private suspend fun runAudioEval(
        instruction: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean
    ): Result<SpeechEvalResult> {
        val validatedAudio = try {
            validateAudioBytes(audioBytes)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        require(instruction.isNotBlank()) { "Evaluation prompt cannot be blank." }
        val wordScoreSchema = Schema.obj(
            properties = mapOf(
                "word" to Schema.string(),
                "score" to Schema.integer()
            )
        )
        val evalSchema = Schema.obj(
            properties = mapOf(
                "transcript" to Schema.string(),
                "score" to Schema.integer(),
                "relevance" to Schema.integer(),
                "grammar" to Schema.integer(),
                "fluency" to Schema.integer(),
                "vocabulary" to Schema.integer(),
                "confidence" to Schema.integer(),
                "pronunciation" to Schema.integer(),
                "paceOrRhythm" to Schema.integer(),
                "wordScores" to Schema.array(wordScoreSchema),
                "missedWords" to Schema.array(Schema.string()),
                "usedTargetWords" to Schema.array(Schema.string()),
                "missedTargetWords" to Schema.array(Schema.string()),
                "corrections" to Schema.string(),
                "modelAnswer" to Schema.string(),
                "followUpQuestion" to Schema.string(),
                "malayalamHint" to Schema.string(),
                "newVocab" to Schema.array(Schema.string())
            )
        )
        return try {
            val mlNote = if (includeMalayalam) "Include a helpful, friendly Malayalam explanation in malayalamHint." else "Keep malayalamHint brief."
            val prompt = content {
                inlineData(validatedAudio, "audio/mp4")
                text("$instruction $mlNote")
            }
            val json = JSONObject(streamJson(evalSchema, prompt))
            val wsArr = json.optJSONArray("wordScores")
            val wordScores = buildList {
                if (wsArr != null) {
                    for (i in 0 until wsArr.length()) {
                        val obj = wsArr.getJSONObject(i)
                        add(obj.optString("word") to obj.optInt("score", 80))
                    }
                }
            }
            Result.success(
                SpeechEvalResult(
                    transcript = json.optString("transcript"),
                    score = json.optInt("score", 75).coerceIn(0, 100),
                    relevance = json.optInt("relevance", 75).coerceIn(0, 100),
                    grammar = json.optInt("grammar", 75).coerceIn(0, 100),
                    fluency = json.optInt("fluency", 75).coerceIn(0, 100),
                    vocabulary = json.optInt("vocabulary", 75).coerceIn(0, 100),
                    confidence = json.optInt("confidence", 75).coerceIn(0, 100),
                    pronunciation = json.optInt("pronunciation", 75).coerceIn(0, 100),
                    paceOrRhythm = json.optInt("paceOrRhythm", 75).coerceIn(0, 100),
                    wordScores = wordScores,
                    missedWords = parseStringList(json.optJSONArray("missedWords")),
                    usedTargetWords = parseStringList(json.optJSONArray("usedTargetWords")),
                    missedTargetWords = parseStringList(json.optJSONArray("missedTargetWords")),
                    corrections = json.optString("corrections"),
                    modelAnswer = json.optString("modelAnswer"),
                    followUpQuestion = json.optString("followUpQuestion"),
                    malayalamHint = json.optString("malayalamHint"),
                    newVocab = parseStringList(json.optJSONArray("newVocab"))
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Audio evaluation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun evaluateIeltsSpeakingAudio(
        partPrompt: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean,
        targetWords: List<String> = emptyList()
    ): Result<IeltsBandEval> {
        val validatedAudio = try {
            validateAudioBytes(audioBytes)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val schema = Schema.obj(
            properties = mapOf(
                "transcript" to Schema.string(),
                "overallBand" to Schema.double("0.0 to 9.0"),
                "fluencyBand" to Schema.double("0.0 to 9.0"),
                "vocabularyBand" to Schema.double("0.0 to 9.0"),
                "grammarBand" to Schema.double("0.0 to 9.0"),
                "pronunciationBand" to Schema.double("0.0 to 9.0"),
                "usedTargetWords" to Schema.array(Schema.string()),
                "missedTargetWords" to Schema.array(Schema.string()),
                "feedback" to Schema.string(),
                "corrections" to Schema.string(),
                "malayalamHint" to Schema.string()
            )
        )
        return try {
            val targetNote = if (targetWords.isEmpty()) "" else {
                " Check if the candidate used these target IELTS words naturally in speech: ${targetWords.joinToString(", ")}. " +
                    "Put used ones in usedTargetWords and unused ones in missedTargetWords."
            }
            val mlNote = if (includeMalayalam) "Include a concise Malayalam summary in malayalamHint." else "Keep malayalamHint short."
            val prompt = content {
                inlineData(validatedAudio, "audio/mp4")
                text(
                    "IELTS Speaking Examiner. Prompt: \"$partPrompt\". " +
                        "Listen to the candidate's audio recording, transcribe it accurately, and assign estimated IELTS band scores (0.0-9.0) " +
                        "for overallBand, fluencyBand, vocabularyBand, grammarBand, and pronunciationBand with constructive feedback and corrections.$targetNote $mlNote"
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            Result.success(
                IeltsBandEval(
                    transcript = json.optString("transcript"),
                    overallBand = json.optDouble("overallBand", 6.0).coerceIn(0.0, 9.0),
                    fluencyBand = json.optDouble("fluencyBand", 6.0).coerceIn(0.0, 9.0),
                    vocabularyBand = json.optDouble("vocabularyBand", 6.0).coerceIn(0.0, 9.0),
                    grammarBand = json.optDouble("grammarBand", 6.0).coerceIn(0.0, 9.0),
                    pronunciationBand = json.optDouble("pronunciationBand", 6.0).coerceIn(0.0, 9.0),
                    usedTargetWords = parseStringList(json.optJSONArray("usedTargetWords")),
                    missedTargetWords = parseStringList(json.optJSONArray("missedTargetWords")),
                    feedback = json.optString("feedback"),
                    corrections = json.optString("corrections"),
                    malayalamHint = json.optString("malayalamHint")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "IELTS speaking eval failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun chatTurn(
        roleContext: String,
        level: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean
    ): Result<ChatTurnResult> {
        val validatedAudio = try {
            validateAudioBytes(audioBytes)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val schema = Schema.obj(
            properties = mapOf(
                "reply" to Schema.string("Natural conversational reply in English"),
                "gentleCorrection" to Schema.string("Gentle, encouraging grammar tip if needed, or 'Sounds natural!'"),
                "malayalamHint" to Schema.string("Brief Malayalam explanation of your reply")
            )
        )
        return try {
            val mlNote = if (includeMalayalam) "Include a clear Malayalam hint." else "Keep malayalamHint short."
            val prompt = content {
                inlineData(validatedAudio, "audio/mp4")
                text(
                    "Role: $roleContext. Learner level: $level. Listen to the learner's voice audio. " +
                        "Reply naturally in 1-3 short sentences, ask a follow-up question, and offer a gentle grammar correction. $mlNote"
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            Result.success(
                ChatTurnResult(
                    reply = json.optString("reply"),
                    gentleCorrection = json.optString("gentleCorrection"),
                    malayalamHint = json.optString("malayalamHint")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Chat turn failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun generateAiLesson(
        category: String,
        level: String,
        includeMalayalam: Boolean
    ): Result<GeneratedLesson> {
        val quizSchema = Schema.obj(
            properties = mapOf(
                "question" to Schema.string(),
                "options" to Schema.array(Schema.string()),
                "correctIndex" to Schema.integer(),
                "explanation" to Schema.string()
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(),
                "explanation" to Schema.string("Clear, friendly spoken explanation for $category"),
                "malayalamExplanation" to Schema.string("Helpful explanation in Malayalam script"),
                "examples" to Schema.array(Schema.string("Spoken example sentence")),
                "quiz" to Schema.array(quizSchema, "3 short multiple choice questions")
            )
        )
        return try {
            val mlNote = if (includeMalayalam) "Provide a warm, clear Malayalam explanation." else "Keep malayalamExplanation concise."
            val prompt = content {
                text(
                    "Create a practical CEFR $level English lesson focused on $category (speaking-first, conversational). " +
                        "Include a concise explanation, 3 natural spoken examples, and a 3-question quiz with 3 options each. $mlNote"
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val exArr = json.getJSONArray("examples")
            val examples = (0 until exArr.length()).map { exArr.getString(it) }
            val qArr = json.getJSONArray("quiz")
            val quiz = (0 until qArr.length()).map { idx ->
                val q = qArr.getJSONObject(idx)
                val opts = q.getJSONArray("options")
                LessonQuizItem(
                    question = q.getString("question"),
                    options = (0 until opts.length()).map { opts.getString(it) },
                    correctIndex = q.optInt("correctIndex", 0),
                    explanation = q.optString("explanation")
                )
            }
            Result.success(
                GeneratedLesson(
                    title = json.getString("title"),
                    explanation = json.getString("explanation"),
                    malayalamExplanation = json.optString("malayalamExplanation"),
                    examples = examples,
                    quiz = quiz
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "AI lesson generation failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    // Serialization helpers for Room daily caching
    fun serializeDailyTopic(item: DailyTopicHighlight): String = JSONObject().apply {
        put("topic", item.topic)
        put("likelyTopicsTag", item.likelyTopicsTag)
        put("predictionNote", item.predictionNote)
        put("summary", item.summary)
        put("keyVocabulary", item.keyVocabulary.toJsonArray())
        put("searchQueries", JSONArray(item.searchQueries))
    }.toString()

    fun deserializeDailyTopic(raw: String): DailyTopicHighlight {
        val j = JSONObject(raw)
        return DailyTopicHighlight(
            topic = j.optString("topic"),
            likelyTopicsTag = j.optString("likelyTopicsTag"),
            predictionNote = j.optString("predictionNote", PREDICTED_PRACTICE_NOTE),
            summary = j.optString("summary"),
            keyVocabulary = parseVocabList(j.optJSONArray("keyVocabulary")),
            searchQueries = parseStringList(j.optJSONArray("searchQueries"))
        )
    }

    fun serializeMockTest(item: IeltsMockTestSet): String = JSONObject().apply {
        put("topic", item.topic)
        put("likelyTopicsTag", item.likelyTopicsTag)
        put("predictionNote", item.predictionNote)
        put("listeningPrompt", item.listeningPrompt)
        put("readingTitle", item.readingTitle)
        put("readingPassage", item.readingPassage)
        put("part1", item.part1)
        put("part2CueCard", item.part2CueCard)
        put("part3", item.part3)
        put("targetWords", item.targetWords.toJsonArray())
        put("searchQueries", JSONArray(item.searchQueries))
    }.toString()

    fun deserializeMockTest(raw: String): IeltsMockTestSet {
        val j = JSONObject(raw)
        return IeltsMockTestSet(
            topic = j.optString("topic"),
            likelyTopicsTag = j.optString("likelyTopicsTag"),
            predictionNote = j.optString("predictionNote", PREDICTED_PRACTICE_NOTE),
            listeningPrompt = j.optString("listeningPrompt"),
            readingTitle = j.optString("readingTitle"),
            readingPassage = j.optString("readingPassage"),
            part1 = j.optString("part1"),
            part2CueCard = j.optString("part2CueCard"),
            part3 = j.optString("part3"),
            targetWords = parseVocabList(j.optJSONArray("targetWords")),
            searchQueries = parseStringList(j.optJSONArray("searchQueries"))
        )
    }

    fun serializeReadingSet(item: IeltsReadingSet): String = JSONObject().apply {
        put("topicName", item.topicName)
        put("title", item.title)
        put("likelyTopicsTag", item.likelyTopicsTag)
        put("predictionNote", item.predictionNote)
        put("passages", JSONArray().apply {
            item.passages.forEach { p ->
                put(JSONObject().apply {
                    put("passageNumber", p.passageNumber)
                    put("title", p.title)
                    put("text", p.text)
                })
            }
        })
        put("targetWords", item.targetWords.toJsonArray())
        put("searchQueries", JSONArray(item.searchQueries))
    }.toString()

    fun deserializeReadingSet(raw: String): IeltsReadingSet {
        val j = JSONObject(raw)
        val pArr = j.optJSONArray("passages")
        val passages = buildList {
            if (pArr != null) {
                for (i in 0 until pArr.length()) {
                    val o = pArr.getJSONObject(i)
                    add(IeltsReadingPassage(o.optInt("passageNumber", i + 1), o.optString("title"), o.optString("text")))
                }
            }
        }
        return IeltsReadingSet(
            topicName = j.optString("topicName"),
            title = j.optString("title"),
            likelyTopicsTag = j.optString("likelyTopicsTag"),
            predictionNote = j.optString("predictionNote", PREDICTED_PRACTICE_NOTE),
            passages = passages,
            targetWords = parseVocabList(j.optJSONArray("targetWords")),
            searchQueries = parseStringList(j.optJSONArray("searchQueries"))
        )
    }

    fun serializeListeningSet(item: IeltsListeningSet): String = JSONObject().apply {
        put("topicName", item.topicName)
        put("title", item.title)
        put("likelyTopicsTag", item.likelyTopicsTag)
        put("predictionNote", item.predictionNote)
        put("sections", JSONArray().apply {
            item.sections.forEach { s ->
                put(JSONObject().apply {
                    put("sectionNumber", s.sectionNumber)
                    put("label", s.label)
                    put("audioScript", s.audioScript)
                })
            }
        })
        put("targetWords", item.targetWords.toJsonArray())
        put("searchQueries", JSONArray(item.searchQueries))
    }.toString()

    fun deserializeListeningSet(raw: String): IeltsListeningSet {
        val j = JSONObject(raw)
        val sArr = j.optJSONArray("sections")
        val sections = buildList {
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val o = sArr.getJSONObject(i)
                    add(IeltsListeningSection(o.optInt("sectionNumber", i + 1), o.optString("label"), o.optString("audioScript")))
                }
            }
        }
        return IeltsListeningSet(
            topicName = j.optString("topicName"),
            title = j.optString("title"),
            likelyTopicsTag = j.optString("likelyTopicsTag"),
            predictionNote = j.optString("predictionNote", PREDICTED_PRACTICE_NOTE),
            sections = sections,
            targetWords = parseVocabList(j.optJSONArray("targetWords")),
            searchQueries = parseStringList(j.optJSONArray("searchQueries"))
        )
    }

    fun serializeSpeakingSet(item: IeltsSpeakingSet): String = JSONObject().apply {
        put("topicName", item.topicName)
        put("likelyTopicsTag", item.likelyTopicsTag)
        put("predictionNote", item.predictionNote)
        put("part1", item.part1.toJson())
        put("part2CueCard", item.part2CueCard.toJson())
        put("part3", item.part3.toJson())
        put("targetWords", item.targetWords.toJsonArray())
        put("searchQueries", JSONArray(item.searchQueries))
    }.toString()

    fun deserializeSpeakingSet(raw: String): IeltsSpeakingSet {
        val j = JSONObject(raw)
        return IeltsSpeakingSet(
            topicName = j.optString("topicName"),
            likelyTopicsTag = j.optString("likelyTopicsTag"),
            predictionNote = j.optString("predictionNote", PREDICTED_PRACTICE_NOTE),
            part1 = parseScaffoldQuestion(j.getJSONObject("part1")),
            part2CueCard = parseScaffoldQuestion(j.getJSONObject("part2CueCard")),
            part3 = parseScaffoldQuestion(j.getJSONObject("part3")),
            targetWords = parseVocabList(j.optJSONArray("targetWords")),
            searchQueries = parseStringList(j.optJSONArray("searchQueries"))
        )
    }

    private fun parseStringList(arr: JSONArray?): List<String> = buildList {
        if (arr != null) {
            for (i in 0 until arr.length()) add(arr.getString(i))
        }
    }

    fun offlineFallbackDailyTopic(level: String): DailyTopicHighlight = DailyTopicHighlight(
        topic = "Sustainable Everyday Commuting ($level)",
        likelyTopicsTag = "Likely topics: Offline starter · Urban transport & lifestyle",
        predictionNote = "Offline fallback set — connect to internet to refresh live predictions.",
        summary = "Cities are investing in cleaner public transport and walkable neighborhoods. Practice expressing clear opinions on daily travel.",
        keyVocabulary = listOf(
            IeltsVocabWord("sustainable", "AWL", "Able to continue without harming the environment", "പരിസ്ഥിതി സൗഹൃദമായ / നിലനിൽക്കുന്ന", "Cycling is a sustainable way to travel."),
            IeltsVocabWord("commute", "Topic", "Regular journey between home and work", "ദൈനംദിന യാത്ര", "My morning commute takes twenty minutes."),
            IeltsVocabWord("traffic congestion", "Collocation", "Heavy crowding of vehicles on roads", "ഗതാഗതക്കുരുക്ക്", "Better buses reduce traffic congestion."),
            IeltsVocabWord("in the long run", "Idiom", "Over a long period of time in the future", "ദീർഘകാലാടിസ്ഥാനത്തിൽ", "Electric trains save money in the long run."),
            IeltsVocabWord("as a result", "Linking", "Because of what happened before", "അതിന്റെ ഫലമായി", "More people take the metro; as a result, air quality improves.")
        ),
        searchQueries = emptyList()
    )

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeechWav(text: String, languageCode: String = "ml-IN"): ByteArray? {
        if (text.isBlank()) return null
        val ttsConfig = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(
                voice = Voice("Kore"),
                languageCode = languageCode
            )
        }
        val primaryTts = Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash-tts",
            generationConfig = ttsConfig
        )
        val fallbackTts = Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash-lite-tts",
            generationConfig = ttsConfig
        )
        return try {
            runWithFallback(primaryTts, fallbackTts) { model ->
                val response = model.generateContent(content { text(text) })
                response.candidates.firstOrNull()
                    ?.content?.parts
                    ?.filterIsInstance<InlineDataPart>()
                    ?.firstOrNull()
                    ?.inlineData
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Gemini TTS synthesis failed", e)
            null
        }
    }

    suspend fun generateC1SayItDrills(): Result<List<SayItDrillItem>> {
        val itemSchema = Schema.obj(
            properties = mapOf(
                "grammarPattern" to Schema.string("Advanced IELTS-style or C1 structure name"),
                "malayalamSentence" to Schema.string("Natural Malayalam sentence to translate into English"),
                "englishSentence" to Schema.string("Sophisticated C1 natural English sentence (10-18 words)"),
                "blankSentence" to Schema.string("Same English sentence with one key academic/idiomatic word replaced by ___"),
                "blankOptions" to Schema.array(Schema.string(), "4 plausible word choices"),
                "correctOptionIndex" to Schema.integer("0-based index of correct option"),
                "topicHint" to Schema.string("2-4 word topic label")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "drills" to Schema.array(itemSchema, "4 advanced C1 Malayalam-to-English speaking drills")
            )
        )
        return try {
            val prompt = content {
                text(
                    "Generate 4 CEFR C1 Malayalam-to-English speaking drills for advanced learners and IELTS Band 7.5-8.5 candidates. " +
                        "Include longer, nuanced sentences with IELTS-style structures (e.g., 'In my opinion', 'It depends on', 'Were it not for', 'Not only does', 'From an economic standpoint'). " +
                        "Write natural Malayalam script sentences and idiomatic C1 English targets."
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val arr = json.optJSONArray("drills")
            val items = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val opts = parseStringList(o.optJSONArray("blankOptions"))
                        if (opts.size >= 3) {
                            add(
                                SayItDrillItem(
                                    id = "c1_ai_${System.currentTimeMillis()}_$i",
                                    level = "C1",
                                    grammarPattern = o.optString("grammarPattern", "C1 IELTS Structure"),
                                    malayalamSentence = o.optString("malayalamSentence"),
                                    englishSentence = o.optString("englishSentence"),
                                    blankSentence = o.optString("blankSentence"),
                                    blankOptions = opts,
                                    correctOptionIndex = o.optInt("correctOptionIndex", 0).coerceIn(0, opts.lastIndex),
                                    topicHint = o.optString("topicHint", "C1 Academic")
                                )
                            )
                        }
                    }
                }
            }
            if (items.isEmpty()) Result.success(offlineFallbackC1SayItDrills()) else Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "C1 Say It drill generation failed, using fallback", e)
            Result.success(offlineFallbackC1SayItDrills())
        }
    }

    fun offlineFallbackC1SayItDrills(): List<SayItDrillItem> = listOf(
        SayItDrillItem(
            id = "c1_fb_1",
            level = "C1",
            grammarPattern = "IELTS: It depends on",
            malayalamSentence = "ദീർഘകാല വിജയം സാഹചര്യങ്ങളെയല്ല, നമ്മുടെ ദിനചര്യകളെയാണ് ആശ്രയിച്ചിരിക്കുന്നത്.",
            englishSentence = "Long-term success depends largely on our daily habits rather than circumstances.",
            blankSentence = "Long-term success ___ largely on our daily habits rather than circumstances.",
            blankOptions = listOf("depends", "depending", "consists", "relies of"),
            correctOptionIndex = 0,
            topicHint = "Nuanced IELTS opinion"
        ),
        SayItDrillItem(
            id = "c1_fb_2",
            level = "C1",
            grammarPattern = "IELTS: In my opinion",
            malayalamSentence = "എന്റെ അഭിപ്രായത്തിൽ, പൊതുഗതാഗതത്തിൽ നിക്ഷേപിക്കുന്നത് നഗരങ്ങളിലെ തിരക്ക് ഗണ്യമായി കുറയ്ക്കും.",
            englishSentence = "In my opinion, investing in public transport substantially alleviates urban congestion.",
            blankSentence = "In my opinion, investing in public transport substantially ___ urban congestion.",
            blankOptions = listOf("alleviates", "enlarges", "compels", "prevents from"),
            correctOptionIndex = 0,
            topicHint = "Urban policy"
        ),
        SayItDrillItem(
            id = "c1_fb_3",
            level = "C1",
            grammarPattern = "Inversion & Emphasis",
            malayalamSentence = "സാങ്കേതികവിദ്യ ജോലി എളുപ്പമാക്കുക മാത്രമല്ല, ആഗോള സഹകരണത്തിന് വഴിയൊരുക്കുകയും ചെയ്യുന്നു.",
            englishSentence = "Not only does technology streamline work, but it also fosters global collaboration.",
            blankSentence = "Not only ___ technology streamline work, but it also fosters global collaboration.",
            blankOptions = listOf("does", "is", "has", "was"),
            correctOptionIndex = 0,
            topicHint = "C1 inversion"
        )
    )

    suspend fun evaluateMalayalamToEnglish(
        malayalamSentence: String,
        expectedEnglish: String,
        grammarPattern: String,
        targetLevel: String,
        audioBytes: ByteArray?,
        includeMalayalam: Boolean
    ): Result<SpeechEvalResult> {
        val validatedAudio = try {
            validateAudioBytes(audioBytes)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val schema = Schema.obj(
            properties = mapOf(
                "transcript" to Schema.string("Verbatim English words spoken by the learner"),
                "score" to Schema.integer("Overall 0-100 score combining meaning accuracy, grammar, and pronunciation"),
                "meaningAccuracy" to Schema.integer("0-100 score for how accurately the English conveys the Malayalam sentence"),
                "grammar" to Schema.integer("0-100 grammar accuracy score"),
                "pronunciation" to Schema.integer("0-100 pronunciation clarity score"),
                "fluency" to Schema.integer("0-100 fluency and natural rhythm score"),
                "missedWords" to Schema.array(Schema.string(), "Key target words missed or mispronounced"),
                "corrections" to Schema.string("Gentle, supportive correction explaining any grammar or meaning gap"),
                "modelAnswer" to Schema.string("Natural, polite spoken English sentence matching the Malayalam"),
                "malayalamHint" to Schema.string("Helpful explanation in Malayalam script")
            )
        )
        return try {
            val mlNote = if (includeMalayalam) {
                "Provide a warm, brief Malayalam explanation in malayalamHint."
            } else {
                "Keep malayalamHint empty."
            }
            val prompt = content {
                inlineData(validatedAudio, "audio/mp4")
                text(
                    "Malayalam-to-English speaking drill (CEFR $targetLevel, structure '$grammarPattern'). " +
                        "Malayalam prompt shown to learner: \"$malayalamSentence\". " +
                        "Reference English meaning: \"$expectedEnglish\". " +
                        "Listen to the learner's English audio. Accept natural equivalent phrasings if meaning and grammar are accurate. " +
                        "Score meaningAccuracy, grammar, pronunciation, fluency, and overall score (0-100). " +
                        "Give gentle corrections and a clear modelAnswer. $mlNote"
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val meaning = json.optInt("meaningAccuracy", 75).coerceIn(0, 100)
            val grammar = json.optInt("grammar", 75).coerceIn(0, 100)
            val pron = json.optInt("pronunciation", 75).coerceIn(0, 100)
            val fluency = json.optInt("fluency", 75).coerceIn(0, 100)
            val overall = json.optInt("score", (meaning + grammar + pron) / 3).coerceIn(0, 100)
            val missed = parseStringList(json.optJSONArray("missedWords"))
            Result.success(
                SpeechEvalResult(
                    transcript = json.optString("transcript"),
                    score = overall,
                    relevance = meaning,
                    grammar = grammar,
                    fluency = fluency,
                    vocabulary = meaning,
                    confidence = fluency,
                    pronunciation = pron,
                    paceOrRhythm = fluency,
                    wordScores = emptyList(),
                    missedWords = missed,
                    corrections = json.optString("corrections"),
                    modelAnswer = json.optString("modelAnswer").ifBlank { expectedEnglish },
                    followUpQuestion = "",
                    malayalamHint = if (includeMalayalam) json.optString("malayalamHint") else "",
                    newVocab = emptyList()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "ML->EN speaking eval failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    suspend fun startDailyCall(
        level: String,
        dailyTopic: String,
        recentTopics: List<String>,
        lastTomorrowFocus: String
    ): Result<DailyCallOpening> {
        val schema = Schema.obj(
            properties = mapOf(
                "topic" to Schema.string("Short friendly daily conversation topic title"),
                "greetingAndQuestion" to Schema.string("Warm teacher greeting that calls the learner, briefly references yesterday's focus if present, and asks one engaging personal question"),
                "malayalamHint" to Schema.string("Malayalam translation/hint ONLY for A1-B1, MUST be empty string for B2/C1")
            )
        )
        return try {
            val langPolicy = when (level) {
                "A1", "A2" -> "Learner is $level beginner: include a helpful, warm Malayalam hint of your question in malayalamHint."
                "B1" -> "Learner is B1: keep English clear and include a short Malayalam cue in malayalamHint."
                else -> "Learner is $level (B2/C1): ENGLISH ONLY. You MUST return an empty string \"\" for malayalamHint."
            }
            val memoryNote = if (lastTomorrowFocus.isNotBlank()) {
                "Yesterday's note to practice today: \"$lastTomorrowFocus\". Naturally weave it into your greeting!"
            } else {
                "This is today's fresh check-in call."
            }
            val recentList = recentTopics.take(5).joinToString(", ").ifBlank { "none yet" }
            val prompt = content {
                text(
                    "You are Pip, a warm human-like English speaking teacher calling your student on their daily 2-minute phone call. " +
                        "Student CEFR level: $level. Today's theme: \"$dailyTopic\". Recent call topics to avoid repeating verbatim: [$recentList]. " +
                        "$memoryNote Speak first like a supportive coach calling a friend: greet them warmly and ask ONE personal question in 2-3 short spoken sentences. " +
                        langPolicy
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val allowMl = level in setOf("A1", "A2", "B1")
            Result.success(
                DailyCallOpening(
                    topic = json.optString("topic").ifBlank { dailyTopic.ifBlank { "Your Day & Goals" } },
                    greetingAndQuestion = json.optString("greetingAndQuestion")
                        .ifBlank { "Hi there! How is your day going so far, and what is one small thing you enjoyed today?" },
                    malayalamHint = if (allowMl) json.optString("malayalamHint") else ""
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Daily call start failed, using fallback", e)
            val allowMl = level in setOf("A1", "A2", "B1")
            Result.success(
                DailyCallOpening(
                    topic = dailyTopic.ifBlank { "Everyday Routine & Plans" },
                    greetingAndQuestion = if (lastTomorrowFocus.isNotBlank()) {
                        "Hello! Good to hear from you today. Yesterday we noted: $lastTomorrowFocus. Tell me, how has your day been so far?"
                    } else {
                        "Hello! Welcome to your daily English call. Tell me one thing you did today or plan to do this evening!"
                    },
                    malayalamHint = if (allowMl) "ഹലോ! ഇന്ന് നിങ്ങൾ ചെയ്തതോ ചെയ്യാൻ പോകുന്നതോ ആയ ഒരു കാര്യം ഇംഗ്ലീഷിൽ പറയൂ." else ""
                )
            )
        }
    }

    suspend fun evaluateDailyCallTurn(
        level: String,
        topic: String,
        turnNumber: Int,
        maxTurns: Int,
        conversationHistory: List<Pair<String, String>>,
        audioBytes: ByteArray?
    ): Result<DailyCallTurnResult> {
        val validatedAudio = try {
            validateAudioBytes(audioBytes)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val schema = Schema.obj(
            properties = mapOf(
                "learnerTranscript" to Schema.string("What the learner actually said"),
                "gentleCorrection" to Schema.string("Kind, encouraging correction or phrasing upgrade (1 short sentence)"),
                "teacherReplyAndNextQuestion" to Schema.string("Warm response reacting to what the learner said plus next natural question (or warm wrap-up if final turn)"),
                "malayalamHint" to Schema.string("Malayalam support ONLY for A1-B1; MUST be empty string for B2 and C1"),
                "newWords" to Schema.array(Schema.string(), "1-2 useful English words/phrases introduced or recommended in this turn"),
                "turnScore" to Schema.integer("0-100 score for naturalness, clarity, and grammar"),
                "mistakeNote" to Schema.string("Short label of a mistake made if any, or empty string if none"),
                "tomorrowFocus" to Schema.string("One concrete 5-8 word speaking tip to practice tomorrow")
            )
        )
        return try {
            val langPolicy = when (level) {
                "A1", "A2" -> "Learner is $level: include a clear Malayalam translation/hint in malayalamHint."
                "B1" -> "Learner is B1: optional brief Malayalam clue in malayalamHint."
                else -> "Learner is $level (B2/C1): ENGLISH ONLY. malayalamHint MUST be empty string \"\"."
            }
            val historySnippet = conversationHistory.takeLast(6).joinToString("\n") { "${it.first}: ${it.second}" }
            val closingInstruction = if (turnNumber >= maxTurns) {
                "This is the final turn ($turnNumber/$maxTurns). Warmly praise their effort and wrap up the phone call instead of asking a new question."
            } else {
                "Turn $turnNumber of $maxTurns. React genuinely to the learner's answer, give one gentle correction, and ask ONE short follow-up question."
            }
            val prompt = content {
                inlineData(validatedAudio, "audio/mp4")
                text(
                    "Daily voice phone call with CEFR $level student on topic \"$topic\".\n" +
                        "Recent turns:\n$historySnippet\n" +
                        "$closingInstruction\n$langPolicy"
                )
            }
            val json = JSONObject(streamJson(schema, prompt))
            val allowMl = level in setOf("A1", "A2", "B1")
            Result.success(
                DailyCallTurnResult(
                    learnerTranscript = json.optString("learnerTranscript"),
                    gentleCorrection = json.optString("gentleCorrection", "Good effort! Very clear."),
                    teacherReplyAndNextQuestion = json.optString("teacherReplyAndNextQuestion"),
                    malayalamHint = if (allowMl) json.optString("malayalamHint") else "",
                    newWords = parseStringList(json.optJSONArray("newWords")),
                    turnScore = json.optInt("turnScore", 78).coerceIn(0, 100),
                    mistakeNote = json.optString("mistakeNote"),
                    tomorrowFocus = json.optString("tomorrowFocus", "Use complete sentences with past-tense verbs.")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Daily call turn failed", e)
            Result.failure(toFriendlyError(e))
        }
    }

    fun offlineFallbackMockTest(level: String): IeltsMockTestSet = IeltsMockTestSet(
        topic = "Community Health & Daily Habits ($level)",
        likelyTopicsTag = "Likely topics: Offline practice · Health & public spaces",
        predictionNote = "Offline fallback set — $PREDICTED_PRACTICE_NOTE",
        listeningPrompt = "Regular morning walks in local parks significantly reduce stress and strengthen community wellbeing.",
        readingTitle = "Designing Walkable Neighborhoods",
        readingPassage = "Urban planners increasingly recognize that shaded footpaths and safe cycling lanes encourage residents to remain active. When families can walk to schools and grocery stores safely, neighborhood bonds grow stronger and local air becomes noticeably cleaner.",
        part1 = "Do you enjoy spending time outdoors in your neighborhood? Why or why not?",
        part2CueCard = "Describe a healthy daily habit you would like to build.\nYou should say:\n• what the habit is\n• when you plan to practice it\n• how it helps your energy and focus",
        part3 = "How can local governments make it easier for older adults and families to stay active?",
        targetWords = listOf(
            IeltsVocabWord("wellbeing", "Topic", "State of feeling healthy and happy", "ആരോഗ്യവും സന്തോഷവും", "Fresh air improves mental wellbeing."),
            IeltsVocabWord("increasingly", "AWL", "More and more over time", "കൂടുതൽ കൂടുതലായി", "Cities are increasingly adding green parks."),
            IeltsVocabWord("encourage", "AWL", "Give support or motivation to do something", "പ്രോത്സാഹനം നൽകുക", "Safe footpaths encourage daily walking."),
            IeltsVocabWord("noticeably", "AWL", "Clearly easy to see or feel", "വ്യക്തമായി", "Morning air feels noticeably fresher.")
        ),
        searchQueries = emptyList()
    )
}
