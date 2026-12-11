package com.peglaona.radio.domain.catalog

import com.peglaona.radio.domain.model.Station
import org.junit.Assert.assertEquals
import org.junit.Test

class StationIdentityTest {
    @Test
    fun normalizesProtocolAndTrackingForDeduplication() {
        val first = station("http://STREAM.example.test/live/?utm_source=a&token=1")
        val second = station("https://stream.example.test/live?token=1&utm_medium=b")

        assertEquals(
            StationIdentity.canonical(first),
            StationIdentity.canonical(second),
        )
    }

    private fun station(url: String) = Station(
        id = url,
        changeId = null,
        name = "Test",
        streamUrl = url,
        resolvedStreamUrl = null,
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
        isHls = false,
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
