package com.peglaona.radio.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.core.common.AppResult
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.service.playback.PlaybackManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CollectionUiState(
    val favorites: List<Station> = emptyList(),
    val history: List<Station> = emptyList(),
    val mostPlayed: List<Station> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class CollectionViewModel @Inject constructor(
    private val personalRepository: PersonalStationRepository,
    private val playbackManager: PlaybackManager,
) : ViewModel() {
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CollectionUiState> = combine(
        personalRepository.observeFavorites(),
        personalRepository.observeHistory(),
        personalRepository.observeMostPlayed(),
        errorMessage,
    ) { favorites, history, mostPlayed, error ->
        CollectionUiState(favorites, history, mostPlayed, error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionUiState())

    fun toggleFavorite(station: Station) {
        viewModelScope.launch {
            if (personalRepository.setFavorite(
                    station.id,
                    !station.isFavorite
                ) is AppResult.Failure
            ) {
                errorMessage.value = "Favorite could not be updated."
            }
        }
    }

    fun play(station: Station) = playbackManager.play(station)

    fun playRandomFavorite(stations: List<Station>): Station? {
        val station = randomDifferentOrNull(
            items = stations,
            currentKey = playbackManager.state.value.station?.id,
            key = Station::id,
        ) ?: return null
        playbackManager.play(station)
        return station
    }

    fun clearHistory() {
        viewModelScope.launch {
            if (personalRepository.clearHistory() is AppResult.Failure) {
                errorMessage.value = "Listening history could not be cleared."
            }
        }
    }
}

internal fun <T, K> randomDifferentOrNull(
    items: List<T>,
    currentKey: K?,
    key: (T) -> K,
): T? {
    if (items.size <= 1) return null
    return items.filterNot { key(it) == currentKey }.randomOrNull()
}
