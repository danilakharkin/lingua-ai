package com.lingua.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import com.lingua.ai.domain.SupportedLanguage
import com.lingua.ai.ui.viewmodel.VoiceSpeaker
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ml.OfflineTtsEngine
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.viewmodel.LinguaViewModel

@Composable
fun VoiceTranslateScreen(viewModel: LinguaViewModel) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val view = LocalView.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    DisposableEffect(speechState.isListening) {
        view.keepScreenOn = speechState.isListening
        onDispose { view.keepScreenOn = false }
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            viewModel.startVoiceListening()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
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

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (speechState.isListening) strings.listeningNow else strings.tapToSpeakDialog,
                    style = MaterialTheme.typography.titleMedium
                )
                if (speechState.isListening) {
                    val normalizedRms = (speechState.rmsEnergy / 2500f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { normalizedRms },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (speechState.partialText.isNotBlank()) {
                    Text(
                        text = speechState.partialText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                speechState.error?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val meLabel = SupportedLanguage.fromCode(settings.sourceLang).nativeName
                    val partnerLabel = SupportedLanguage.fromCode(settings.targetLang).nativeName

                    Button(
                        onClick = {
                            if (speechState.isListening) {
                                viewModel.stopVoiceListening()
                            } else if (hasAudioPermission) {
                                viewModel.startVoiceListening(VoiceSpeaker.ME)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = if (speechState.isListening && uiState.activeVoiceSpeaker == VoiceSpeaker.ME) {
                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        } else {
                            ButtonDefaults.buttonColors()
                        }
                    ) {
                        Icon(
                            if (speechState.isListening && uiState.activeVoiceSpeaker == VoiceSpeaker.ME) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null
                        )
                        Text(String.format(strings.speakerMeFormat, meLabel))
                    }

                    FilledTonalButton(
                        onClick = {
                            if (speechState.isListening) {
                                viewModel.stopVoiceListening()
                            } else if (hasAudioPermission) {
                                viewModel.startVoiceListening(VoiceSpeaker.PARTNER)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (speechState.isListening && uiState.activeVoiceSpeaker == VoiceSpeaker.PARTNER) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null
                        )
                        Text(String.format(strings.speakerPartnerFormat, partnerLabel))
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(uiState.voiceTurns, key = { it.id }) { turn ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        val who = if (turn.speaker == VoiceSpeaker.ME) strings.whoMe else strings.whoPartner
                        Text(
                            text = "$who (${turn.sourceLang.uppercase()}): ${turn.sourceText}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${turn.targetLang.uppercase()}: ${turn.translatedText}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(
                                    onClick = {
                                        viewModel.speak(
                                            turn.translatedText,
                                            turn.targetLang,
                                            OfflineTtsEngine.SPEED_NORMAL
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = "Озвучить")
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.speak(
                                            turn.translatedText,
                                            turn.targetLang,
                                            OfflineTtsEngine.SPEED_SLOW
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.SlowMotionVideo, contentDescription = "Медленно")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}