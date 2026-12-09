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
}

@Database(
    entities = [TranslationEntity::class, ModelEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(LinguaTypeConverters::class)
abstract class LinguaDatabase : RoomDatabase() {
    abstract fun linguaDao(): LinguaDao
}