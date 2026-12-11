package com.peglaona.radio.data.repository

import com.peglaona.radio.core.common.AppError
import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.data.local.toDomain
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.repository.PersonalStationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RoomPersonalStationRepository @Inject constructor(
    private val database: PeglaonaDatabase,
) : PersonalStationRepository {
    private val stationDao = database.stationDao()

    override fun observeFavorites(): Flow<List<Station>> =
        stationDao.observeFavorites().map { stations -> stations.map { it.toDomain() } }

    override fun observeHistory(): Flow<List<Station>> =
        stationDao.observeHistory().map { stations -> stations.map { it.toDomain() } }

    override fun observeMostPlayed(): Flow<List<Station>> =
        stationDao.observeMostPlayed().map { stations -> stations.map { it.toDomain() } }

    override suspend fun setFavorite(
        stationId: String,
        isFavorite: Boolean,
    ): AppResult<Unit> {
        val station = stationDao.get(stationId)
            ?: return AppResult.Failure(AppError.StorageFailed("Station is not in the catalog"))
        return runCatching {
            stationDao.updateFavorite(
                id = station.id,
                isFavorite = isFavorite,
                favoritedAt = if (isFavorite) System.currentTimeMillis() else null,
            )
        }.fold(
            onSuccess = { AppResult.Success(Unit) },
            onFailure = { AppResult.Failure(AppError.StorageFailed("Favorite could not be saved")) },
        )
    }

    override suspend fun recordPlay(
        stationId: String,
        activePlaybackMs: Long,
    ): AppResult<Unit> = runCatching {
        require(activePlaybackMs >= PLAY_EVENT_THRESHOLD_MS)
        stationDao.incrementPlay(
            id = stationId,
            activeMs = activePlaybackMs,
            playedAt = System.currentTimeMillis(),
        )
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Failure(AppError.StorageFailed("Listening history could not be saved")) },
    )

    override suspend fun clearHistory(): AppResult<Unit> = runCatching {
        stationDao.clearHistory()
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Failure(AppError.StorageFailed("History could not be cleared")) },
    )

    companion object {
        const val PLAY_EVENT_THRESHOLD_MS = 1_000L
    }
}
