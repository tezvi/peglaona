package com.peglaona.radio.ui.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.data.local.CatalogSyncStatus
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.model.StationFilter
import com.peglaona.radio.domain.repository.CatalogSyncRepository
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.domain.repository.StationRepository
import com.peglaona.radio.service.playback.PlaybackManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BrowseUiState(
    val filter: StationFilter = StationFilter(),
    val query: String = "",
    val countries: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val countryOptions: List<String> = emptyList(),
    val tagOptions: List<String> = emptyList(),
    val states: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val codecs: List<String> = emptyList(),
    val stations: List<Station> = emptyList(),
    val stationCount: Int = 0,
    val isSyncingCatalog: Boolean = false,
    val availableInitials: Set<Char> = emptySet(),
    val isLoadingMore: Boolean = false,
    val hasMoreStations: Boolean = true,
    val filteredStationCount: Int = 0,
    val loadedOffset: Int = 0,
    val seekToken: Int = 0,
    val savedScrollIndex: Int = 0,
    val savedScrollOffset: Int = 0,
    val errorMessage: String? = null,
)

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val stationRepository: StationRepository,
    private val personalRepository: PersonalStationRepository,
    private val playbackManager: PlaybackManager,
    private val settingsRepository: SettingsRepository,
    private val catalogSyncRepository: CatalogSyncRepository,
) : ViewModel() {
    private val filter = MutableStateFlow(settingsRepository.lastStationFilter())
    private val errorMessage = MutableStateFlow<String?>(null)

    private val window = MutableStateFlow(StationWindow())
    private val isLoadingMore = MutableStateFlow(false)
    private val hasMoreStations = MutableStateFlow(true)
    private var pageOffset = 0
    private var pageGeneration = 0
    private val filteredStationCount = MutableStateFlow(0)
    private val savedScrollIndex = savedStateHandle.getStateFlow(SAVED_SCROLL_INDEX, 0)
    private val savedScrollOffset = savedStateHandle.getStateFlow(SAVED_SCROLL_OFFSET, 0)

    private val filterOptions = combine(
        stationRepository.observeCountries(),
        stationRepository.observeTags(),
        stationRepository.observeStates(),
        stationRepository.observeLanguages(),
        stationRepository.observeCodecs(),
    ) { countries, tags, states, languages, codecs ->
        FilterOptions(countries, tags, states, languages, codecs)
    }

    fun seekToOffset(offset: Int) {
        viewModelScope.launch {
            clearSavedScrollPosition()
            val generation = ++pageGeneration
            val requestedFilter = filter.value
            val target = offset.coerceIn(0, filteredStationCount.value.coerceAtLeast(1) - 1)
            isLoadingMore.value = true
            try {
                val page = stationRepository.pageStationsAt(requestedFilter, target, PAGE_SIZE)
                if (generation != pageGeneration || filter.value != requestedFilter) return@launch
                window.update { StationWindow(page, target, it.seekToken + 1) }
                pageOffset = target + page.size
                hasMoreStations.value = pageOffset < filteredStationCount.value
            } catch (_: CancellationException) {
                throw CancellationException("Station offset seek cancelled")
            } catch (_: Exception) {
                errorMessage.value = "The selected list position could not be loaded."
            } finally {
                isLoadingMore.value = false
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val initialFlow = filter.flatMapLatest(stationRepository::observeStationInitials)

    private val stationState = combine(
        window,
        isLoadingMore,
        hasMoreStations,
        filteredStationCount,
    ) { current, loading, hasMore, total ->
        StationPageState(
            current.stations,
            loading,
            hasMore,
            total,
            current.offset,
            current.seekToken
        )
    }

    private val browseContent = combine(
        filter,
        stationState,
        filterOptions,
        initialFlow,
    ) { currentFilter, paging, options, initials ->
        val (stationList, loading, hasMore, total, offset) = paging
        val seekToken = paging.seekToken
        BrowseUiState(
            filter = currentFilter,
            query = currentFilter.query,
            countries = currentFilter.countries,
            tags = currentFilter.tags,
            countryOptions = options.countries,
            tagOptions = options.tags,
            states = options.states,
            languages = options.languages,
            codecs = options.codecs,
            stations = stationList,
            isLoadingMore = loading,
            hasMoreStations = hasMore,
            filteredStationCount = total,
            loadedOffset = offset,
            seekToken = seekToken,
            availableInitials = initials.mapNotNull { it.firstOrNull() }
                .map(Char::uppercaseChar)
                .filter { it == '#' || it in 'A'..'Z' }
                .toSet(),
        )
    }

    private val browseContentWithScroll = combine(
        browseContent,
        savedScrollIndex,
        savedScrollOffset,
    ) { content, scrollIndex, scrollOffset ->
        content.copy(
            savedScrollIndex = scrollIndex,
            savedScrollOffset = scrollOffset,
        )
    }

    val uiState: StateFlow<BrowseUiState> = combine(
        browseContentWithScroll,
        stationRepository.observeStationCount(),
        catalogSyncRepository.latestJob,
        errorMessage,
    ) { content, stationCount, latestSync, error ->
        content.copy(
            stationCount = stationCount,
            isSyncingCatalog = latestSync?.status in setOf(
                CatalogSyncStatus.Queued.name,
                CatalogSyncStatus.Running.name,
            ),
            errorMessage = error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowseUiState())

    init {
        viewModelScope.launch {
            filter.collectLatest { current ->
                settingsRepository.setLastStationFilter(current)
                pageGeneration++
                pageOffset = 0
                hasMoreStations.value = true
                window.update { StationWindow(emptyList(), 0, it.seekToken + 1) }
                isLoadingMore.value = false
                filteredStationCount.value = stationRepository.countStations(current)
                loadNextPage()
            }
        }
        viewModelScope.launch {
            personalRepository.observeFavorites().collectLatest { favorites ->
                val favoriteIds = favorites.mapTo(mutableSetOf()) { it.id }
                window.update { current ->
                    current.copy(
                        stations = current.stations.map { station ->
                            station.copy(isFavorite = station.id in favoriteIds)
                        },
                    )
                }
            }
        }
        queueDailyCatalogRefresh()
    }

    private fun queueDailyCatalogRefresh() {
        viewModelScope.launch {
            val settings = settingsRepository.snapshot()
            if (!settings.autoRefreshCatalog) return@launch
            val providers = buildSet {
                if (settings.radioBrowserEnabled) add(CatalogProviderId.RadioBrowser)
                if (settings.iprdEnabled) add(CatalogProviderId.Iprd)
            }
            if (providers.isEmpty()) return@launch
            catalogSyncRepository.enqueueIfDue(
                providers = providers,
                maxPerProvider = settings.providerStationLimit,
                minimumIntervalMs = DAILY_REFRESH_MS,
            )
        }
    }

    fun updateQuery(query: String) {
        clearSavedScrollPosition()
        filter.update { it.copy(query = query) }
    }

    fun selectCountries(countries: List<String>) {
        clearSavedScrollPosition()
        filter.update { it.copy(countries = countries) }
    }

    fun selectTags(tags: List<String>) {
        clearSavedScrollPosition()
        filter.update { it.copy(tags = tags) }
    }

    fun updateFilter(update: (StationFilter) -> StationFilter) {
        clearSavedScrollPosition()
        filter.update(update)
    }

    fun clearFilters() {
        clearSavedScrollPosition()
        filter.value = StationFilter(query = filter.value.query)
    }

    fun saveScrollPosition(index: Int, offset: Int) {
        savedStateHandle[SAVED_SCROLL_INDEX] = index.coerceAtLeast(0)
        savedStateHandle[SAVED_SCROLL_OFFSET] = offset.coerceAtLeast(0)
    }

    private fun clearSavedScrollPosition() {
        savedStateHandle[SAVED_SCROLL_INDEX] = 0
        savedStateHandle[SAVED_SCROLL_OFFSET] = 0
    }

    fun toggleFavorite(station: Station) {
        viewModelScope.launch {
            if (personalRepository.setFavorite(
                    station.id,
                    !station.isFavorite
                ) is AppResult.Failure
            ) {
                errorMessage.value = "Favorite could not be saved."
            } else {
                window.update { current ->
                    current.copy(
                        stations = current.stations.map {
                            if (it.id == station.id) it.copy(isFavorite = !station.isFavorite)
                            else it
                        },
                    )
                }
            }
        }
    }

    fun play(station: Station) = playbackManager.play(station)

    suspend fun surpriseMe(): Station? {
        val stationCount = stationRepository.countStations(filter.value)
        if (stationCount <= 1) return null
        val station = stationRepository.randomStation(
            filter.value,
            playbackManager.state.value.station?.id,
        )
        if (station == null) {
            errorMessage.value = "No station matches the current filters."
            return null
        }
        playbackManager.play(station)
        window.update { current ->
            if (current.stations.any { it.id == station.id }) {
                current
            } else {
                current.copy(stations = current.stations + station)
            }
        }
        return station
    }

    fun loadMoreStations() {
        if (!isLoadingMore.value && hasMoreStations.value) {
            viewModelScope.launch { loadNextPage() }
        }
    }

    fun loadPreviousStations() {
        if (!isLoadingMore.value && window.value.offset > 0) {
            viewModelScope.launch { loadPreviousPage() }
        }
    }

    private suspend fun loadPreviousPage() {
        isLoadingMore.value = true
        val currentOffset = window.value.offset
        val pageSize = PAGE_SIZE.coerceAtMost(currentOffset)
        val target = currentOffset - pageSize
        val requestedFilter = filter.value
        val generation = pageGeneration
        try {
            val page = stationRepository.pageStationsAt(requestedFilter, target, pageSize)
            if (generation != pageGeneration || filter.value != requestedFilter) return
            window.update { current ->
                current.copy(
                    stations = (page + current.stations).distinctBy(Station::id),
                    offset = target,
                )
            }
        } catch (_: CancellationException) {
            throw CancellationException("Previous station page load cancelled")
        } catch (_: Exception) {
            errorMessage.value = "Previous stations could not be loaded."
        } finally {
            isLoadingMore.value = false
        }
    }

    fun seekToInitial(initial: Char) {
        viewModelScope.launch {
            clearSavedScrollPosition()
            val generation = ++pageGeneration
            isLoadingMore.value = true
            val requestedFilter = filter.value
            try {
                val sectionOffset =
                    stationRepository.firstStationOffsetForInitial(
                        requestedFilter,
                        initial.toString().lowercase(),
                    ) ?: 0
                val page = stationRepository.pageStationsAt(
                    requestedFilter,
                    sectionOffset,
                    PAGE_SIZE,
                )
                if (generation != pageGeneration || filter.value != requestedFilter) {
                    return@launch
                }
                window.update { StationWindow(page, sectionOffset, it.seekToken + 1) }
                pageOffset = sectionOffset + page.size
                hasMoreStations.value = pageOffset < filteredStationCount.value
            } catch (_: CancellationException) {
                throw CancellationException("Station section load cancelled")
            } catch (_: Exception) {
                errorMessage.value = "The selected station section could not be loaded."
            } finally {
                isLoadingMore.value = false
            }
        }
    }

    private suspend fun loadNextPage() {
        if (isLoadingMore.value) return
        isLoadingMore.value = true
        val requestedFilter = filter.value
        val requestedOffset = pageOffset
        val generation = pageGeneration
        try {
            val page = stationRepository.pageStationsAt(
                requestedFilter,
                requestedOffset,
                PAGE_SIZE,
            )
            if (generation != pageGeneration || filter.value != requestedFilter) {
                return
            }
            window.update { current ->
                current.copy(stations = (current.stations + page).distinctBy(Station::id))
            }
            pageOffset += page.size
            hasMoreStations.value = page.size == PAGE_SIZE
        } catch (_: CancellationException) {
            throw CancellationException("Station page load cancelled")
        } catch (_: Exception) {
            errorMessage.value = "More stations could not be loaded."
        } finally {
            isLoadingMore.value = false
        }
    }

    private companion object {
        const val DAILY_REFRESH_MS = 24L * 60 * 60 * 1000
        const val PAGE_SIZE = 60
        const val SAVED_SCROLL_INDEX = "browse_saved_scroll_index"
        const val SAVED_SCROLL_OFFSET = "browse_saved_scroll_offset"
    }

    private data class FilterOptions(
        val countries: List<String>,
        val tags: List<String>,
        val states: List<String>,
        val languages: List<String>,
        val codecs: List<String>,
    )

    private data class StationPageState(
        val stations: List<Station>,
        val loading: Boolean,
        val hasMore: Boolean,
        val total: Int,
        val offset: Int,
        val seekToken: Int,
    )

    private data class StationWindow(
        val stations: List<Station> = emptyList(),
        val offset: Int = 0,
        val seekToken: Int = 0,
    )
}
