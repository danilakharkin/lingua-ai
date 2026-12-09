package com.lingua.ai.ml

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

enum class AppMode {
    TEXT,
    VOICE,
    CAMERA_OCR,
    CAMERA_ASL,
    IDLE
}

enum class MemoryPressure {
    NORMAL,
    MODERATE,
    HIGH,
    CRITICAL
}

interface MemoryManagedEngine {
    val engineName: String
    val supportedModes: Set<AppMode>
    fun isModelLoaded(): Boolean
    fun unloadModel()
}

data class MemorySnapshot(
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val appHeapUsedMb: Long = 0L,
    val appHeapMaxMb: Long = 0L,
    val isLowMemory: Boolean = false,
    val pressure: MemoryPressure = MemoryPressure.NORMAL,
    val activeMode: AppMode = AppMode.TEXT,
    val loadedEngines: List<String> = emptyList()
)

@Singleton
class MemoryManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "LinguaMemoryManager"
        private const val TARGET_DEVICE_RAM_LIMIT_MB = 6144L
        private const val CRITICAL_FREE_RAM_MB = 650L
        private const val HIGH_PRESSURE_FREE_RAM_MB = 1100L
        private const val MODERATE_PRESSURE_FREE_RAM_MB = 1700L
    }

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    private val registeredEngines = CopyOnWriteArrayList<MemoryManagedEngine>()
    private var currentMode: AppMode = AppMode.TEXT

    private val _memoryState = MutableStateFlow(captureSnapshot())
    val memoryState: StateFlow<MemorySnapshot> = _memoryState.asStateFlow()

    fun registerEngine(engine: MemoryManagedEngine) {
        if (registeredEngines.none { it.engineName == engine.engineName }) {
            registeredEngines.add(engine)
            refreshSnapshot()
        }
    }

    @Synchronized
    fun onModeChanged(newMode: AppMode) {
        val previousMode = currentMode
        currentMode = newMode
        val snapshot = captureSnapshot()

        val shouldAggressivelyUnload =
            snapshot.isLowMemory ||
                snapshot.availableRamMb < HIGH_PRESSURE_FREE_RAM_MB ||
                snapshot.totalRamMb <= TARGET_DEVICE_RAM_LIMIT_MB

        if (previousMode != newMode || shouldAggressivelyUnload) {
            registeredEngines.forEach { engine ->
                val neededInNewMode = engine.supportedModes.contains(newMode)
                if (!neededInNewMode && engine.isModelLoaded()) {
                    Log.i(TAG, "Unloading ${engine.engineName} on mode switch: $previousMode -> $newMode")
                    runCatching { engine.unloadModel() }
                        .onFailure { Log.w(TAG, "Failed unloading ${engine.engineName}", it) }
                }
            }
        }

        if (snapshot.pressure == MemoryPressure.CRITICAL) {
            forceTrimInactiveEngines(keepMode = newMode)
        }

        refreshSnapshot()
    }

    @Synchronized
    fun ensureBudgetForEngine(targetEngineName: String): Boolean {
        val snapshot = captureSnapshot()
        if (snapshot.availableRamMb >= CRITICAL_FREE_RAM_MB && !snapshot.isLowMemory) {
            return true
        }

        Log.w(TAG, "Low RAM (${snapshot.availableRamMb} MB) before loading $targetEngineName. Trimming...")
        registeredEngines.forEach { engine ->
            if (engine.engineName != targetEngineName &&
                !engine.supportedModes.contains(currentMode) &&
                engine.isModelLoaded()
            ) {
                runCatching { engine.unloadModel() }
            }
        }
        System.gc()
        refreshSnapshot()
        return captureSnapshot().availableRamMb >= 350L
    }

    @Synchronized
    fun onSystemTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                forceTrimInactiveEngines(keepMode = AppMode.IDLE)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                forceTrimInactiveEngines(keepMode = currentMode)
            }
        }
        refreshSnapshot()
    }

    fun refreshSnapshot() {
        _memoryState.value = captureSnapshot()
    }

    private fun forceTrimInactiveEngines(keepMode: AppMode) {
        registeredEngines.forEach { engine ->
            val keep = keepMode != AppMode.IDLE && engine.supportedModes.contains(keepMode)
            if (!keep && engine.isModelLoaded()) {
                Log.w(TAG, "Memory trim: unloading ${engine.engineName}")
                runCatching { engine.unloadModel() }
            }
        }
    }

    private fun captureSnapshot(): MemorySnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)

        val runtime = Runtime.getRuntime()
        val heapUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val heapMaxMb = runtime.maxMemory() / (1024L * 1024L)

        val pressure = when {
            memInfo.lowMemory || availMb < CRITICAL_FREE_RAM_MB -> MemoryPressure.CRITICAL
            availMb < HIGH_PRESSURE_FREE_RAM_MB -> MemoryPressure.HIGH
            availMb < MODERATE_PRESSURE_FREE_RAM_MB -> MemoryPressure.MODERATE
            else -> MemoryPressure.NORMAL
        }

        val loaded = registeredEngines
            .filter { it.isModelLoaded() }
            .map { it.engineName }

        return MemorySnapshot(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            usedRamMb = usedMb,
            appHeapUsedMb = heapUsedMb,
            appHeapMaxMb = heapMaxMb,
            isLowMemory = memInfo.lowMemory,
            pressure = pressure,
            activeMode = currentMode,
            loadedEngines = loaded
        )
    }
}