package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey val id: Int = 1,
    val level: String = "A1",
    val unlockedLevels: String = "A1",
    val streak: Int = 1,
    val xp: Int = 120,
    val todayMinutes: Int = 0,
    val dailyTasksDone: String = "",
    val completedLessons: String = "",
    val badges: String = "First Step,Voice Starter",
    val speakingScore: Int = 65,
    val listeningScore: Int = 68,
    val readingScore: Int = 70,
    val vocabScore: Int = 72,
    val grammarScore: Int = 64,
    val unlockedHardInterviews: Boolean = false,
    val placementCompleted: Boolean = false
)

@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String, // "Interview", "IELTS Reading", "IELTS Listening", "IELTS Speaking", "IELTS Mock", "Checkpoint", "Placement", "Game", "Say It (ML-EN)", "Daily Call"
    val title: String,
    val scoreText: String,
    val numericScore: Int,
    val summary: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey val id: String,
    val word: String,
    val emoji: String,
    val level: String,
    val exampleSentence: String,
    val malayalamMeaning: String,
    val category: String = "Core", // "AWL", "Collocation", "Idiom", "Linking", "Topic", "Core", "Say It ML-EN"
    val meaning: String = "",
    val source: String = "curriculum", // "curriculum", "tapped", "missed", "ml_en_missed"
    val intervalDays: Int = 1,
    val nextReviewTimestamp: Long = 0L,
    val repetitions: Int = 0
)

@Entity(tableName = "daily_content_cache")
data class DailyContentCacheEntity(
    @PrimaryKey val cacheKey: String, // e.g. "2026-12-03_daily_mock_B1"
    val dateIso: String,
    val contentType: String, // "daily_topic", "daily_mock", "ielts_reading", "ielts_listening", "ielts_speaking"
    val topic: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "used_topics")
data class UsedTopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val topic: String,
    val category: String, // "ielts", "interview", "daily", "daily_call"
    val dateIso: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_call_memory")
data class DailyCallMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val dateIso: String,
    val topic: String,
    val score: Int,
    val newWords: String,
    val mistakesSummary: String,
    val tomorrowFocus: String,
    val timestamp: Long = System.currentTimeMillis()
)
