package com.lingua.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.lingua.ai.ui.viewmodel.LinguaViewModel

@Composable
fun SettingsScreen(viewModel: LinguaViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Языки по умолчанию",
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
            text = "Скорость синтеза речи (TTS)",
            style = MaterialTheme.typography.titleMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(
                selected = settings.ttsSpeed >= 0.9f,
                onClick = { viewModel.setTtsSpeed(OfflineTtsEngine.SPEED_NORMAL) },
                label = { Text("Обычная (1.0x)") }
            )
            FilterChip(
                selected = settings.ttsSpeed < 0.9f,
                onClick = { viewModel.setTtsSpeed(OfflineTtsEngine.SPEED_SLOW) },
                label = { Text("Медленная (0.65x)") }
            )
        }

        HorizontalDivider()

        SettingSwitchRow(
            title = "Тёмная тема",
            subtitle = "Снижает нагрузку на экран и батарею",
            checked = settings.isDarkTheme,
            onCheckedChange = viewModel::setDarkTheme
        )
        SettingSwitchRow(
            title = "Автоозвучка в голосовом диалоге",
            subtitle = "Автоматически произносить перевод после паузы VAD",
            checked = settings.autoSpeakVoice,
            onCheckedChange = viewModel::setAutoSpeakVoice
        )
        SettingSwitchRow(
            title = "Сохранять историю переводов",
            subtitle = "Локальная база Room (последние 100 записей)",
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