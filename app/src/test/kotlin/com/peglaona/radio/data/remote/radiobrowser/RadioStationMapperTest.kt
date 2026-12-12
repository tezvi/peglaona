package com.peglaona.radio.data.remote.radiobrowser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RadioStationMapperTest {
    @Test
    fun mapsValidStationAndNormalizesTags() {
        val mapped = RadioStationMapper.map(
            validStation(tags = "Rock,  Alternative,Rock", lastCheckOk = 1),
        )

        assertEquals(listOf("rock", "alternative"), mapped?.tags)
        assertEquals("US", mapped?.countryCode)
        assertEquals(true, mapped?.isOnline)
    }

    @Test
    fun rejectsStationWithoutWebStreamUrl() {
        val mapped = RadioStationMapper.map(validStation(url = "file:///tmp/stream"))

        assertNull(mapped)
    }

    @Test
    fun handlesInvalidTimestamp() {
        val mapped = RadioStationMapper.map(validStation(lastChangeTime = "not-a-time"))

        assertEquals(0L, mapped?.updatedAtEpochMs)
    }

    @Test
    fun handlesMissingSubdivision() {
        val mapped = RadioStationMapper.map(validStation(subdivision = null))

        assertNull(mapped?.subdivision)
    }

    @Test
    fun isolatesMalformedOptionalUrl() {
        val mapped =
            RadioStationMapper.map(validStation(favicon = "https://example.test/icon.png "))

        assertEquals("https://example.test/icon.png", mapped?.faviconUrl)
    }

    private fun validStation(
        url: String = "https://stream.example.test/radio",
        tags: String = "",
        lastCheckOk: Int = 0,
        lastChangeTime: String = "2025-01-01T00:00:00Z",
        subdivision: String? = "US-CA",
        favicon: String = "https://example.test/icon.png",
    ) = RadioStationDto(
        stationuuid = "station-1",
        name = "Example Radio",
        url = url,
        resolvedUrl = url,
        homepage = "https://example.test",
        favicon = favicon,
        country = "United States",
        countrycode = "us",
        subdivision = subdivision,
        tags = tags,
        codec = "MP3",
        bitrate = 128,
        lastCheckOk = lastCheckOk,
        lastChangeTime = lastChangeTime,
    )
}
