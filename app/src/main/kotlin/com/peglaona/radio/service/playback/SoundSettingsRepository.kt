package com.peglaona.radio.service.playback

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
data class EqualizerPreset(
    val name: String,
    val bands: List<Int>,
)

@Serializable
data class SoundSettings(
    val enabled: Boolean = false,
    val bands: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val loudnessGain: Int = 0,
    val selectedPreset: String? = null,
    val customPresets: List<EqualizerPreset> = emptyList(),
)

@Singleton
class SoundSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("peglaona_sound", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(read())
    val state = mutableState.asStateFlow()

    fun update(transform: (SoundSettings) -> SoundSettings) {
        val updated = transform(mutableState.value)
        mutableState.value = updated
        preferences.edit().putString(KEY_SETTINGS, Json.encodeToString(updated)).apply()
    }

    fun savePreset(name: String) {
        val cleaned = name.trim().take(32)
        if (cleaned.isEmpty()) return
        update { settings ->
            settings.copy(
                selectedPreset = cleaned,
                customPresets = settings.customPresets
                    .filterNot { it.name.equals(cleaned, ignoreCase = true) } +
                    EqualizerPreset(cleaned, settings.bands),
            )
        }
    }

    fun reset() {
        update {
            it.copy(
                enabled = false,
                bands = List(5) { 0 },
                bassBoost = 0,
                virtualizer = 0,
                loudnessGain = 0,
                selectedPreset = null,
            )
        }
    }

    private fun read(): SoundSettings =
        preferences.getString(KEY_SETTINGS, null)
            ?.let { runCatching { Json.decodeFromString<SoundSettings>(it) }.getOrNull() }
            ?: SoundSettings()

    private companion object {
        const val KEY_SETTINGS = "sound_settings"
    }
}
