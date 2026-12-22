package com.peglaona.radio.domain.repository

import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.model.AppSettings
import com.peglaona.radio.domain.model.StationFilter
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun setAutoRefreshCatalog(enabled: Boolean)
    fun setKeepScreenOn(enabled: Boolean)
    fun setResumeOnBluetoothReconnect(enabled: Boolean)
    fun setThemeMode(themeMode: com.peglaona.radio.domain.model.ThemeMode)
    fun setProviderEnabled(provider: CatalogProviderId, enabled: Boolean)
    fun setProviderStationLimit(limit: Int)
    fun setRadioBrowserBaseUrl(url: String)
    fun lastStationFilter(): StationFilter
    fun setLastStationFilter(filter: StationFilter)
    fun lastAppRoute(): String?
    fun setLastAppRoute(route: String)
    fun lastPlayedStationId(): String?
    fun setLastPlayedStationId(stationId: String)
    fun replace(settings: AppSettings)
    fun snapshot(): AppSettings
}
