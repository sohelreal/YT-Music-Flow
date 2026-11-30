package com.musicflow.app.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.AppThemeMode
import com.musicflow.app.player.MusicPlayerController
import com.musicflow.app.ui.components.EqualizerDialog
import com.musicflow.app.utilities.LocaleHelper
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    playerController: MusicPlayerController
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val playbackState by playerController.playbackState.collectAsStateWithLifecycle()
    val eqState by playerController.equalizerManager.state.collectAsStateWithLifecycle()

    var apiKeyDraft by remember(prefs.customYouTubeApiKey) { mutableStateOf(prefs.customYouTubeApiKey) }
    var showEqualizer by remember { mutableStateOf(false) }

    if (showEqualizer) {
        EqualizerDialog(
            state = eqState,
            audioSessionId = playbackState.audioSessionId,
            onToggleEnabled = { playerController.equalizerManager.setEnabled(it) },
            onSelectPreset = { playerController.equalizerManager.usePreset(it) },
            onBandLevelChange = { idx, level -> playerController.equalizerManager.setBandLevel(idx, level) },
            onDismiss = { showEqualizer = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(text = "Settings", style = MaterialTheme.typography.headlineMedium) }

        if (statusMsg != null) {
            item {
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(statusMsg.orEmpty(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = viewModel::dismissStatusMessage) { Text("OK") }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Appearance & Theme") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(selected = prefs.themeMode == mode, onClick = { viewModel.setThemeMode(mode) }, label = { Text(mode.label) })
                    }
                }
            }
        }

        item {
            SettingsCard(title = "App Language") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LocaleHelper.supportedAppLocales.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (tag, label) ->
                                FilterChip(selected = prefs.appLanguage == tag, onClick = { viewModel.setAppLanguage(tag) }, label = { Text(label) })
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Audio & Playback") {
                ToggleRow("Gapless Playback", "Seamless track transitions using Media3 ExoPlayer", prefs.gaplessPlayback, viewModel::setGaplessPlayback)
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "Smooth Crossfade Transition: ${if (prefs.crossfadeSeconds == 0) "Off (Pure Gapless)" else "${prefs.crossfadeSeconds}s"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(value = prefs.crossfadeSeconds.toFloat(), onValueChange = { viewModel.setCrossfadeSeconds(it.roundToInt()) }, valueRange = 0f..8f, steps = 7)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showEqualizer = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Equalizer")
                    }
                    OutlinedButton(
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Cast, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cast / Output")
                    }
                }
            }
        }

        item {
            SettingsCard(title = "YouTube Data API v3 Configuration") {
                val statusLabel = when {
                    prefs.customYouTubeApiKey.isNotBlank() -> "Status: Custom key configured on device"
                    viewModel.hasBuildConfigKey -> "Status: Key configured at build time"
                    else -> "Status: Not configured (local offline music still works)"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(statusLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text("Personal YouTube Data API v3 Key (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.saveCustomYouTubeApiKey(apiKeyDraft) }) { Text("Save Key") }
                    if (prefs.customYouTubeApiKey.isNotBlank()) {
                        OutlinedButton(onClick = { apiKeyDraft = ""; viewModel.saveCustomYouTubeApiKey("") }) { Text("Clear") }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Keys are stored privately on your device only. See API_SETUP.md for Google Cloud setup & GitHub Secrets instructions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SettingsCard(title = "Data Saver & Privacy") {
                ToggleRow("Data Saver Mode", "Smaller thumbnails, fewer API items per request, and longer cache retention", prefs.dataSaverEnabled, viewModel::setDataSaver)
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow("Pause Search History", "Do not save new search queries locally", prefs.pauseSearchHistory, viewModel::setPauseSearchHistory)
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow("Pause Viewing History", "Do not record newly watched YouTube video references locally", prefs.pauseWatchHistory, viewModel::setPauseWatchHistory)
            }
        }

        item {
            SettingsCard(title = "Storage & Cleanup") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::clearAllCaches, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Network & Image Cache")
                    }
                    OutlinedButton(onClick = viewModel::clearSearchHistory, modifier = Modifier.fillMaxWidth()) { Text("Clear Search History") }
                    OutlinedButton(onClick = viewModel::clearViewingHistory, modifier = Modifier.fillMaxWidth()) { Text("Clear Local Viewing History") }
                    OutlinedButton(onClick = viewModel::clearLocalPlaybackHistory, modifier = Modifier.fillMaxWidth()) { Text("Clear Local Music Playback History") }
                }
            }
        }

        item {
            SettingsCard(title = "About MusicFlow") {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "MusicFlow v1.0.0 — Free, account-free local music player and official YouTube discovery app. Zero app-inserted ads. Background playback applies exclusively to local audio via Android Media3; YouTube playback uses the official embedded player in compliance with YouTube policies. Supports Android Auto (local audio library), Picture-in-Picture (videos), and Home-Screen Widget.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
