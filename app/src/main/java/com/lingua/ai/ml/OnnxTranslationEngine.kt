package com.lingua.ai.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import com.lingua.ai.data.local.db.LinguaDao
import com.lingua.ai.di.IoDispatcher
import com.lingua.ai.domain.SupportedLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.LongBuffer
import java.text.BreakIterator
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class WordBreakdownItem(
    val sourceWord: String,
    val translatedWord: String,
    val ipaOrNote: String = ""
)

data class TranslationOutput(
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val wordBreakdown: List<WordBreakdownItem>,
    val inferenceTimeMs: Long
)

@Singleton
class OnnxTranslationEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val linguaDao: LinguaDao,
    private val memoryManager: MemoryManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MemoryManagedEngine {

    companion object {
        private const val TAG = "OnnxTranslationEngine"
        private const val NLLB_MODEL_ID = "nllb_200_600m_int8"
        private const val MAX_DECODE_STEPS = 128
        private const val IDLE_UNLOAD_DELAY_MS = 90_000L
    }

    override val engineName: String = "NLLB_ONNX_INT8"
    override val supportedModes: Set<AppMode> = setOf(
        AppMode.TEXT,
        AppMode.VOICE,
        AppMode.CAMERA_OCR,
        AppMode.CAMERA_ASL
    )

    private val lock = Mutex()
    private val idleScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var idleUnloadJob: Job? = null
    private var ortEnv: OrtEnvironment? = null
    private var encoderSession: OrtSession? = null
    private var decoderSession: OrtSession? = null
    private val tokenizer = SentencePieceTokenizer()
    private var loadedModelKey: String? = null

    init {
        memoryManager.registerEngine(this)
    }

    override fun isModelLoaded(): Boolean = encoderSession != null

    suspend fun warmupIfReady(sourceLang: String, targetLang: String) = withContext(ioDispatcher) {
        if (isModelLoaded()) return@withContext
        lock.withLock {
            runCatching {
                val src = SupportedLanguage.fromCode(sourceLang)
                val trg = SupportedLanguage.fromCode(targetLang)
                ensureNllbModelLoaded(src, trg)
                scheduleIdleUnload()
            }
        }
    }

    private fun scheduleIdleUnload() {
        idleUnloadJob?.cancel()
        idleUnloadJob = idleScope.launch {
            delay(IDLE_UNLOAD_DELAY_MS)
            if (!lock.isLocked && isModelLoaded()) {
                Log.i(TAG, "Auto-unloading NLLB after 90s idle to free RAM")
                unloadModel()
                memoryManager.refreshSnapshot()
            }
        }
    }

    override fun unloadModel() {
        idleUnloadJob?.cancel()
        if (lock.isLocked) {
            Log.w(TAG, "Skip unloadModel: inference/load in progress")
            return
        }
        runCatching { encoderSession?.close() }
        runCatching { decoderSession?.close() }
        encoderSession = null
        decoderSession = null
        tokenizer.clear()
        loadedModelKey = null
        Log.i(TAG, "NLLB ONNX sessions unloaded")
    }

    suspend fun translate(
        text: String,
        sourceLang: String,
        targetLang: String
    ): Result<TranslationOutput> = withContext(ioDispatcher) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Пустой текст для перевода"))
        }
        val src = SupportedLanguage.fromCode(sourceLang)
        val trg = SupportedLanguage.fromCode(targetLang)

        if (src == trg) {
            val words = splitIntoWords(cleanText, src)
                .map { WordBreakdownItem(it, it) }
            return@withContext Result.success(
                TranslationOutput(cleanText, cleanText, src.code, trg.code, words, 0L)
            )
        }

        val startTime = System.currentTimeMillis()
        lock.withLock {
            runCatching {
                ensureNllbModelLoaded(src, trg)
                val translated = runNllbInference(cleanText, src, trg)
                val breakdown = buildWordBreakdown(cleanText, translated, src, trg)
                scheduleIdleUnload()
                TranslationOutput(
                    sourceText = cleanText,
                    translatedText = translated,
                    sourceLang = src.code,
                    targetLang = trg.code,
                    wordBreakdown = breakdown,
                    inferenceTimeMs = System.currentTimeMillis() - startTime
                )
            }
        }
    }

    suspend fun translateSingleWord(
        word: String,
        sourceLang: String,
        targetLang: String
    ): Result<String> = withContext(ioDispatcher) {
        val clean = word.trim().trim(',', '.', '!', '?', ':', ';', '"', '\'', '،', '؟', '。', '，')
        if (clean.isEmpty()) return@withContext Result.success("")
        val src = SupportedLanguage.fromCode(sourceLang)
        val trg = SupportedLanguage.fromCode(targetLang)
        lock.withLock {
            runCatching {
                ensureNllbModelLoaded(src, trg)
                scheduleIdleUnload()
                runNllbInference(clean, src, trg)
            }
        }
    }

    private suspend fun ensureNllbModelLoaded(src: SupportedLanguage, trg: SupportedLanguage) {
        if (loadedModelKey == NLLB_MODEL_ID && encoderSession != null && tokenizer.isLoaded) {
            return
        }

        if (!memoryManager.ensureBudgetForEngine(engineName)) {
            throw IllegalStateException("Недостаточно оперативной памяти для загрузки NLLB-200 INT8")
        }

        unloadModel()

        val nllbRecord = linguaDao.getModelById(NLLB_MODEL_ID)
        val pairRecord = linguaDao.getDownloadedNmtModel(src.code, trg.code)
        val candidateDirs = listOfNotNull(
            nllbRecord?.localPath?.takeIf { it.isNotBlank() }?.let { File(it) },
            File(context.filesDir, "models/$NLLB_MODEL_ID"),
            pairRecord?.localPath?.takeIf { it.isNotBlank() }?.let { File(it) },
            File(context.filesDir, "models/nmt_${src.code}_${trg.code}")
        )
        val modelDir = candidateDirs.firstOrNull { it.exists() && it.isDirectory }
            ?: throw IllegalStateException(
                "Модель перевода NLLB-200 (INT8) не загружена. Скачайте её в Менеджере моделей."
            )

        val vocabFile = listOf("tokenizer.json", "vocab.txt", "spiece.vocab", "sentencepiece.vocab")
            .map { File(modelDir, it) }
            .firstOrNull { it.exists() }
            ?: throw IllegalStateException("Не найден словарь SentencePiece в ${modelDir.name}")

        val encoderFile = listOf(
            "encoder_model_quantized.onnx",
            "encoder_model.onnx",
            "encoder.onnx",
            "model.onnx"
        ).map { File(modelDir, it) }.firstOrNull { it.exists() }
            ?: throw IllegalStateException("Не найден файл encoder ONNX в ${modelDir.name}")

        val decoderFile = listOf(
            "decoder_model_quantized.onnx",
            "decoder_model.onnx",
            "decoder.onnx"
        ).map { File(modelDir, it) }.firstOrNull { it.exists() }

        val env = ortEnv ?: OrtEnvironment.getEnvironment().also { ortEnv = it }
        val sessionOptions = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setInterOpNumThreads(1)
            setCPUArenaAllocator(false)
            setMemoryPatternOptimization(false)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            addConfigEntry("session.use_env_allocators", "1")
            addConfigEntry("session.set_denormal_as_zero", "1")
        }

        tokenizer.loadFromFile(vocabFile)
        encoderSession = env.createSession(encoderFile.absolutePath, sessionOptions)
        decoderSession = decoderFile?.let { env.createSession(it.absolutePath, sessionOptions) }
        loadedModelKey = if (modelDir.name == NLLB_MODEL_ID) NLLB_MODEL_ID else "nmt_${src.code}_${trg.code}"
        memoryManager.refreshSnapshot()
        Log.i(TAG, "Loaded NLLB/ONNX model from ${modelDir.name}")
    }

    private fun runNllbInference(
        text: String,
        src: SupportedLanguage,
        trg: SupportedLanguage
    ): String {
        val env = ortEnv ?: throw IllegalStateException("ORT environment is null")
        val encSession = encoderSession ?: throw IllegalStateException("Encoder session not loaded")

        // Передаём точный ID спецтокена исходного языка NLLB (не разбивая его на подслова)
        val srcLangId = tokenizer.getTokenId(src.nllbToken)
        val textIds = tokenizer.encode(text, addBos = false, addEos = true)
        if (textIds.isEmpty()) return ""
        val inputIds = if (srcLangId != null) {
            intArrayOf(srcLangId) + textIds
        } else {
            textIds
        }

        val seqLen = inputIds.size.toLong()
        val inputIdsLong = LongArray(inputIds.size) { inputIds[it].toLong() }
        val attentionMaskLong = LongArray(inputIds.size) { 1L }

        val inputIdsTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(inputIdsLong), longArrayOf(1L, seqLen))
        val attentionTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(attentionMaskLong), longArrayOf(1L, seqLen))

        return try {
            val decSession = decoderSession
            if (decSession == null) {
                val inputs = buildMap {
                    val names = encSession.inputNames
                    if (names.contains("input_ids")) put("input_ids", inputIdsTensor)
                    if (names.contains("attention_mask")) put("attention_mask", attentionTensor)
                }
                encSession.run(inputs).use { outputs ->
                    val outTensor = outputs[0] as OnnxTensor
                    tokenizer.decode(extractTokenIds(outTensor))
                }
            } else {
                val encInputs = buildMap {
                    val names = encSession.inputNames
                    if (names.contains("input_ids")) put("input_ids", inputIdsTensor)
                    if (names.contains("attention_mask")) put("attention_mask", attentionTensor)
                }
                encSession.run(encInputs).use { encOutputs ->
                    val encoderHidden = encOutputs[0] as OnnxTensor
                    val trgLangId = tokenizer.getTokenId(trg.nllbToken)
                        ?: tokenizer.encode(trg.nllbToken, addBos = false, addEos = false).firstOrNull()
                    val generated = ArrayList<Int>().apply {
                        add(tokenizer.eosId)
                        trgLangId?.let { add(it) }
                    }

                    val dynamicMaxSteps = minOf(MAX_DECODE_STEPS, inputIds.size * 3 + 12)
                    for (step in 0 until dynamicMaxSteps) {
                        val decIdsLong = LongArray(generated.size) { generated[it].toLong() }
                        val decTensor = OnnxTensor.createTensor(
                            env,
                            LongBuffer.wrap(decIdsLong),
                            longArrayOf(1L, generated.size.toLong())
                        )
                        try {
                            val decInputs = buildMap {
                                val names = decSession.inputNames
                                if (names.contains("input_ids")) put("input_ids", decTensor)
                                if (names.contains("decoder_input_ids")) put("decoder_input_ids", decTensor)
                                if (names.contains("encoder_hidden_states")) put("encoder_hidden_states", encoderHidden)
                                if (names.contains("encoder_attention_mask")) put("encoder_attention_mask", attentionTensor)
                            }
                            val nextId = decSession.run(decInputs).use { decOutputs ->
                                argmaxLastStep(decOutputs[0] as OnnxTensor)
                            }
                            if (nextId == tokenizer.eosId || nextId == tokenizer.padId) break
                            generated.add(nextId)
                        } finally {
                            decTensor.close()
                        }
                    }
                    tokenizer.decode(generated.toIntArray())
                }
            }
        } finally {
            inputIdsTensor.close()
            attentionTensor.close()
        }
    }

    private fun extractTokenIds(tensor: OnnxTensor): IntArray {
        val value = tensor.value
        return when (value) {
            is Array<*> -> {
                when (val first = value.firstOrNull()) {
                    is LongArray -> IntArray(first.size) { first[it].toInt() }
                    is IntArray -> first
                    else -> intArrayOf()
                }
            }
            is LongArray -> IntArray(value.size) { value[it].toInt() }
            is IntArray -> value
            else -> intArrayOf()
        }
    }

    private fun argmaxLastStep(logitsTensor: OnnxTensor): Int {
        val shape = logitsTensor.info.shape
        if (shape.size < 3) return tokenizer.eosId
        val seqLen = shape[1].toInt()
        val vocabSize = shape[2].toInt()
        if (seqLen <= 0 || vocabSize <= 0) return tokenizer.eosId

        val buf = logitsTensor.floatBuffer
        val offset = (seqLen - 1) * vocabSize
        var bestIdx = 0
        var bestVal = Float.NEGATIVE_INFINITY
        for (i in 0 until vocabSize) {
            val v = buf.get(offset + i)
            if (v > bestVal) {
                bestVal = v
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun splitIntoWords(text: String, lang: SupportedLanguage): List<String> {
        if (lang == SupportedLanguage.CHINESE) {
            val iterator = BreakIterator.getWordInstance(Locale.CHINESE)
            iterator.setText(text)
            val words = ArrayList<String>()
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                val segment = text.substring(start, end).trim()
                if (segment.isNotEmpty() && segment.any { it.isLetterOrDigit() }) {
                    words.add(segment)
                }
                start = end
                end = iterator.next()
            }
            return words
        }
        return text.split(Regex("[\\s.,!?;:\"'«»()\\[\\]{}،؟]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun buildWordBreakdown(
        sourceText: String,
        translatedText: String,
        src: SupportedLanguage,
        trg: SupportedLanguage
    ): List<WordBreakdownItem> {
        val srcWords = splitIntoWords(sourceText, src)
        val trgWords = splitIntoWords(translatedText, trg)
        if (trgWords.isEmpty()) return emptyList()

        return trgWords.mapIndexed { idx, trgWord ->
            val mappedSrc = if (srcWords.isNotEmpty()) {
                val srcIdx = ((idx.toFloat() / trgWords.size) * srcWords.size)
                    .toInt()
                    .coerceIn(0, srcWords.lastIndex)
                srcWords[srcIdx]
            } else {
                ""
            }
            WordBreakdownItem(sourceWord = mappedSrc, translatedWord = trgWord)
        }
    }
}