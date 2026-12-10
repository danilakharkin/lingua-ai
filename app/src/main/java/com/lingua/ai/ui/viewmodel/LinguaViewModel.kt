package com.lingua.ai.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.lingua.ai.data.local.datastore.AppSettings
import com.lingua.ai.data.local.datastore.SettingsDataStore
import com.lingua.ai.data.local.db.LinguaDao
import com.lingua.ai.data.local.db.ModelEntity
import com.lingua.ai.data.local.db.ModelType
import com.lingua.ai.data.local.db.TranslationEntity
import com.lingua.ai.data.local.db.TranslationInputType
import com.lingua.ai.domain.SupportedLanguage
import com.lingua.ai.ml.AppMode
import com.lingua.ai.ml.AslFrameResult
import com.lingua.ai.ml.AslGestureAnalyzer
import com.lingua.ai.ml.CameraOcrAnalyzer
import com.lingua.ai.ml.MemoryManager
import com.lingua.ai.ml.MemorySnapshot
import com.lingua.ai.ml.OfflineTtsEngine
import com.lingua.ai.ml.OnnxTranslationEngine
import com.lingua.ai.ml.SpeechRecognitionState
import com.lingua.ai.ml.TtsAvailabilityStatus
import com.lingua.ai.ml.VoskSpeechEngine
import com.lingua.ai.ml.WordBreakdownItem
import com.lingua.ai.worker.ModelDownloadWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class LanguageOption(val code: String, val label: String)

enum class VoiceSpeaker { ME, PARTNER }

data class VoiceDialogueTurn(
    val id: Long = System.currentTimeMillis(),
    val speaker: VoiceSpeaker = VoiceSpeaker.ME,
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String
)

data class SelectedWordDetail(
    val sourceWord: String,
    val translatedWord: String,
    val targetLang: String,
    val isLoading: Boolean = false
)

