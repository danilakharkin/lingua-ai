package com.lingua.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.viewmodel.LinguaViewModel

@Composable
fun ModelsManagerScreen(viewModel: LinguaViewModel) {
    val strings = LocalAppStrings.current
    val models by viewModel.models.collectAsStateWithLifecycle()
    val memory by viewModel.memoryState.collectAsStateWithLifecycle()
    val diskUsageMb by viewModel.modelsDiskUsageMb.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null)
                        Text(
                            text = strings.ramControlTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = String.format(strings.ramDetailsFormat, memory.availableRamMb, memory.totalRamMb, memory.pressure.name),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = String.format(strings.heapDetailsFormat, memory.appHeapUsedMb, memory.appHeapMaxMb),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Активные ML-движки: ${
                            if (memory.loadedEngines.isEmpty()) strings.enginesNone else memory.loadedEngines.joinToString(", ")
                        }",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = String.format(strings.diskUsageFormat, diskUsageMb),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::scanLocalModels) {
                            Text(strings.scanLocalBtn)
                        }
                        OutlinedButton(onClick = viewModel::clearDownloadCache) {
                            Text(strings.clearCacheBtn)
                        }
                    }
                }
            }
        }

        items(models, key = { it.modelId }) { model ->
            val sizeMb = (model.sizeBytes / (1024L * 1024L)).coerceAtLeast(1L)
            val isDownloading = !model.isDownloaded && model.downloadProgress in 1..99

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = model.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${model.modelType.name} • ~$sizeMb МБ • v${model.version}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        when {
                            model.isDownloaded -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Загружено",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(onClick = { viewModel.deleteDownloadedModel(model) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Удалить модель")
                                    }
                                }
                            }
                            isDownloading -> {
                                IconButton(onClick = { viewModel.cancelModelDownload(model.modelId) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Отменить")
                                }
                            }
                            else -> {
                                IconButton(onClick = { viewModel.enqueueModelDownload(model) }) {
                                    Icon(Icons.Default.Download, contentDescription = "Скачать")
                                }
                            }
                        }
                    }

                    if (isDownloading) {
                        LinearProgressIndicator(
                            progress = { model.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = String.format(strings.downloadProgressFormat, model.downloadProgress),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}