package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM user_progress WHERE id = 1")
    fun getProgress(): Flow<UserProgressEntity?>

    @Query("SELECT * FROM user_progress WHERE id = 1")
    suspend fun getProgressSync(): UserProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: UserProgressEntity)

    @Query("SELECT * FROM session_history ORDER BY timestamp DESC LIMIT 50")
    fun getSessionHistory(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT * FROM session_history ORDER BY timestamp DESC")
    suspend fun getAllHistorySync(): List<SessionHistoryEntity>

    @Query("SELECT * FROM session_history WHERE type = 'Interview' ORDER BY timestamp DESC LIMIT 10")
    suspend fun getRecentInterviews(): List<SessionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: SessionHistoryEntity)

    @Query("DELETE FROM session_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM flashcards ORDER BY nextReviewTimestamp ASC")
    fun getAllFlashcards(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards")
    suspend fun getAllFlashcardsSync(): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards WHERE id = :id LIMIT 1")
    suspend fun getFlashcardById(id: String): FlashcardEntity?

    @Query("SELECT COUNT(*) FROM flashcards")
    suspend fun getFlashcardCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcards(cards: List<FlashcardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards")
    suspend fun clearFlashcards()

    @Query("SELECT * FROM daily_content_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getDailyCache(cacheKey: String): DailyContentCacheEntity?

    @Query("SELECT * FROM daily_content_cache WHERE contentType = :contentType ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestDailyCache(contentType: String): DailyContentCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyCache(cache: DailyContentCacheEntity)

    @Query("DELETE FROM daily_content_cache")
    suspend fun clearDailyCache()

    @Query("SELECT topic FROM used_topics WHERE category = :category AND timestamp >= :sinceMs ORDER BY timestamp DESC")
    suspend fun getUsedTopicsSince(category: String, sinceMs: Long): List<String>

    @Query("SELECT topic FROM used_topics WHERE timestamp >= :sinceMs ORDER BY timestamp DESC")
    suspend fun getAllUsedTopicsSince(sinceMs: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsedTopic(entry: UsedTopicEntity)

    @Query("DELETE FROM used_topics")
    suspend fun clearUsedTopics()

    @Query("SELECT * FROM daily_call_memory ORDER BY timestamp DESC LIMIT 10")
    fun getRecentDailyCalls(): Flow<List<DailyCallMemoryEntity>>

    @Query("SELECT * FROM daily_call_memory ORDER BY timestamp DESC LIMIT 10")
    suspend fun getRecentDailyCallsSync(): List<DailyCallMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyCallMemory(entry: DailyCallMemoryEntity)

    @Query("DELETE FROM daily_call_memory")
    suspend fun clearDailyCallMemory()
}
