package com.peglaona.radio.service.playback

import com.peglaona.radio.domain.model.Station

enum class PlaybackStatus {
    Idle,
    Loading,
    Playing,
    Paused,
    Buffering,
    Reconnecting,
    Error,
}

data class PlaybackUiState(
    val station: Station? = null,
    val status: PlaybackStatus = PlaybackStatus.Idle,
    val errorMessage: String? = null,
    val streamTitle: String? = null,
)
