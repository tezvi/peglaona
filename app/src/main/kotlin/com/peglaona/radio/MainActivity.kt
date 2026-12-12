package com.peglaona.radio

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.ui.PeglaonaApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsRepository: SettingsRepository
    private var foreground = false
    private val openNowPlaying = mutableStateOf(false)
    private val openSettings = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            settingsRepository.settings.collect { settings ->
                updateKeepScreenOn(settings.keepScreenOn)
            }
        }
        openNowPlaying.value = intent.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false)
        openSettings.value = intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)
        enableEdgeToEdge()
        setContent {
            PeglaonaApp(
                openNowPlaying = openNowPlaying.value,
                openSettings = openSettings.value,
                onNowPlayingOpened = { openNowPlaying.value = false },
                onSettingsOpened = { openSettings.value = false },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false)) {
            openNowPlaying.value = true
        }

        if (intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
            openSettings.value = true
        }
    }

    override fun onStart() {
        super.onStart()
        foreground = true
        updateKeepScreenOn(settingsRepository.snapshot().keepScreenOn)
    }

    override fun onStop() {
        foreground = false
        updateKeepScreenOn(false)
        super.onStop()
    }

    private fun updateKeepScreenOn(enabled: Boolean) {
        if (foreground && enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "open_now_playing"
        const val EXTRA_OPEN_SETTINGS = "open_settings"
    }
}
