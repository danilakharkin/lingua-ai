package com.lingua.ai.ml

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import com.lingua.ai.data.local.db.LinguaDao
import com.lingua.ai.di.IoDispatcher
import com.lingua.ai.domain.SupportedLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

data class SpeechRecognitionState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val rmsEnergy: Float = 0f,
    val error: String? = null
)

@Singleton
class VoskSpeechEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val linguaDao: LinguaDao,
    private val memoryManager: MemoryManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MemoryManagedEngine {

    companion object {
        private const val TAG = "VoskSpeechEngine"
        private const val SAMPLE_RATE = 16000
        private const val VAD_RMS_THRESHOLD = 250.0
        private const val VAD_SILENCE_TIMEOUT_MS = 1300L
    }

    override val engineName: String = "VOSK_STT"
    override val supportedModes: Set<AppMode> = setOf(AppMode.VOICE)

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var voskModel: Model? = null
    private var loadedLang: String? = null
    private var recordingJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var activeUtteranceCallback: ((String) -> Unit)? = null
    private var lastNonEmptyPartial: String = ""

    private val _state = MutableStateFlow(SpeechRecognitionState())
    val state: StateFlow<SpeechRecognitionState> = _state.asStateFlow()

    init {
        memoryManager.registerEngine(this)
    }

    override fun isModelLoaded(): Boolean = voskModel != null

    override fun unloadModel() {
        stopListening()
        runCatching { voskModel?.close() }
        voskModel = null
        loadedLang = null
        Log.i(TAG, "Vosk STT model unloaded")
    }

    @SuppressLint("MissingPermission")
    fun startListening(
        langCode: String,
        onUtteranceComplete: (String) -> Unit
    ) {
        if (recordingJob?.isActive == true) return
        activeUtteranceCallback = onUtteranceComplete
        lastNonEmptyPartial = ""

        recordingJob = scope.launch {
            _state.value = SpeechRecognitionState(isListening = true)
            try {
                val model = ensureModelLoaded(langCode)
                val minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("Не удалось инициализировать микрофон")
                }
                audioRecord = recorder
                val recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
                val buffer = ShortArray(minBuf / 2)

                recorder.startRecording()

                var speechDetected = false
                var lastSpeechAt = System.currentTimeMillis()

                try {
                    while (isActive) {
                        val read = recorder.read(buffer, 0, buffer.size)
                        if (read <= 0) continue

                        val rms = calculateRms(buffer, read)
                        val now = System.currentTimeMillis()
                        if (rms >= VAD_RMS_THRESHOLD) {
                            speechDetected = true
                            lastSpeechAt = now
                        }

                        val isFinal = recognizer.acceptWaveForm(buffer, read)
                        if (isFinal) {
                            val text = extractJsonField(recognizer.result, "text")
                                .ifBlank { lastNonEmptyPartial }
                            if (text.isNotBlank()) {
                                _state.value = _state.value.copy(
                                    isListening = false,
                                    finalText = text,
                                    partialText = "",
                                    rmsEnergy = 0f
                                )
                                lastNonEmptyPartial = ""
                                onUtteranceComplete(text)
                                break
                            }
                        } else {
                            val partial = extractJsonField(recognizer.partialResult, "partial")
                            if (partial.isNotBlank()) {
                                if (partial != lastNonEmptyPartial) {
                                    speechDetected = true
                                    lastSpeechAt = now
                                }
                                lastNonEmptyPartial = partial
                            }
                            _state.value = _state.value.copy(
                                partialText = partial,
                                rmsEnergy = rms.toFloat()
                            )

                            // Автоопределение паузы (VAD) -> завершаем запись и отдаём фразу на перевод + TTS
                            if (speechDetected && (now - lastSpeechAt) >= VAD_SILENCE_TIMEOUT_MS) {
                                val flushed = extractJsonField(recognizer.finalResult, "text")
                                    .ifBlank { lastNonEmptyPartial }
                                if (flushed.isNotBlank()) {
                                    _state.value = _state.value.copy(
                                        isListening = false,
                                        finalText = flushed,
                                        partialText = "",
                                        rmsEnergy = 0f
                                    )
                                    lastNonEmptyPartial = ""
                                    onUtteranceComplete(flushed)
                                    break
                                } else {
                                    speechDetected = false
                                }
                            }
                        }
                    }
                } finally {
                    runCatching { recorder.stop() }
                    runCatching { recorder.release() }
                    runCatching { recognizer.close() }
                    audioRecord = null
                    _state.value = _state.value.copy(isListening = false, rmsEnergy = 0f)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Vosk listening error", t)
                _state.value = _state.value.copy(
                    isListening = false,
                    error = t.message ?: "Ошибка распознавания речи"
                )
            }
        }
    }

    fun stopListening() {
        val pending = lastNonEmptyPartial.trim()
        lastNonEmptyPartial = ""
        recordingJob?.cancel()
        recordingJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        _state.value = _state.value.copy(isListening = false, partialText = "", rmsEnergy = 0f)
        if (pending.isNotBlank()) {
            activeUtteranceCallback?.invoke(pending)
        }
    }

    private suspend fun ensureModelLoaded(langCode: String): Model {
        val current = voskModel
        if (current != null && loadedLang == langCode) return current

        if (!memoryManager.ensureBudgetForEngine(engineName)) {
            throw IllegalStateException("Недостаточно RAM для загрузки Vosk-модели")
        }
        runCatching { voskModel?.close() }
        voskModel = null

        val lang = SupportedLanguage.fromCode(langCode)
        val record = linguaDao.getDownloadedVoskModel(lang.code)
        val modelDir = listOfNotNull(
            record?.localPath?.takeIf { it.isNotBlank() }?.let { File(it) },
            File(context.filesDir, "models/${lang.voskModelName}"),
            File(context.filesDir, "models/vosk_${lang.code}")
        ).firstOrNull { it.exists() && it.isDirectory }
            ?: File(context.filesDir, "models/vosk_${lang.code}")

        if (!modelDir.exists() || !modelDir.isDirectory) {
            throw IllegalStateException(
                "Голосовая модель (${lang.displayName}) не загружена. Скачайте её в Менеджере моделей."
            )
        }

        val resolvedDir = resolveVoskRootDir(modelDir)
        val loaded = Model(resolvedDir.absolutePath)
        voskModel = loaded
        loadedLang = langCode
        memoryManager.refreshSnapshot()
        return loaded
    }

    private fun resolveVoskRootDir(baseDir: File): File {
        if (File(baseDir, "conf").exists() && File(baseDir, "am").exists()) {
            return baseDir
        }
        return baseDir.listFiles()
            ?.firstOrNull { it.isDirectory && File(it, "conf").exists() && File(it, "am").exists() }
            ?: baseDir
    }

    private fun calculateRms(buffer: ShortArray, length: Int): Double {
        var sum = 0.0
        for (i in 0 until length) {
            val s = buffer[i].toDouble()
            sum += s * s
        }
        return sqrt(sum / length.coerceAtLeast(1))
    }

    private fun extractJsonField(json: String, field: String): String {
        return runCatching {
            JSONObject(json).optString(field, "").trim()
        }.getOrDefault("")
    }
}