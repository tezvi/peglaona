package com.peglaona.radio.data.remote.iprd

import com.peglaona.radio.domain.catalog.CatalogProviderId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class IprdM3uParserTest {
    @Test
    fun parsesExtendedInfoAndSkipsNonWebStreams() {
        val parser = IprdM3uParser()
        val result = parser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-logo="https://example.test/fm1.png" group-title="Hits;Pop",FM1 Nord
            https://radio.example.test/fm1-128.mp3
            #EXTINF:-1,Not supported
            file:///tmp/test.mp3
            """.trimIndent(),
            countryCode = "ch",
            sourcePath = "streams/ch/ch.m3u",
        )

        assertEquals(1, result.size)
        val station = result.single()
        assertEquals(CatalogProviderId.Iprd, station.provider)
        assertEquals("FM1 Nord", station.station.name)
        assertEquals("CH", station.station.countryCode)
        assertEquals(listOf("hits", "pop"), station.station.tags)
        assertEquals(128, station.station.bitrateKbps)
        assertFalse(station.station.isHls)
    }

    @Test
    fun recognizesHlsTransport() {
        val result = IprdM3uParser().parse(
            """
            #EXTINF:-1,Live HLS
            https://example.test/live.m3u8
            """.trimIndent(),
            "xx",
            "streams/xx/xx.m3u",
        )

        assertEquals(true, result.single().station.isHls)
    }
}
