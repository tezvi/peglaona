package com.peglaona.radio.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class StationNameTest {
    @Test
    fun stripsEdgePunctuationAndWhitespace() {
        assertEquals("Radio One", normalizeStationName("  ~#-- Radio One ^  "))
    }

    @Test
    fun keepsMeaningfulInternalPunctuation() {
        assertEquals("Rock 98.7 - Live", normalizeStationName("--- Rock 98.7 - Live ###"))
    }
}
