package com.peglaona.radio.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackSessionTrackerTest {
    @Test
    fun countsExactlyOnceAtThreshold() {
        val tracker = PlaybackSessionTracker(thresholdMs = 30_000)
        tracker.start("station-1")

        assertNull(tracker.addActiveDuration(29_999))
        assertEquals(
            PlaybackSessionTracker.CountedPlay("station-1", 30_001),
            tracker.addActiveDuration(2),
        )
        assertNull(tracker.addActiveDuration(60_000))
    }

    @Test
    fun switchStartsIndependentSession() {
        val tracker = PlaybackSessionTracker(thresholdMs = 30_000)
        tracker.start("station-1")
        tracker.addActiveDuration(20_000)
        tracker.start("station-2")

        assertNull(tracker.addActiveDuration(20_000))
        assertEquals(
            PlaybackSessionTracker.CountedPlay("station-2", 30_000),
            tracker.addActiveDuration(10_000),
        )
    }
}
