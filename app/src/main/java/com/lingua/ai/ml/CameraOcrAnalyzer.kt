package com.lingua.ai.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.lingua.ai.domain.OcrScript
import com.lingua.ai.domain.SupportedLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.FloatBuffer
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.exp
import kotlin.math.roundToInt

@Singleton
class CameraOcrAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryManager: MemoryManager
) : ImageAnalysis.Analyzer, MemoryManagedEngine {

    companion object {
        private const val TAG = "CameraOcrAnalyzer"
        private const val FRAME_THROTTLE_MS = 500L
        private const val MIN_LINE_HEIGHT_PX = 18
        private const val MIN_LINE_CONFIDENCE = 0.55f
        private const val PADDLE_REC_HEIGHT = 48
        private const val PADDLE_REC_MAX_WIDTH = 320
        private const val MAX_LINES_PER_FRAME = 8
    }

    override val engineName: String = "MLKIT_PADDLE_OCR"
    override val supportedModes: Set<AppMode> = setOf(AppMode.CAMERA_OCR)

    private var recognizer: TextRecognizer? = null
    private var paddleRecSession: OrtSession? = null
    private var paddleDict: List<String> = emptyList()
    private var loadedPaddleFolder: String? = null
    private var activeScript: OcrScript = OcrScript.LATIN
    private val lastAnalyzedAt = AtomicLong(0L)
    private val isPaused = AtomicBoolean(false)
    private var previousCandidate: String = ""
    private var onTextDetected: ((String) -> Unit)? = null

    init {
        memoryManager.registerEngine(this)
    }

    fun setListener(listener: (String) -> Unit) {
        onTextDetected = listener
    }

    fun setPaused(paused: Boolean) {
        isPaused.set(paused)
    }

    private fun targetPaddleFolder(): String =
        if (activeScript == OcrScript.ARABIC) "paddle_ocr_arabic" else "paddle_ocr_multi"

    private fun resolveDictFile(dir: File): File =
        listOf("dict.txt", "dictionary.txt").map { File(dir, it) }.firstOrNull { it.exists() }
            ?: File(dir, "dict.txt")

    fun hasPaddleOcrPack(): Boolean {
        val dir = File(context.filesDir, "models/${targetPaddleFolder()}")
        return File(dir, "rec.onnx").exists() && resolveDictFile(dir).exists()
    }

    @Synchronized
    fun setSourceLanguage(langCode: String) {
        val targetScript = SupportedLanguage.fromCode(langCode).ocrScript
        if (targetScript != activeScript) {
            activeScript = targetScript
            previousCandidate = ""
            runCatching { recognizer?.close() }
            recognizer = null
            if (loadedPaddleFolder != targetPaddleFolder()) {
                runCatching { paddleRecSession?.close() }
                paddleRecSession = null
                paddleDict = emptyList()
                loadedPaddleFolder = null
            }
        }
    }

    override fun isModelLoaded(): Boolean = recognizer != null || paddleRecSession != null

    @Synchronized
    override fun unloadModel() {
        previousCandidate = ""
        runCatching { recognizer?.close() }
        runCatching { paddleRecSession?.close() }
        recognizer = null
        paddleRecSession = null
        paddleDict = emptyList()
        loadedPaddleFolder = null
    }

    @Synchronized
    private fun getOrCreateRecognizer(): TextRecognizer {
        recognizer?.let { return it }
        val created = when (activeScript) {
            OcrScript.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            OcrScript.LATIN, OcrScript.ARABIC -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }
        recognizer = created
        memoryManager.refreshSnapshot()
        return created
    }

    @Synchronized
    private fun ensurePaddleLoaded(): Boolean {
        val folder = targetPaddleFolder()
        if (paddleRecSession != null && paddleDict.isNotEmpty() && loadedPaddleFolder == folder) {
            return true
        }
        runCatching { paddleRecSession?.close() }
        paddleRecSession = null
        paddleDict = emptyList()
        loadedPaddleFolder = null

        val dir = File(context.filesDir, "models/$folder")
        val recFile = File(dir, "rec.onnx")
        val dictFile = resolveDictFile(dir)
        if (!recFile.exists() || !dictFile.exists()) return false

        return runCatching {
            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setCPUArenaAllocator(false)
            }
            paddleRecSession = env.createSession(recFile.absolutePath, opts)
            paddleDict = listOf("") + dictFile.readLines(Charsets.UTF_8) + listOf(" ")
            loadedPaddleFolder = folder
            memoryManager.refreshSnapshot()
            true
        }.getOrDefault(false)
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isPaused.get()) {
            imageProxy.close()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastAnalyzedAt.get() < FRAME_THROTTLE_MS) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        lastAnalyzedAt.set(now)
        try {
            val rotation = imageProxy.imageInfo.rotationDegrees
            val client = getOrCreateRecognizer()
            val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
            val visionText = Tasks.await(client.process(inputImage), 1500, TimeUnit.MILLISECONDS)

            val candidateLines = extractValidLines(visionText)
            if (candidateLines.isEmpty()) return

            val usePaddle = activeScript != OcrScript.CHINESE && hasPaddleOcrPack() && ensurePaddleLoaded()
            val finalLines = if (usePaddle) {
                recognizeLinesWithPaddle(imageProxy, rotation, candidateLines)
            } else {
                candidateLines.mapNotNull { line ->
                    val clean = line.text.trim()
                    if (isMeaningfulText(clean)) clean else null
                }
            }

            val cleanText = finalLines.joinToString("\n").trim()
            if (cleanText.length >= 2) {
                emitStabilized(cleanText)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "OCR analyze failed", t)
        } finally {
            imageProxy.close()
        }
    }

    private fun extractValidLines(visionText: Text): List<Text.Line> {
        return visionText.textBlocks
            .flatMap { it.lines }
            .filter { line ->
                val text = line.text.trim()
                if (text.length < 2) return@filter false
                val box = line.boundingBox ?: return@filter false
                if (box.height() < MIN_LINE_HEIGHT_PX || box.width() < 20) return@filter false
                val conf = line.confidence
                if (conf > 0f && conf < MIN_LINE_CONFIDENCE) return@filter false
                true
            }
            .sortedBy { it.boundingBox?.top ?: 0 }
            .take(MAX_LINES_PER_FRAME)
    }

    private fun recognizeLinesWithPaddle(
        imageProxy: ImageProxy,
        rotationDegrees: Int,
        lines: List<Text.Line>
    ): List<String> {
        val raw = imageProxy.toBitmap()
        val rotated = rotateBitmap(raw, rotationDegrees)
        if (rotated !== raw) raw.recycle()

        val results = mutableListOf<String>()
        try {
            for (line in lines) {
                val box = line.boundingBox ?: continue
                val padX = (box.height() * 0.2f).toInt().coerceIn(4, 14)
                val padY = (box.height() * 0.15f).toInt().coerceIn(3, 10)
                val rect = Rect(
                    (box.left - padX).coerceAtLeast(0),
                    (box.top - padY).coerceAtLeast(0),
                    (box.right + padX).coerceAtMost(rotated.width),
                    (box.bottom + padY).coerceAtMost(rotated.height)
                )
                if (rect.width() < 16 || rect.height() < 12) continue

                val crop = Bitmap.createBitmap(rotated, rect.left, rect.top, rect.width(), rect.height())
                val paddleText = runPaddleRec(crop)
                crop.recycle()

                val chosen = if (isMeaningfulText(paddleText)) {
                    paddleText
                } else {
                    val mlKitFallback = line.text.trim()
                    if (isMeaningfulText(mlKitFallback)) mlKitFallback else ""
                }
                if (chosen.isNotBlank()) {
                    results.add(chosen)
                }
            }
        } finally {
            rotated.recycle()
        }
        return results
    }

    private fun runPaddleRec(bitmap: Bitmap): String {
        val session = paddleRecSession ?: return ""

        // Масштабируем с сохранением пропорций до высоты 48px + padding справа до ширины <= 320px
        val ratio = PADDLE_REC_HEIGHT.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
        val resizedW = (bitmap.width * ratio).roundToInt().coerceIn(8, PADDLE_REC_MAX_WIDTH)
        val scaled = Bitmap.createScaledBitmap(bitmap, resizedW, PADDLE_REC_HEIGHT, true)

        val padded = Bitmap.createBitmap(PADDLE_REC_MAX_WIDTH, PADDLE_REC_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(padded)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (scaled !== bitmap) scaled.recycle()

        val pixels = IntArray(PADDLE_REC_MAX_WIDTH * PADDLE_REC_HEIGHT)
        padded.getPixels(pixels, 0, PADDLE_REC_MAX_WIDTH, 0, 0, PADDLE_REC_MAX_WIDTH, PADDLE_REC_HEIGHT)
        padded.recycle()

        val planeSize = PADDLE_REC_MAX_WIDTH * PADDLE_REC_HEIGHT
        val floatData = FloatArray(3 * planeSize)
        for (i in 0 until planeSize) {
            val px = pixels[i]
            floatData[i] = (((px shr 16) and 0xFF) / 255f - 0.5f) / 0.5f
            floatData[planeSize + i] = (((px shr 8) and 0xFF) / 255f - 0.5f) / 0.5f
            floatData[2 * planeSize + i] = ((px and 0xFF) / 255f - 0.5f) / 0.5f
        }

        val env = OrtEnvironment.getEnvironment()
        val inputName = session.inputNames.firstOrNull() ?: "x"
        val tensor = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(floatData),
            longArrayOf(1L, 3L, PADDLE_REC_HEIGHT.toLong(), PADDLE_REC_MAX_WIDTH.toLong())
        )
        return try {
            session.run(mapOf(inputName to tensor)).use { outputs ->
                val outTensor = outputs[0] as OnnxTensor
                val shape = outTensor.info.shape
                if (shape.size < 3) return ""
                val steps = shape[1].toInt()
                val classes = shape[2].toInt()
                val buf = outTensor.floatBuffer

                val sb = StringBuilder()
                var lastIdx = 0
                var confSum = 0f
                var charCount = 0
                for (t in 0 until steps) {
                    val base = t * classes
                    var bestIdx = 0
                    var bestVal = Float.NEGATIVE_INFINITY
                    for (c in 0 until classes) {
                        val v = buf.get(base + c)
                        if (v > bestVal) {
                            bestVal = v
                            bestIdx = c
                        }
                    }
                    if (bestIdx != 0 && bestIdx != lastIdx) {
                        var sumExp = 0.0
                        for (c in 0 until classes) {
                            sumExp += exp((buf.get(base + c) - bestVal).toDouble())
                        }
                        val prob = (1.0 / sumExp).toFloat()
                        confSum += prob
                        charCount++
                        sb.append(paddleDict.getOrElse(bestIdx) { "" })
                    }
                    lastIdx = bestIdx
                }
                if (charCount == 0) return ""
                val avgConf = confSum / charCount
                if (avgConf < 0.45f) "" else sb.toString().trim()
            }
        } finally {
            tensor.close()
        }
    }

    private fun isMeaningfulText(text: String): Boolean {
        val clean = text.trim()
        if (clean.length < 2) return false
        val nonSpace = clean.count { !it.isWhitespace() }.coerceAtLeast(1)
        val alphaNum = clean.count { it.isLetterOrDigit() }
        val letters = clean.count { it.isLetter() }
        if (letters == 0 || alphaNum.toFloat() / nonSpace < 0.55f) return false
        // Отсекаем артефакты вроде "аааааа" или "|||||"
        val uniqueChars = clean.filter { !it.isWhitespace() }.lowercase().toSet().size
        return !(clean.length >= 4 && uniqueChars <= 1)
    }

    private fun emitStabilized(cleanText: String) {
        if (previousCandidate.isNotEmpty() && isSimilar(previousCandidate, cleanText)) {
            onTextDetected?.invoke(cleanText)
        }
        previousCandidate = cleanText
    }

    private fun isSimilar(a: String, b: String): Boolean {
        if (a == b) return true
        val wordsA = a.lowercase().split(Regex("\\s+")).toSet()
        val wordsB = b.lowercase().split(Regex("\\s+")).toSet()
        val intersection = wordsA.intersect(wordsB).size
        val minSize = minOf(wordsA.size, wordsB.size).coerceAtLeast(1)
        return intersection.toFloat() / minSize >= 0.5f
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return source
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}