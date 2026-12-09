package com.lingua.ai.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.lingua.ai.data.local.db.LinguaDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

data class AslFrameResult(
    val landmarks: List<Pair<Float, Float>> = emptyList(),
    val detectedSymbol: String = "",
    val confidence: Float = 0f,
    val holdProgress: Float = 0f,
    val statusMessage: String? = null
)

@Singleton
class AslGestureAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val linguaDao: LinguaDao,
    private val memoryManager: MemoryManager
) : ImageAnalysis.Analyzer, MemoryManagedEngine {

    companion object {
        private const val TAG = "AslGestureAnalyzer"
        private const val LANDMARK_COUNT = 21
        private const val FEATURE_SIZE = LANDMARK_COUNT * 3
        private const val STABILIZATION_WINDOW = 5
        private const val TRAIL_WINDOW = 10
        private const val MIN_CONFIDENCE = 0.65f
        private const val REPEAT_COOLDOWN_MS = 950L
        private const val BUFFER_RESET_MS = 450L
        private const val RETRY_INIT_MS = 3000L

        private val ASL_LABELS = listOf(
            "A", "B", "C", "D", "E", "F", "G", "H", "I", "J",
            "K", "L", "M", "N", "O", "P", "Q", "R", "S", "T",
            "U", "V", "W", "X", "Y", "Z", "SPACE", "DELETE", "NOTHING"
        )
    }

    override val engineName: String = "ASL_MEDIAPIPE_TFLITE"
    override val supportedModes: Set<AppMode> = setOf(AppMode.CAMERA_ASL)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var handLandmarker: HandLandmarker? = null
    private var tfliteInterpreter: Interpreter? = null
    private val isInitializing = AtomicBoolean(false)
    private val lastInitAttemptAt = AtomicLong(0L)

    private val recentPredictions = ArrayDeque<String>(STABILIZATION_WINDOW)
    private val indexTipTrail = ArrayDeque<Pair<Float, Float>>(TRAIL_WINDOW)
    private val pinkyTipTrail = ArrayDeque<Pair<Float, Float>>(TRAIL_WINDOW)
    private var lastCommittedSymbol: String = ""
    private var lastCommittedAt: Long = 0L
    private var lastValidFrameAt: Long = 0L
    private var onStableSymbolListener: ((String) -> Unit)? = null

    private val _frameState = MutableStateFlow(AslFrameResult())
    val frameState: StateFlow<AslFrameResult> = _frameState.asStateFlow()

    init {
        memoryManager.registerEngine(this)
    }

    fun setOnStableSymbolListener(listener: (String) -> Unit) {
        onStableSymbolListener = listener
    }

    override fun isModelLoaded(): Boolean = handLandmarker != null || tfliteInterpreter != null

    override fun unloadModel() {
        runCatching { handLandmarker?.close() }
        runCatching { tfliteInterpreter?.close() }
        handLandmarker = null
        tfliteInterpreter = null
        lastInitAttemptAt.set(0L)
        recentPredictions.clear()
        indexTipTrail.clear()
        pinkyTipTrail.clear()
        _frameState.value = AslFrameResult()
        Log.i(TAG, "ASL MediaPipe + TFLite unloaded")
    }

    override fun analyze(imageProxy: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            if (handLandmarker == null &&
                !isInitializing.get() &&
                (now - lastInitAttemptAt.get()) > RETRY_INIT_MS
            ) {
                lastInitAttemptAt.set(now)
                scope.launch { initializeModelsIfAvailable() }
            }

            val landmarker = handLandmarker
            if (landmarker == null) {
                _frameState.value = AslFrameResult(
                    statusMessage = "Скачайте пакет ASL (Жесты) в Менеджере моделей"
                )
                return
            }

            val bitmap = imageProxy.toBitmap()
            val rotated = rotateBitmap(bitmap, imageProxy.imageInfo.rotationDegrees)
            if (rotated !== bitmap) bitmap.recycle()

            val mpImage = BitmapImageBuilder(rotated).build()
            val result = landmarker.detect(mpImage)
            rotated.recycle()

            val firstHand = result.landmarks().firstOrNull()
            if (firstHand == null || firstHand.size < LANDMARK_COUNT) {
                recentPredictions.clear()
                indexTipTrail.clear()
                pinkyTipTrail.clear()
                _frameState.value = AslFrameResult(landmarks = emptyList())
                return
            }

            if (indexTipTrail.size >= TRAIL_WINDOW) indexTipTrail.removeFirst()
            indexTipTrail.addLast(firstHand[8].x() to firstHand[8].y())
            if (pinkyTipTrail.size >= TRAIL_WINDOW) pinkyTipTrail.removeFirst()
            pinkyTipTrail.addLast(firstHand[20].x() to firstHand[20].y())

            val points2d = firstHand.map { it.x() to it.y() }
            val (predicted, bestConf) = classifyHand(firstHand)

            var progress = 0f
            if (bestConf >= MIN_CONFIDENCE && predicted != "NOTHING") {
                lastValidFrameAt = now
                if (recentPredictions.size >= STABILIZATION_WINDOW) {
                    recentPredictions.removeFirst()
                }
                recentPredictions.addLast(predicted)

                val majorityCount = recentPredictions.count { it == predicted }
                progress = (majorityCount.toFloat() / STABILIZATION_WINDOW).coerceIn(0f, 1f)
                if (recentPredictions.size == STABILIZATION_WINDOW &&
                    majorityCount >= STABILIZATION_WINDOW - 1 &&
                    (predicted != lastCommittedSymbol || (now - lastCommittedAt) > REPEAT_COOLDOWN_MS)
                ) {
                    lastCommittedSymbol = predicted
                    lastCommittedAt = now
                    recentPredictions.clear()
                    progress = 1f
                    onStableSymbolListener?.invoke(predicted)
                }
            } else if (now - lastValidFrameAt > BUFFER_RESET_MS) {
                recentPredictions.clear()
            }

            _frameState.value = AslFrameResult(
                landmarks = points2d,
                detectedSymbol = if (bestConf >= MIN_CONFIDENCE) predicted else "",
                confidence = bestConf,
                holdProgress = progress
            )
        } catch (t: Throwable) {
            Log.e(TAG, "ASL analyze error", t)
        } finally {
            imageProxy.close()
        }
    }

    private fun classifyHand(lm: List<NormalizedLandmark>): Pair<String, Float> {
        val interpreter = tfliteInterpreter
        if (interpreter != null) {
            val wrist = lm[0]
            val shifted = FloatArray(FEATURE_SIZE)
            var maxDist = 1e-5f
            for (i in 0 until LANDMARK_COUNT) {
                val dx = lm[i].x() - wrist.x()
                val dy = lm[i].y() - wrist.y()
                val dz = lm[i].z() - wrist.z()
                shifted[i * 3] = dx
                shifted[i * 3 + 1] = dy
                shifted[i * 3 + 2] = dz
                val dist = sqrt(dx * dx + dy * dy + dz * dz)
                if (dist > maxDist) maxDist = dist
            }
            for (i in shifted.indices) shifted[i] /= maxDist

            val inputBuffer = ByteBuffer.allocateDirect(FEATURE_SIZE * 4).apply {
                order(ByteOrder.nativeOrder())
                for (v in shifted) putFloat(v)
                rewind()
            }
            val outputProbs = Array(1) { FloatArray(ASL_LABELS.size) }
            interpreter.run(inputBuffer, outputProbs)

            val probs = outputProbs[0]
            var bestIdx = 0
            var bestConf = 0f
            for (i in probs.indices) {
                if (probs[i] > bestConf) {
                    bestConf = probs[i]
                    bestIdx = i
                }
            }
            return ASL_LABELS[bestIdx] to bestConf
        }

        val palm = dist2d(lm[0], lm[9]).coerceAtLeast(1e-4f)

        val indexAngle = angleDeg(lm[5], lm[6], lm[8])
        val middleAngle = angleDeg(lm[9], lm[10], lm[12])
        val ringAngle = angleDeg(lm[13], lm[14], lm[16])
        val pinkyAngle = angleDeg(lm[17], lm[18], lm[20])
        val thumbAngle = angleDeg(lm[2], lm[3], lm[4])

        val indexStraight = indexAngle > 152f
        val middleStraight = middleAngle > 152f
        val ringStraight = ringAngle > 152f
        val pinkyStraight = pinkyAngle > 152f

        val indexCurved = indexAngle in 90f..152f
        val middleCurved = middleAngle in 90f..152f
        val ringCurved = ringAngle in 90f..152f
        val pinkyCurved = pinkyAngle in 90f..152f

        val indexClosed = indexAngle < 95f
        val middleClosed = middleAngle < 95f
        val ringClosed = ringAngle < 95f
        val pinkyClosed = pinkyAngle < 95f

        val thumbOut = dist2d(lm[4], lm[13]) > palm * 0.78f && thumbAngle > 130f
        val thumbTuckedAcross = dist2d(lm[4], lm[13]) < palm * 0.65f || dist2d(lm[4], lm[9]) < palm * 0.55f
        val thumbIndexDist = dist2d(lm[4], lm[8]) / palm
        val thumbMiddleDist = dist2d(lm[4], lm[12]) / palm
        val thumbMiddlePipDist = dist2d(lm[4], lm[10]) / palm
        val indexMiddleDist = dist2d(lm[8], lm[12]) / palm
        val ringPinkyDist = dist2d(lm[16], lm[20]) / palm

        // Направления пальцев (как на таблице: G/H вбок, P средний вниз, Q указательный+большой вниз)
        val idxDx = lm[8].x() - lm[5].x()
        val idxDy = lm[8].y() - lm[5].y()
        val midDy = lm[12].y() - lm[9].y()
        val pointingHorizontal = abs(idxDx) > abs(idxDy) * 1.25f
        val indexPointingDown = idxDy > palm * 0.35f
        val middlePointingDown = midDy > palm * 0.25f
        val thumbPointingDown = (lm[4].y() - lm[2].y()) > palm * 0.20f

        // Скрещены ли указательный и средний (буква R)
        val mcpSign = lm[5].x() - lm[9].x()
        val tipSign = lm[8].x() - lm[12].x()
        val fingersCrossed = (mcpSign * tipSign) < 0f && indexMiddleDist < 0.35f

        // Траектория для динамических букв Z и J
        val indexZigZag = trailSpanX(indexTipTrail) > palm * 0.45f && trailSpanY(indexTipTrail) > palm * 0.15f
        val pinkyHookMove = trailSpanX(pinkyTipTrail) > palm * 0.30f && trailSpanY(pinkyTipTrail) > palm * 0.30f

        val gesture = when {
            // P и Q (направлены вниз, как на схеме)
            indexStraight && middlePointingDown && !ringStraight && !pinkyStraight -> "P"
            indexPointingDown && thumbPointingDown && !middleStraight && !ringStraight -> "Q"

            // G и H (направлены горизонтально вбок)
            pointingHorizontal && indexStraight && middleStraight && !ringStraight && !pinkyStraight -> "H"
            pointingHorizontal && indexStraight && !middleStraight && !ringStraight && !pinkyStraight -> "G"

            // O и C (изогнутые пальцы)
            !indexStraight && !middleStraight && !ringStraight && !pinkyStraight &&
                (indexCurved || middleCurved) && thumbIndexDist < 0.48f -> "O"
            indexCurved && middleCurved && ringCurved && pinkyCurved &&
                thumbIndexDist in 0.48f..1.20f -> "C"

            // B (пальцы вместе, большой прижат к ладони) и SPACE (раскрытая ладонь)
            indexStraight && middleStraight && ringStraight && pinkyStraight &&
                thumbTuckedAcross && indexMiddleDist < 0.30f -> "B"
            indexStraight && middleStraight && ringStraight && pinkyStraight &&
                thumbOut && (indexMiddleDist >= 0.24f || ringPinkyDist >= 0.24f) -> "SPACE"

            // F (указательный + большой в кольце, 3 пальца вверх)
            thumbIndexDist < 0.38f && middleStraight && ringStraight && pinkyStraight -> "F"

            // W (3 пальца вверх)
            indexStraight && middleStraight && ringStraight && !pinkyStraight -> "W"

            // R, K, U, V (указательный и средний вверх)
            indexStraight && middleStraight && !ringStraight && !pinkyStraight -> when {
                fingersCrossed -> "R"
                thumbMiddlePipDist < 0.42f && lm[4].y() < lm[5].y() -> "K"
                indexMiddleDist < 0.28f -> "U"
                else -> "V"
            }

            // L, Z, D, X (указательный)
            indexStraight && !middleStraight && !ringStraight && !pinkyStraight -> when {
                thumbOut && thumbIndexDist > 0.72f -> "L"
                indexZigZag -> "Z"
                thumbMiddleDist < 0.52f -> "D"
                else -> "D"
            }
            !indexStraight && indexAngle in 65f..135f && middleClosed && ringClosed && pinkyClosed -> "X"

            // Y, J, I (мизинец вверх)
            !indexStraight && !middleStraight && !ringStraight && pinkyStraight -> when {
                thumbOut -> "Y"
                pinkyHookMove || abs(lm[20].x() - lm[17].x()) > palm * 0.35f -> "J"
                else -> "I"
            }

            // Кулак: A, E, M, N, T, S
            !indexStraight && !middleStraight && !ringStraight && !pinkyStraight -> {
                val thumbOnSide = lm[4].y() < lm[6].y() && abs(lm[4].x() - lm[5].x()) > palm * 0.22f
                val thumbUnderThree = dist2d(lm[4], lm[18]) < palm * 0.45f ||
                    isBetweenX(lm[4].x(), lm[13].x(), lm[17].x())
                val thumbUnderTwo = dist2d(lm[4], lm[14]) < palm * 0.42f ||
                    isBetweenX(lm[4].x(), lm[9].x(), lm[13].x())
                val thumbBetweenIndexMiddle = dist2d(lm[4], lm[6]) < palm * 0.38f &&
                    isBetweenX(lm[4].x(), lm[5].x(), lm[9].x())
                val fingersHoveringAboveThumb = lm[8].y() < lm[4].y() &&
                    lm[12].y() < lm[4].y() && !indexClosed && !middleClosed

                when {
                    fingersHoveringAboveThumb -> "E"
                    thumbOnSide -> "A"
                    thumbUnderThree -> "M"
                    thumbUnderTwo -> "N"
                    thumbBetweenIndexMiddle -> "T"
                    else -> "S"
                }
            }

            else -> "NOTHING"
        }

        return gesture to if (gesture == "NOTHING") 0.3f else 0.87f
    }

    private fun isBetweenX(x: Float, a: Float, b: Float): Boolean {
        val minX = minOf(a, b)
        val maxX = maxOf(a, b)
        return x in minX..maxX
    }

    private fun trailSpanX(trail: ArrayDeque<Pair<Float, Float>>): Float {
        if (trail.size < 4) return 0f
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        trail.forEach { (x, _) ->
            if (x < minX) minX = x
            if (x > maxX) maxX = x
        }
        return maxX - minX
    }

    private fun trailSpanY(trail: ArrayDeque<Pair<Float, Float>>): Float {
        if (trail.size < 4) return 0f
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE
        trail.forEach { (_, y) ->
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        return maxY - minY
    }

    private fun angleDeg(
        a: NormalizedLandmark,
        b: NormalizedLandmark,
        c: NormalizedLandmark
    ): Float {
        val v1x = a.x() - b.x()
        val v1y = a.y() - b.y()
        val v1z = a.z() - b.z()
        val v2x = c.x() - b.x()
        val v2y = c.y() - b.y()
        val v2z = c.z() - b.z()
        val mag1 = sqrt(v1x * v1x + v1y * v1y + v1z * v1z).coerceAtLeast(1e-5f)
        val mag2 = sqrt(v2x * v2x + v2y * v2y + v2z * v2z).coerceAtLeast(1e-5f)
        val cos = ((v1x * v2x + v1y * v2y + v1z * v2z) / (mag1 * mag2)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos.toDouble())).toFloat()
    }

    private fun dist2d(a: NormalizedLandmark, b: NormalizedLandmark): Float {
        val dx = a.x() - b.x()
        val dy = a.y() - b.y()
        return sqrt(dx * dx + dy * dy)
    }

    private suspend fun initializeModelsIfAvailable() {
        if (!isInitializing.compareAndSet(false, true)) return
        try {
            if (!memoryManager.ensureBudgetForEngine(engineName)) return

            val aslRecord = linguaDao.getDownloadedAslModel()
            val modelDir = if (aslRecord != null && aslRecord.localPath.isNotBlank()) {
                File(aslRecord.localPath)
            } else {
                File(context.filesDir, "models/asl_bundle")
            }

            val taskFile = File(modelDir, "hand_landmarker.task")
            if (!taskFile.exists()) {
                Log.w(TAG, "hand_landmarker.task missing in ${modelDir.absolutePath}")
                return
            }

            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(taskFile.absolutePath)
                .build()
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setRunningMode(RunningMode.IMAGE)
                .build()

            handLandmarker = HandLandmarker.createFromOptions(context, options)

            val tfliteFile = File(modelDir, "asl_classifier.tflite")
            if (tfliteFile.exists()) {
                tfliteInterpreter = Interpreter(
                    mapFile(tfliteFile),
                    Interpreter.Options().setNumThreads(2)
                )
            }

            memoryManager.refreshSnapshot()
            Log.i(TAG, "ASL HandLandmarker loaded (tflite=${tfliteInterpreter != null})")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load ASL models", t)
            unloadModel()
        } finally {
            isInitializing.set(false)
        }
    }

    private fun mapFile(file: File): MappedByteBuffer {
        FileInputStream(file).use { fis ->
            val channel = fis.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, 0L, channel.size())
        }
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return source
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}