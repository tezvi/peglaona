package com.peglaona.radio.service.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult
import com.peglaona.radio.MainActivity
import com.peglaona.radio.R
import com.peglaona.radio.data.repository.RoomPersonalStationRepository
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.domain.repository.StationRepository
import com.peglaona.radio.domain.usecase.PlaybackSessionTracker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PeglaonaPlaybackService : MediaSessionService() {
    @Inject
    lateinit var personalStationRepository: PersonalStationRepository
    @Inject
    lateinit var stationRepository: StationRepository
    @Inject
    lateinit var soundSettingsRepository: SoundSettingsRepository
    @Inject
    lateinit var streamMetadataStore: StreamMetadataStore
    @Inject
    lateinit var settingsRepository: SettingsRepository
    @Inject
    lateinit var bluetoothReconnectStore: BluetoothReconnectStore
    @Inject
    lateinit var bluetoothAudioRouteTracker: BluetoothAudioRouteTracker

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val playbackTracker = PlaybackSessionTracker(
        thresholdMs = RoomPersonalStationRepository.PLAY_EVENT_THRESHOLD_MS,
    )
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private var activeSinceEpochMs: Long? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var effectAudioSessionId = 0
    private var trackedStationId: String? = null
    private var fadeInJob: Job? = null
    private var fadeTargetVolume: Float? = null
    private var fadeStarted = false
    private var playAfterRestore = false
    private var missingBluetoothRouteTicks = 0
    private var reconnectAttempt: BluetoothResumeAttempt? = null
    private var reconnectSources: List<StreamSource> = emptyList()
    private var reconnectSourceIndex = 0

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setWakeMode(C.WAKE_MODE_NETWORK)
                addListener(playerListener)
            }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .setCallback(mediaSessionCallback)
            .build()
        RadioMediaNotificationProvider(this).also { provider ->
            provider.setSmallIcon(R.drawable.ic_radio_notification)
            setMediaNotificationProvider(provider)
        }
        trackActivePlayback()
        observeSoundSettings()
        bluetoothAudioRouteTracker.start()
        restoreLastStation()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_BLUETOOTH_DISCONNECTED) {
            val deviceId = intent.getStringExtra(EXTRA_BLUETOOTH_DEVICE_ID)
            if (deviceId != null && bluetoothReconnectStore.pendingPlayback(deviceId) != null) {
                player.pause()
                Log.i(BLUETOOTH_LOG_TAG, "Paused playback for matching Bluetooth disconnect")
            }
        } else if (intent?.action == ACTION_BLUETOOTH_RESUME) {
            val deviceId = intent.getStringExtra(EXTRA_BLUETOOTH_DEVICE_ID)
            val stationId = intent.getStringExtra(EXTRA_BLUETOOTH_STATION_ID)
            val token = intent.getLongExtra(EXTRA_BLUETOOTH_REQUEST_TOKEN, -1)
            if (deviceId != null && stationId != null && token >= 0) {
                resumeAfterBluetoothReconnect(deviceId, stationId, token)
            }
        } else if (intent?.action == ACTION_BLUETOOTH_ROUTE_CHECK) {
            val deviceId = intent.getStringExtra(EXTRA_BLUETOOTH_DEVICE_ID)
            val token = intent.getLongExtra(EXTRA_BLUETOOTH_REQUEST_TOKEN, -1)
            if (deviceId != null && token >= 0) {
                checkBluetoothRouteAndResume(deviceId, token)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!player.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        streamMetadataStore.clear()
        mediaSession?.release()
        player.removeListener(playerListener)
        player.release()
        releaseSoundEffects()
        bluetoothAudioRouteTracker.release()
        fadeInJob?.cancel()
        playbackTracker.reset()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun trackActivePlayback() {
        serviceScope.launch {
            while (isActive) {
                delay(PLAYBACK_TICK_MS)
                player.currentMediaItem?.mediaId?.let(playbackTracker::start)
                if (player.isPlaying) {
                    recordActiveBluetoothOutput()
                    recordActiveDuration(System.currentTimeMillis())
                }
            }
        }
    }

    private fun recordActiveBluetoothOutput() {
        if (!settingsRepository.snapshot().resumeOnBluetoothReconnect) return
        val stationId = player.currentMediaItem?.mediaId ?: return
        val deviceId = bluetoothAudioRouteTracker.currentDeviceId()
        if (deviceId == null) {
            missingBluetoothRouteTicks++
            if (missingBluetoothRouteTicks >= MISSING_ROUTE_GRACE_TICKS) {
                bluetoothReconnectStore.clearActivePlayback()
            }
        } else {
            missingBluetoothRouteTicks = 0
            bluetoothReconnectStore.recordActivePlayback(deviceId, stationId)
        }
    }

    private fun prepareFadeIn() {
        cancelFadeIn(restoreVolume = true)
        fadeTargetVolume = player.volume.takeIf { it > 0f } ?: 1f
        fadeStarted = false
        player.volume = 0f
    }

    private fun startFadeIn() {
        if (fadeStarted) return
        val targetVolume = fadeTargetVolume ?: return
        fadeStarted = true
        fadeInJob = serviceScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            while (isActive) {
                val elapsed = SystemClock.elapsedRealtime() - startedAt
                player.volume = AudioFadePolicy.volumeAt(elapsed, targetVolume)
                if (elapsed >= AudioFadePolicy.RECONNECT_FADE_DURATION_MS) break
                delay(FADE_UPDATE_MS)
            }
            player.volume = targetVolume
            fadeTargetVolume = null
            fadeStarted = false
        }
    }

    private fun cancelFadeIn(restoreVolume: Boolean) {
        fadeInJob?.cancel()
        fadeInJob = null
        if (restoreVolume) {
            fadeTargetVolume?.let { player.volume = it }
        }
        fadeTargetVolume = null
        fadeStarted = false
    }

    private fun observeSoundSettings() {
        serviceScope.launch {
            soundSettingsRepository.state.collectLatest { settings ->
                applySoundSettings(player.audioSessionId, settings)
            }
        }
    }

    private fun restoreLastStation() {
        serviceScope.launch {
            val stationId = settingsRepository.lastPlayedStationId() ?: return@launch
            val station = stationRepository.getStation(stationId) ?: return@launch
            val source = StreamTransportPolicy.sources(station).firstOrNull() ?: return@launch
            if (player.currentMediaItem != null) return@launch
            player.setMediaItem(StationMediaItemFactory.build(station, source))
            player.prepare()
            if (playAfterRestore) {
                playAfterRestore = false
                player.play()
            }
        }
    }

    private fun resumeAfterBluetoothReconnect(
        deviceId: String,
        stationId: String,
        requestToken: Long,
    ) {
        serviceScope.launch {
            val pending = bluetoothReconnectStore.pendingPlayback(deviceId)
            if (pending?.stationId != stationId) {
                bluetoothReconnectStore.retryResume(deviceId, requestToken)
                Log.w(BLUETOOTH_LOG_TAG, "Ignored stale Bluetooth resume request")
                return@launch
            }
            val station = stationRepository.getStation(stationId)
            val source = station?.let(StreamTransportPolicy::sources)?.firstOrNull()
            if (station == null || source == null) {
                bluetoothReconnectStore.clear()
                Log.w(BLUETOOTH_LOG_TAG, "Cleared Bluetooth resume for unavailable station")
                return@launch
            }
            reconnectAttempt = BluetoothResumeAttempt(deviceId, stationId, requestToken)
            reconnectSources = StreamTransportPolicy.sources(station)
            reconnectSourceIndex = 0
            player.setMediaItem(
                StationMediaItemFactory.build(
                    station,
                    source,
                    fadeAfterReconnect = true,
                ),
            )
            player.prepare()
            player.play()
        }
    }

    private fun checkBluetoothRouteAndResume(deviceId: String, requestToken: Long) {
        serviceScope.launch {
            repeat(3) { attempt ->
                delay(BLUETOOTH_ROUTE_CHECK_DELAYS_MS[attempt])
                val routeDeviceId = bluetoothAudioRouteTracker.currentDeviceId()
                if (routeDeviceId != deviceId) return@repeat
                val pending = bluetoothReconnectStore.beginResume(deviceId, requestToken)
                if (pending != null) {
                    resumeAfterBluetoothReconnect(deviceId, pending.stationId, requestToken)
                    return@launch
                }
            }
        }
    }

    private fun applySoundSettings(audioSessionId: Int, settings: SoundSettings) {
        if (audioSessionId <= 0) return
        runCatching {
            if (equalizer == null || effectAudioSessionId != audioSessionId) {
                releaseSoundEffects()
                effectAudioSessionId = audioSessionId
                equalizer = Equalizer(0, audioSessionId)
                bassBoost = BassBoost(0, audioSessionId)
                virtualizer = Virtualizer(0, audioSessionId)
                loudness = LoudnessEnhancer(audioSessionId)
            }
            equalizer?.apply {
                enabled = settings.enabled
                settings.bands.forEachIndexed { index, level ->
                    if (index < numberOfBands) {
                        setBandLevel(
                            index.toShort(),
                            level.toShort().coerceIn(bandLevelRange[0], bandLevelRange[1]),
                        )
                    }
                }
            }
            bassBoost?.apply {
                enabled = settings.bassBoost > 0
                setStrength((settings.bassBoost * 10).coerceIn(0, 1_000).toShort())
            }
            virtualizer?.apply {
                enabled = settings.virtualizer > 0
                setStrength((settings.virtualizer * 10).coerceIn(0, 1_000).toShort())
            }
            loudness?.apply {
                enabled = settings.loudnessGain > 0
                setTargetGain(settings.loudnessGain.coerceIn(0, 2_000))
            }
        }
    }

    private fun releaseSoundEffects() {
        equalizer?.release()
        bassBoost?.release()
        virtualizer?.release()
        loudness?.release()
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudness = null
        effectAudioSessionId = 0
    }

    private suspend fun recordActiveDuration(nowEpochMs: Long) {
        val elapsed = activeSinceEpochMs?.let { (nowEpochMs - it).coerceAtLeast(0) } ?: return
        activeSinceEpochMs = nowEpochMs
        recordCountedPlay(elapsed)
    }

    private suspend fun recordCountedPlay(elapsed: Long) {
        playbackTracker.addActiveDuration(elapsed)?.let { countedPlay ->
            personalStationRepository.recordPlay(
                stationId = countedPlay.stationId,
                activePlaybackMs = countedPlay.activePlaybackMs,
            )
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            applySoundSettings(audioSessionId, soundSettingsRepository.state.value)
        }

        override fun onMetadata(metadata: Metadata) {
            val title = (metadata.length() - 1 downTo 0)
                .map(metadata::get)
                .filterIsInstance<IcyInfo>()
                .firstOrNull()
                ?.title
                ?: return
            val stationId = player.currentMediaItem?.mediaId ?: return
            streamMetadataStore.update(stationId, title)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            streamMetadataStore.clear()
            missingBluetoothRouteTicks = 0
            if (mediaItem?.mediaMetadata?.extras
                    ?.getBoolean(BLUETOOTH_RECONNECT_FADE_EXTRA) == true
            ) {
                prepareFadeIn()
            } else {
                cancelFadeIn(restoreVolume = true)
            }
            val nextStationId = mediaItem?.mediaId
            if (nextStationId == trackedStationId) {
                return
            }
            val now = System.currentTimeMillis()
            val elapsed = activeSinceEpochMs?.let { (now - it).coerceAtLeast(0) }
            activeSinceEpochMs = null
            val countedPlay = elapsed?.let(playbackTracker::addActiveDuration)
            playbackTracker.reset()
            countedPlay?.let { play ->
                serviceScope.launch {
                    personalStationRepository.recordPlay(
                        stationId = play.stationId,
                        activePlaybackMs = play.activePlaybackMs,
                    )
                }
            }
            trackedStationId = nextStationId
            nextStationId?.let(playbackTracker::start)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val now = System.currentTimeMillis()
            if (isPlaying) {
                reconnectAttempt?.takeIf { it.stationId == player.currentMediaItem?.mediaId }
                    ?.let { attempt ->
                        if (
                            bluetoothReconnectStore.completeResume(
                                attempt.deviceId,
                                attempt.requestToken,
                            )
                        ) {
                            Log.i(BLUETOOTH_LOG_TAG, "Bluetooth reconnect playback accepted")
                            reconnectAttempt = null
                        }
                    }
                recordActiveBluetoothOutput()
                startFadeIn()
                activeSinceEpochMs = now
            } else {
                val elapsed = activeSinceEpochMs?.let { (now - it).coerceAtLeast(0) }
                activeSinceEpochMs = null
                if (elapsed != null) serviceScope.launch { recordCountedPlay(elapsed) }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                bluetoothReconnectStore.clearActivePlayback()
                cancelFadeIn(restoreVolume = true)
                streamMetadataStore.clear()
                activeSinceEpochMs = null
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val attempt = reconnectAttempt
            if (attempt != null) {
                val nextIndex = StreamTransportPolicy.fallbackIndexAfter(
                    reconnectSourceIndex,
                    reconnectSources,
                    error.errorCode,
                )
                if (nextIndex != null) {
                    val stationId = attempt.stationId
                    serviceScope.launch {
                        val station = stationRepository.getStation(stationId) ?: run {
                            bluetoothReconnectStore.clear()
                            return@launch
                        }
                        reconnectSourceIndex = nextIndex
                        player.setMediaItem(
                            StationMediaItemFactory.build(
                                station,
                                reconnectSources[nextIndex],
                                fadeAfterReconnect = true,
                            ),
                        )
                        player.prepare()
                        player.play()
                    }
                    Log.i(BLUETOOTH_LOG_TAG, "Retrying Bluetooth reconnect with fallback stream")
                } else {
                    bluetoothReconnectStore.retryResume(attempt.deviceId, attempt.requestToken)
                    reconnectAttempt = null
                    reconnectSources = emptyList()
                    Log.w(BLUETOOTH_LOG_TAG, "Bluetooth reconnect failed; retaining pending state")
                }
            } else {
                bluetoothReconnectStore.clear()
            }
            cancelFadeIn(restoreVolume = true)
            streamMetadataStore.clear()
        }
    }

    private val mediaSessionCallback = object : MediaSession.Callback {
        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int {
            if (playerCommand == Player.COMMAND_PLAY_PAUSE && player.currentMediaItem == null) {
                playAfterRestore = true
            }
            if (playerCommand in MANUAL_PLAYBACK_COMMANDS) {
                bluetoothReconnectStore.clear()
                reconnectAttempt = null
            }
            if (playerCommand in FADE_CANCEL_COMMANDS) {
                cancelFadeIn(restoreVolume = true)
            }
            return SessionResult.RESULT_SUCCESS
        }
    }

    companion object {
        internal const val ACTION_BLUETOOTH_DISCONNECTED =
            "com.peglaona.radio.playback.action.BLUETOOTH_DISCONNECTED"
        internal const val ACTION_BLUETOOTH_RESUME =
            "com.peglaona.radio.playback.action.BLUETOOTH_RESUME"
        internal const val ACTION_BLUETOOTH_ROUTE_CHECK =
            "com.peglaona.radio.playback.action.BLUETOOTH_ROUTE_CHECK"
        internal const val EXTRA_BLUETOOTH_DEVICE_ID =
            "com.peglaona.radio.playback.extra.BLUETOOTH_DEVICE_ID"
        internal const val EXTRA_BLUETOOTH_STATION_ID =
            "com.peglaona.radio.playback.extra.BLUETOOTH_STATION_ID"
        internal const val EXTRA_BLUETOOTH_REQUEST_TOKEN =
            "com.peglaona.radio.playback.extra.BLUETOOTH_REQUEST_TOKEN"
        const val BLUETOOTH_LOG_TAG = "PeglaonaBluetooth"
        val BLUETOOTH_ROUTE_CHECK_DELAYS_MS = listOf(250L, 500L, 750L)
        const val PLAYBACK_TICK_MS = 1_000L
        const val MISSING_ROUTE_GRACE_TICKS = 3
        const val FADE_UPDATE_MS = 16L
        val MANUAL_PLAYBACK_COMMANDS = setOf(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_STOP,
            Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_CHANGE_MEDIA_ITEMS,
        )
        val FADE_CANCEL_COMMANDS = MANUAL_PLAYBACK_COMMANDS + setOf(
            Player.COMMAND_SET_VOLUME,
        )
    }

    private data class BluetoothResumeAttempt(
        val deviceId: String,
        val stationId: String,
        val requestToken: Long,
    )
}
