package com.peglaona.radio.domain.repository

import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.domain.model.Station
import kotlinx.coroutines.flow.Flow

interface PersonalStationRepository {
    fun observeFavorites(): Flow<List<Station>>
    fun observeHistory(): Flow<List<Station>>
    fun observeMostPlayed(): Flow<List<Station>>
    suspend fun setFavorite(stationId: String, isFavorite: Boolean): AppResult<Unit>
    suspend fun recordPlay(stationId: String, activePlaybackMs: Long): AppResult<Unit>
    suspend fun clearHistory(): AppResult<Unit>
}
