package com.peglaona.radio.domain.usecase

class PlaybackSessionTracker(
    private val thresholdMs: Long,
) {
    private var stationId: String? = null
    private var activeMs = 0L
    private var counted = false

    fun start(stationId: String) {
        if (this.stationId != stationId) {
            reset()
            this.stationId = stationId
        }
    }

    fun addActiveDuration(durationMs: Long): CountedPlay? {
        val currentStationId = stationId ?: return null
        if (durationMs <= 0 || counted) return null
        activeMs += durationMs
        if (activeMs < thresholdMs) return null
        counted = true
        return CountedPlay(currentStationId, activeMs)
    }

    fun reset() {
        stationId = null
        activeMs = 0
        counted = false
    }

    data class CountedPlay(
        val stationId: String,
        val activePlaybackMs: Long,
    )
}
