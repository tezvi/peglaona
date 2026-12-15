package com.peglaona.radio.service.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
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
import com.peglaona.radio.MainActivity
import com.peglaona.radio.R
import com.peglaona.radio.data.repository.RoomPersonalStationRepository
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.domain.usecase.PlaybackSessionTracker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    lateinit var soundSettingsRepository: SoundSettingsRepository
    @Inject
    lateinit var streamMetadataStore: StreamMetadataStore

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
            .build()
        RadioMediaNotificationProvider(this).also { provider ->
            provider.setSmallIcon(R.drawable.ic_radio_notification)
            setMediaNotificationProvider(provider)
        }
        trackActivePlayback()
        observeSoundSettings()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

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
                    recordActiveDuration(System.currentTimeMillis())
                }
            }
        }
    }

    private fun observeSoundSettings() {
        serviceScope.launch {
            soundSettingsRepository.state.collectLatest { settings ->
                applySoundSettings(player.audioSessionId, settings)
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
                activeSinceEpochMs = now
            } else {
                val elapsed = activeSinceEpochMs?.let { (now - it).coerceAtLeast(0) }
                activeSinceEpochMs = null
                if (elapsed != null) serviceScope.launch { recordCountedPlay(elapsed) }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                streamMetadataStore.clear()
                activeSinceEpochMs = null
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            streamMetadataStore.clear()
        }
    }

    private companion object {
        const val PLAYBACK_TICK_MS = 1_000L
    }
}
