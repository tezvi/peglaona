package com.peglaona.radio.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.peglaona.radio.data.catalog.CatalogPoolService
import com.peglaona.radio.data.local.CatalogSyncStatus
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.domain.catalog.CatalogProviderId
import kotlinx.coroutines.CancellationException
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import com.peglaona.radio.notification.CatalogSyncNotification

@HiltWorker
class CatalogSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val poolService: CatalogPoolService,
    private val database: PeglaonaDatabase,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        val providerIds = inputData.getStringArray(KEY_PROVIDERS)
            ?.mapNotNull { runCatching { CatalogProviderId.valueOf(it) }.getOrNull() }
            ?.toSet()
            .orEmpty()
        val maxPerProvider = inputData.getInt(KEY_LIMIT, DEFAULT_PROVIDER_LIMIT)
            .coerceAtLeast(MIN_PROVIDER_LIMIT)
        if (providerIds.isEmpty()) return Result.failure()

        return try {
            poolService.pool(jobId, providerIds, maxPerProvider)
            database.catalogSyncDao().get(jobId)?.let {
                CatalogSyncNotification.show(applicationContext, it)
            }
            Result.success()
        } catch (cancellation: CancellationException) {
            database.catalogSyncDao().finish(
                id = jobId,
                status = CatalogSyncStatus.Cancelled.name,
                finishedAt = System.currentTimeMillis(),
                errorMessage = null,
            )
            database.catalogProviderProgressDao().cancelOutstanding(
                jobId = jobId,
                updatedAt = System.currentTimeMillis(),
            )
            throw cancellation
        } catch (failure: Exception) {
            database.catalogSyncDao().finish(
                id = jobId,
                status = CatalogSyncStatus.Failed.name,
                finishedAt = System.currentTimeMillis(),
                errorMessage = failure.message?.take(240),
            )
            database.catalogProviderProgressDao().failOutstanding(
                jobId = jobId,
                updatedAt = System.currentTimeMillis(),
                errorMessage = failure.message?.take(240),
            )
            Result.retry()
        }
    }

    companion object {
        const val KEY_JOB_ID = "job_id"
        const val KEY_PROVIDERS = "providers"
        const val KEY_LIMIT = "provider_limit"
        const val DEFAULT_PROVIDER_LIMIT = 5_000
        const val MIN_PROVIDER_LIMIT = 100

        fun input(jobId: String, providers: Set<CatalogProviderId>, maxPerProvider: Int): Data =
            Data.Builder()
                .putString(KEY_JOB_ID, jobId)
                .putStringArray(KEY_PROVIDERS, providers.map { it.name }.toTypedArray())
                .putInt(KEY_LIMIT, maxPerProvider)
                .build()
    }
}
