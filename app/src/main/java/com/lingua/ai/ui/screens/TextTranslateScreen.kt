package com.lingua.ai.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.domain.SupportedLanguage
import com.lingua.ai.ml.OfflineTtsEngine
import com.lingua.ai.ui.viewmodel.LanguageOption
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.viewmodel.LinguaViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TextTranslateScreen(viewModel: LinguaViewModel) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsAvailability.collectAsStateWithLifecycle()

    val sourceLanguage = SupportedLanguage.fromCode(settings.sourceLang)
    val targetLanguage = SupportedLanguage.fromCode(settings.targetLang)
    val inputDirection = if (sourceLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val outputDirection = if (targetLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LanguagePairSelectorRow(
            sourceLang = settings.sourceLang,
            targetLang = settings.targetLang,
            languages = viewModel.supportedLanguages,
            onSelectSource = viewModel::setSourceLang,
            onSelectTarget = viewModel::setTargetLang,
            onSwap = viewModel::swapLanguages
        )

        ttsStatus.warningMessage?.let { warning ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null)
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                            }
                        }
                    ) {
                        Text(strings.installBtn)
                    }
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides inputDirection) {
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = viewModel::updateInputText,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                label = { Text(String.format(strings.enterTextFormat, sourceLanguage.nativeName)) },
                trailingIcon = {
                    if (uiState.inputText.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateInputText("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Очистить")
                        }
                    }
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = viewModel::translateCurrentText,
                enabled = uiState.inputText.isNotBlank() && !uiState.isTranslating,
                modifier = Modifier.weight(1f)
            ) {
                if (uiState.isTranslating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(strings.translateBtn)
                }
            }

            OutlinedButton(
                onClick = { viewModel.speak(uiState.inputText, settings.sourceLang) },
                enabled = uiState.inputText.isNotBlank()
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = "Озвучить оригинал")
            }
        }

        if (uiState.translatedText.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides outputDirection) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(strings.translationMsFormat, uiState.inferenceTimeMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row {
                                IconButton(
                                    onClick = {
                                        viewModel.speak(
                                            uiState.translatedText,
                                            settings.targetLang,
                                            OfflineTtsEngine.SPEED_NORMAL
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = "Озвучить 1.0x")
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.speak(
                                            uiState.translatedText,
                                            settings.targetLang,
                                            OfflineTtsEngine.SPEED_SLOW
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.SlowMotionVideo, contentDescription = "Медленно 0.65x")
                                }
                            }
                        }

                        Text(
                            text = uiState.translatedText,
                            style = MaterialTheme.typography.titleMedium
                        )

                        if (uiState.wordBreakdown.isNotEmpty()) {
                            Text(
                                text = strings.tapWordBreakdown,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                uiState.wordBreakdown.forEach { item ->
                                    InputChip(
                                        selected = false,
                                        onClick = { viewModel.onWordClicked(item) },
                                        label = { Text(item.translatedWord) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedWord = uiState.selectedWord
    if (selectedWord != null) {
        ModalBottomSheet(onDismissRequest = viewModel::dismissWordSheet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.wordBreakdownTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = selectedWord.sourceWord,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (selectedWord.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Text(
                        text = selectedWord.translatedWord,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(
                        onClick = {
                            viewModel.speak(
                                selectedWord.translatedWord,
                                selectedWord.targetLang,
                                OfflineTtsEngine.SPEED_NORMAL
                            )
                        }
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.speakNormalBtn)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.speak(
                                selectedWord.translatedWord,
                                selectedWord.targetLang,
                                OfflineTtsEngine.SPEED_SLOW
                            )
                        }
                    ) {
                        Icon(Icons.Default.SlowMotionVideo, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(strings.speakSlowBtn)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun LanguagePairSelectorRow(
    sourceLang: String,
    targetLang: String,
    languages: List<LanguageOption>,
    onSelectSource: (String) -> Unit,
    onSelectTarget: (String) -> Unit,
    onSwap: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LanguageDropdown(
            selectedCode = sourceLang,
            languages = languages,
            onSelect = onSelectSource,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSwap) {
            Icon(Icons.Default.SwapHoriz, contentDescription = "Поменять языки")
        }
        LanguageDropdown(
            selectedCode = targetLang,
            languages = languages,
            onSelect = onSelectTarget,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LanguageDropdown(
    selectedCode: String,
    languages: List<LanguageOption>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = languages.firstOrNull { it.code == selectedCode }?.label ?: selectedCode

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(currentLabel)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            languages.forEach { lang ->
                DropdownMenuItem(
                    text = { Text("${lang.label} (${lang.code})") },
                    onClick = {
                        onSelect(lang.code)
                        expanded = false
                    }
                )
            }
        }
    }
}