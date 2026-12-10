package com.lingua.ai.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DifficultyLevel(val code: String, val title: String) {
    A1("A1", "A1 • Начальный"),
    A2("A2", "A2 • Базовый"),
    B1("B1", "B1 • Средний"),
    B2("B2", "B2 • Выше среднего"),
    C1("C1", "C1 • Продвинутый"),
    C2("C2", "C2 • Владение")
}

@Entity(tableName = "personal_words")
data class PersonalWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val translation: String,
    val transcription: String = "",
    val sourceLang: String,
    val targetLang: String,
    val example: String = "",
    val level: DifficultyLevel = DifficultyLevel.A1,
    val errorCount: Int = 0,
    val correctCount: Int = 0,
    val repetition: Int = 0,
    val intervalDays: Int = 1,
    val easeFactor: Float = 2.5f,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val isMastered: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val langCode: String,
    val level: DifficultyLevel,
    val scorePercent: Int,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_quests", primaryKeys = ["dateKey", "questId"])
data class DailyQuestEntity(
    val dateKey: String,
    val questId: String,
    val title: String,
    val targetCount: Int,
    val currentCount: Int = 0,
    val isCompleted: Boolean = false
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val targetCount: Int,
    val currentCount: Int = 0,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long = 0L
)