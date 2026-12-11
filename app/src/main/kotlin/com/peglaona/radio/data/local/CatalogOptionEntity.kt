package com.peglaona.radio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "catalog_options",
    primaryKeys = ["type", "value"],
)
data class CatalogOptionEntity(
    val type: CatalogOptionType,
    val value: String,
)

enum class CatalogOptionType {
    Country,
    Genre,
    State,
    Language,
    Codec,
}

@Dao
interface CatalogOptionDao {
    @Query("SELECT value FROM catalog_options WHERE type = 'Country' ORDER BY value")
    fun observeCountries(): Flow<List<String>>

    @Query("SELECT value FROM catalog_options WHERE type = 'Genre' ORDER BY value")
    fun observeGenres(): Flow<List<String>>

    @Query("SELECT value FROM catalog_options WHERE type = 'State' ORDER BY value")
    fun observeStates(): Flow<List<String>>

    @Query("SELECT value FROM catalog_options WHERE type = 'Language' ORDER BY value")
    fun observeLanguages(): Flow<List<String>>

    @Query("SELECT value FROM catalog_options WHERE type = 'Codec' ORDER BY value")
    fun observeCodecs(): Flow<List<String>>

    @Upsert
    suspend fun upsert(options: List<CatalogOptionEntity>)

    @Query("DELETE FROM catalog_options")
    suspend fun clear()

    @Transaction
    suspend fun replace(options: List<CatalogOptionEntity>) {
        clear()
        upsert(options)
    }
}
