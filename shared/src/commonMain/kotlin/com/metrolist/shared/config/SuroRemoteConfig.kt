/*
 * Suro Music — Layer 1 Live Remote Config (No-APK Updates)
 * Pure KMP store for live kill-switches, 16D/4D DSP tuning & Suro Buddy live packs.
 */

package com.metrolist.shared.config

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile

@Serializable
data class SuroFeatureFlags(
    val audio16dEnabled: Boolean = true,
    val suroBuddyEnabled: Boolean = true,
    val cassetteModeEnabled: Boolean = true,
    val storyShareEnabled: Boolean = true,
)

@Serializable
data class Suro16DModeTuning(
    val sideGain: Double = 1.42,
    val subGain: Double = 1.14,
    val reflectionMix: Double = 0.16,
    val airGain: Double = 0.14,
    val crossfeed: Double = 0.08,
    val orbitHz: Double = 0.0,
    val orbitDepth: Double = 0.0,
    val itdMs: Double = 0.0,
    val headShadowMinHz: Double = 12000.0,
)

@Serializable
data class Suro16DTuningConfig(
    val studio: Suro16DModeTuning =
        Suro16DModeTuning(
            sideGain = 1.42,
            subGain = 1.14,
            reflectionMix = 0.16,
            airGain = 0.14,
            crossfeed = 0.08,
            orbitHz = 0.0,
            orbitDepth = 0.0,
            itdMs = 0.0,
            headShadowMinHz = 12000.0,
        ),
    val theatre: Suro16DModeTuning =
        Suro16DModeTuning(
            sideGain = 1.62,
            subGain = 1.18,
            reflectionMix = 0.24,
            airGain = 0.18,
            crossfeed = 0.10,
            orbitHz = 0.085,
            orbitDepth = 0.85,
            itdMs = 0.55,
            headShadowMinHz = 2400.0,
        ),
    val live: Suro16DModeTuning =
        Suro16DModeTuning(
            sideGain = 1.78,
            subGain = 1.24,
            reflectionMix = 0.30,
            airGain = 0.22,
            crossfeed = 0.12,
            orbitHz = 0.055,
            orbitDepth = 0.35,
            itdMs = 0.28,
            headShadowMinHz = 4200.0,
        ),
)

@Serializable
data class SuroRemoteBuddyMessage(
    val id: String,
    val title: String,
    val body: String,
    val bucket: String = "ANYTIME",
    val dayMask: String = "ALL",
    val featureFlag: String? = null,
    val minInactiveDays: Int = 0,
)

@Serializable
data class SuroBuddyRemoteConfig(
    val dailyCap: Int = 3,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7,
    val extraMessages: List<SuroRemoteBuddyMessage> = emptyList(),
)

@Serializable
data class SuroAnnouncementConfig(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val latestAppVersion: String = "",
)

@Serializable
data class SuroRemoteConfig(
    val configVersion: Int = 1,
    val features: SuroFeatureFlags = SuroFeatureFlags(),
    val audio16d: Suro16DTuningConfig = Suro16DTuningConfig(),
    val buddy: SuroBuddyRemoteConfig = SuroBuddyRemoteConfig(),
    val announcement: SuroAnnouncementConfig = SuroAnnouncementConfig(),
)

object SuroRemoteConfigState {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

    private val _config = MutableStateFlow(SuroRemoteConfig())
    val config: StateFlow<SuroRemoteConfig> = _config.asStateFlow()

    @Volatile
    var current: SuroRemoteConfig = SuroRemoteConfig()
        private set

    fun applyJson(rawJson: String): Boolean {
        if (rawJson.isBlank()) return false
        val parsed = runCatching { json.decodeFromString<SuroRemoteConfig>(rawJson) }.getOrNull() ?: return false
        current = parsed
        _config.value = parsed
        return true
    }
}
