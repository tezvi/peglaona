package com.peglaona.radio.domain.repository

import com.peglaona.radio.data.local.CatalogSyncJobEntity
import com.peglaona.radio.domain.catalog.CatalogProviderId
import kotlinx.coroutines.flow.Flow
import com.peglaona.radio.data.local.CatalogProviderProgressEntity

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
