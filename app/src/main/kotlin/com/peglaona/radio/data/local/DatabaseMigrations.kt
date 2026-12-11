package com.peglaona.radio.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE stations ADD COLUMN change_id TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE stations ADD COLUMN subdivision TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE stations ADD COLUMN region TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE stations ADD COLUMN language TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE stations ADD COLUMN is_hls INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE stations ADD COLUMN last_check_at INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE stations ADD COLUMN votes INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE stations ADD COLUMN click_count INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE stations ADD COLUMN click_trend INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE stations ADD COLUMN has_ssl_error INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE stations ADD COLUMN latitude REAL DEFAULT NULL")
        db.execSQL("ALTER TABLE stations ADD COLUMN longitude REAL DEFAULT NULL")
        db.execSQL(
            "ALTER TABLE sync_metadata ADD COLUMN filterSignature TEXT NOT NULL DEFAULT ''",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_stations_language ON stations(language)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_stations_codec ON stations(codec)")
    }
}
