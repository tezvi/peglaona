package com.peglaona.radio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "station_sources",
    primaryKeys = ["provider", "providerStationId"],
    indices = [Index("stationId")],
)
data class StationSourceEntity(
    val provider: String,
    val providerStationId: String,
    val stationId: String,
    val lastSeenAt: Long,
)

@Dao
interface StationSourceDao {
    @Query("SELECT * FROM station_sources WHERE provider = :provider AND providerStationId = :id")
    suspend fun get(provider: String, id: String): StationSourceEntity?

    @Query("SELECT * FROM station_sources WHERE stationId = :stationId")
    fun observeForStation(stationId: String): Flow<List<StationSourceEntity>>

    @Upsert
    suspend fun upsert(source: StationSourceEntity)

}
