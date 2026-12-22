package com.peglaona.radio.service.playback

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class BluetoothAudioRouteTracker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private var a2dpProfile: BluetoothA2dp? = null
    private var profileRequested = false

    fun start() {
        if (!hasBluetoothPermission() || a2dpProfile != null || profileRequested) return
        profileRequested = true
        val requested = runCatching {
            bluetoothManager?.adapter?.getProfileProxy(
                context,
                profileListener,
                BluetoothProfile.A2DP,
            ) == true
        }.getOrDefault(false)
        if (!requested) profileRequested = false
    }

    @SuppressLint("MissingPermission")
    fun currentDeviceId(): String? {
        if (!hasBluetoothPermission()) return null
        start()
        val profile = a2dpProfile
        val activeA2dpDevices = runCatching {
            profile?.connectedDevices
                .orEmpty()
                .filter { device -> profile?.isA2dpPlaying(device) == true }
                .map { it.address }
        }.getOrNull().orEmpty()
        val connectedA2dpDevices = runCatching {
            profile?.connectedDevices
                .orEmpty()
                .map { it.address }
        }.getOrNull().orEmpty()
        val availableBluetoothOutputs =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                        .orEmpty()
                        .filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
                        .map { it.address }
                }.getOrNull().orEmpty()
            } else {
                emptyList()
            }
        return BluetoothReconnectPolicy.selectDeviceId(
            activeA2dpDevices,
            connectedA2dpDevices,
            availableBluetoothOutputs,
        )
    }

    fun release() {
        runCatching {
            a2dpProfile?.let {
                bluetoothManager?.adapter?.closeProfileProxy(BluetoothProfile.A2DP, it)
            }
        }
        a2dpProfile = null
        profileRequested = false
    }

    private fun hasBluetoothPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProfile = proxy as? BluetoothA2dp
                profileRequested = false
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProfile = null
                profileRequested = false
            }
        }
    }
}
