package com.lingua.ai.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TranslationInputType {
    TEXT,
    VOICE,
    OCR,
    ASL
}

@Entity(tableName = "translations")
data class TranslationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val inputType: TranslationInputType,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)