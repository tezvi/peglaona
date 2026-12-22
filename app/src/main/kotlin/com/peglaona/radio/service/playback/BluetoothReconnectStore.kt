package com.peglaona.radio.service.playback

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothReconnectStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    fun recordActivePlayback(deviceId: String, stationId: String) {
        synchronized(lock) {
            preferences.edit {
                putString(KEY_ACTIVE_DEVICE, deviceId)
                    .putString(KEY_ACTIVE_STATION, stationId)
                    .remove(KEY_PENDING_DEVICE)
                    .remove(KEY_PENDING_STATION)
            }
        }
    }

    fun clearActivePlayback() {
        synchronized(lock) {
            preferences.edit {
                remove(KEY_ACTIVE_DEVICE)
                    .remove(KEY_ACTIVE_STATION)
            }
        }
    }

    fun armAfterDisconnect(deviceId: String): Boolean {
        synchronized(lock) {
            val pending = BluetoothReconnectPolicy.pendingAfterDisconnect(
                activePlayback = readPlayback(KEY_ACTIVE_DEVICE, KEY_ACTIVE_STATION),
                disconnectedDeviceId = deviceId,
            ) ?: return false
            preferences.edit {
                remove(KEY_ACTIVE_DEVICE)
                    .remove(KEY_ACTIVE_STATION)
                    .putString(KEY_PENDING_DEVICE, pending.deviceId)
                    .putString(KEY_PENDING_STATION, pending.stationId)
                    .remove(KEY_ATTEMPT_DEVICE)
                    .remove(KEY_ATTEMPT_TOKEN)
            }
            return true
        }
    }

    fun pendingPlayback(deviceId: String): BluetoothPlayback? =
        synchronized(lock) {
            readPlayback(KEY_PENDING_DEVICE, KEY_PENDING_STATION)
                ?.takeIf { it.deviceId == deviceId }
        }

    fun beginResume(deviceId: String, requestToken: Long): BluetoothPlayback? {
        synchronized(lock) {
            val pending = pendingPlaybackLocked(deviceId) ?: return null
            val attemptedDevice = preferences.getString(KEY_ATTEMPT_DEVICE, null)
            val attemptedAt = preferences.getLong(KEY_ATTEMPT_TOKEN, -1)
            if (
                !BluetoothReconnectPolicy.canStartAttempt(
                    pendingPlayback = pending,
                    connectedDeviceId = deviceId,
                    attemptedDeviceId = attemptedDevice,
                    attemptedToken = attemptedAt,
                    requestToken = requestToken,
                    retryAfterMs = ATTEMPT_RETRY_MS,
                )
            ) {
                return null
            }
            preferences.edit {
                putString(KEY_ATTEMPT_DEVICE, deviceId)
                    .putLong(KEY_ATTEMPT_TOKEN, requestToken)
            }
            return pending
        }
    }

    fun completeResume(deviceId: String, requestToken: Long): Boolean {
        synchronized(lock) {
            if (
                preferences.getString(KEY_ATTEMPT_DEVICE, null) != deviceId ||
                preferences.getLong(KEY_ATTEMPT_TOKEN, -1) != requestToken
            ) {
                return false
            }
            val pendingMatches =
                readPlayback(KEY_PENDING_DEVICE, KEY_PENDING_STATION)?.deviceId == deviceId
            if (!pendingMatches) return false
            preferences.edit {
                remove(KEY_PENDING_DEVICE)
                    .remove(KEY_PENDING_STATION)
                    .remove(KEY_ATTEMPT_DEVICE)
                    .remove(KEY_ATTEMPT_TOKEN)
            }
            return true
        }
    }

    fun retryResume(deviceId: String, requestToken: Long) {
        synchronized(lock) {
            if (
                preferences.getString(KEY_ATTEMPT_DEVICE, null) == deviceId &&
                preferences.getLong(KEY_ATTEMPT_TOKEN, -1) == requestToken
            ) {
                preferences.edit {
                    remove(KEY_ATTEMPT_DEVICE)
                        .remove(KEY_ATTEMPT_TOKEN)
                }
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            preferences.edit {
                clear()
            }
        }
    }

    private fun readPlayback(deviceKey: String, stationKey: String): BluetoothPlayback? {
        val deviceId = preferences.getString(deviceKey, null)
            ?.takeIf(String::isNotBlank)
            ?: return null
        val stationId = preferences.getString(stationKey, null)
            ?.takeIf(String::isNotBlank)
            ?: return null
        return BluetoothPlayback(deviceId, stationId)
    }

    private fun pendingPlaybackLocked(deviceId: String): BluetoothPlayback? =
        readPlayback(KEY_PENDING_DEVICE, KEY_PENDING_STATION)
            ?.takeIf { it.deviceId == deviceId }

    private companion object {
        const val PREFERENCES_NAME = "peglaona_bluetooth_reconnect"
        const val KEY_ACTIVE_DEVICE = "active_device"
        const val KEY_ACTIVE_STATION = "active_station"
        const val KEY_PENDING_DEVICE = "pending_device"
        const val KEY_PENDING_STATION = "pending_station"
        const val KEY_ATTEMPT_DEVICE = "attempt_device"
        const val KEY_ATTEMPT_TOKEN = "attempt_token"
        const val ATTEMPT_RETRY_MS = 10_000L
    }
}
