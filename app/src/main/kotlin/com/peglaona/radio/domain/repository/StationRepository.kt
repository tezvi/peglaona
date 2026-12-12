package com.peglaona.radio.domain.repository

import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.model.StationFilter
import kotlinx.coroutines.flow.Flow

interface StationRepository {
    suspend fun getStation(stationId: String): Station?
    fun observeStationCount(): Flow<Int>
    fun observeStations(filter: StationFilter): Flow<List<Station>>
    suspend fun pageStations(
        filter: StationFilter,
        offset: Int,
        limit: Int,
        initial: String? = null,
    ): List<Station>

    suspend fun randomStation(
        filter: StationFilter,
        excludedStationId: String? = null,
    ): Station?

    suspend fun countStations(filter: StationFilter): Int
    suspend fun countStationsBefore(filter: StationFilter, initial: String?): Int
    suspend fun firstStationOffsetForInitial(filter: StationFilter, initial: String): Int?
    suspend fun pageStationsAt(filter: StationFilter, offset: Int, limit: Int): List<Station>
    fun observeStationInitials(filter: StationFilter): Flow<List<String>>
    fun observeStation(stationId: String): Flow<Station?>
    fun observeCountries(): Flow<List<String>>
    fun observeTags(): Flow<List<String>>
    fun observeStates(): Flow<List<String>>
    fun observeLanguages(): Flow<List<String>>
    fun observeCodecs(): Flow<List<String>>
    suspend fun refresh(
        filter: StationFilter = StationFilter(),
        force: Boolean = false,
    ): AppResult<Unit>

    suspend fun recordStationClick(stationId: String)
}
