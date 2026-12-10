package com.lingua.ai.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class LinguaTypeConverters {
    @TypeConverter
    fun fromInputType(value: TranslationInputType): String = value.name

    @TypeConverter
    fun toInputType(value: String): TranslationInputType =
        runCatching { TranslationInputType.valueOf(value) }.getOrDefault(TranslationInputType.TEXT)

    @TypeConverter
    fun fromModelType(value: ModelType): String = value.name

    @TypeConverter
    fun toModelType(value: String): ModelType =
        runCatching { ModelType.valueOf(value) }.getOrDefault(ModelType.NMT_ONNX)

    @TypeConverter
    fun fromDifficultyLevel(value: DifficultyLevel): String = value.name

    @TypeConverter
    fun toDifficultyLevel(value: String): DifficultyLevel =
        runCatching { DifficultyLevel.valueOf(value) }.getOrDefault(DifficultyLevel.A1)
}

@Database(
    entities = [
        TranslationEntity::class,
        ModelEntity::class,
        PersonalWordEntity::class,
        LessonProgressEntity::class,
        DailyQuestEntity::class,
        AchievementEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(LinguaTypeConverters::class)
abstract class LinguaDatabase : RoomDatabase() {
    abstract fun linguaDao(): LinguaDao
    abstract fun learningDao(): LearningDao
}