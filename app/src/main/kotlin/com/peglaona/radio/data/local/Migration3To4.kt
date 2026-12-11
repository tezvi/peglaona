package com.peglaona.radio.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS catalog_provider_progress (
                jobId TEXT NOT NULL,
                provider TEXT NOT NULL,
                status TEXT NOT NULL,
                processedStations INTEGER NOT NULL,
                targetStations INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                errorMessage TEXT,
                PRIMARY KEY(jobId, provider)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_catalog_provider_progress_jobId " +
                "ON catalog_provider_progress(jobId)",
        )
    }
}
