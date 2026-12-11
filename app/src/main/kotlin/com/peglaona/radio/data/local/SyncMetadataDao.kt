package com.peglaona.radio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val key: String = "catalog",
    val lastSuccessfulSync: Long,
    val filterSignature: String = "",
)

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata WHERE key = 'catalog'")
    suspend fun catalog(): SyncMetadataEntity?

    @Upsert
    suspend fun upsert(metadata: SyncMetadataEntity)
}
