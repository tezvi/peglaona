package com.peglaona.radio.service.playback

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.peglaona.radio.domain.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BluetoothReconnectReceiver : BroadcastReceiver() {
    @Inject
    lateinit var settingsRepository: SettingsRepository
    @Inject
    lateinit var reconnectStore: BluetoothReconnectStore
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SUPPORTED_ACTIONS) return
        if (!hasBluetoothPermission(context)) {
            reconnectStore.clear()
            return
        }
        if (!settingsRepository.snapshot().resumeOnBluetoothReconnect) {
            reconnectStore.clear()
            return
        }
        val device = runCatching { intent.bluetoothDevice() }.getOrNull() ?: return
        val deviceId = runCatching { device.address }
            .getOrNull()
            ?.takeIf(String::isNotBlank)
            ?: return

        if (intent.isDisconnected()) {
            if (reconnectStore.armAfterDisconnect(deviceId)) {
                Log.i(BLUETOOTH_LOG_TAG, "Armed reconnect for matching Bluetooth disconnect")
                startService(
                    context,
                    PeglaonaPlaybackService.ACTION_BLUETOOTH_DISCONNECTED,
                    deviceId,
                )
            }
            return
        }
        if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED) {
            Log.i(BLUETOOTH_LOG_TAG, "ACL connected; retaining pending state until A2DP")
            startService(
                context,
                PeglaonaPlaybackService.ACTION_BLUETOOTH_ROUTE_CHECK,
                deviceId,
                requestToken = SystemClock.elapsedRealtime(),
            )
            return
        }
        if (!intent.isConnected()) return
        val requestToken = SystemClock.elapsedRealtime()
        val pending = reconnectStore.beginResume(deviceId, requestToken)
        if (pending == null) {
            Log.i(BLUETOOTH_LOG_TAG, "A2DP connected; no matching/new pending resume")
            return
        }
        if (
            !startService(
                context,
                PeglaonaPlaybackService.ACTION_BLUETOOTH_RESUME,
                deviceId,
                pending.stationId,
                requestToken,
            )
        ) {
            reconnectStore.retryResume(deviceId, requestToken)
            Log.w(BLUETOOTH_LOG_TAG, "Could not start service for Bluetooth resume")
        }
    }

    private fun startService(
        context: Context,
        action: String,
        deviceId: String,
        stationId: String? = null,
        requestToken: Long? = null,
    ): Boolean {
        val intent = Intent(context, PeglaonaPlaybackService::class.java)
            .setAction(action)
            .putExtra(PeglaonaPlaybackService.EXTRA_BLUETOOTH_DEVICE_ID, deviceId)
        stationId?.let {
            intent.putExtra(PeglaonaPlaybackService.EXTRA_BLUETOOTH_STATION_ID, it)
        }
        requestToken?.let {
            intent.putExtra(PeglaonaPlaybackService.EXTRA_BLUETOOTH_REQUEST_TOKEN, it)
        }
        return runCatching {
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                action == PeglaonaPlaybackService.ACTION_BLUETOOTH_RESUME
            ) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }.isSuccess
    }

    private fun hasBluetoothPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val BLUETOOTH_LOG_TAG = "PeglaonaBluetooth"
        val SUPPORTED_ACTIONS = setOf(
            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
        )
    }
}

private fun Intent.isDisconnected(): Boolean =
    action == BluetoothDevice.ACTION_ACL_DISCONNECTED ||
        (
            action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED &&
                getIntExtra(BluetoothProfile.EXTRA_STATE, -1) ==
                BluetoothProfile.STATE_DISCONNECTED
        )

private fun Intent.isConnected(): Boolean =
    action == BluetoothDevice.ACTION_ACL_CONNECTED ||
        (
            action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED &&
                getIntExtra(BluetoothProfile.EXTRA_STATE, -1) ==
                BluetoothProfile.STATE_CONNECTED
        )

private fun Intent.bluetoothDevice(): BluetoothDevice? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
    }
