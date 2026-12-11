package com.peglaona.radio.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.data.local.CatalogProviderProgressEntity
import com.peglaona.radio.data.local.CatalogSyncJobEntity
import com.peglaona.radio.domain.repository.CatalogSyncRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SyncProgressUiState(
    val job: CatalogSyncJobEntity? = null,
    val providers: List<CatalogProviderProgressEntity> = emptyList(),
)

@HiltViewModel
class SyncProgressViewModel @Inject constructor(
    private val repository: CatalogSyncRepository,
) : ViewModel() {
    val state: StateFlow<SyncProgressUiState> = combine(
        repository.latestJob,
        repository.latestProviderProgress,
    ) { job, providers ->
        SyncProgressUiState(job, providers)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncProgressUiState())

    fun cancel() {
        viewModelScope.launch { repository.cancel() }
    }
}
