package com.peglaona.radio.data.remote.radiobrowser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.UnknownHostException
import javax.inject.Inject
import com.peglaona.radio.domain.repository.SettingsRepository
import java.net.URI

class RadioBrowserServerProvider @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    private val fallbackServers = listOf(
        "de1.api.radio-browser.info",
        "nl1.api.radio-browser.info",
        "at1.api.radio-browser.info",
    )

    suspend fun servers(): List<String> = withContext(Dispatchers.IO) {
        val configured = runCatching {
            URI(settingsRepository.snapshot().radioBrowserBaseUrl).host
        }.getOrNull()
        val discovered = try {
            InetAddress.getAllByName("all.api.radio-browser.info")
                .mapNotNull { address -> address.canonicalHostName.takeIf { it.contains('.') } }
                .distinct()
        } catch (_: UnknownHostException) {
            emptyList()
        }

        (listOfNotNull(configured) + discovered + fallbackServers)
            .map { it.trimEnd('.') }
            .distinct()
            .filter { host ->
                try {
                    InetAddress.getAllByName(host).isNotEmpty()
                } catch (_: UnknownHostException) {
                    false
                }
            }
            .take(5)
    }
}
