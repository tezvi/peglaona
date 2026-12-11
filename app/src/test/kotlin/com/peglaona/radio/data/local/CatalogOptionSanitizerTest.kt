package com.peglaona.radio.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogOptionSanitizerTest {
    @Test
    fun keepsMeaningfulValuesWithNumbers() {
        assertEquals("MP3", CatalogOptionSanitizer.sanitize("  MP3  "))
        assertEquals("FM 98.7", CatalogOptionSanitizer.sanitize("FM 98.7"))
    }

    @Test
    fun removesNumericAndPlaceholderValues() {
        listOf("123", "12-34", "#42", "-", "n/a", "unknown").forEach {
            assertNull(CatalogOptionSanitizer.sanitize(it))
        }
    }
}