data class LinguaUiState(
    val inputText: String = "",
    val translatedText: String = "",
    val wordBreakdown: List<WordBreakdownItem> = emptyList(),
    val inferenceTimeMs: Long = 0L,
    val isTranslating: Boolean = false,
    val selectedWord: SelectedWordDetail? = null,
    val activeVoiceSpeaker: VoiceSpeaker = VoiceSpeaker.ME,
    val voiceTurns: List<VoiceDialogueTurn> = emptyList(),
    val ocrDetectedText: String = "",
    val ocrTranslatedText: String = "",
    val aslAccumulatedText: String = "",
    val aslSuggestions: List<String> = emptyList(),
    val aslTranslatedText: String = "",
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LinguaViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val linguaDao: LinguaDao,
    private val settingsDataStore: SettingsDataStore,
    private val workManager: WorkManager,
    private val memoryManager: MemoryManager,
    private val translationEngine: OnnxTranslationEngine,
    private val voskSpeechEngine: VoskSpeechEngine,
    private val ttsEngine: OfflineTtsEngine,
    val cameraOcrAnalyzer: CameraOcrAnalyzer,
    val aslGestureAnalyzer: AslGestureAnalyzer
) : ViewModel() {

    val supportedLanguages: List<LanguageOption> = SupportedLanguage.entries.map {
        LanguageOption(code = it.code, label = it.nativeName)
    }

    private val aslWordDictionary = listOf(
        "HELLO", "HI", "HELP", "PLEASE", "THANK", "THANKS", "SORRY", "YES", "NO",
        "WATER", "FOOD", "COFFEE", "TEA", "GOOD", "MORNING", "NIGHT", "HOME",
        "WORK", "FRIEND", "FAMILY", "HOSPITAL", "DOCTOR", "HOTEL", "TAXI",
        "TIME", "TODAY", "LOVE", "WANT", "NEED", "OPEN", "CLOSE", "STOP", "WAIT"
    )

    private val _uiState = MutableStateFlow(LinguaUiState())
    val uiState: StateFlow<LinguaUiState> = _uiState.asStateFlow()

    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val memoryState: StateFlow<MemorySnapshot> = memoryManager.memoryState
    val speechState: StateFlow<SpeechRecognitionState> = voskSpeechEngine.state
    val isSpeaking: StateFlow<Boolean> = ttsEngine.isSpeaking
    val ttsAvailability: StateFlow<TtsAvailabilityStatus> = ttsEngine.availabilityStatus
    val aslFrameState: StateFlow<AslFrameResult> = aslGestureAnalyzer.frameState

    val models: StateFlow<List<ModelEntity>> = linguaDao.observeAllModels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _modelsDiskUsageMb = MutableStateFlow(0L)
    val modelsDiskUsageMb: StateFlow<Long> = _modelsDiskUsageMb.asStateFlow()

    val recentHistory: StateFlow<List<TranslationEntity>> = _historyQuery
        .flatMapLatest { query ->
            if (query.isBlank()) {
                linguaDao.observeRecentTranslations()
            } else {
                linguaDao.searchTranslations(query.trim())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<TranslationEntity>> = linguaDao.observeFavoriteTranslations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        syncModelsCatalog()
        setupCameraAnalyzers()
        observeLanguageChanges()
        refreshDiskUsage()
    }

    private fun observeLanguageChanges() {
        viewModelScope.launch {
            settings.collectLatest { s ->
                cameraOcrAnalyzer.setSourceLanguage(s.sourceLang)
                ttsEngine.checkLanguageAvailability(s.targetLang)
            }
        }
    }

    private fun syncModelsCatalog() {
        viewModelScope.launch {
            listOf("nmt_en_de", "nmt_en_ru", "nmt_ru_en", "nmt_kk_ru", "nmt_ru_kk", "nmt_en_fr", "nmt_en_es", "nmt_en_zh", "nmt_en_ar")
                .forEach { linguaDao.deleteModelRecord(it) }

            val existingById = linguaDao.observeAllModels().first().associateBy { it.modelId }

            val nllbModel = ModelEntity(
                modelId = "nllb_200_600m_int8",
                displayName = "NLLB-200-distilled-600M (INT8) — все 7 языков",
                modelType = ModelType.NMT_ONNX,
                sourceLang = "multi",
                targetLang = "multi",
                downloadUrl = "https://huggingface.co/Xenova/nllb-200-distilled-600M/resolve/main/onnx/encoder_model_quantized.onnx;https://huggingface.co/Xenova/nllb-200-distilled-600M/resolve/main/onnx/decoder_model_quantized.onnx;https://huggingface.co/Xenova/nllb-200-distilled-600M/resolve/main/tokenizer.json",
                version = "1.0.0",
                sizeBytes = 1165L * 1024L * 1024L
            )

            val voskModels = SupportedLanguage.entries.map { lang ->
                ModelEntity(
                    modelId = "vosk_${lang.code}",
                    displayName = "Речь (${lang.displayName}): ${lang.voskModelName}",
                    modelType = ModelType.STT_VOSK,
                    sourceLang = lang.code,
                    targetLang = lang.code,
                    downloadUrl = "https://alphacephei.com/vosk/models/${lang.voskModelName}.zip",
                    version = "1.0",
                    sizeBytes = 45L * 1024L * 1024L
                )
            }

            val aslModel = ModelEntity(
                modelId = "asl_bundle",
                displayName = "Жесты: ASL (распознавание руки)",
                modelType = ModelType.ASL_TFLITE,
                sourceLang = "asl",
                targetLang = "en",
                downloadUrl = "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/latest/hand_landmarker.task",
                version = "1.0.0",
                sizeBytes = 18L * 1024L * 1024L
            )

            val paddleOcrModel = ModelEntity(
                modelId = "paddle_ocr_multi",
                displayName = "OCR (Кириллица RU/KK): PaddleOCR",
                modelType = ModelType.NMT_ONNX,
                sourceLang = "ru",
                targetLang = "kk",
                downloadUrl = "https://huggingface.co/ZZZHHHHW/glyphvo-ocr-language-packs/resolve/main/cyrillic/v1/rec.onnx;https://huggingface.co/ZZZHHHHW/glyphvo-ocr-language-packs/resolve/main/cyrillic/v1/dictionary.txt",
                version = "5.0",
                sizeBytes = 8L * 1024L * 1024L
            )

            val paddleOcrArabicModel = ModelEntity(
                modelId = "paddle_ocr_arabic",
                displayName = "OCR (Арабский): PaddleOCR",
                modelType = ModelType.NMT_ONNX,
                sourceLang = "ar",
                targetLang = "ar",
                downloadUrl = "https://huggingface.co/monkt/paddleocr-onnx/resolve/main/languages/arabic/rec.onnx;https://huggingface.co/monkt/paddleocr-onnx/resolve/main/languages/arabic/dict.txt",
                version = "3.0",
                sizeBytes = 9L * 1024L * 1024L
            )

            val catalog = (listOf(nllbModel, paddleOcrModel, paddleOcrArabicModel) + voskModels + aslModel).map { item ->
                val prev = existingById[item.modelId]
                if (prev != null) {
                    val isReallyComplete = if (item.modelId == "nllb_200_600m_int8" && prev.isDownloaded) {
                        val dir = File(prev.localPath)
                        File(dir, "encoder_model_quantized.onnx").exists() &&
                            File(dir, "decoder_model_quantized.onnx").exists() &&
                            (File(dir, "tokenizer.json").exists() || File(dir, "vocab.txt").exists())
                    } else {
                        prev.isDownloaded
                    }
                    item.copy(
                        localPath = if (isReallyComplete) prev.localPath else "",
                        isDownloaded = isReallyComplete,
                        downloadProgress = if (isReallyComplete) 100 else 0
                    )
                } else {
                    item
                }
            }
            linguaDao.upsertModels(catalog)
        }
    }

    private fun setupCameraAnalyzers() {
        cameraOcrAnalyzer.setListener { detected ->
            _uiState.update { it.copy(ocrDetectedText = detected) }
        }
        aslGestureAnalyzer.setOnStableSymbolListener { symbol ->
            _uiState.update { state ->
                val updated = when (symbol) {
                    "SPACE" -> state.aslAccumulatedText + " "
                    "DELETE" -> state.aslAccumulatedText.dropLast(1)
                    else -> state.aslAccumulatedText + symbol
                }
                state.copy(
                    aslAccumulatedText = updated,
                    aslSuggestions = computeAslSuggestions(updated)
                )
            }
        }
    }

    fun onModeChanged(mode: AppMode) {
        if (mode != AppMode.VOICE) {
            voskSpeechEngine.stopListening()
        }
        memoryManager.onModeChanged(mode)
        if (mode == AppMode.TEXT) {
            warmupTranslationModel()
        }
    }

    private fun warmupTranslationModel() {
        viewModelScope.launch {
            val s = settings.value
            translationEngine.warmupIfReady(s.sourceLang, s.targetLang)
        }
    }

    fun updateInputText(text: String) {
        _uiState.update { it.copy(inputText = text, errorMessage = null) }
        if (text.length == 1) warmupTranslationModel()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun translateCurrentText() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            val currentSettings = settings.value
            _uiState.update { it.copy(isTranslating = true, errorMessage = null) }

            translationEngine.translate(
                text = text,
                sourceLang = currentSettings.sourceLang,
                targetLang = currentSettings.targetLang
            ).onSuccess { output ->
                _uiState.update {
                    it.copy(
                        translatedText = output.translatedText,
                        wordBreakdown = output.wordBreakdown,
                        inferenceTimeMs = output.inferenceTimeMs,
                        isTranslating = false
                    )
                }
                if (currentSettings.saveHistory) {
                    linguaDao.insertTranslation(
                        TranslationEntity(
                            sourceText = output.sourceText,
                            translatedText = output.translatedText,
                            sourceLang = output.sourceLang,
                            targetLang = output.targetLang,
                            inputType = TranslationInputType.TEXT
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        errorMessage = err.message ?: "Ошибка перевода"
                    )
                }
            }
        }
    }

    fun onWordClicked(item: WordBreakdownItem) {
        val currentSettings = settings.value
        _uiState.update {
            it.copy(
                selectedWord = SelectedWordDetail(
                    sourceWord = item.sourceWord.ifBlank { item.translatedWord },
                    translatedWord = item.translatedWord,
                    targetLang = currentSettings.targetLang,
                    isLoading = item.sourceWord.isNotBlank()
                )
            )
        }
        if (item.sourceWord.isNotBlank()) {
            viewModelScope.launch {
                val res = translationEngine.translateSingleWord(
                    word = item.sourceWord,
                    sourceLang = currentSettings.sourceLang,
                    targetLang = currentSettings.targetLang
                )
                _uiState.update { state ->
                    val current = state.selectedWord ?: return@update state
                    state.copy(
                        selectedWord = current.copy(
                            translatedWord = res.getOrNull()?.ifBlank { item.translatedWord }
                                ?: item.translatedWord,
                            isLoading = false
                        )
                    )
                }
            }
        }
    }

    fun dismissWordSheet() {
        _uiState.update { it.copy(selectedWord = null) }
    }

    fun startVoiceListening(speaker: VoiceSpeaker = VoiceSpeaker.ME) {
        val currentSettings = settings.value
        val listenLang = if (speaker == VoiceSpeaker.ME) currentSettings.sourceLang else currentSettings.targetLang
        val translateToLang = if (speaker == VoiceSpeaker.ME) currentSettings.targetLang else currentSettings.sourceLang

        _uiState.update { it.copy(activeVoiceSpeaker = speaker) }
        voskSpeechEngine.startListening(listenLang) { spokenText ->
            viewModelScope.launch {
                val result = translationEngine.translate(
                    text = spokenText,
                    sourceLang = listenLang,
                    targetLang = translateToLang
                )
                result.onSuccess { out ->
                    val turn = VoiceDialogueTurn(
                        speaker = speaker,
                        sourceText = out.sourceText,
                        translatedText = out.translatedText,
                        sourceLang = out.sourceLang,
                        targetLang = out.targetLang
                    )
                    _uiState.update { it.copy(voiceTurns = listOf(turn) + it.voiceTurns) }

                    if (currentSettings.autoSpeakVoice) {
                        ttsEngine.speak(out.translatedText, out.targetLang, currentSettings.ttsSpeed)
                    }
                    if (currentSettings.saveHistory) {
                        linguaDao.insertTranslation(
                            TranslationEntity(
                                sourceText = out.sourceText,
                                translatedText = out.translatedText,
                                sourceLang = out.sourceLang,
                                targetLang = out.targetLang,
                                inputType = TranslationInputType.VOICE
                            )
                        )
                    }
                }.onFailure { err ->
                    val fallbackTurn = VoiceDialogueTurn(
                        speaker = speaker,
                        sourceText = spokenText,
                        translatedText = "Ошибка перевода: ${err.message ?: "проверьте модель NLLB"}",
                        sourceLang = listenLang,
                        targetLang = translateToLang
                    )
                    _uiState.update {
                        it.copy(
                            voiceTurns = listOf(fallbackTurn) + it.voiceTurns,
                            errorMessage = err.message
                        )
                    }
                }
            }
        }
    }

    fun stopVoiceListening() {
        voskSpeechEngine.stopListening()
    }

    fun sendOcrToTextAndTranslate() {
        val text = _uiState.value.ocrDetectedText.trim()
        if (text.isEmpty()) return
        _uiState.update {
            it.copy(
                inputText = text,
                translatedText = "",
                wordBreakdown = emptyList(),
                errorMessage = null
            )
        }
        translateWithType(text, settings.value.sourceLang, settings.value.targetLang, TranslationInputType.OCR)
    }

    fun appendAslSpace() {
        _uiState.update {
            val next = it.aslAccumulatedText + " "
            it.copy(aslAccumulatedText = next, aslSuggestions = emptyList())
        }
    }

    fun backspaceAslText() {
        _uiState.update {
            val next = it.aslAccumulatedText.dropLast(1)
            it.copy(aslAccumulatedText = next, aslSuggestions = computeAslSuggestions(next))
        }
    }

    fun clearAslText() {
        _uiState.update {
            it.copy(aslAccumulatedText = "", aslSuggestions = emptyList(), aslTranslatedText = "")
        }
    }

    fun selectAslSuggestion(word: String) {
        _uiState.update { state ->
            val current = state.aslAccumulatedText
            val lastSpace = current.lastIndexOf(' ')
            val prefix = if (lastSpace >= 0) current.substring(0, lastSpace + 1) else ""
            state.copy(aslAccumulatedText = "$prefix$word ", aslSuggestions = emptyList())
        }
    }

    private fun computeAslSuggestions(text: String): List<String> {
        val currentWord = text.substringAfterLast(' ').trim().uppercase()
        if (currentWord.isEmpty()) return emptyList()
        return aslWordDictionary.filter { it.startsWith(currentWord) && it != currentWord }.take(4)
    }

    fun sendAslToTextAndTranslate() {
        val text = _uiState.value.aslAccumulatedText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            val s = settings.value
            val resolvedTarget = if (s.targetLang == "en") {
                if (s.sourceLang != "en") s.sourceLang else "ru"
            } else {
                s.targetLang
            }
            if (s.sourceLang != "en") {
                settingsDataStore.setSourceLang("en")
            }
            if (s.targetLang != resolvedTarget) {
                settingsDataStore.setTargetLang(resolvedTarget)
            }
            _uiState.update {
                it.copy(
                    inputText = text,
                    translatedText = "",
                    wordBreakdown = emptyList(),
                    errorMessage = null
                )
            }
            translateWithType(text, "en", resolvedTarget, TranslationInputType.ASL)
        }
    }

    private fun translateWithType(
        text: String,
        sourceLang: String,
        targetLang: String,
        inputType: TranslationInputType
    ) {
        viewModelScope.launch {
            val currentSettings = settings.value
            _uiState.update { it.copy(isTranslating = true, errorMessage = null) }
            translationEngine.translate(
                text = text,
                sourceLang = sourceLang,
                targetLang = targetLang
            ).onSuccess { output ->
                _uiState.update {
                    it.copy(
                        translatedText = output.translatedText,
                        wordBreakdown = output.wordBreakdown,
                        inferenceTimeMs = output.inferenceTimeMs,
                        isTranslating = false
                    )
                }
                if (currentSettings.saveHistory) {
                    linguaDao.insertTranslation(
                        TranslationEntity(
                            sourceText = output.sourceText,
                            translatedText = output.translatedText,
                            sourceLang = output.sourceLang,
                            targetLang = output.targetLang,
                            inputType = inputType
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        errorMessage = err.message ?: "Ошибка перевода"
                    )
                }
            }
        }
    }

    fun speak(text: String, langCode: String, speedOverride: Float? = null) {
        val speed = speedOverride ?: settings.value.ttsSpeed
        ttsEngine.speak(text, langCode, speed)
    }

    fun stopSpeaking() {
        ttsEngine.stop()
    }

    fun setSourceLang(lang: String) {
        viewModelScope.launch { settingsDataStore.setSourceLang(lang) }
    }

    fun setTargetLang(lang: String) {
        viewModelScope.launch { settingsDataStore.setTargetLang(lang) }
    }

    fun swapLanguages() {
        viewModelScope.launch { settingsDataStore.swapLanguages() }
    }

    fun setTtsSpeed(speed: Float) {
        viewModelScope.launch { settingsDataStore.setTtsSpeed(speed) }
    }

    fun setUiLanguage(langCode: String) {
        viewModelScope.launch { settingsDataStore.setUiLanguage(langCode) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setDarkTheme(enabled) }
    }

    fun setAutoSpeakVoice(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAutoSpeakVoice(enabled) }
    }

    fun setSaveHistory(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setSaveHistory(enabled) }
    }

    fun updateHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun toggleFavorite(item: TranslationEntity) {
        viewModelScope.launch {
            linguaDao.updateFavorite(item.id, !item.isFavorite)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            linguaDao.deleteTranslation(id)
        }
    }

    fun clearNonFavoriteHistory() {
        viewModelScope.launch {
            linguaDao.clearNonFavoriteHistory()
        }
    }

    fun enqueueModelDownload(model: ModelEntity) {
        viewModelScope.launch {
            linguaDao.updateModelDownloadState(model.modelId, false, 1, "")
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ModelDownloadWorker.KEY_MODEL_ID to model.modelId,
                    ModelDownloadWorker.KEY_DOWNLOAD_URL to model.downloadUrl,
                    ModelDownloadWorker.KEY_DISPLAY_NAME to model.displayName
                )
            )
            .addTag("download_${model.modelId}")
            .build()

        workManager.enqueueUniqueWork(
            "model_${model.modelId}",
            ExistingWorkPolicy.REPLACE,
            request
        )

        viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(request.id).collectLatest { info ->
                if (info != null && info.state == WorkInfo.State.FAILED) {
                    val err = info.outputData.getString("error") ?: "Не удалось скачать файл"
                    _uiState.update {
                        it.copy(errorMessage = "Ошибка загрузки (${model.displayName}): $err")
                    }
                }
            }
        }
    }

    fun scanLocalModels() {
        viewModelScope.launch {
            val modelsRoot = File(context.filesDir, "models")
            val all = linguaDao.observeAllModels().first()
            var foundCount = 0
            all.forEach { model ->
                val candidateDirs = listOf(
                    File(modelsRoot, model.modelId),
                    File(modelsRoot, SupportedLanguage.fromCode(model.sourceLang).voskModelName)
                )
                val existingDir = candidateDirs.firstOrNull { dir ->
                    dir.exists() && dir.isDirectory && (dir.listFiles()?.isNotEmpty() == true)
                }
                if (existingDir != null) {
                    linguaDao.updateModelDownloadState(
                        modelId = model.modelId,
                        isDownloaded = true,
                        progress = 100,
                        localPath = existingDir.absolutePath
                    )
                    foundCount++
                }
            }
            _uiState.update {
                it.copy(errorMessage = "Проверено локальное хранилище: найдено моделей — $foundCount")
            }
        }
    }

    fun cancelModelDownload(modelId: String) {
        workManager.cancelUniqueWork("model_$modelId")
        viewModelScope.launch {
            linguaDao.updateModelDownloadState(modelId, false, 0, "")
        }
    }

    fun deleteDownloadedModel(model: ModelEntity) {
        viewModelScope.launch {
            if (model.localPath.isNotBlank()) {
                File(model.localPath).deleteRecursively()
            }
            linguaDao.updateModelDownloadState(model.modelId, false, 0, "")
            memoryManager.refreshSnapshot()
            refreshDiskUsage()
        }
    }

    fun clearDownloadCache() {
        viewModelScope.launch {
            context.cacheDir.listFiles()
                ?.filter { it.name.endsWith(".tmp") }
                ?.forEach { it.delete() }
            refreshDiskUsage()
            _uiState.update { it.copy(errorMessage = "Кэш временных файлов очищен") }
        }
    }

    fun refreshDiskUsage() {
        viewModelScope.launch {
            val modelsDir = File(context.filesDir, "models")
            val totalBytes = if (modelsDir.exists()) {
                modelsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            } else 0L
            _modelsDiskUsageMb.value = totalBytes / (1024L * 1024L)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voskSpeechEngine.stopListening()
        ttsEngine.shutdown()
    }
}