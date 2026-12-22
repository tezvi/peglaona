package com.peglaona.radio.data.remote.radiobrowser

import com.peglaona.radio.domain.model.StationFilter
import com.peglaona.radio.domain.model.StationSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject

class RadioBrowserDataSource @Inject constructor(
    private val api: RadioBrowserApi,
    private val serverProvider: RadioBrowserServerProvider,
) {
    suspend fun stations(filter: StationFilter): List<RadioStationDto> {
        val selections = filter.expandSelections()
        return selections
            .flatMap { selected ->
                request { baseUrl ->
                    api.searchStations(
                        "$baseUrl/json/stations/search",
                        StationSearchRequest(
                            name = selected.query.trim().takeIf(String::isNotEmpty),
                            country = selected.countries.firstOrNull(),
                            tag = selected.tags.firstOrNull(),
                            state = selected.states.firstOrNull(),
                            language = selected.languages.firstOrNull(),
                            codec = selected.codecs.firstOrNull(),
                            bitrateMin = selected.minBitrateKbps,
                            bitrateMax = selected.maxBitrateKbps,
                            order = selected.sort.apiOrder,
                            reverse = selected.sort != StationSort.Name,
                            hidebroken = selected.onlyHealthy,
                            limit = PAGE_SIZE,
                        ),
                    )
                }
            }
            .distinctBy { it.stationuuid }
            .take(PAGE_SIZE)
    }

    suspend fun popularStations(offset: Int, limit: Int): List<RadioStationDto> =
        request { baseUrl ->
            api.searchStations(
                "$baseUrl/json/stations/search",
                StationSearchRequest(
                    limit = limit,
                    offset = offset,
                    order = "clickcount",
                    reverse = true,
                ),
            )
        }

    suspend fun countries(): List<RadioCountryDto> =
        request { baseUrl -> api.countries("$baseUrl/json/countries") }

    suspend fun tags(): List<RadioTagDto> =
        request { baseUrl -> api.tags("$baseUrl/json/tags") }

    suspend fun states() =
        request { baseUrl -> api.states("$baseUrl/json/states") }

    suspend fun languages() =
        request { baseUrl -> api.languages("$baseUrl/json/languages") }

    suspend fun codecs() =
        request { baseUrl -> api.codecs("$baseUrl/json/codecs") }

    suspend fun click(stationId: String) = withContext(Dispatchers.IO) {
        serverProvider.servers().any { host ->
            runCatching {
                api.clickStation("https://$host/json/url/$stationId").isSuccessful
            }.getOrDefault(false)
        }
    }

    private suspend fun <T> request(block: suspend (String) -> Response<List<T>>): List<T> =
        withContext(Dispatchers.IO) {
            var lastFailure: Exception? = null
            for (server in serverProvider.servers()) {
                for (attempt in 0 until MAX_ATTEMPTS) {
                    try {
                        val response = block("https://$server")
                        if (response.isSuccessful) {
                            return@withContext response.body().orEmpty()
                        }
                        lastFailure =
                            IOException("Radio Browser request failed: ${response.code()}")
                        if (response.code() !in RETRYABLE_CODES || attempt == MAX_ATTEMPTS - 1) {
                            break
                        }
                        delay(RETRY_BASE_DELAY_MS * (1L shl attempt))
                    } catch (failure: IOException) {
                        lastFailure = failure
                        if (attempt < MAX_ATTEMPTS - 1) {
                            delay(RETRY_BASE_DELAY_MS * (1L shl attempt))
                        }
                    } catch (failure: SerializationException) {
                        lastFailure = failure
                        break
                    }
                }
            }
            throw lastFailure ?: IOException("No Radio Browser server available")
        }

    private companion object {
        const val PAGE_SIZE = 250
        const val MAX_ATTEMPTS = 3
        const val RETRY_BASE_DELAY_MS = 500L
        val RETRYABLE_CODES = setOf(429, 502, 503, 504)
    }
}

private fun StationFilter.expandSelections(): List<StationFilter> {
    data class Dimension(
        val values: List<String>,
        val apply: (StationFilter, String) -> StationFilter,
    )

    return listOf(
        Dimension(countries) { filter, value -> filter.copy(countries = listOf(value)) },
        Dimension(tags) { filter, value -> filter.copy(tags = listOf(value)) },
        Dimension(states) { filter, value -> filter.copy(states = listOf(value)) },
        Dimension(languages) { filter, value -> filter.copy(languages = listOf(value)) },
        Dimension(codecs) { filter, value -> filter.copy(codecs = listOf(value)) },
    ).fold(listOf(this)) { filters, dimension ->
        if (dimension.values.isEmpty()) {
            filters
        } else {
            filters.flatMap { filter -> dimension.values.map { dimension.apply(filter, it) } }
        }
    }
}

private val StationSort.apiOrder: String
    get() = when (this) {
        StationSort.Popular -> "clickcount"
        StationSort.Votes -> "votes"
        StationSort.Trending -> "clicktrend"
        StationSort.Quality -> "bitrate"
        StationSort.RecentCheck -> "lastchecktime"
        StationSort.Name -> "name"
    }
