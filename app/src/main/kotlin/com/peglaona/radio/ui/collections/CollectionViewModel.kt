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
import kotlinx.coroutines.flow.map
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
            if (personalRepository.setFavorite(station.id, !station.isFavorite) is AppResult.Failure) {
                errorMessage.value = "Favorite could not be updated."
            }
        }
    }

    fun play(station: Station) = playbackManager.play(station)

    fun playRandomFavorite(): Boolean {
        val station = uiState.value.favorites.randomOrNull() ?: return false
        playbackManager.play(station)
        return true
    }

    fun clearHistory() {
        viewModelScope.launch {
            if (personalRepository.clearHistory() is AppResult.Failure) {
                errorMessage.value = "Listening history could not be cleared."
            }
        }
    }
}
