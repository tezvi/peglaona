package com.peglaona.radio.ui.collections

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RandomStationSelectionTest {
    @Test
    fun singleStationIsANoOp() {
        assertNull(randomDifferentOrNull(listOf("station-1"), null, { it }))
    }

    @Test
    fun doesNotSelectCurrentStation() {
        repeat(100) {
            val station = randomDifferentOrNull(
                listOf("station-1", "station-2", "station-3"),
                "station-1",
                { it },
            )

            assertNotEquals("station-1", station)
        }
    }
}
