package com.peglaona.radio.data.catalog

import androidx.room.withTransaction
import com.peglaona.radio.data.local.CatalogOptionEntity
import com.peglaona.radio.data.local.CatalogOptionSanitizer
import com.peglaona.radio.data.local.CatalogOptionType
import com.peglaona.radio.data.local.CatalogProviderProgressEntity
import com.peglaona.radio.data.local.CatalogProviderSyncStatus
import com.peglaona.radio.data.local.CatalogSyncStatus
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.data.local.StationEntity
import com.peglaona.radio.data.local.StationSourceEntity
import com.peglaona.radio.data.local.toEntity
import com.peglaona.radio.domain.catalog.CatalogProvider
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.catalog.ProviderStation
import com.peglaona.radio.domain.catalog.StationIdentity
import com.peglaona.radio.domain.model.normalizeStationName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogPoolService @Inject constructor(
    private val database: PeglaonaDatabase,
    private val providers: List<@JvmSuppressWildcards CatalogProvider>,
) {
    suspend fun pool(jobId: String, providerIds: Set<CatalogProviderId>, maxPerProvider: Int) {
        val startedAt = System.currentTimeMillis()
        val processed = AtomicInteger()
        val merged = AtomicInteger()
        val added = AtomicInteger()
        val updated = AtomicInteger()
        val deleted = AtomicInteger()
        val failed = AtomicInteger()
        val failureMessages = ConcurrentHashMap<CatalogProviderId, String>()

        database.catalogSyncDao().updateProgress(
            id = jobId,
            status = CatalogSyncStatus.Running.name,
            startedAt = startedAt,
            processedStations = 0,
            mergedStations = 0,
            addedStations = 0,
            updatedStations = 0,
            deletedStations = 0,
            currentStation = null,
            failedProviders = 0,
        )

        val selectedProviders = providers.filter { it.id in providerIds }
        coroutineScope {
            selectedProviders.map { provider ->
                async {
                    try {
                        updateProvider(
                            jobId,
                            provider.id,
                            CatalogProviderSyncStatus.Fetching,
                            0,
                            maxPerProvider,
                        )
                        val stations = provider.fetch(maxPerProvider) { _, count ->
                            currentCoroutineContext().ensureActive()
                            database.catalogSyncDao().updateProgress(
                                id = jobId,
                                status = CatalogSyncStatus.Running.name,
                                startedAt = startedAt,
                                processedStations = processed.get() + count,
                                mergedStations = merged.get(),
                                addedStations = added.get(),
                                updatedStations = updated.get(),
                                deletedStations = deleted.get(),
                                currentStation = null,
                                failedProviders = failed.get(),
                            )
                            updateProvider(
                                jobId,
                                provider.id,
                                CatalogProviderSyncStatus.Fetching,
                                count,
                                maxPerProvider,
                            )
                        }
                        updateProvider(
                            jobId,
                            provider.id,
                            CatalogProviderSyncStatus.Merging,
                            stations.size,
                            maxPerProvider,
                        )
                        val mergeResult = merge(jobId, startedAt, provider.id, stations) {
                            database.catalogSyncDao().updateProgress(
                                id = jobId,
                                status = CatalogSyncStatus.Running.name,
                                startedAt = startedAt,
                                processedStations = processed.get() + it.merged,
                                mergedStations = merged.get() + it.merged,
                                addedStations = added.get() + it.added,
                                updatedStations = updated.get() + it.updated,
                                deletedStations = deleted.get(),
                                currentStation = it.currentStation,
                                failedProviders = failed.get(),
                            )
                        }
                        processed.addAndGet(stations.size)
                        merged.addAndGet(mergeResult.merged)
                        added.addAndGet(mergeResult.added)
                        updated.addAndGet(mergeResult.updated)
                        updateProvider(
                            jobId,
                            provider.id,
                            CatalogProviderSyncStatus.Succeeded,
                            stations.size,
                            stations.size.coerceAtLeast(maxPerProvider),
                        )
                    } catch (_: CancellationException) {
                        throw CancellationException("Catalog pooling cancelled")
                    } catch (failure: Exception) {
                        val failedCount = failed.incrementAndGet()
                        val failureMessage =
                            "${provider.id}: ${failure.message ?: failure.javaClass.simpleName}"
                        failureMessages[provider.id] = failureMessage
                        updateProvider(
                            jobId,
                            provider.id,
                            CatalogProviderSyncStatus.Failed,
                            0,
                            maxPerProvider,
                            failureMessage.take(240),
                        )
                        database.catalogSyncDao().updateFailure(
                            id = jobId,
                            status = CatalogSyncStatus.Running.name,
                            failedProviders = failedCount,
                            errorMessage = failureMessages.values.sorted().joinToString("; ")
                                .take(480),
                        )
                    }
                    database.catalogSyncDao().updateProgress(
                        id = jobId,
                        status = CatalogSyncStatus.Running.name,
                        startedAt = startedAt,
                        processedStations = processed.get(),
                        mergedStations = merged.get(),
                        addedStations = added.get(),
                        updatedStations = updated.get(),
                        deletedStations = deleted.get(),
                        currentStation = null,
                        failedProviders = failed.get(),
                    )
                }
            }.awaitAll()
        }

        val status = if (failed.get() == 0) CatalogSyncStatus.Succeeded else {
            if (merged.get() > 0) CatalogSyncStatus.Succeeded else CatalogSyncStatus.Failed
        }
        val deletedCount = if (failed.get() == 0) {
            database.stationDao().markOwnedStationsUnavailable(startedAt)
        } else {
            0
        }
        deleted.addAndGet(deletedCount)
        database.catalogSyncDao().updateProgress(
            id = jobId,
            status = status.name,
            startedAt = startedAt,
            processedStations = processed.get(),
            mergedStations = merged.get(),
            addedStations = added.get(),
            updatedStations = updated.get(),
            deletedStations = deleted.get(),
            currentStation = null,
            failedProviders = failed.get(),
        )
        database.catalogSyncDao().finish(
            id = jobId,
            status = status.name,
            finishedAt = System.currentTimeMillis(),
            errorMessage = if (failed.get() > 0) {
                failureMessages.values.sorted().joinToString("; ").take(480)
            } else {
                null
            },
        )
        rebuildCatalogOptions()
    }

    private suspend fun rebuildCatalogOptions() {
        val stationDao = database.stationDao()
        val options = buildList {
            addAll(
                stationDao.catalogCountries().mapNotNull {
                    CatalogOptionSanitizer.sanitize(it)
                }.map { CatalogOptionEntity(CatalogOptionType.Country, it) },
            )
            addAll(
                stationDao.catalogStates().mapNotNull {
                    CatalogOptionSanitizer.sanitize(it)
                }.map { CatalogOptionEntity(CatalogOptionType.State, it) },
            )
            addAll(
                stationDao.catalogLanguages()
                    .flatMap { it.split(',', '\u001f') }
                    .mapNotNull(CatalogOptionSanitizer::sanitize)
                    .distinct()
                    .map { CatalogOptionEntity(CatalogOptionType.Language, it) },
            )
            addAll(
                stationDao.catalogCodecs().mapNotNull {
                    CatalogOptionSanitizer.sanitize(it)
                }.map { CatalogOptionEntity(CatalogOptionType.Codec, it) },
            )
            addAll(
                stationDao.catalogTags()
                    .flatMap { it.split('\u001f') }
                    .mapNotNull(CatalogOptionSanitizer::sanitize)
                    .distinct()
                    .map { CatalogOptionEntity(CatalogOptionType.Genre, it.lowercase()) },
            )
        }.distinct()
        if (options.isNotEmpty()) {
            database.catalogOptionDao().replace(options)
        }
    }

    private suspend fun merge(
        jobId: String,
        startedAt: Long,
        provider: CatalogProviderId,
        stations: List<ProviderStation>,
        onProgress: suspend (MergeProgress) -> Unit,
    ): MergeResult {
        var added = 0
        var updated = 0
        stations.forEachIndexed { index, providerStation ->
            currentCoroutineContext().ensureActive()
            updateProvider(
                jobId,
                provider,
                CatalogProviderSyncStatus.Merging,
                index,
                stations.size,
                currentStation = providerStation.station.name,
            )
            val canonicalKey = StationIdentity.canonical(providerStation.station)
            val isAdded = database.withTransaction {
                val sourceDao = database.stationSourceDao()
                val stationDao = database.stationDao()
                val linked = sourceDao.get(
                    providerStation.provider.name,
                    providerStation.providerStationId,
                )
                val existing = linked?.let { stationDao.get(it.stationId) }
                    ?: stationDao.getByCanonicalKey(canonicalKey)
                    ?: stationDao.get(providerStation.station.id)
                val incoming = providerStation.station.toEntity().copy(canonicalKey = canonicalKey)
                val normalizedIncoming = incoming.copy(
                    name = normalizeStationName(incoming.name),
                    nameNormalized = normalizeStationName(incoming.name).lowercase(),
                )
                val target = existing?.mergeWith(normalizedIncoming) ?: normalizedIncoming
                stationDao.upsert(listOf(target.copy(isAvailable = true)))
                sourceDao.upsert(
                    StationSourceEntity(
                        provider = providerStation.provider.name,
                        providerStationId = providerStation.providerStationId,
                        stationId = target.id,
                        lastSeenAt = System.currentTimeMillis(),
                    ),
                )
                existing == null
            }
            if (isAdded) added += 1 else updated += 1
            onProgress(
                MergeProgress(
                    merged = index + 1,
                    added = added,
                    updated = updated,
                    currentStation = providerStation.station.name,
                ),
            )
        }
        return MergeResult(added + updated, added, updated)
    }

    private suspend fun updateProvider(
        jobId: String,
        provider: CatalogProviderId,
        status: CatalogProviderSyncStatus,
        processed: Int,
        target: Int,
        errorMessage: String? = null,
        currentStation: String? = null,
    ) {
        database.catalogProviderProgressDao().upsert(
            CatalogProviderProgressEntity(
                jobId = jobId,
                provider = provider.name,
                status = status.name,
                processedStations = processed,
                targetStations = target,
                currentStation = currentStation,
                updatedAt = System.currentTimeMillis(),
                errorMessage = errorMessage,
            ),
        )
    }

    private fun StationEntity.mergeWith(incoming: StationEntity): StationEntity = copy(
        canonicalKey = incoming.canonicalKey ?: canonicalKey,
        changeId = changeId ?: incoming.changeId,
        name = if (incoming.name.isNotBlank()) incoming.name else name,
        nameNormalized = if (incoming.name.isNotBlank()) incoming.nameNormalized else nameNormalized,
        resolvedStreamUrl = incoming.resolvedStreamUrl ?: resolvedStreamUrl,
        homepageUrl = incoming.homepageUrl ?: homepageUrl,
        faviconUrl = incoming.faviconUrl ?: faviconUrl,
        country = incoming.country.ifBlank { country },
        countryCode = incoming.countryCode.ifBlank { countryCode },
        subdivision = incoming.subdivision ?: subdivision,
        state = incoming.state ?: state,
        language = incoming.language.ifBlank { language },
        tags = (tags.split('\u001f') + incoming.tags.split('\u001f'))
            .filter(String::isNotBlank)
            .distinct()
            .joinToString("\u001f"),
        codec = incoming.codec ?: codec,
        bitrateKbps = listOfNotNull(bitrateKbps, incoming.bitrateKbps).maxOrNull(),
        isHls = isHls || incoming.isHls,
        isOnline = isOnline || incoming.isOnline,
        lastCheckAtEpochMs = listOfNotNull(lastCheckAtEpochMs, incoming.lastCheckAtEpochMs)
            .maxOrNull(),
        votes = maxOf(votes, incoming.votes),
        clickCount = maxOf(clickCount, incoming.clickCount),
        clickTrend = maxOf(clickTrend, incoming.clickTrend),
        hasSslError = hasSslError && incoming.hasSslError,
        latitude = latitude ?: incoming.latitude,
        longitude = longitude ?: incoming.longitude,
        updatedAtEpochMs = maxOf(updatedAtEpochMs, incoming.updatedAtEpochMs),
    )
}

private data class MergeProgress(
    val merged: Int,
    val added: Int,
    val updated: Int,
    val currentStation: String,
)

private data class MergeResult(
    val merged: Int,
    val added: Int,
    val updated: Int,
)
