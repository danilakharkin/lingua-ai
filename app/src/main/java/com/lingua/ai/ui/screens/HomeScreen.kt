package com.lingua.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ml.AppMode
import com.lingua.ai.ml.MemoryPressure
import com.lingua.ai.ui.viewmodel.LinguaViewModel

enum class LinguaTab(val title: String, val icon: ImageVector) {
    TEXT("Текст", Icons.Default.Translate),
    VOICE("Голос", Icons.Default.Mic),
    CAMERA("Камера", Icons.Default.CameraAlt),
    MODELS("Модели", Icons.Default.CloudDownload),
    HISTORY("История", Icons.Default.History)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: LinguaViewModel = hiltViewModel()
) {
    var selectedTab by rememberSaveable { mutableStateOf(LinguaTab.TEXT) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val memoryState by viewModel.memoryState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    LaunchedEffect(selectedTab, showSettings) {
        if (showSettings) {
            viewModel.onModeChanged(AppMode.IDLE)
        } else {
            when (selectedTab) {
                LinguaTab.TEXT -> viewModel.onModeChanged(AppMode.TEXT)
                LinguaTab.VOICE -> viewModel.onModeChanged(AppMode.VOICE)
                LinguaTab.CAMERA -> viewModel.onModeChanged(AppMode.CAMERA_OCR)
                LinguaTab.MODELS, LinguaTab.HISTORY -> viewModel.onModeChanged(AppMode.IDLE)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (showSettings) "Настройки" else "LINGUA AI",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (showSettings) {
                        IconButton(onClick = { showSettings = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val ramColor = when (memoryState.pressure) {
                            MemoryPressure.CRITICAL -> MaterialTheme.colorScheme.errorContainer
                            MemoryPressure.HIGH -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                        AssistChip(
                            onClick = {
                                showSettings = false
                                selectedTab = LinguaTab.MODELS
                            },
                            label = {
                                Text(
                                    text = "${memoryState.availableRamMb} МБ свободно",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(containerColor = ramColor)
                        )
                        if (!showSettings) {
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Default.Settings, contentDescription = "Настройки")
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!showSettings) {
                NavigationBar {
                    LinguaTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = { Text(tab.title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showSettings) {
                SettingsScreen(viewModel = viewModel)
            } else {
                when (selectedTab) {
                    LinguaTab.TEXT -> TextTranslateScreen(viewModel = viewModel)
                    LinguaTab.VOICE -> VoiceTranslateScreen(viewModel = viewModel)
                    LinguaTab.CAMERA -> CameraScreen(
                        viewModel = viewModel,
                        onNavigateToText = { selectedTab = LinguaTab.TEXT }
                    )
                    LinguaTab.MODELS -> ModelsManagerScreen(viewModel = viewModel)
                    LinguaTab.HISTORY -> HistoryScreen(viewModel = viewModel)
                }
            }
        }
    }
}