package com.lingua.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ml.OfflineTtsEngine
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.localization.SupportedUiLanguages
import com.lingua.ai.ui.viewmodel.LinguaViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: LinguaViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = strings.uiLanguageLabel,
            style = MaterialTheme.typography.titleMedium
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SupportedUiLanguages.forEach { lang ->
                FilterChip(
                    selected = settings.uiLanguage == lang.code,
                    onClick = { viewModel.setUiLanguage(lang.code) },
                    label = { Text(lang.nativeName) }
                )
            }
        }

        HorizontalDivider()

        Text(
            text = strings.defaultLanguagesTitle,
            style = MaterialTheme.typography.titleMedium
        )
        LanguagePairSelectorRow(
            sourceLang = settings.sourceLang,
            targetLang = settings.targetLang,
            languages = viewModel.supportedLanguages,
            onSelectSource = viewModel::setSourceLang,
            onSelectTarget = viewModel::setTargetLang,
            onSwap = viewModel::swapLanguages
        )

        HorizontalDivider()

        Text(
            text = strings.ttsSpeedTitle,
            style = MaterialTheme.typography.titleMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(
                selected = settings.ttsSpeed >= 0.9f,
                onClick = { viewModel.setTtsSpeed(OfflineTtsEngine.SPEED_NORMAL) },
                label = { Text(strings.ttsNormalChip) }
            )
            FilterChip(
                selected = settings.ttsSpeed < 0.9f,
                onClick = { viewModel.setTtsSpeed(OfflineTtsEngine.SPEED_SLOW) },
                label = { Text(strings.ttsSlowChip) }
            )
        }

        HorizontalDivider()

        SettingSwitchRow(
            title = strings.darkThemeTitle,
            subtitle = strings.darkThemeSubtitle,
            checked = settings.isDarkTheme,
            onCheckedChange = viewModel::setDarkTheme
        )
        SettingSwitchRow(
            title = strings.autoSpeakTitle,
            subtitle = strings.autoSpeakSubtitle,
            checked = settings.autoSpeakVoice,
            onCheckedChange = viewModel::setAutoSpeakVoice
        )
        SettingSwitchRow(
            title = strings.saveHistoryTitle,
            subtitle = strings.saveHistorySubtitle,
            checked = settings.saveHistory,
            onCheckedChange = viewModel::setSaveHistory
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}