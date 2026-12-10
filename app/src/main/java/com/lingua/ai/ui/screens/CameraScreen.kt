package com.lingua.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.platform.LocalView
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ml.AppMode
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.viewmodel.LinguaViewModel
import java.util.concurrent.Executors

enum class CameraModeTab(val label: String) {
    OCR("OCR Текст"),
    ASL("ASL Жесты")
}

private val HAND_CONNECTIONS = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,
    0 to 5, 5 to 6, 6 to 7, 7 to 8,
    5 to 9, 9 to 10, 10 to 11, 11 to 12,
    9 to 13, 13 to 14, 14 to 15, 15 to 16,
    13 to 17, 17 to 18, 18 to 19, 19 to 20, 0 to 17
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(
    viewModel: LinguaViewModel,
    onNavigateToText: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val aslFrame by viewModel.aslFrameState.collectAsStateWithLifecycle()

    var activeMode by remember { mutableStateOf(CameraModeTab.OCR) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var isTorchOn by remember { mutableStateOf(false) }
    var isOcrPaused by remember { mutableStateOf(false) }
    var showAslGuide by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(activeMode) {
        useFrontCamera = activeMode == CameraModeTab.ASL
        isTorchOn = false
        isOcrPaused = false
        viewModel.cameraOcrAnalyzer.setPaused(false)
        viewModel.onModeChanged(
            if (activeMode == CameraModeTab.OCR) AppMode.CAMERA_OCR else AppMode.CAMERA_ASL
        )
    }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            CameraModeTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = activeMode == tab,
                    onClick = { activeMode = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = CameraModeTab.entries.size
                    )
                ) {
                    Text(tab.label)
                }
            }
        }

        if (!hasCameraPermission) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text(strings.grantCameraBtn)
                }
            }
            return
        }

        Box(modifier = Modifier.weight(1f)) {
            val previewView = remember {
                PreviewView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            }

            DisposableEffect(activeMode, useFrontCamera, lifecycleOwner) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val listener = Runnable {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    val targetSize = if (activeMode == CameraModeTab.OCR) {
                        Size(720, 1280)
                    } else {
                        Size(480, 640)
                    }
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setTargetResolution(targetSize)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .apply {
                            val analyzer = if (activeMode == CameraModeTab.OCR) {
                                viewModel.cameraOcrAnalyzer
                            } else {
                                viewModel.aslGestureAnalyzer
                            }
                            setAnalyzer(cameraExecutor, analyzer)
                        }

                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    runCatching {
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            imageAnalysis
                        )
                        boundCamera = camera
                        if (camera.cameraInfo.hasFlashUnit()) {
                            camera.cameraControl.enableTorch(isTorchOn)
                        }
                    }
                }
                cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                onDispose {
                    runCatching {
                        boundCamera?.cameraControl?.enableTorch(false)
                        boundCamera = null
                        cameraProviderFuture.get().unbindAll()
                    }
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeMode == CameraModeTab.ASL) {
                    FilledTonalIconButton(onClick = { showAslGuide = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Шпаргалка жестов ASL"
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = {
                        isTorchOn = false
                        useFrontCamera = !useFrontCamera
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = "Переключить камеру"
                    )
                }

                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                    FilledTonalIconButton(
                        onClick = {
                            val next = !isTorchOn
                            isTorchOn = next
                            boundCamera?.cameraControl?.enableTorch(next)
                        }
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = if (isTorchOn) "Выключить вспышку" else "Включить вспышку"
                        )
                    }
                }
            }

            // Отрисовка скелета кисти (21 точка MediaPipe) в режиме ASL
            if (activeMode == CameraModeTab.ASL && aslFrame.landmarks.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pts = aslFrame.landmarks.map { (nx, ny) ->
                        val mirroredX = if (useFrontCamera) 1f - nx else nx
                        Offset(mirroredX * size.width, ny * size.height)
                    }
                    HAND_CONNECTIONS.forEach { (startIdx, endIdx) ->
                        if (startIdx < pts.size && endIdx < pts.size) {
                            drawLine(
                                color = Color(0xFF00E5FF),
                                start = pts[startIdx],
                                end = pts[endIdx],
                                strokeWidth = 5f
                            )
                        }
                    }
                    pts.forEachIndexed { index, pt ->
                        drawCircle(
                            color = if (index == 0) Color(0xFFFF5252) else Color(0xFF76FF03),
                            radius = if (index == 0) 10f else 7f,
                            center = pt
                        )
                    }
                }
            }

            // Нижняя панель результатов
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            ) {
                if (activeMode == CameraModeTab.OCR) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = uiState.ocrDetectedText.ifBlank { strings.cameraHintOcr },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3
                        )
                        if (uiState.ocrTranslatedText.isNotBlank()) {
                            Text(
                                text = uiState.ocrTranslatedText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = {
                                    isOcrPaused = !isOcrPaused
                                    viewModel.cameraOcrAnalyzer.setPaused(isOcrPaused)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isOcrPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = if (isOcrPaused) "Продолжить OCR" else "Пауза OCR"
                                )
                            }
                            Button(
                                onClick = {
                                    viewModel.sendOcrToTextAndTranslate()
                                    onNavigateToText()
                                },
                                enabled = uiState.ocrDetectedText.isNotBlank()
                            ) {
                                Icon(Icons.Default.Translate, contentDescription = null)
                                Text(" " + strings.translateBtn)
                            }
                            IconButton(
                                onClick = {
                                    viewModel.speak(uiState.ocrTranslatedText, settings.targetLang)
                                },
                                enabled = uiState.ocrTranslatedText.isNotBlank()
                            ) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "Озвучить")
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        aslFrame.statusMessage?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (aslFrame.detectedSymbol.isNotBlank()) {
                            Text(
                                text = String.format(strings.gestureFormat, aslFrame.detectedSymbol, (aslFrame.confidence * 100).toInt()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { aslFrame.holdProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (uiState.aslSuggestions.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                uiState.aslSuggestions.forEach { word ->
                                    SuggestionChip(
                                        onClick = { viewModel.selectAslSuggestion(word) },
                                        label = { Text(word) }
                                    )
                                }
                            }
                        }
                        Text(
                            text = uiState.aslAccumulatedText.ifBlank { strings.cameraHintAsl },
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (uiState.aslTranslatedText.isNotBlank()) {
                            Text(
                                text = uiState.aslTranslatedText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = viewModel::appendAslSpace) {
                                Icon(Icons.Default.SpaceBar, contentDescription = "Пробел")
                            }
                            IconButton(onClick = viewModel::backspaceAslText) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Удалить символ")
                            }
                            IconButton(onClick = viewModel::clearAslText) {
                                Icon(Icons.Default.Delete, contentDescription = "Очистить")
                            }
                            Button(
                                onClick = {
                                    viewModel.sendAslToTextAndTranslate()
                                    onNavigateToText()
                                },
                                enabled = uiState.aslAccumulatedText.isNotBlank()
                            ) {
                                Text(strings.translateBtn)
                            }
                            IconButton(
                                onClick = {
                                    viewModel.speak(uiState.aslTranslatedText, settings.targetLang)
                                },
                                enabled = uiState.aslTranslatedText.isNotBlank()
                            ) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "Озвучить")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAslGuide) {
        val aslHints = listOf(
            "A" to "Кулак, большой палец прямой сбоку",
            "B" to "4 пальца прямо вверх вместе, большой прижат к ладони",
            "C" to "Пальцы согнуты полукругом в форме буквы C",
            "D" to "Указательный вверх, остальные в кольце с большим",
            "E" to "Пальцы согнуты над горизонтально прижатым большим",
            "F" to "Указательный и большой в кольце, 3 пальца вверх",
            "G" to "Указательный и большой направлены горизонтально вбок",
            "H" to "Указательный и средний направлены горизонтально вбок",
            "I" to "Только мизинец вверх, остальные сжаты в кулак",
            "J" to "Мизинец вверх + плавное движение дугой вниз-вбок",
            "K" to "Указательный и средний вверх, большой между ними",
            "L" to "Указательный вверх + большой вбок (угол 90°)",
            "M" to "Кулак, большой палец под тремя пальцами",
            "N" to "Кулак, большой палец под двумя пальцами",
            "O" to "Все пальцы согнуты в кольцо с большим пальцем",
            "P" to "Указательный вперёд, средний смотрит вниз",
            "Q" to "Указательный и большой направлены вниз",
            "R" to "Указательный и средний вверх и скрещены",
            "S" to "Плотный кулак, большой палец поперёк спереди",
            "T" to "Кулак, большой между указательным и средним",
            "U" to "Указательный и средний вверх и сомкнуты",
            "V" to "Указательный и средний вверх и разведены (знак Victory)",
            "W" to "Указательный, средний и безымянный вверх",
            "X" to "Указательный согнут крючком, остальные сжаты",
            "Y" to "Большой и мизинец в стороны («шака»)",
            "Z" to "Указательным пальцем нарисовать Z в воздухе",
            "SPACE" to "Полностью раскрытая ладонь с разведёнными пальцами"
        )
        ModalBottomSheet(onDismissRequest = { showAslGuide = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = strings.aslCheatsheetTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(aslHints) { (letter, hint) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}