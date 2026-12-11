package com.peglaona.radio.ui.settings

import androidx.lifecycle.ViewModel
import com.peglaona.radio.service.playback.EqualizerPreset
import com.peglaona.radio.service.playback.SoundSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SoundSettingsViewModel @Inject constructor(
    private val repository: SoundSettingsRepository,
) : ViewModel() {
    val state = repository.state

    fun setEnabled(enabled: Boolean) = repository.update { it.copy(enabled = enabled) }

    fun setBand(index: Int, value: Int) = repository.update { settings ->
        settings.copy(
            selectedPreset = null,
            bands = settings.bands.toMutableList().also { it[index] = value }.toList(),
        )
    }

    fun setBass(value: Int) = repository.update { it.copy(bassBoost = value) }
    fun setVirtualizer(value: Int) = repository.update { it.copy(virtualizer = value) }
    fun setLoudness(value: Int) = repository.update { it.copy(loudnessGain = value) }

    fun applyPreset(preset: EqualizerPreset) = repository.update {
        it.copy(enabled = true, bands = preset.bands, selectedPreset = preset.name)
    }

    fun savePreset(name: String) = repository.savePreset(name)
    fun reset() = repository.reset()
}
