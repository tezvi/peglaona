package com.peglaona.radio.data.catalog

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.peglaona.radio.data.local.CatalogSyncJobEntity
import com.peglaona.radio.data.local.CatalogSyncStatus
import com.peglaona.radio.data.local.CatalogProviderProgressEntity
import com.peglaona.radio.data.local.CatalogProviderSyncStatus
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.repository.CatalogSyncRepository
import com.peglaona.radio.work.CatalogSyncWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject

class RoomCatalogSyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PeglaonaDatabase,
) : CatalogSyncRepository {
    override val latestJob = database.catalogSyncDao().observeLatest()
    override val latestProviderProgress =
        database.catalogProviderProgressDao().observeLatest()

    override suspend fun enqueue(
        providers: Set<CatalogProviderId>,
        maxPerProvider: Int,
    ): String {
        require(providers.isNotEmpty())
        val jobId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        database.catalogSyncDao().upsert(
            CatalogSyncJobEntity(
                id = jobId,
                providers = providers.joinToString(",") { it.name },
                status = CatalogSyncStatus.Queued.name,
                createdAt = now,
                startedAt = null,
                finishedAt = null,
                processedStations = 0,
                mergedStations = 0,
                failedProviders = 0,
                addedStations = 0,
                updatedStations = 0,
                deletedStations = 0,
                currentStation = null,
                errorMessage = null,
            ),
        )
        database.catalogSyncDao().deleteOlderThan(now - JOB_RETENTION_MS)
        providers.forEach { provider ->
            database.catalogProviderProgressDao().upsert(
                CatalogProviderProgressEntity(
                    jobId = jobId,
                    provider = provider.name,
                    status = CatalogProviderSyncStatus.Queued.name,
                    processedStations = 0,
                    targetStations = maxPerProvider,
                    updatedAt = now,
                    currentStation = null,
                    errorMessage = null,
                ),
            )
        }
        val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .setInputData(CatalogSyncWorker.input(jobId, providers, maxPerProvider))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CATALOG_SYNC_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
        return jobId
    }

    override suspend fun enqueueIfDue(
        providers: Set<CatalogProviderId>,
        maxPerProvider: Int,
        minimumIntervalMs: Long,
    ): String? {
        val latest = database.catalogSyncDao().getLatest()
        if (latest?.status in setOf(
                CatalogSyncStatus.Queued.name,
                CatalogSyncStatus.Running.name,
            )
        ) {
            return null
        }
        val latestRefreshAt = latest?.finishedAt ?: latest?.createdAt ?: 0L
        if (System.currentTimeMillis() - latestRefreshAt < minimumIntervalMs) return null
        return enqueue(providers, maxPerProvider)
    }

    override suspend fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(CATALOG_SYNC_WORK)
        database.catalogSyncDao().getLatest()?.let { job ->
            if (job.status in setOf(
                    CatalogSyncStatus.Queued.name,
                    CatalogSyncStatus.Running.name,
                )
            ) {
                database.catalogSyncDao().finish(
                    id = job.id,
                    status = CatalogSyncStatus.Cancelled.name,
                    finishedAt = System.currentTimeMillis(),
                    errorMessage = null,
                )
                database.catalogProviderProgressDao().cancelOutstanding(
                    jobId = job.id,
                    updatedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    private companion object {
        const val CATALOG_SYNC_WORK = "catalog_pool_sync"
        const val JOB_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }
}
