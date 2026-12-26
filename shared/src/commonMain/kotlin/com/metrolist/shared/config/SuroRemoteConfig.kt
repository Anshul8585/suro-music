/*
 * Suro Music — Layer 1 Remote Config (No-APK Live Tuning & Kill-Switches)
 * Pure KMP; zero Protected Core dependencies, safe for real-time audio thread reads.
 */

package com.metrolist.shared.config

import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile

@Serializable
data class SuroFeatureFlags(
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class) @kotlinx.serialization.json.JsonNames("audio16dEnabled")
    val audio16DEnabled: Boolean = true,
    val buddyEnabled: Boolean = true,
    val cassetteDeckEnabled: Boolean = true,
    val storyShareEnabled: Boolean = true,
)

@Serializable
data class SuroAudioTuning(
    val enabled: Boolean = true,
    val sideGainMultiplier: Double = 1.0,
    val subGainMultiplier: Double = 1.0,
    val reflectionMultiplier: Double = 1.0,
    val airMultiplier: Double = 1.0,
    val orbitEnabled: Boolean = true,
    val orbitSpeedHz: Double = 0.145,
    val orbitDepth: Double = 0.85,
)

@Serializable
data class SuroLiveMessage(
    val id: String = "",
    val title: String = "",
    val body: String = "",
)

@Serializable
data class SuroBuddyRemoteTuning(
    val enabled: Boolean = true,
    val dailyCapOverride: Int? = null,
    val liveMessages: List<SuroLiveMessage> = emptyList(),
)

@Serializable
data class SuroRemoteConfigData(
    val schemaVersion: Int = 1,
    val minRecommendedVersion: String = "",
    val announcementBanner: String = "",
    val features: SuroFeatureFlags = SuroFeatureFlags(),
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class) @kotlinx.serialization.json.JsonNames("audio16d")
    val audio16D: SuroAudioTuning = SuroAudioTuning(),
    val buddy: SuroBuddyRemoteTuning = SuroBuddyRemoteTuning(),
)

object SuroRemoteConfig {
    /**
     * Public GitHub Raw URL for live Layer 1 config updates (no APK rebuild needed).
     */
    const val DEFAULT_CONFIG_URL: String =
        "https://raw.githubusercontent.com/Anshul8585/suro-releases/main/suro_config.json"

    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

    @Volatile
    var current: SuroRemoteConfigData = SuroRemoteConfigData()
        private set

    private val _state = MutableStateFlow(SuroRemoteConfigData())
    val state: StateFlow<SuroRemoteConfigData> = _state.asStateFlow()

    val is16DAllowed: Boolean
        get() = current.features.audio16DEnabled && current.audio16D.enabled

    val isBuddyAllowed: Boolean
        get() = current.features.buddyEnabled && current.buddy.enabled

    fun applyJson(rawJson: String): Boolean {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) return false
        val parsed =
            runCatching { json.decodeFromString<SuroRemoteConfigData>(trimmed) }.getOrNull()
                ?: return false
        current = parsed
        _state.value = parsed
        if (!is16DAllowed && Suro4DAudioState.isActive) {
            Suro4DAudioState.setMode(Suro4DMode.OFF)
        }
        return true
    }
}
