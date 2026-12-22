package com.peglaona.radio

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.peglaona.radio.service.playback.PlaybackManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class RoutinePlayActivity : ComponentActivity() {
    @Inject
    lateinit var playbackManager: PlaybackManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (
            intent.action == ACTION_PLAY_LAST &&
                (intent.data == null || intent.data?.scheme == ROUTINE_SCHEME)
        ) {
            playbackManager.playLastStation()
        }
        finish()
    }

    companion object {
        const val ACTION_PLAY_LAST = "com.peglaona.radio.action.PLAY_LAST"
        const val ROUTINE_SCHEME = "peglaona-routine-play"
    }
}
