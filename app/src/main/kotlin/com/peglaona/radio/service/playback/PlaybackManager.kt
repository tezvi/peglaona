package com.peglaona.radio.service.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.domain.repository.StationRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stationRepository: StationRepository,
    private val settingsRepository: SettingsRepository,
    private val streamMetadataStore: StreamMetadataStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = mutableState.asStateFlow()

    private var controller: MediaController? = null
    private var pendingStation: Station? = null
    private var currentStation: Station? = null
    private var connection: ListenableFuture<MediaController>? = null
    private var sources: List<StreamSource> = emptyList()
    private var sourceIndex = 0

    init {
        observeStreamMetadata()
        connect()
    }

    fun play(station: Station) {
        streamMetadataStore.clear()
        settingsRepository.setLastPlayedStationId(station.id)
        currentStation = station
        sources = StreamTransportPolicy.sources(station)
        sourceIndex = 0
        mutableState.value = PlaybackUiState(station, PlaybackStatus.Loading)
        pendingStation = station
        connect()
    }

    fun togglePlayback() {
        ensureConnected {
            if (it.isPlaying) {
                it.pause()
            } else {
                it.play()
            }
        }
    }

    fun stop() {
        streamMetadataStore.clear()
        controller?.stop()
        controller?.clearMediaItems()
        currentStation = null
        pendingStation = null
        sources = emptyList()
        sourceIndex = 0
        mutableState.value = PlaybackUiState()
    }

    private fun connect() {
        if (controller != null) {
            pendingStation?.let(::startStation)
            return
        }
        if (connection != null) return

        val token = SessionToken(
            context,
            ComponentName(context, PeglaonaPlaybackService::class.java),
        )
        connection = MediaController.Builder(context, token).buildAsync().also { future ->
            future.addListener(
                {
                    runCatching { future.get() }
                        .onSuccess { connectedController ->
                            connection = null
                            controller = connectedController
                            connectedController.addListener(playerListener)
                            pendingStation?.let(::startStation)
                            restoreCurrentStation()
                        }
                        .onFailure {
                            connection = null
                            mutableState.value = mutableState.value.copy(
                                status = PlaybackStatus.Error,
                                errorMessage = "Playback service could not start",
                            )
                        }
                },
                MoreExecutors.directExecutor(),
            )
        }
    }

    private fun ensureConnected(action: (MediaController) -> Unit) {
        controller?.let(action) ?: connect()
    }

    private fun startStation(station: Station) {
        sources = sources.takeIf(List<StreamSource>::isNotEmpty)
            ?: StreamTransportPolicy.sources(station)
        sourceIndex = 0
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(station.country.takeIf(String::isNotBlank))
            .setArtworkUri(station.faviconUrl?.let(Uri::parse))
            .build()
        val source = sources.firstOrNull()
        if (source == null) {
            mutableState.value = PlaybackUiState(
                station = station,
                status = PlaybackStatus.Error,
                errorMessage = "The station has no usable stream URL.",
            )
            pendingStation = null
            return
        }
        playSource(station, source, metadata, autoplay = true)
        pendingStation = null
        scope.launch { stationRepository.recordStationClick(station.id) }
    }

    private fun playSource(
        station: Station,
        source: StreamSource,
        metadata: MediaMetadata,
        autoplay: Boolean,
    ) {
        val mediaItem = MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(source.url)
            .apply {
                if (source.transport == StreamTransport.Hls) {
                    setMimeType(MIME_TYPE_HLS)
                }
            }
            .setMediaMetadata(metadata)
            .build()

        controller?.apply {
            setMediaItem(mediaItem)
            prepare()
            if (autoplay) play() else pause()
        }
        pendingStation = null
    }

    private fun useFallback(error: PlaybackException): Boolean {
        val station = currentStation ?: return false
        val nextIndex = StreamTransportPolicy.fallbackIndexAfter(
            currentIndex = sourceIndex,
            sources = sources,
            errorCode = error.errorCode,
        ) ?: return false
        val metadata = controller?.currentMediaItem?.mediaMetadata
            ?: MediaMetadata.Builder().setTitle(station.name).build()
        sourceIndex = nextIndex
        mutableState.value = mutableState.value.copy(
            status = PlaybackStatus.Reconnecting,
            errorMessage = null,
        )
        streamMetadataStore.clear()
        playSource(station, sources[nextIndex], metadata, autoplay = true)
        return true
    }

    private fun restoreCurrentStation() {
        val mediaId = controller?.currentMediaItem?.mediaId
        scope.launch {
            val station = if (mediaId != null) {
                stationRepository.getStation(mediaId)
            } else {
                settingsRepository.lastPlayedStationId()
                    ?.let { stationRepository.getStation(it) }
            }
            if (station == null) {
                updateState()
                return@launch
            }
            currentStation = station
            mutableState.value = PlaybackUiState(station = station)
            sources = StreamTransportPolicy.sources(station)
            if (mediaId == null) {
                sourceIndex = 0
                val source = sources.firstOrNull()
                if (source == null) {
                    mutableState.value = mutableState.value.copy(
                        status = PlaybackStatus.Error,
                        errorMessage = "The station has no usable stream URL.",
                    )
                    return@launch
                }
                val metadata = MediaMetadata.Builder()
                    .setTitle(station.name)
                    .setArtist(station.country.takeIf(String::isNotBlank))
                    .setArtworkUri(station.faviconUrl?.let(Uri::parse))
                    .build()
                playSource(station, source, metadata, autoplay = false)
            } else {
                val currentUri = controller?.currentMediaItem
                    ?.localConfiguration
                    ?.uri
                    ?.toString()
                sourceIndex = sources.indexOfFirst { it.url == currentUri }.coerceAtLeast(0)
            }
            updateState()
        }
    }

    private fun observeStreamMetadata() {
        scope.launch {
            streamMetadataStore.state.collect { metadata ->
                val streamTitle = metadata
                    ?.takeIf { it.stationId == currentStation?.id }
                    ?.title
                mutableState.value = mutableState.value.copy(streamTitle = streamTitle)
            }
        }
    }

    private fun streamTitleForCurrentStation(): String? =
        streamMetadataStore.state.value
            ?.takeIf { it.stationId == currentStation?.id }
            ?.title

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = updateState()

        override fun onPlayerError(error: PlaybackException) {
            if (!useFallback(error)) {
                updateState(StreamTransportPolicy.terminalErrorMessage(error.errorCode))
            }
        }
    }

    private fun updateState(errorMessageOverride: String? = null) {
        val player = controller ?: return
        val status = when {
            player.playerError != null -> PlaybackStatus.Error
            player.playbackState == Player.STATE_BUFFERING -> {
                if (player.isLoading) PlaybackStatus.Buffering else PlaybackStatus.Reconnecting
            }
            player.isPlaying -> PlaybackStatus.Playing
            player.playWhenReady -> PlaybackStatus.Loading
            player.playbackState == Player.STATE_READY -> PlaybackStatus.Paused
            else -> PlaybackStatus.Idle
        }
        mutableState.value = mutableState.value.copy(
            station = currentStation,
            status = status,
            errorMessage = errorMessageOverride ?: player.playerError?.localizedMessage,
            streamTitle = streamTitleForCurrentStation(),
        )
    }

    private companion object {
        const val MIME_TYPE_HLS = MimeTypes.APPLICATION_M3U8
    }
}
