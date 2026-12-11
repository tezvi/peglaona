package com.peglaona.radio.service.playback

import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.peglaona.radio.R

class RadioMediaNotificationProvider(context: Context) :
    DefaultMediaNotificationProvider(context) {

    override fun getMediaButtons(
        session: MediaSession,
        playerCommands: Player.Commands,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        showPauseButton: Boolean,
    ): ImmutableList<CommandButton> {
        val buttons = ImmutableList.builder<CommandButton>()
        if (playerCommands.contains(Player.COMMAND_PLAY_PAUSE)) {
            buttons.add(
                CommandButton.Builder(
                    if (showPauseButton) CommandButton.ICON_PAUSE else CommandButton.ICON_PLAY,
                )
                    .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
                    .setDisplayName(
                        if (showPauseButton) {
                            getString(R.string.pause)
                        } else {
                            getString(R.string.play)
                        },
                    )
                    .setExtras(compactViewExtras(index = 0))
                    .build(),
            )
        }
        if (playerCommands.contains(Player.COMMAND_STOP)) {
            buttons.add(
                CommandButton.Builder(CommandButton.ICON_STOP)
                    .setPlayerCommand(Player.COMMAND_STOP)
                    .setDisplayName(getString(R.string.stop))
                    .setExtras(compactViewExtras(index = 1))
                    .build(),
            )
        }
        return buttons.build()
    }

    private fun compactViewExtras(index: Int) = Bundle().apply {
        putInt(COMMAND_KEY_COMPACT_VIEW_INDEX, index)
    }

    private fun getString(id: Int): String = context.getString(id)

    private val context: Context = context.applicationContext
}
