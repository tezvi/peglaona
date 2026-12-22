package com.peglaona.radio.service.playback

data class BluetoothPlayback(
    val deviceId: String,
    val stationId: String,
)

const val BLUETOOTH_RECONNECT_FADE_EXTRA =
    "com.peglaona.radio.playback.bluetooth_reconnect_fade"

object BluetoothReconnectPolicy {
    fun canStartAttempt(
        pendingPlayback: BluetoothPlayback?,
        connectedDeviceId: String,
        attemptedDeviceId: String?,
        attemptedToken: Long,
        requestToken: Long,
        retryAfterMs: Long,
    ): Boolean {
        if (pendingPlayback?.deviceId != connectedDeviceId) return false
        return attemptedDeviceId != connectedDeviceId ||
            attemptedToken < 0 ||
            requestToken - attemptedToken >= retryAfterMs
    }

    fun selectDeviceId(
        activeA2dpDevices: List<String>,
        connectedA2dpDevices: List<String>,
        availableOutputDevices: List<String>,
    ): String? =
        activeA2dpDevices.singleDistinct()
            ?: connectedA2dpDevices.singleDistinct()
            ?: availableOutputDevices.singleDistinct()

    fun pendingAfterDisconnect(
        activePlayback: BluetoothPlayback?,
        disconnectedDeviceId: String,
    ): BluetoothPlayback? =
        activePlayback?.takeIf { it.deviceId == disconnectedDeviceId }

    fun stationAfterReconnect(
        pendingPlayback: BluetoothPlayback?,
        connectedDeviceId: String,
    ): String? =
        pendingPlayback
            ?.takeIf { it.deviceId == connectedDeviceId }
            ?.stationId

    private fun List<String>.singleDistinct(): String? =
        filter(String::isNotBlank).distinct().singleOrNull()
}
