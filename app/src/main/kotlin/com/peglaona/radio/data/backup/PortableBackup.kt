package com.peglaona.radio.data.backup

import com.peglaona.radio.domain.model.AppSettings

data class PortableBackup(
    val schemaVersion: Int = SCHEMA_VERSION,
    val createdAtEpochMs: Long,
    val settings: AppSettings,
    val stations: List<BackupStation>,
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

data class BackupStation(
    val id: String,
    val changeId: String?,
    val name: String,
    val streamUrl: String,
    val resolvedStreamUrl: String?,
    val homepageUrl: String?,
    val faviconUrl: String?,
    val country: String,
    val countryCode: String,
    val subdivision: String?,
    val state: String?,
    val language: String,
    val tags: List<String>,
    val codec: String?,
    val bitrateKbps: Int?,
    val isHls: Boolean,
    val isOnline: Boolean,
    val lastCheckAtEpochMs: Long?,
    val votes: Long,
    val clickCount: Long,
    val clickTrend: Long,
    val hasSslError: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val updatedAtEpochMs: Long,
    val isFavorite: Boolean,
    val favoritedAtEpochMs: Long?,
    val playCount: Long,
    val activePlaybackMs: Long,
    val lastPlayedAtEpochMs: Long?,
)
