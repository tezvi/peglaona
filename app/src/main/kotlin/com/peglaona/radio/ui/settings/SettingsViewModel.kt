package com.peglaona.radio.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.data.backup.BackupManager
import com.peglaona.radio.data.local.CatalogProviderProgressEntity
import com.peglaona.radio.data.local.CatalogSyncJobEntity
import com.peglaona.radio.data.local.CatalogSyncStatus
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.model.AppSettings
import com.peglaona.radio.domain.model.ThemeMode
import com.peglaona.radio.domain.repository.CatalogSyncRepository
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.service.playback.BluetoothReconnectStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val isWorking: Boolean = false,
    val message: String? = null,
    val settings: AppSettings = AppSettings(),
    val latestSync: CatalogSyncJobEntity? = null,
    val providerProgress: List<CatalogProviderProgressEntity> = emptyList(),
    val isSyncing: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupManager: BackupManager,
    private val catalogSyncRepository: CatalogSyncRepository,
    private val bluetoothReconnectStore: BluetoothReconnectStore,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collectLatest { settings ->
                mutableState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            catalogSyncRepository.latestJob.collectLatest { job ->
                mutableState.update {
                    it.copy(
                        latestSync = job,
                        isSyncing = job?.status in setOf(
                            CatalogSyncStatus.Queued.name,
                            CatalogSyncStatus.Running.name,
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            catalogSyncRepository.latestProviderProgress.collectLatest { progress ->
                mutableState.update { it.copy(providerProgress = progress) }
            }
        }
    }

    fun setAutoRefresh(enabled: Boolean) {
        settingsRepository.setAutoRefreshCatalog(enabled)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        settingsRepository.setKeepScreenOn(enabled)
    }

    fun setResumeOnBluetoothReconnect(enabled: Boolean) {
        if (!enabled) bluetoothReconnectStore.clear()
        settingsRepository.setResumeOnBluetoothReconnect(enabled)
    }

    fun setTheme(themeMode: ThemeMode) {
        settingsRepository.setThemeMode(themeMode)
    }

    fun setProviderEnabled(provider: CatalogProviderId, enabled: Boolean) {
        settingsRepository.setProviderEnabled(provider, enabled)
    }

    fun setProviderLimit(limit: Int) {
        settingsRepository.setProviderStationLimit(limit)
    }

    fun setRadioBrowserBaseUrl(url: String) {
        if (url.matches(Regex("^https?://[^/\\s]+/?$"))) {
            settingsRepository.setRadioBrowserBaseUrl(url)
        }
    }

    fun resetRadioBrowserBaseUrl() {
        settingsRepository.setRadioBrowserBaseUrl(
            com.peglaona.radio.domain.model.DEFAULT_RADIO_BROWSER_BASE_URL,
        )
    }

    fun poolCatalogs() {
        viewModelScope.launch {
            val settings = settingsRepository.snapshot()
            val providers = buildSet {
                if (settings.radioBrowserEnabled) add(CatalogProviderId.RadioBrowser)
                if (settings.iprdEnabled) add(CatalogProviderId.Iprd)
            }
            if (providers.isEmpty()) {
                mutableState.update { it.copy(message = "Select at least one registry.") }
                return@launch
            }
            mutableState.update { it.copy(isSyncing = true, message = null) }
            catalogSyncRepository.enqueue(providers, settings.providerStationLimit)
            mutableState.update { it.copy(message = "Catalog pooling queued in the background.") }
        }
    }

    fun cancelPool() {
        viewModelScope.launch {
            catalogSyncRepository.cancel()
            mutableState.update { it.copy(isSyncing = false) }
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            mutableState.update { it.copy(isWorking = true, message = null) }
            val message = when (val result = backupManager.export(uri)) {
                is AppResult.Success ->
                    "Exported ${result.value.stationCount} stations and app settings."

                is AppResult.Failure -> "Backup could not be exported."
            }
            mutableState.update { it.copy(isWorking = false, message = message) }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            mutableState.update { it.copy(isWorking = true, message = null) }
            val message = when (val result = backupManager.import(uri)) {
                is AppResult.Success ->
                    "Imported ${result.value.stationCount} stations and app settings."

                is AppResult.Failure -> "Backup could not be imported. The file is invalid or damaged."
            }
            mutableState.update { it.copy(isWorking = false, message = message) }
        }
    }
}
