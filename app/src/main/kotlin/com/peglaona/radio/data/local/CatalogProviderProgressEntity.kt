package com.peglaona.radio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "catalog_provider_progress",
    primaryKeys = ["jobId", "provider"],
    indices = [Index("jobId")],
)
data class CatalogProviderProgressEntity(
    val jobId: String,
    val provider: String,
    val status: String,
    val processedStations: Int,
    val targetStations: Int,
    val currentStation: String? = null,
    val updatedAt: Long,
    val errorMessage: String?,
)

enum class CatalogProviderSyncStatus {
    Queued,
    Fetching,
    Merging,
    Succeeded,
    Failed,
    Cancelled,
}

@Dao
interface CatalogProviderProgressDao {
    @Query(
        """
        SELECT * FROM catalog_provider_progress
        WHERE jobId = (SELECT id FROM catalog_sync_jobs ORDER BY createdAt DESC LIMIT 1)
        ORDER BY provider
        """,
    )
    fun observeLatest(): Flow<List<CatalogProviderProgressEntity>>

    @Upsert
    suspend fun upsert(progress: CatalogProviderProgressEntity)

    @Query(
        "UPDATE catalog_provider_progress SET status = 'Failed', " +
            "updatedAt = :updatedAt, errorMessage = :errorMessage WHERE jobId = :jobId " +
            "AND status IN ('Queued', 'Fetching', 'Merging')",
    )
    suspend fun failOutstanding(jobId: String, updatedAt: Long, errorMessage: String?)

    @Query(
        "UPDATE catalog_provider_progress SET status = 'Cancelled', updatedAt = :updatedAt " +
            "WHERE jobId = :jobId AND status IN ('Queued', 'Fetching', 'Merging')",
    )
    suspend fun cancelOutstanding(jobId: String, updatedAt: Long)
}
