package com.peglaona.radio.service.playback

import com.peglaona.radio.domain.model.Station
import java.net.URI

internal data class StreamSource(
    val url: String,
    val transport: StreamTransport,
)

internal enum class StreamTransport {
    Hls,
    Progressive,
}

internal object StreamTransportPolicy {
    fun sources(station: Station): List<StreamSource> {
        val urls = listOfNotNull(
            station.resolvedStreamUrl?.trim()?.takeIf(String::isNotEmpty),
            station.streamUrl.trim().takeIf(String::isNotEmpty),
        ).distinctBy(::normalizeUrl)

        if (urls.isEmpty()) return emptyList()

        val anyPlaylist = urls.any(::isHlsPlaylist)
        val classified = urls.mapIndexed { index, url ->
            StreamSource(
                url = url,
                transport = when {
                    isHlsPlaylist(url) -> StreamTransport.Hls
                    station.isHls && !anyPlaylist && index == 0 -> StreamTransport.Hls
                    else -> StreamTransport.Progressive
                },
            )
        }
        return classified.sortedBy { it.transport != StreamTransport.Hls }
    }

    fun fallbackIndexAfter(
        currentIndex: Int,
        sources: List<StreamSource>,
        errorCode: Int,
    ): Int? {
        if (sources.getOrNull(currentIndex)?.transport != StreamTransport.Hls) return null
        return sources.indices
            .asSequence()
            .drop(currentIndex + 1)
            .firstOrNull { sources[it].transport == StreamTransport.Progressive }
    }

    fun terminalErrorMessage(errorCode: Int): String = when (errorCode) {
        2_004, 2_005, 2_006, 2_007, 2_008 -> "The station stream could not be reached."
        3_001, 3_002 -> "This stream format is not supported on this device."
        else -> "The station stream is malformed or currently unavailable."
    }

    private fun isHlsPlaylist(value: String): Boolean = try {
        val path = URI(value).path.orEmpty().trimEnd('/').lowercase()
        path.endsWith(".m3u8")
    } catch (_: Exception) {
        value.substringBefore('?').substringBefore('#').endsWith(".m3u8", true)
    }

    private fun normalizeUrl(value: String): String =
        value.trim().let { if (it.endsWith('/')) it.dropLast(1) else it }
}
