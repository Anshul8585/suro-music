package com.metrolist.android.suro.pass
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
object SuroAudioRouteGuard {
    @Volatile private var suspendedMode: Suro4DMode? = null
    fun hasHeadphones(am: AudioManager): Boolean = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { d ->
        d.isSink && (d.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || d.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || d.type == AudioDeviceInfo.TYPE_USB_HEADSET || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d.type == AudioDeviceInfo.TYPE_HEARING_AID) || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET))
    }
    fun syncWithRoute(am: AudioManager) { runCatching {
        val onPhones = hasHeadphones(am); val active = Suro4DAudioState.currentMode
        if (!onPhones && active.isEnabled) { suspendedMode = active; Suro4DAudioState.setMode(Suro4DMode.OFF) }
        else if (onPhones && !active.isEnabled) { suspendedMode?.let { saved -> suspendedMode = null; Suro4DAudioState.setMode(saved) } }
    } }
}
