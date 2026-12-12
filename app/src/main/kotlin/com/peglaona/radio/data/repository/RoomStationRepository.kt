package com.peglaona.radio.data.repository

import android.util.Log
import com.peglaona.radio.core.common.AppError
import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.data.local.CatalogOptionEntity
import com.peglaona.radio.data.local.CatalogOptionSanitizer
import com.peglaona.radio.data.local.CatalogOptionType
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.data.local.SyncMetadataEntity
import com.peglaona.radio.data.local.toDomain
import com.peglaona.radio.data.local.toEntity
import com.peglaona.radio.data.remote.radiobrowser.RadioBrowserDataSource
import com.peglaona.radio.data.remote.radiobrowser.RadioStationMapper
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.model.StationFilter
import com.peglaona.radio.domain.repository.StationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

class RoomStationRepository @Inject constructor(
    private val database: PeglaonaDatabase,
    private val dataSource: RadioBrowserDataSource,
) : StationRepository {
    override suspend fun getStation(stationId: String): Station? =
        database.stationDao().get(stationId)?.toDomain()

    override fun observeStation(stationId: String): Flow<Station?> =
        database.stationDao().observe(stationId).map { it?.toDomain() }

    override fun observeStationCount(): Flow<Int> =
        database.stationDao().observeCount()

    override fun observeStations(filter: StationFilter): Flow<List<Station>> =
        database.stationDao().observeStations(
            query = filter.query.trim().lowercase(),
            countries = filter.countries,
            countryCount = filter.countries.size,
            states = filter.states,
            stateCount = filter.states.size,
            languages = filter.languages.joinToString(SELECTED_VALUES_SEPARATOR),
            languageCount = filter.languages.size,
            codecs = filter.codecs,
            codecCount = filter.codecs.size,
            minBitrate = filter.minBitrateKbps,
            maxBitrate = filter.maxBitrateKbps,
            onlyHealthy = filter.onlyHealthy,
            hlsMode = filter.hlsMode.name,
            httpsOnly = filter.httpsOnly,
            hasArtwork = filter.hasArtwork,
            hasHomepage = filter.hasHomepage,
            hasGeoInfo = filter.hasGeoInfo,
            excludeSslErrors = filter.excludeSslErrors,
            minVotes = filter.minVotes,
            minClicks = filter.minClicks,
            sort = filter.sort.name,
            tags = filter.tags.joinToString(SELECTED_VALUES_SEPARATOR),
            tagCount = filter.tags.size,
            limit = CATALOG_CACHE_LIMIT,
        ).map { entities -> entities.map { it.toDomain() } }

    override suspend fun pageStations(
        filter: StationFilter,
        offset: Int,
        limit: Int,
        initial: String?,
    ): List<Station> = database.stationDao().pageStations(
        query = filter.query.trim().lowercase(),
        countries = filter.countries,
        countryCount = filter.countries.size,
        states = filter.states,
        stateCount = filter.states.size,
        languages = filter.languages.joinToString(SELECTED_VALUES_SEPARATOR),
        languageCount = filter.languages.size,
        codecs = filter.codecs,
        codecCount = filter.codecs.size,
        minBitrate = filter.minBitrateKbps,
        maxBitrate = filter.maxBitrateKbps,
        onlyHealthy = filter.onlyHealthy,
        hlsMode = filter.hlsMode.name,
        httpsOnly = filter.httpsOnly,
        hasArtwork = filter.hasArtwork,
        hasHomepage = filter.hasHomepage,
        hasGeoInfo = filter.hasGeoInfo,
        excludeSslErrors = filter.excludeSslErrors,
        minVotes = filter.minVotes,
        minClicks = filter.minClicks,
        tags = filter.tags.joinToString(SELECTED_VALUES_SEPARATOR),
        tagCount = filter.tags.size,
        initial = initial,
        limit = limit,
        offset = offset,
    ).map { it.toDomain() }

    override fun observeStationInitials(filter: StationFilter): Flow<List<String>> =
        database.stationDao().observeStationInitials(
            query = filter.query.trim().lowercase(),
            countries = filter.countries,
            countryCount = filter.countries.size,
            states = filter.states,
            stateCount = filter.states.size,
            languages = filter.languages.joinToString(SELECTED_VALUES_SEPARATOR),
            languageCount = filter.languages.size,
            codecs = filter.codecs,
            codecCount = filter.codecs.size,
            minBitrate = filter.minBitrateKbps,
            maxBitrate = filter.maxBitrateKbps,
            onlyHealthy = filter.onlyHealthy,
            hlsMode = filter.hlsMode.name,
            httpsOnly = filter.httpsOnly,
            hasArtwork = filter.hasArtwork,
            hasHomepage = filter.hasHomepage,
            hasGeoInfo = filter.hasGeoInfo,
            excludeSslErrors = filter.excludeSslErrors,
            minVotes = filter.minVotes,
            minClicks = filter.minClicks,
            tags = filter.tags.joinToString(SELECTED_VALUES_SEPARATOR),
            tagCount = filter.tags.size,
        )

    override suspend fun randomStation(
        filter: StationFilter,
        excludedStationId: String?,
    ): Station? =
        database.stationDao().randomStation(
            query = filter.query.trim().lowercase(),
            countries = filter.countries,
            countryCount = filter.countries.size,
            states = filter.states,
            stateCount = filter.states.size,
            languages = filter.languages.joinToString(SELECTED_VALUES_SEPARATOR),
            languageCount = filter.languages.size,
            codecs = filter.codecs,
            codecCount = filter.codecs.size,
            minBitrate = filter.minBitrateKbps,
            maxBitrate = filter.maxBitrateKbps,
            onlyHealthy = filter.onlyHealthy,
            hlsMode = filter.hlsMode.name,
            httpsOnly = filter.httpsOnly,
            hasArtwork = filter.hasArtwork,
            hasHomepage = filter.hasHomepage,
            hasGeoInfo = filter.hasGeoInfo,
            excludeSslErrors = filter.excludeSslErrors,
            minVotes = filter.minVotes,
            minClicks = filter.minClicks,
            tags = filter.tags.joinToString(SELECTED_VALUES_SEPARATOR),
            tagCount = filter.tags.size,
            excludedStationId = excludedStationId,
        )?.toDomain()

    override suspend fun pageStationsAt(
        filter: StationFilter,
        offset: Int,
        limit: Int,
    ): List<Station> = pageStations(filter, offset, limit, initial = null)

    override suspend fun countStationsBefore(
        filter: StationFilter,
        initial: String?,
    ): Int = database.stationDao().countStationsBefore(
        query = filter.query.trim().lowercase(),
        countries = filter.countries,
        countryCount = filter.countries.size,
        states = filter.states,
        stateCount = filter.states.size,
        languages = filter.languages.joinToString(SELECTED_VALUES_SEPARATOR),
        languageCount = filter.languages.size,
        codecs = filter.codecs,
        codecCount = filter.codecs.size,
        minBitrate = filter.minBitrateKbps,
        maxBitrate = filter.maxBitrateKbps,
        onlyHealthy = filter.onlyHealthy,
        hlsMode = filter.hlsMode.name,
        httpsOnly = filter.httpsOnly,
        hasArtwork = filter.hasArtwork,
        hasHomepage = filter.hasHomepage,
        hasGeoInfo = filter.hasGeoInfo,
        excludeSslErrors = filter.excludeSslErrors,
        minVotes = filter.minVotes,
        minClicks = filter.minClicks,
        tags = filter.tags.joinToString(SELECTED_VALUES_SEPARATOR),
        tagCount = filter.tags.size,
        initial = initial,
    )

    override suspend fun firstStationOffsetForInitial(
        filter: StationFilter,
        initial: String,
    ): Int? {
        val normalizedInitial = initial.lowercase()
        val before = countStationsBefore(filter, normalizedInitial)
        return if (before < countStations(filter)) before else null
    }

    override suspend fun countStations(filter: StationFilter): Int =
        database.stationDao().countStations(
            query = filter.query.trim().lowercase(),
            countries = filter.countries,
            countryCount = filter.countries.size,
            states = filter.states,
            stateCount = filter.states.size,
            languages = filter.languages.joinToString(SELECTED_VALUES_SEPARATOR),
            languageCount = filter.languages.size,
            codecs = filter.codecs,
            codecCount = filter.codecs.size,
            minBitrate = filter.minBitrateKbps,
            maxBitrate = filter.maxBitrateKbps,
            onlyHealthy = filter.onlyHealthy,
            hlsMode = filter.hlsMode.name,
            httpsOnly = filter.httpsOnly,
            hasArtwork = filter.hasArtwork,
            hasHomepage = filter.hasHomepage,
            hasGeoInfo = filter.hasGeoInfo,
            excludeSslErrors = filter.excludeSslErrors,
            minVotes = filter.minVotes,
            minClicks = filter.minClicks,
            tags = filter.tags.joinToString(SELECTED_VALUES_SEPARATOR),
            tagCount = filter.tags.size,
        )

    override fun observeCountries(): Flow<List<String>> =
        database.catalogOptionDao().observeCountries().map(::sanitizeOptions)

    override fun observeTags(): Flow<List<String>> =
        database.catalogOptionDao().observeGenres().map(::sanitizeOptions)

    override fun observeStates(): Flow<List<String>> =
        database.catalogOptionDao().observeStates().map(::sanitizeOptions)

    override fun observeLanguages(): Flow<List<String>> =
        database.catalogOptionDao().observeLanguages().map(::sanitizeOptions)

    override fun observeCodecs(): Flow<List<String>> =
        database.catalogOptionDao().observeCodecs().map(::sanitizeOptions)

    override suspend fun refresh(filter: StationFilter, force: Boolean): AppResult<Unit> {
        return try {
            val lastSync = database.syncMetadataDao().catalog()?.lastSuccessfulSync ?: 0
            val cachedCount = database.stationDao().count()
            val needsOptionRefresh = lastSync == 0L || force
            val filterSignature = filter.toString()
            val cachedFilterSignature =
                database.syncMetadataDao().catalog()?.filterSignature.orEmpty()
            if (!force && cachedCount > 0 &&
                cachedFilterSignature == filterSignature &&
                System.currentTimeMillis() - lastSync < CACHE_MAX_AGE_MS
            ) {
                return AppResult.Success(Unit)
            }

            val stations = dataSource.stations(filter).mapNotNull(RadioStationMapper::map)
            database.stationDao().replaceCatalog(stations.map { it.toEntity() })
            val countries = if (needsOptionRefresh && filter == StationFilter()) {
                try {
                    dataSource.countries().mapNotNull {
                        CatalogOptionSanitizer.sanitize(it.name)?.let { country ->
                            CatalogOptionEntity(CatalogOptionType.Country, country)
                        }
                    }
                } catch (_: IOException) {
                    emptyList()
                }
            } else {
                emptyList()
            }
            val genres = if (needsOptionRefresh && filter == StationFilter()) {
                try {
                    dataSource.tags().mapNotNull {
                        CatalogOptionSanitizer.sanitize(it.name.lowercase())?.let { genre ->
                            CatalogOptionEntity(CatalogOptionType.Genre, genre)
                        }
                    }
                } catch (_: IOException) {
                    emptyList()
                }
            } else {
                emptyList()
            }
            val states = if (needsOptionRefresh && filter == StationFilter()) {
                fetchOptions(CatalogOptionType.State) { dataSource.states() }
            } else {
                emptyList()
            }
            val languages = if (needsOptionRefresh && filter == StationFilter()) {
                fetchOptions(CatalogOptionType.Language) { dataSource.languages() }
            } else {
                emptyList()
            }
            val codecs = if (needsOptionRefresh && filter == StationFilter()) {
                fetchOptions(CatalogOptionType.Codec) { dataSource.codecs() }
            } else {
                emptyList()
            }
            val options = countries + genres + states + languages + codecs
            if (options.isNotEmpty()) database.catalogOptionDao().replace(options)
            database.syncMetadataDao().upsert(
                SyncMetadataEntity(
                    lastSuccessfulSync = System.currentTimeMillis(),
                    filterSignature = filterSignature,
                ),
            )
            AppResult.Success(Unit)
        } catch (failure: IOException) {
            Log.w(TAG, "Station catalog refresh failed because it is offline", failure)
            AppResult.Failure(AppError.Offline)
        } catch (failure: Exception) {
            Log.e(TAG, "Station catalog refresh failed", failure)
            AppResult.Failure(AppError.CatalogUnavailable)
        }
    }

    override suspend fun recordStationClick(stationId: String) {
        dataSource.click(stationId)
    }

    private suspend fun fetchOptions(
        type: CatalogOptionType,
        fetch: suspend () -> List<com.peglaona.radio.data.remote.radiobrowser.RadioOptionDto>,
    ): List<CatalogOptionEntity> = try {
        fetch().mapNotNull { dto ->
            CatalogOptionSanitizer.sanitize(dto.name)?.let { CatalogOptionEntity(type, it) }
        }
    } catch (_: IOException) {
        emptyList()
    }

    private fun sanitizeOptions(values: List<String>): List<String> =
        values.mapNotNull(CatalogOptionSanitizer::sanitize).distinct()

    private companion object {
        const val TAG = "StationRepository"
        const val SELECTED_VALUES_SEPARATOR = "\u001f"
        const val CACHE_MAX_AGE_MS = 24L * 60 * 60 * 1000
        const val CATALOG_CACHE_LIMIT = 250
    }
}
