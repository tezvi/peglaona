package com.peglaona.radio.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StationEntity::class,
        SyncMetadataEntity::class,
        CatalogOptionEntity::class,
        CatalogSyncJobEntity::class,
        StationSourceEntity::class,
        CatalogProviderProgressEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class PeglaonaDatabase : RoomDatabase() {
    abstract fun stationDao(): StationDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun catalogOptionDao(): CatalogOptionDao
    abstract fun catalogSyncDao(): CatalogSyncDao
    abstract fun stationSourceDao(): StationSourceDao
    abstract fun catalogProviderProgressDao(): CatalogProviderProgressDao
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE catalog_sync_jobs ADD COLUMN addedStations INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "ALTER TABLE catalog_sync_jobs ADD COLUMN updatedStations INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "ALTER TABLE catalog_sync_jobs ADD COLUMN deletedStations INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "ALTER TABLE catalog_sync_jobs ADD COLUMN currentStation TEXT",
        )
        db.execSQL(
            "ALTER TABLE catalog_provider_progress ADD COLUMN currentStation TEXT",
        )
    }

}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE stations ADD COLUMN is_available INTEGER NOT NULL DEFAULT 1",
        )
    }
}
