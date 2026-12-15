package com.peglaona.radio.service.playback

import com.peglaona.radio.domain.model.Station
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamTransportPolicyTest {
    @Test
    fun prefersHlsPlaylistAndKeepsDistinctProgressiveFallback() {
        val sources = StreamTransportPolicy.sources(
            station(
                streamUrl = "https://radio.test/live",
                resolvedStreamUrl = "https://cdn.test/live.m3u8?token=abc",
            ),
        )

        assertEquals(
            listOf(
                StreamSource("https://cdn.test/live.m3u8?token=abc", StreamTransport.Hls),
                StreamSource("https://radio.test/live", StreamTransport.Progressive),
            ),
            sources,
        )
    }

    @Test
    fun usesExtensionlessResolvedUrlAsHlsWhenProviderMarksIt() {
        assertEquals(
            StreamTransport.Hls,
            StreamTransportPolicy.sources(
                station(
                    streamUrl = "https://radio.test/live",
                    resolvedStreamUrl = "https://cdn.test/endpoint",
                    isHls = true,
                ),
            ).first().transport,
        )
    }

    @Test
    fun fallsBackFromHlsOnceOnly() {
        val sources = listOf(
            StreamSource("https://radio.test/live.m3u8", StreamTransport.Hls),
            StreamSource("https://radio.test/live.mp3", StreamTransport.Progressive),
        )

        assertEquals(1, StreamTransportPolicy.fallbackIndexAfter(0, sources, 2_004))
        assertNull(StreamTransportPolicy.fallbackIndexAfter(1, sources, 2_004))
    }

    @Test
    fun deduplicatesEquivalentUrlsAndDoesNotRedirectLoop() {
        val sources = StreamTransportPolicy.sources(
            station(
                streamUrl = "https://radio.test/live.m3u8",
                resolvedStreamUrl = "https://radio.test/live.m3u8/",
            ),
        )

        assertEquals(1, sources.size)
        assertNull(StreamTransportPolicy.fallbackIndexAfter(0, sources, 2_004))
    }

    @Test
    fun classifiesNetworkAndFormatFailuresDifferently() {
        assertEquals(
            "The station stream could not be reached.",
            StreamTransportPolicy.terminalErrorMessage(2_004),
        )
        assertEquals(
            "This stream format is not supported on this device.",
            StreamTransportPolicy.terminalErrorMessage(3_001),
        )
    }

    private fun station(
        streamUrl: String,
        resolvedStreamUrl: String,
        isHls: Boolean = false,
    ) = Station(
        id = "station-1",
        changeId = null,
        name = "Test Radio",
        streamUrl = streamUrl,
        resolvedStreamUrl = resolvedStreamUrl,
        homepageUrl = null,
        faviconUrl = null,
        country = "Test",
        countryCode = "XX",
        subdivision = null,
        state = null,
        language = "",
        tags = emptyList(),
        codec = null,
        bitrateKbps = null,
        isHls = isHls,
        isOnline = true,
        lastCheckAtEpochMs = null,
        votes = 0,
        clickCount = 0,
        clickTrend = 0,
        hasSslError = false,
        latitude = null,
        longitude = null,
        updatedAtEpochMs = 0,
    )
}
