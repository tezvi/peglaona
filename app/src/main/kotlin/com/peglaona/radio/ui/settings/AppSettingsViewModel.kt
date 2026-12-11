package com.peglaona.radio.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.domain.model.AppSettings
import com.peglaona.radio.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    catalogSyncRepository: com.peglaona.radio.domain.repository.CatalogSyncRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val initialRoute: String? = settingsRepository.lastAppRoute()
    val latestSync = catalogSyncRepository.latestJob
        .stateIn(
            viewModelScope,
            kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000),
            null,
        )

    fun rememberRoute(route: String) {
        settingsRepository.setLastAppRoute(route)
    }
}
