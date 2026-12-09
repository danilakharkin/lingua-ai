package com.lingua.ai.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LinguaDao {

    // --- Translations (LIMIT 100 для экономии ОЗУ) ---

    @Query("SELECT * FROM translations ORDER BY createdAt DESC LIMIT 100")
    fun observeRecentTranslations(): Flow<List<TranslationEntity>>

    @Query("SELECT * FROM translations WHERE isFavorite = 1 ORDER BY createdAt DESC LIMIT 100")
    fun observeFavoriteTranslations(): Flow<List<TranslationEntity>>

    @Query(
        "SELECT * FROM translations " +
            "WHERE sourceText LIKE '%' || :query || '%' OR translatedText LIKE '%' || :query || '%' " +
            "ORDER BY createdAt DESC LIMIT 100"
    )
    fun searchTranslations(query: String): Flow<List<TranslationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslation(entity: TranslationEntity): Long

    @Query("UPDATE translations SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM translations WHERE id = :id")
    suspend fun deleteTranslation(id: Long)

    @Query("DELETE FROM translations WHERE isFavorite = 0")
    suspend fun clearNonFavoriteHistory()

    // --- Models Registry ---

    @Query("SELECT * FROM models ORDER BY modelType ASC, displayName ASC")
    fun observeAllModels(): Flow<List<ModelEntity>>

    @Query("SELECT * FROM models WHERE modelId = :modelId LIMIT 1")
    suspend fun getModelById(modelId: String): ModelEntity?

    @Query(
        "SELECT * FROM models WHERE modelType = 'NMT_ONNX' " +
            "AND sourceLang = :sourceLang AND targetLang = :targetLang AND isDownloaded = 1 LIMIT 1"
    )
    suspend fun getDownloadedNmtModel(sourceLang: String, targetLang: String): ModelEntity?

    @Query(
        "SELECT * FROM models WHERE modelType = 'STT_VOSK' " +
            "AND sourceLang = :lang AND isDownloaded = 1 LIMIT 1"
    )
    suspend fun getDownloadedVoskModel(lang: String): ModelEntity?

    @Query("SELECT * FROM models WHERE modelType = 'ASL_TFLITE' AND isDownloaded = 1 LIMIT 1")
    suspend fun getDownloadedAslModel(): ModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModel(model: ModelEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModels(models: List<ModelEntity>)

    @Query(
        "UPDATE models SET isDownloaded = :isDownloaded, downloadProgress = :progress, " +
            "localPath = :localPath, updatedAt = :updatedAt WHERE modelId = :modelId"
    )
    suspend fun updateModelDownloadState(
        modelId: String,
        isDownloaded: Boolean,
        progress: Int,
        localPath: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM models WHERE modelId = :modelId")
    suspend fun deleteModelRecord(modelId: String)
}