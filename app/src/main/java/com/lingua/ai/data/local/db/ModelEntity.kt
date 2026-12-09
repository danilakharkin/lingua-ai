package com.lingua.ai.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ModelType {
    NMT_ONNX,
    STT_VOSK,
    ASL_TFLITE
}

@Entity(tableName = "models")
data class ModelEntity(
    @PrimaryKey
    val modelId: String,
    val displayName: String,
    val modelType: ModelType,
    val sourceLang: String,
    val targetLang: String,
    val downloadUrl: String,
    val version: String,
    val sizeBytes: Long,
    val localPath: String = "",
    val isDownloaded: Boolean = false,
    val downloadProgress: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)