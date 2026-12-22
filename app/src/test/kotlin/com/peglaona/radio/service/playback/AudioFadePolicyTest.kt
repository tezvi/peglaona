package com.peglaona.radio.service.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioFadePolicyTest {
    @Test
    fun fadesLinearlyOverTwoSeconds() {
        assertEquals(0f, AudioFadePolicy.volumeAt(0, 1f), 0f)
        assertEquals(0.25f, AudioFadePolicy.volumeAt(500, 1f), 0.0001f)
        assertEquals(0.5f, AudioFadePolicy.volumeAt(1_000, 1f), 0.0001f)
        assertEquals(1f, AudioFadePolicy.volumeAt(2_000, 1f), 0f)
    }

    @Test
    fun clampsFadeToConfiguredVolumeAndDuration() {
        assertEquals(0f, AudioFadePolicy.volumeAt(-1, 0.6f), 0f)
        assertEquals(0.3f, AudioFadePolicy.volumeAt(1_000, 0.6f), 0.0001f)
        assertEquals(0.6f, AudioFadePolicy.volumeAt(3_000, 0.6f), 0f)
        assertEquals(0.5f, AudioFadePolicy.volumeAt(1_000, 2f), 0f)
        assertEquals(0f, AudioFadePolicy.volumeAt(1_000, -1f), 0f)
    }
}
