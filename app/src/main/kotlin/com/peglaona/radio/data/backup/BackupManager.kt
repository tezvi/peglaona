package com.peglaona.radio.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.peglaona.radio.core.common.AppError
import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.data.local.StationEntity
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.domain.model.normalizeStationName
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PeglaonaDatabase,
    private val settingsRepository: SettingsRepository,
    private val xmlCodec: BackupXmlCodec,
) {
    suspend fun export(destination: Uri): AppResult<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val stations = database.stationDao().getOwned().map { it.toBackupStation() }
            val xml = xmlCodec.encode(
                PortableBackup(
                    createdAtEpochMs = System.currentTimeMillis(),
                    settings = settingsRepository.snapshot(),
                    stations = stations,
                ),
            )
            val output = context.contentResolver.openOutputStream(destination, "wt")
                ?: throw IOException("Destination cannot be opened")
            ZipOutputStream(output.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(BACKUP_ENTRY))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            AppResult.Success(
                BackupSummary(
                    stationCount = stations.size,
                    favoriteCount = stations.count { it.isFavorite },
                ),
            )
        } catch (_: IOException) {
            AppResult.Failure(AppError.StorageFailed("Backup could not be written"))
        } catch (_: Exception) {
            AppResult.Failure(AppError.StorageFailed("Backup could not be created"))
        }
    }

    suspend fun import(source: Uri): AppResult<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val xml = readXml(source)
            val backup = xmlCodec.decode(xml)
            validate(backup)
            database.withTransaction {
                val stationDao = database.stationDao()
                backup.stations.forEach { incoming ->
                    val existing = stationDao.get(incoming.id)
                    stationDao.upsert(
                        listOf(merge(existing, incoming.toEntity())),
                    )
                }
            }
            settingsRepository.replace(backup.settings)
            AppResult.Success(
                BackupSummary(
                    stationCount = backup.stations.size,
                    favoriteCount = backup.stations.count { it.isFavorite },
                ),
            )
        } catch (_: IOException) {
            AppResult.Failure(AppError.StorageFailed("Backup could not be read"))
        } catch (_: IllegalArgumentException) {
            AppResult.Failure(AppError.InvalidData("This is not a valid Peglaona backup"))
        } catch (_: Exception) {
            AppResult.Failure(AppError.StorageFailed("Backup could not be imported"))
        }
    }

    private fun readXml(source: Uri): String {
        val input = context.contentResolver.openInputStream(source)
            ?: throw IOException("Backup cannot be opened")
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name == BACKUP_ENTRY) {
                    val bytes = ByteArrayOutputStream()
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_XML_BYTES) { "Backup XML is too large" }
                        bytes.write(buffer, 0, count)
                    }
                    return bytes.toString(Charsets.UTF_8.name())
                }
                entry = zip.nextEntry
            }
        }
        throw IllegalArgumentException("Backup XML entry is missing")
    }

    private fun validate(backup: PortableBackup) {
        require(backup.createdAtEpochMs >= 0)
        backup.stations.forEach { station ->
            require(station.id.isNotBlank() && station.id.length <= 128)
            require(station.name.isNotBlank() && station.name.length <= 500)
            require(station.streamUrl.isSupportedWebUrl())
            require(
                station.playCount >= 0 &&
                    station.activePlaybackMs >= 0 &&
                    station.votes >= 0 &&
                    station.clickCount >= 0 &&
                    station.updatedAtEpochMs >= 0,
            )
            station.lastCheckAtEpochMs?.let { require(it >= 0) }
            station.latitude?.let { require(it in -90.0..90.0) }
            station.longitude?.let { require(it in -180.0..180.0) }
            station.favoritedAtEpochMs?.let { require(it >= 0) }
            station.lastPlayedAtEpochMs?.let { require(it >= 0) }
            station.resolvedStreamUrl?.let { require(it.isSupportedWebUrl()) }
            station.homepageUrl?.let { require(it.isSupportedWebUrl()) }
            station.faviconUrl?.let { require(it.isSupportedWebUrl()) }
        }
    }

    private fun merge(existing: StationEntity?, incoming: StationEntity): StationEntity =
        if (existing == null) {
            incoming
        } else {
            incoming.copy(
                isFavorite = existing.isFavorite || incoming.isFavorite,
                favoritedAt = maxOfNullable(existing.favoritedAt, incoming.favoritedAt),
                playCount = maxOf(existing.playCount, incoming.playCount),
                activePlaybackMs = maxOf(existing.activePlaybackMs, incoming.activePlaybackMs),
                lastPlayedAt = maxOfNullable(existing.lastPlayedAt, incoming.lastPlayedAt),
            )
        }

    private fun maxOfNullable(first: Long?, second: Long?): Long? =
        if (first == null) second else if (second == null) first else maxOf(first, second)

    private fun String.isSupportedWebUrl(): Boolean = try {
        val uri = URI(this)
        !uri.host.isNullOrBlank() && uri.scheme?.lowercase() in setOf("http", "https")
    } catch (_: IllegalArgumentException) {
        false
    }

    private companion object {
        const val BACKUP_ENTRY = "peglaona-backup.xml"
        const val MAX_XML_BYTES = 4 * 1024 * 1024
    }
}

data class BackupSummary(
    val stationCount: Int,
    val favoriteCount: Int,
)

private fun StationEntity.toBackupStation() = BackupStation(
    id = id,
    changeId = changeId,
    name = name,
    streamUrl = streamUrl,
    resolvedStreamUrl = resolvedStreamUrl,
    homepageUrl = homepageUrl,
    faviconUrl = faviconUrl,
    country = country,
    countryCode = countryCode,
    subdivision = subdivision,
    state = state,
    language = language,
    tags = tags.split('\u001f').filter(String::isNotBlank),
    codec = codec,
    bitrateKbps = bitrateKbps,
    isHls = isHls,
    isOnline = isOnline,
    lastCheckAtEpochMs = lastCheckAtEpochMs,
    votes = votes,
    clickCount = clickCount,
    clickTrend = clickTrend,
    hasSslError = hasSslError,
    latitude = latitude,
    longitude = longitude,
    updatedAtEpochMs = updatedAtEpochMs,
    isFavorite = isFavorite,
    favoritedAtEpochMs = favoritedAt,
    playCount = playCount,
    activePlaybackMs = activePlaybackMs,
    lastPlayedAtEpochMs = lastPlayedAt,
)

private fun BackupStation.toEntity() = StationEntity(
    id = id,
    changeId = changeId,
    name = normalizeStationName(name),
    nameNormalized = normalizeStationName(name).lowercase(),
    streamUrl = streamUrl,
    resolvedStreamUrl = resolvedStreamUrl,
    homepageUrl = homepageUrl,
    faviconUrl = faviconUrl,
    country = country,
    countryCode = countryCode,
    subdivision = subdivision,
    state = state,
    language = language,
    tags = tags.joinToString("\u001f"),
    codec = codec,
    bitrateKbps = bitrateKbps,
    isHls = isHls,
    isOnline = isOnline,
    lastCheckAtEpochMs = lastCheckAtEpochMs,
    votes = votes,
    clickCount = clickCount,
    clickTrend = clickTrend,
    hasSslError = hasSslError,
    latitude = latitude,
    longitude = longitude,
    updatedAtEpochMs = updatedAtEpochMs,
    isFavorite = isFavorite,
    favoritedAt = favoritedAtEpochMs,
    playCount = playCount,
    activePlaybackMs = activePlaybackMs,
    lastPlayedAt = lastPlayedAtEpochMs,
)
