package com.lingua.ai.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.lingua.ai.domain.OcrScript
import com.lingua.ai.domain.SupportedLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CameraOcrAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryManager: MemoryManager
) : ImageAnalysis.Analyzer, MemoryManagedEngine {

    companion object {
        private const val TAG = "CameraOcrAnalyzer"
        private const val FRAME_THROTTLE_MS = 450L
        private const val MIN_LINE_HEIGHT_PX = 18
        private const val MIN_LINE_CONFIDENCE = 0.55f
        private const val PADDLE_REC_HEIGHT = 48
        private const val PADDLE_REC_WIDTH = 320
    }

    override val engineName: String = "MLKIT_PADDLE_OCR"
    override val supportedModes: Set<AppMode> = setOf(AppMode.CAMERA_OCR)

    private var recognizer: TextRecognizer? = null
    private var paddleRecSession: OrtSession? = null
    private var paddleDict: List<String> = emptyList()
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

    fun hasPaddleOcrPack(): Boolean {
        val dir = File(context.filesDir, "models/paddle_ocr_multi")
        return File(dir, "rec.onnx").exists() && (listOf("dict.txt", "dictionary.txt").map { File(dir, it) }.firstOrNull { it.exists() } ?: File(dir, "dict.txt")).exists()
    }

    @Synchronized
    fun setSourceLanguage(langCode: String) {
        val targetScript = SupportedLanguage.fromCode(langCode).ocrScript
        if (targetScript != activeScript) {
            activeScript = targetScript
            previousCandidate = ""
            runCatching { recognizer?.close() }
            recognizer = null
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
        if (paddleRecSession != null && paddleDict.isNotEmpty()) return true
        val dir = File(context.filesDir, "models/paddle_ocr_multi")
        val recFile = File(dir, "rec.onnx")
        val dictFile = (listOf("dict.txt", "dictionary.txt").map { File(dir, it) }.firstOrNull { it.exists() } ?: File(dir, "dict.txt"))
        if (!recFile.exists() || !dictFile.exists()) return false

        return runCatching {
            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setCPUArenaAllocator(false)
            }
            paddleRecSession = env.createSession(recFile.absolutePath, opts)
            paddleDict = listOf("") + dictFile.readLines(Charsets.UTF_8) + listOf(" ")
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

        if (activeScript != OcrScript.CHINESE && hasPaddleOcrPack() && ensurePaddleLoaded()) {
            try {
                lastAnalyzedAt.set(now)
                val raw = imageProxy.toBitmap()
                val rotated = rotateBitmap(raw, imageProxy.imageInfo.rotationDegrees)
                if (rotated !== raw) raw.recycle()

                // Берём центральную полосу кадра для распознавания строки PaddleOCR
                val cropH = (rotated.height * 0.28f).toInt().coerceAtLeast(48)
                val cropY = ((rotated.height - cropH) / 2).coerceAtLeast(0)
                val cropped = Bitmap.createBitmap(rotated, 0, cropY, rotated.width, cropH)
                rotated.recycle()

                val recognized = runPaddleRec(cropped)
                cropped.recycle()
                if (recognized.length >= 2) {
                    emitStabilized(recognized)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "PaddleOCR frame failed", t)
            } finally {
                imageProxy.close()
            }
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        lastAnalyzedAt.set(now)
        val client = getOrCreateRecognizer()
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        client.process(inputImage)
            .addOnSuccessListener { visionText ->
                val filteredLines = visionText.textBlocks
                    .flatMap { it.lines }
                    .mapNotNull { line ->
                        val text = line.text.trim()
                        if (text.length < 2) return@mapNotNull null

                        val boxHeight = line.boundingBox?.height() ?: 0
                        if (boxHeight in 1 until MIN_LINE_HEIGHT_PX) return@mapNotNull null

                        val conf = line.confidence
                        if (conf > 0f && conf < MIN_LINE_CONFIDENCE) return@mapNotNull null

                        val nonSpaceCount = text.count { !it.isWhitespace() }.coerceAtLeast(1)
                        val letterCount = text.count { it.isLetter() }
                        if (letterCount == 0 || letterCount.toFloat() / nonSpaceCount < 0.5f) {
                            return@mapNotNull null
                        }
                        text
                    }

                val cleanText = filteredLines.joinToString("\n").trim()
                if (cleanText.length >= 2) {
                    emitStabilized(cleanText)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun runPaddleRec(bitmap: Bitmap): String {
        val session = paddleRecSession ?: return ""
        val scaled = Bitmap.createScaledBitmap(bitmap, PADDLE_REC_WIDTH, PADDLE_REC_HEIGHT, true)
        val pixels = IntArray(PADDLE_REC_WIDTH * PADDLE_REC_HEIGHT)
        scaled.getPixels(pixels, 0, PADDLE_REC_WIDTH, 0, 0, PADDLE_REC_WIDTH, PADDLE_REC_HEIGHT)
        if (scaled !== bitmap) scaled.recycle()

        val planeSize = PADDLE_REC_WIDTH * PADDLE_REC_HEIGHT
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
            longArrayOf(1L, 3L, PADDLE_REC_HEIGHT.toLong(), PADDLE_REC_WIDTH.toLong())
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
                        sb.append(paddleDict.getOrElse(bestIdx) { "" })
                    }
                    lastIdx = bestIdx
                }
                sb.toString().trim()
            }
        } finally {
            tensor.close()
        }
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