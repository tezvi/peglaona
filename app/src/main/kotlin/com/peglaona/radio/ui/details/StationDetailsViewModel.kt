package com.peglaona.radio.ui.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.domain.repository.StationRepository
import com.peglaona.radio.service.playback.PlaybackManager
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.service.playback.PlaybackUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StationDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val stationRepository: StationRepository,
    private val personalRepository: PersonalStationRepository,
    private val playbackManager: PlaybackManager,
) : ViewModel() {
    private val stationId: String = requireNotNull(savedStateHandle["stationId"])

    val station: StateFlow<Station?> =
        stationRepository.observeStation(stationId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val playbackState: StateFlow<PlaybackUiState> = playbackManager.state

    fun play() {
        station.value?.let(playbackManager::play)
    }

    fun toggleFavorite() {
        station.value?.let { station ->
            viewModelScope.launch {
                personalRepository.setFavorite(station.id, !station.isFavorite)
            }
        }
    }

    fun togglePlayback() = playbackManager.togglePlayback()

    fun stop() = playbackManager.stop()
}
