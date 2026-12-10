package com.lingua.ai.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lingua.ai.data.local.db.LearningDao
import com.lingua.ai.data.local.db.LinguaDao
import com.lingua.ai.data.local.db.LinguaDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `personal_words` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `word` TEXT NOT NULL,
                    `translation` TEXT NOT NULL,
                    `transcription` TEXT NOT NULL,
                    `sourceLang` TEXT NOT NULL,
                    `targetLang` TEXT NOT NULL,
                    `example` TEXT NOT NULL,
                    `level` TEXT NOT NULL,
                    `errorCount` INTEGER NOT NULL,
                    `correctCount` INTEGER NOT NULL,
                    `repetition` INTEGER NOT NULL,
                    `intervalDays` INTEGER NOT NULL,
                    `easeFactor` REAL NOT NULL,
                    `nextReviewAt` INTEGER NOT NULL,
                    `isMastered` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `lesson_progress` (
                    `lessonId` TEXT NOT NULL,
                    `langCode` TEXT NOT NULL,
                    `level` TEXT NOT NULL,
                    `scorePercent` INTEGER NOT NULL,
                    `completedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`lessonId`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_quests` (
                    `dateKey` TEXT NOT NULL,
                    `questId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `targetCount` INTEGER NOT NULL,
                    `currentCount` INTEGER NOT NULL,
                    `isCompleted` INTEGER NOT NULL,
                    PRIMARY KEY(`dateKey`, `questId`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `achievements` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `targetCount` INTEGER NOT NULL,
                    `currentCount` INTEGER NOT NULL,
                    `isUnlocked` INTEGER NOT NULL,
                    `unlockedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }

    @Provides
    @Singleton
    fun provideLinguaDatabase(
        @ApplicationContext context: Context
    ): LinguaDatabase {
        return Room.databaseBuilder(
            context,
            LinguaDatabase::class.java,
            "lingua_ai.db"
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideLinguaDao(database: LinguaDatabase): LinguaDao {
        return database.linguaDao()
    }

    @Provides
    @Singleton
    fun provideLearningDao(database: LinguaDatabase): LearningDao {
        return database.learningDao()
    }
}