package com.peglaona.radio.domain.model

enum class ThemeMode {
    System,
    Light,
    Dark,
}

data class AppSettings(
    val autoRefreshCatalog: Boolean = true,
    val keepScreenOn: Boolean = false,
    val resumeOnBluetoothReconnect: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.System,
    val radioBrowserEnabled: Boolean = true,
    val iprdEnabled: Boolean = true,
    val providerStationLimit: Int = 5_000,
    val radioBrowserBaseUrl: String = DEFAULT_RADIO_BROWSER_BASE_URL,
)

const val DEFAULT_RADIO_BROWSER_BASE_URL = "https://de1.api.radio-browser.info/"
