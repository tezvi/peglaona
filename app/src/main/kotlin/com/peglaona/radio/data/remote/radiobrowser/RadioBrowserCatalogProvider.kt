package com.peglaona.radio.data.remote.radiobrowser

import com.peglaona.radio.domain.catalog.CatalogProgress
import com.peglaona.radio.domain.catalog.CatalogProvider
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.catalog.ProviderStation
import javax.inject.Inject

class RadioBrowserCatalogProvider @Inject constructor(
    private val dataSource: RadioBrowserDataSource,
) : CatalogProvider {
    override val id = CatalogProviderId.RadioBrowser

    override suspend fun fetch(
        maxStations: Int,
        progress: CatalogProgress,
    ): List<ProviderStation> {
        val result = mutableListOf<ProviderStation>()
        var offset = 0
        while (result.size < maxStations) {
            val page =
                dataSource.popularStations(offset, (maxStations - result.size).coerceAtMost(250))
            page.mapNotNull(RadioStationMapper::map).forEach { station ->
                result += ProviderStation(
                    provider = id,
                    providerStationId = station.id,
                    station = station,
                )
            }
            progress.onProgress(id, result.size)
            if (page.size < 250 || page.isEmpty()) break
            offset += page.size
        }
        return result
    }
}
