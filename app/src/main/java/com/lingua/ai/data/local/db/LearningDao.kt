package com.lingua.ai.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningDao {

    // Личный словарь
    @Query("SELECT * FROM personal_words ORDER BY createdAt DESC")
    fun observePersonalWords(): Flow<List<PersonalWordEntity>>

    @Query("SELECT * FROM personal_words WHERE nextReviewAt <= :now ORDER BY errorCount DESC, nextReviewAt ASC LIMIT :limit")
    suspend fun getWordsDueForReview(now: Long = System.currentTimeMillis(), limit: Int = 15): List<PersonalWordEntity>

    @Query("SELECT * FROM personal_words ORDER BY errorCount DESC, correctCount ASC LIMIT :limit")
    suspend fun getWeakestWords(limit: Int = 15): List<PersonalWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPersonalWord(word: PersonalWordEntity): Long

    @Query("DELETE FROM personal_words WHERE id = :id")
    suspend fun deletePersonalWord(id: Long)

    @Query("SELECT COUNT(*) FROM personal_words")
    suspend fun getPersonalWordsCount(): Int

    // Прогресс уроков
    @Query("SELECT * FROM lesson_progress ORDER BY completedAt DESC")
    fun observeLessonProgress(): Flow<List<LessonProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(progress: LessonProgressEntity)

    @Query("SELECT COUNT(*) FROM lesson_progress")
    suspend fun getCompletedLessonsCount(): Int

    // Ежедневные задания
    @Query("SELECT * FROM daily_quests WHERE dateKey = :dateKey ORDER BY questId ASC")
    fun observeDailyQuests(dateKey: String): Flow<List<DailyQuestEntity>>

    @Query("SELECT * FROM daily_quests WHERE dateKey = :dateKey")
    suspend fun getDailyQuestsOnce(dateKey: String): List<DailyQuestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyQuests(quests: List<DailyQuestEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyQuest(quest: DailyQuestEntity)

    // Достижения
    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, id ASC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAchievementsOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(items: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(item: AchievementEntity)
}