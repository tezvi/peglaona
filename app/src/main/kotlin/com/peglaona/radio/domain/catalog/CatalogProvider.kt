package com.peglaona.radio.domain.catalog

import com.peglaona.radio.domain.model.Station

enum class CatalogProviderId {
    RadioBrowser,
    Iprd,
}

data class ProviderStation(
    val provider: CatalogProviderId,
    val providerStationId: String,
    val station: Station,
)

fun interface CatalogProgress {
    suspend fun onProgress(provider: CatalogProviderId, processed: Int)
}

interface CatalogProvider {
    val id: CatalogProviderId
    suspend fun fetch(maxStations: Int, progress: CatalogProgress): List<ProviderStation>
}
