package com.peglaona.radio.service.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothReconnectPolicyTest {
    private val activePlayback = BluetoothPlayback(
        deviceId = "00:11:22:33:44:55",
        stationId = "station-1",
    )

    @Test
    fun onlyMatchingDeviceCanStartResumeAttempt() {
        assertTrue(
            BluetoothReconnectPolicy.canStartAttempt(
                pendingPlayback = activePlayback,
                connectedDeviceId = activePlayback.deviceId,
                attemptedDeviceId = null,
                attemptedToken = -1,
                requestToken = 1_000,
                retryAfterMs = 10_000,
            ),
        )
        assertFalse(
            BluetoothReconnectPolicy.canStartAttempt(
                pendingPlayback = activePlayback,
                connectedDeviceId = "66:77:88:99:AA:BB",
                attemptedDeviceId = null,
                attemptedToken = -1,
                requestToken = 1_000,
                retryAfterMs = 10_000,
            ),
        )
    }

    @Test
    fun deduplicatesRecentAttemptButAllowsRetryLater() {
        assertFalse(
            BluetoothReconnectPolicy.canStartAttempt(
                pendingPlayback = activePlayback,
                connectedDeviceId = activePlayback.deviceId,
                attemptedDeviceId = activePlayback.deviceId,
                attemptedToken = 1_000,
                requestToken = 5_000,
                retryAfterMs = 10_000,
            ),
        )
        assertTrue(
            BluetoothReconnectPolicy.canStartAttempt(
                pendingPlayback = activePlayback,
                connectedDeviceId = activePlayback.deviceId,
                attemptedDeviceId = activePlayback.deviceId,
                attemptedToken = 1_000,
                requestToken = 11_000,
                retryAfterMs = 10_000,
            ),
        )
    }

    @Test
    fun resolvesSingleActiveDeviceWithoutAnAvailableProfile() {
        assertEquals(
            activePlayback.deviceId,
            BluetoothReconnectPolicy.selectDeviceId(
                activeA2dpDevices = emptyList(),
                connectedA2dpDevices = emptyList(),
                availableOutputDevices = listOf(activePlayback.deviceId),
            ),
        )
    }

    @Test
    fun refusesAmbiguousBluetoothOutputs() {
        assertNull(
            BluetoothReconnectPolicy.selectDeviceId(
                activeA2dpDevices = emptyList(),
                connectedA2dpDevices = emptyList(),
                availableOutputDevices = listOf(
                    activePlayback.deviceId,
                    "66:77:88:99:AA:BB",
                ),
            ),
        )
    }

    @Test
    fun prefersExactlyOneProfileDeviceOverOutputEnumeration() {
        assertEquals(
            activePlayback.deviceId,
            BluetoothReconnectPolicy.selectDeviceId(
                activeA2dpDevices = emptyList(),
                connectedA2dpDevices = listOf(activePlayback.deviceId),
                availableOutputDevices = listOf("66:77:88:99:AA:BB"),
            ),
        )
    }

    @Test
    fun armsOnlyWhenTheActiveBluetoothDeviceDisconnects() {
        assertEquals(
            activePlayback,
            BluetoothReconnectPolicy.pendingAfterDisconnect(
                activePlayback,
                activePlayback.deviceId,
            ),
        )
        assertNull(
            BluetoothReconnectPolicy.pendingAfterDisconnect(
                activePlayback,
                "66:77:88:99:AA:BB",
            ),
        )
        assertNull(
            BluetoothReconnectPolicy.pendingAfterDisconnect(
                null,
                activePlayback.deviceId,
            ),
        )
    }

    @Test
    fun resumesStationOnlyForTheMatchingReconnect() {
        assertEquals(
            activePlayback.stationId,
            BluetoothReconnectPolicy.stationAfterReconnect(
                activePlayback,
                activePlayback.deviceId,
            ),
        )
        assertNull(
            BluetoothReconnectPolicy.stationAfterReconnect(
                activePlayback,
                "66:77:88:99:AA:BB",
            ),
        )
        assertNull(
            BluetoothReconnectPolicy.stationAfterReconnect(
                null,
                activePlayback.deviceId,
            ),
        )
    }
}
