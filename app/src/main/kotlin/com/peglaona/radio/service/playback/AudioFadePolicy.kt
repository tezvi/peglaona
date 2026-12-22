package com.peglaona.radio.service.playback

object AudioFadePolicy {
    const val RECONNECT_FADE_DURATION_MS = 2_000L

    fun volumeAt(
        elapsedMs: Long,
        targetVolume: Float,
        durationMs: Long = RECONNECT_FADE_DURATION_MS,
    ): Float {
        val target = targetVolume.coerceIn(0f, 1f)
        if (durationMs <= 0) return target
        return target * (elapsedMs.toFloat() / durationMs).coerceIn(0f, 1f)
    }
}
