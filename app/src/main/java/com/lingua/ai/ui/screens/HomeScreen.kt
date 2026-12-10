package com.lingua.ai.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ml.AppMode
import com.lingua.ai.ml.MemoryPressure
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.localization.SupportedUiLanguages
import com.lingua.ai.ui.viewmodel.LinguaViewModel

enum class LinguaTab(val title: String, val icon: ImageVector) {
    TEXT("Текст", Icons.Default.Translate),
    VOICE("Голос", Icons.Default.Mic),
    CAMERA("Камера", Icons.Default.CameraAlt),
    LEARN("Учёба", Icons.Default.School),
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
    var showLangMenu by rememberSaveable { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val memoryState by viewModel.memoryState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    val pulseTransition = rememberInfiniteTransition(label = "ramDotPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ramDotAlpha"
    )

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
                LinguaTab.LEARN, LinguaTab.MODELS, LinguaTab.HISTORY -> viewModel.onModeChanged(AppMode.IDLE)
            }
        }
    }

    val tabLabels = mapOf(
        LinguaTab.TEXT to strings.tabText,
        LinguaTab.VOICE to strings.tabVoice,
        LinguaTab.CAMERA to strings.tabCamera,
        LinguaTab.LEARN to strings.tabLearn,
        LinguaTab.MODELS to strings.tabModels,
        LinguaTab.HISTORY to strings.tabHistory
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (showSettings) strings.settingsTitle else "LINGUA AI",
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .alpha(dotAlpha)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = String.format(strings.ramFreeFormat, memoryState.availableRamMb),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            },
                            colors = AssistChipDefaults.assistChipColors(containerColor = ramColor)
                        )
                        Box {
                            IconButton(onClick = { showLangMenu = true }) {
                                Icon(Icons.Default.Language, contentDescription = strings.uiLanguageLabel)
                            }
                            DropdownMenu(
                                expanded = showLangMenu,
                                onDismissRequest = { showLangMenu = false }
                            ) {
                                SupportedUiLanguages.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (lang.code == settings.uiLanguage) "✓ ${lang.nativeName}" else lang.nativeName
                                            )
                                        },
                                        onClick = {
                                            viewModel.setUiLanguage(lang.code)
                                            showLangMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        if (!showSettings) {
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle)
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
                        val iconScale by animateFloatAsState(
                            targetValue = if (selectedTab == tab) 1.18f else 1f,
                            animationSpec = tween(220),
                            label = "tabScale"
                        )
                        val tabLabel = tabLabels[tab] ?: tab.title
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tabLabel,
                                    modifier = Modifier.scale(iconScale)
                                )
                            },
                            label = {
                                Text(
                                    text = tabLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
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
            AnimatedContent(
                targetState = if (showSettings) null else selectedTab,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 16 }) togetherWith fadeOut(tween(150))
                },
                label = "mainTabTransition"
            ) { currentTab ->
                if (currentTab == null) {
                    SettingsScreen(viewModel = viewModel)
                } else {
                    when (currentTab) {
                        LinguaTab.TEXT -> TextTranslateScreen(viewModel = viewModel)
                        LinguaTab.VOICE -> VoiceTranslateScreen(viewModel = viewModel)
                        LinguaTab.CAMERA -> CameraScreen(
                            viewModel = viewModel,
                            onNavigateToText = { selectedTab = LinguaTab.TEXT }
                        )
                        LinguaTab.LEARN -> LearnScreen()
                        LinguaTab.MODELS -> ModelsManagerScreen(viewModel = viewModel)
                        LinguaTab.HISTORY -> HistoryScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}