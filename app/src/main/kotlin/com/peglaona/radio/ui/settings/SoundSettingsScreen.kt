package com.peglaona.radio.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peglaona.radio.R
import com.peglaona.radio.service.playback.EqualizerPreset

@Composable
fun SoundSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SoundSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var saveName by remember { mutableStateOf("") }
    var showSave by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
            Text(
                stringResource(R.string.sound_effects),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.enable_equalizer),
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = state.enabled, onCheckedChange = viewModel::setEnabled)
            }
            Text(stringResource(R.string.presets), style = MaterialTheme.typography.titleMedium)
            val builtIns = listOf(
                EqualizerPreset(stringResource(R.string.preset_flat), List(5) { 0 }),
                EqualizerPreset(
                    stringResource(R.string.preset_bass),
                    listOf(600, 400, 100, -100, 0)
                ),
                EqualizerPreset(
                    stringResource(R.string.preset_voice),
                    listOf(-200, 0, 500, 400, 100)
                ),
                EqualizerPreset(
                    stringResource(R.string.preset_treble),
                    listOf(-100, 0, 200, 500, 700)
                ),
            )
            (builtIns + state.customPresets).chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { preset ->
                        FilterChip(
                            selected = state.selectedPreset == preset.name,
                            onClick = { viewModel.applyPreset(preset) },
                            label = { Text(preset.name) },
                        )
                    }
                }
            }
            HorizontalDivider()
            Text(stringResource(R.string.equalizer), style = MaterialTheme.typography.titleMedium)
            state.bands.forEachIndexed { index, level ->
                Column {
                    Text("${BAND_LABELS[index]}  ${level / 100f} dB")
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { viewModel.setBand(index, it.toInt()) },
                        valueRange = -1_500f..1_500f,
                        steps = 11,
                    )
                }
            }
            OutlinedButton(onClick = { showSave = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save_preset))
            }
            HorizontalDivider()
            EffectSlider(
                label = stringResource(R.string.bass_boost),
                value = state.bassBoost,
                onChange = viewModel::setBass,
                max = 100,
            )
            EffectSlider(
                label = stringResource(R.string.virtualizer),
                value = state.virtualizer,
                onChange = viewModel::setVirtualizer,
                max = 100,
            )
            EffectSlider(
                label = stringResource(R.string.loudness),
                value = state.loudnessGain,
                onChange = viewModel::setLoudness,
                max = 2_000,
            )
            Button(onClick = viewModel::reset, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reset_sound))
            }
        }
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text(stringResource(R.string.save_preset)) },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it.take(32) },
                    label = { Text(stringResource(R.string.preset_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.savePreset(saveName)
                    showSave = false
                    saveName = ""
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSave = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun EffectSlider(label: String, value: Int, onChange: (Int) -> Unit, max: Int) {
    Column {
        Text("$label: $value")
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..max.toFloat(),
        )
    }
}

private val BAND_LABELS = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
