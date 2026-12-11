package com.peglaona.radio.service.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamTitleSanitizerTest {
    @Test
    fun preservesPlainAndUnicodeTitles() {
        assertEquals("Artist - Željko", StreamTitleSanitizer.sanitize("Artist - Željko"))
        assertEquals("Track 🎵", StreamTitleSanitizer.sanitize("Track 🎵"))
    }

    @Test
    fun normalizesWhitespaceAndControlCharacters() {
        assertEquals(
            "Artist - Title",
            StreamTitleSanitizer.sanitize("  Artist\u0000\n-\tTitle\r\n"),
        )
    }

    @Test
    fun rejectsBlankAndPunctuationOnlyTitles() {
        assertNull(StreamTitleSanitizer.sanitize(null))
        assertNull(StreamTitleSanitizer.sanitize(" \t\n"))
        assertNull(StreamTitleSanitizer.sanitize(" - … "))
    }

    @Test
    fun truncatesWithoutSplittingUnicodeCodePoints() {
        val result = StreamTitleSanitizer.sanitize("🎵".repeat(201))

        assertEquals(200, result?.codePoints()?.count()?.toInt())
        assertTrue(result.orEmpty().endsWith("🎵"))
    }
}
