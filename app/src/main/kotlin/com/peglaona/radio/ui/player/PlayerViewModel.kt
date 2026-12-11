package com.peglaona.radio.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.domain.repository.StationRepository
import com.peglaona.radio.service.playback.PlaybackManager
import com.peglaona.radio.service.playback.PlaybackUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackManager: PlaybackManager,
    private val personalRepository: PersonalStationRepository,
    stationRepository: StationRepository,
) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val persistedStation = playbackManager.state.flatMapLatest { playback ->
        playback.station?.let { stationRepository.observeStation(it.id) } ?: flowOf(null)
    }

    val state: StateFlow<PlaybackUiState> = combine(
        playbackManager.state,
        persistedStation,
    ) { playback, station ->
        playback.copy(station = station ?: playback.station)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PlaybackUiState())

    fun togglePlayback() = playbackManager.togglePlayback()
    fun stop() = playbackManager.stop()
    fun retry() = state.value.station?.let(playbackManager::play)

    fun toggleFavorite() {
        val station = state.value.station ?: return
        viewModelScope.launch {
            personalRepository.setFavorite(station.id, !station.isFavorite)
        }
    }
}
