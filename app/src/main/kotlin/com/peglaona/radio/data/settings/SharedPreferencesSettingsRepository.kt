package com.peglaona.radio.data.settings

import android.content.Context
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.model.AppSettings
import com.peglaona.radio.domain.model.DEFAULT_RADIO_BROWSER_BASE_URL
import com.peglaona.radio.domain.model.StationFilter
import com.peglaona.radio.domain.model.ThemeMode
import com.peglaona.radio.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SharedPreferencesSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsRepository {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val mutableSettings = MutableStateFlow(readSettings())
    override val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()

    override fun setAutoRefreshCatalog(enabled: Boolean) {
        replace(mutableSettings.value.copy(autoRefreshCatalog = enabled))
    }

    override fun setKeepScreenOn(enabled: Boolean) {
        replace(mutableSettings.value.copy(keepScreenOn = enabled))
    }

    override fun setResumeOnBluetoothReconnect(enabled: Boolean) {
        replace(mutableSettings.value.copy(resumeOnBluetoothReconnect = enabled))
    }

    override fun setThemeMode(themeMode: ThemeMode) {
        replace(mutableSettings.value.copy(themeMode = themeMode))
    }

    override fun setProviderEnabled(provider: CatalogProviderId, enabled: Boolean) {
        replace(
            when (provider) {
                CatalogProviderId.RadioBrowser ->
                    mutableSettings.value.copy(radioBrowserEnabled = enabled)

                CatalogProviderId.Iprd ->
                    mutableSettings.value.copy(iprdEnabled = enabled)
            },
        )
    }

    override fun setProviderStationLimit(limit: Int) {
        replace(mutableSettings.value.copy(providerStationLimit = limit.coerceAtLeast(100)))
    }

    override fun setRadioBrowserBaseUrl(url: String) {
        replace(mutableSettings.value.copy(radioBrowserBaseUrl = normalizeBaseUrl(url)))
    }

    override fun lastStationFilter(): StationFilter =
        preferences.getString(KEY_LAST_FILTER, null)
            ?.let { runCatching { Json.decodeFromString<StationFilter>(it) }.getOrNull() }
            ?: StationFilter()

    override fun setLastStationFilter(filter: StationFilter) {
        preferences.edit()
            .putString(KEY_LAST_FILTER, Json.encodeToString(filter))
            .apply()
    }

    override fun lastAppRoute(): String? = preferences.getString(KEY_LAST_ROUTE, null)

    override fun setLastAppRoute(route: String) {
        preferences.edit().putString(KEY_LAST_ROUTE, route).apply()
    }

    override fun lastPlayedStationId(): String? =
        preferences.getString(KEY_LAST_PLAYED_STATION, null)

    override fun setLastPlayedStationId(stationId: String) {
        preferences.edit().putString(KEY_LAST_PLAYED_STATION, stationId).apply()
    }

    override fun replace(settings: AppSettings) {
        preferences.edit()
            .putBoolean(KEY_AUTO_REFRESH, settings.autoRefreshCatalog)
            .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            .putBoolean(KEY_RESUME_BLUETOOTH, settings.resumeOnBluetoothReconnect)
            .putString(KEY_THEME, settings.themeMode.name)
            .putBoolean(KEY_RADIO_BROWSER, settings.radioBrowserEnabled)
            .putBoolean(KEY_IPRD, settings.iprdEnabled)
            .putInt(KEY_PROVIDER_LIMIT, settings.providerStationLimit)
            .putString(KEY_RADIO_BROWSER_URL, normalizeBaseUrl(settings.radioBrowserBaseUrl))
            .apply()
        mutableSettings.value = settings
    }

    override fun snapshot(): AppSettings = mutableSettings.value

    private fun readSettings(): AppSettings = AppSettings(
        autoRefreshCatalog = preferences.getBoolean(KEY_AUTO_REFRESH, true),
        keepScreenOn = preferences.getBoolean(KEY_KEEP_SCREEN_ON, false),
        resumeOnBluetoothReconnect = preferences.getBoolean(KEY_RESUME_BLUETOOTH, false),
        themeMode = preferences.getString(KEY_THEME, ThemeMode.System.name)
            ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
            ?: ThemeMode.System,
        radioBrowserEnabled = preferences.getBoolean(KEY_RADIO_BROWSER, true),
        iprdEnabled = preferences.getBoolean(KEY_IPRD, true),
        providerStationLimit = preferences.getInt(KEY_PROVIDER_LIMIT, 5_000)
            .coerceAtLeast(100),
        radioBrowserBaseUrl = normalizeBaseUrl(
            preferences.getString(KEY_RADIO_BROWSER_URL, DEFAULT_RADIO_BROWSER_BASE_URL)
                ?: DEFAULT_RADIO_BROWSER_BASE_URL,
        ),
    )

    private companion object {
        const val PREFERENCES_NAME = "peglaona_settings"
        const val KEY_AUTO_REFRESH = "auto_refresh_catalog"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_RESUME_BLUETOOTH = "resume_on_bluetooth_reconnect"
        const val KEY_THEME = "theme_mode"
        const val KEY_RADIO_BROWSER = "provider_radio_browser"
        const val KEY_IPRD = "provider_iprd"
        const val KEY_PROVIDER_LIMIT = "provider_station_limit"
        const val KEY_RADIO_BROWSER_URL = "radio_browser_base_url"
        const val KEY_LAST_FILTER = "last_station_filter"
        const val KEY_LAST_ROUTE = "last_app_route"
        const val KEY_LAST_PLAYED_STATION = "last_played_station_id"
    }

    private fun normalizeBaseUrl(value: String): String =
        value.trim().let { url ->
            if (url.endsWith('/')) url else "$url/"
        }
}
