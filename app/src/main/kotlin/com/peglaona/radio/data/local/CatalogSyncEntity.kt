package com.peglaona.radio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.peglaona.radio.domain.catalog.CatalogProviderId
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "catalog_sync_jobs")
data class CatalogSyncJobEntity(
    @PrimaryKey val id: String,
    val providers: String,
    val status: String,
    val createdAt: Long,
    val startedAt: Long?,
    val finishedAt: Long?,
    val processedStations: Int,
    val mergedStations: Int,
    val addedStations: Int = 0,
    val updatedStations: Int = 0,
    val deletedStations: Int = 0,
    val currentStation: String? = null,
    val failedProviders: Int,
    val errorMessage: String?,
)

enum class CatalogSyncStatus {
    Queued,
    Running,
    Succeeded,
    Failed,
    Cancelled,
}

@Dao
interface CatalogSyncDao {
    @Query("SELECT * FROM catalog_sync_jobs ORDER BY createdAt DESC LIMIT 1")
    fun observeLatest(): Flow<CatalogSyncJobEntity?>

    @Query("SELECT * FROM catalog_sync_jobs WHERE id = :id LIMIT 1")
    suspend fun get(id: String): CatalogSyncJobEntity?

    @Query("SELECT * FROM catalog_sync_jobs ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatest(): CatalogSyncJobEntity?

    @Upsert
    suspend fun upsert(job: CatalogSyncJobEntity)

    @Query(
        "UPDATE catalog_sync_jobs SET status = :status, finishedAt = :finishedAt, " +
            "errorMessage = :errorMessage WHERE id = :id",
    )
    suspend fun finish(
        id: String,
        status: String,
        finishedAt: Long,
        errorMessage: String?,
    )

    @Query(
        "UPDATE catalog_sync_jobs SET status = :status, startedAt = :startedAt, " +
            "processedStations = :processedStations, mergedStations = :mergedStations, " +
            "addedStations = :addedStations, updatedStations = :updatedStations, " +
            "deletedStations = :deletedStations, currentStation = :currentStation, " +
            "failedProviders = :failedProviders WHERE id = :id",
    )
    suspend fun updateProgress(
        id: String,
        status: String,
        startedAt: Long,
        processedStations: Int,
        mergedStations: Int,
        addedStations: Int,
        updatedStations: Int,
        deletedStations: Int,
        currentStation: String?,
        failedProviders: Int,
    )

    @Query(
        "UPDATE catalog_sync_jobs SET status = :status, failedProviders = :failedProviders, " +
            "currentStation = NULL, errorMessage = :errorMessage WHERE id = :id",
    )
    suspend fun updateFailure(
        id: String,
        status: String,
        failedProviders: Int,
        errorMessage: String,
    )

    @Query("DELETE FROM catalog_sync_jobs WHERE createdAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}

fun CatalogSyncJobEntity.providerIds(): List<CatalogProviderId> =
    providers.split(',').filter(String::isNotBlank).map(CatalogProviderId::valueOf)
