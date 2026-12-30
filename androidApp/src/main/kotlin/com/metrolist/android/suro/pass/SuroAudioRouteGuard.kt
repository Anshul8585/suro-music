package com.metrolist.android.suro.pass

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.settings.Settings
import java.util.concurrent.ConcurrentHashMap

object SuroAudioRouteGuard {
    @Volatile private var suspendedMode: Suro4DMode? = null
    @Volatile private var lastRoute: String? = null
    private val routeEq = ConcurrentHashMap<String, Pair<String, String>>()

    fun detectRoute(am: AudioManager): String {
        val sinks = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink }
        val bt = sinks.firstOrNull { d ->
            d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d.type == AudioDeviceInfo.TYPE_HEARING_AID) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        if (bt != null) {
            return bt.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { "BT:$it" } ?: "BT"
        }
        val isWired = sinks.any { d ->
            d.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                d.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                d.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                d.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        return if (isWired) "WIRED" else "SPEAKER"
    }

    fun hasHeadphones(am: AudioManager): Boolean = detectRoute(am) != "SPEAKER"

    fun syncWithRoute(am: AudioManager) {
        runCatching {
            val route = detectRoute(am)
            val onPhones = route != "SPEAKER"
            val active = Suro4DAudioState.currentMode
            if (!onPhones && active.isEnabled) {
                suspendedMode = active
                Suro4DAudioState.setMode(Suro4DMode.OFF)
            } else if (onPhones && !active.isEnabled) {
                suspendedMode?.let { saved ->
                    suspendedMode = null
                    Suro4DAudioState.setMode(saved)
                }
            }
            val prev = lastRoute
            if (prev != null && prev != route) {
                routeEq[prev] = Settings.shared.equalizerActiveProfileId to Settings.shared.equalizerCurrentProfileJson
                routeEq[route]?.let { target ->
                    Settings.shared.equalizerActiveProfileId = target.first
                    Settings.shared.equalizerCurrentProfileJson = target.second
                }
            }
            lastRoute = route
        }
    }
}
