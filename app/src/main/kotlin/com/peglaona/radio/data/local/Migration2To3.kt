package com.peglaona.radio.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE stations ADD COLUMN canonical_key TEXT DEFAULT NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_stations_canonical_key ON stations(canonical_key)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS catalog_sync_jobs (
                id TEXT NOT NULL PRIMARY KEY,
                providers TEXT NOT NULL,
                status TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                startedAt INTEGER,
                finishedAt INTEGER,
                processedStations INTEGER NOT NULL,
                mergedStations INTEGER NOT NULL,
                failedProviders INTEGER NOT NULL,
                errorMessage TEXT
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS station_sources (
                provider TEXT NOT NULL,
                providerStationId TEXT NOT NULL,
                stationId TEXT NOT NULL,
                lastSeenAt INTEGER NOT NULL,
                PRIMARY KEY(provider, providerStationId)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_station_sources_stationId " +
                "ON station_sources(stationId)",
        )
    }
}
