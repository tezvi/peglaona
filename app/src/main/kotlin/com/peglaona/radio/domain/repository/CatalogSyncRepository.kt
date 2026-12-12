package com.peglaona.radio.domain.repository

import com.peglaona.radio.data.local.CatalogProviderProgressEntity
import com.peglaona.radio.data.local.CatalogSyncJobEntity
import com.peglaona.radio.domain.catalog.CatalogProviderId
import kotlinx.coroutines.flow.Flow

interface CatalogSyncRepository {
    val latestJob: Flow<CatalogSyncJobEntity?>
    val latestProviderProgress: Flow<List<CatalogProviderProgressEntity>>
    suspend fun enqueue(providers: Set<CatalogProviderId>, maxPerProvider: Int): String
    suspend fun enqueueIfDue(
        providers: Set<CatalogProviderId>,
        maxPerProvider: Int,
        minimumIntervalMs: Long,
    ): String?

    suspend fun cancel()
}
