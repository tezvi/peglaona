package com.peglaona.radio.service.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.peglaona.radio.domain.model.Station

internal object StationMediaItemFactory {
    fun build(
        station: Station,
        source: StreamSource,
        fadeAfterReconnect: Boolean = false,
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(station.country.takeIf(String::isNotBlank))
            .setArtworkUri(station.faviconUrl?.let(Uri::parse))
            .setExtras(
                Bundle().apply {
                    putBoolean(BLUETOOTH_RECONNECT_FADE_EXTRA, fadeAfterReconnect)
                },
            )
            .build()
        return MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(source.url)
            .apply {
                if (source.transport == StreamTransport.Hls) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                }
            }
            .setMediaMetadata(metadata)
            .build()
    }
}
