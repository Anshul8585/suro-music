package com.metrolist.shared.suro

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Suro Pass exclusive features gated across shared player UI and Android screens.
 * Free Core (Modern stage, OFF/4D audio, Obsidian Glass share, Obsidian Olive theme,
 * Manrope font, Obsidian Orbit intro, unlimited Suro Blend, Listen Together, downloads)
 * is NEVER gated here.
 */
enum class SuroGatedFeature(
    val title: String,
    val subtitle: String,
    val badge: String,
) {
    STAGE_VINTAGE(
        title = "Vintage Vinyl Stage",
        subtitle = "Spinning analog vinyl deck with brass tonearm physics and sleeve warmth.",
        badge = "STAGE",
    ),
    STAGE_CASSETTE(
        title = "Retro Cassette Stage",
        subtitle = "Tactile dual-reel tape deck with synchronized playback motion.",
        badge = "STAGE",
    ),
    AUDIO_16D(
        title = "16D Cinema Spatial Audio",
        subtitle = "Wide theatre acoustics with rich studio depth and zero dizzy spinning.",
        badge = "16D AUDIO",
    ),
    AUDIO_LIVE(
        title = "Live Concert Acoustics",
        subtitle = "Front-row arena presence tuned for vocals, bass, and live atmosphere.",
        badge = "LIVE AUDIO",
    ),
    AUDIO_16D_AI(
        title = "16D AI Ultra Spatial Audio",
        subtitle = "AI stem-separated 360° spatial sound with 4 custom acoustic presets.",
        badge = "16D AI",
    ),
    SHARE_VINYL(
        title = "Vinyl Story Share Card",
        subtitle = "Spinning vinyl sleeve frame crafted for Instagram and WhatsApp stories.",
        badge = "SHARE CARD",
    ),
    SHARE_POLAROID(
        title = "Polaroid Story Share Card",
        subtitle = "Editorial instant-film frame with poetic typography for lyrics and tracks.",
        badge = "SHARE CARD",
    ),
    PAID_THEMES(
        title = "6 Audiophile Pass Themes",
        subtitle = "Raat & Resham, AMOLED Titanium, Kyoto Espresso, Midnight Sapphire, Hardware Slate & Crimson Velvet.",
        badge = "THEMES",
    ),
    VIBE_PRESETS(
        title = "1-Tap Vibe Presets",
        subtitle = "Transform theme, stage, typography, icon, and supporter badge in a single tap.",
        badge = "VIBES",
    ),
    CUSTOM_ICONS(
        title = "6 Sculpted App Icons",
        subtitle = "Switch your launcher icon anytime between Aurum Noir, Liquid Mercury, Ceramic, and more.",
        badge = "APP ICONS",
    ),
    CLIMATIC_INTROS(
        title = "6 Climatic Launch Intros",
        subtitle = "Signature 60fps launch choreography synchronized with your chosen Suro vibe.",
        badge = "INTROS",
    ),
    CUSTOM_FONTS(
        title = "5 Editorial Typefaces",
        subtitle = "Fraunces, Plus Jakarta Sans, Outfit, Space Grotesk, and Playfair Display bundled offline.",
        badge = "FONTS",
    ),
    PROFILE_FLEX(
        title = "Supporter Badges & Brass Ring",
        subtitle = "Stand out with a Warm Brass profile ring and exclusive Founder, Vinyl, Studio, or Royal badges.",
        badge = "PROFILE FLEX",
    ),
    SURO_BUDDY_FULL(
        title = "Full Suro Buddy Personalization",
        subtitle = "Unlock artist affinity, comeback reminders, and deep discovery pings.",
        badge = "SURO BUDDY",
    ),
    THIRD_DEVICE_SYNC(
        title = "3-Device Cloud Sync",
        subtitle = "Stay signed in and synced across up to 3 active Android devices simultaneously.",
        badge = "DEVICE SYNC",
    ),
    AUTO_DAY_NIGHT_VIBE(
        title = "Auto Day / Night Vibe Shift",
        subtitle = "Automatically shifts your theme, font, stage, and audio between daytime and late-night hours.",
        badge = "AUTO VIBE",
    ),
    CUSTOM_VIBE_SLOTS(
        title = "My Custom Vibe Slots",
        subtitle = "Save up to 3 personal setups (Theme, Font, Icon, Intro, Stage & Audio) and switch in 1 tap.",
        badge = "MY VIBES",
    ),
    TACTILE_HAPTICS(
        title = "Tactile Studio Haptics",
        subtitle = "Subtle mechanical Vinyl Click or Soft Pulse haptics across studio controls and playback.",
        badge = "TACTILE",
    ),
    SURO_RECEIPT(
        title = "Weekly Suro Receipt (9:16)",
        subtitle = "Generate an aesthetic thermal receipt of your top tracks, listening hours, and OG Pass stamp for IG Stories.",
        badge = "RECEIPT",
    ),
    SETTINGS_APPEARANCE(title = "Appearance Studio", subtitle = "Deep layout, theme and visual controls unlocked with Suro Pass.", badge = "APPEARANCE"),
    SETTINGS_ANDROID_AUTO(title = "Android Auto", subtitle = "Full dashboard playback controls for your car unlocked with Suro Pass.", badge = "ANDROID AUTO"),
    INTEGRATION_CAR_LIGHTS(title = "Car Light Sync", subtitle = "Ambient beat-synced cabin lighting unlocked with Suro Pass.", badge = "CAR LIGHT"),
    INTEGRATION_REMOTE_API(title = "Remote API", subtitle = "Local network remote playback API unlocked with Suro Pass.", badge = "REMOTE API"),
    INTEGRATION_DISCORD(title = "Discord Profile RPC", subtitle = "Live Rich Presence on your Discord profile unlocked with Suro Pass.", badge = "DISCORD"),
    PLAYLIST_MOOD_MEMORY(
        title = "Per-Playlist Mood Memory",
        subtitle = "Pin a custom Stage & Spatial Audio mode to any playlist so it auto-tunes every time you open it.",
        badge = "MOOD PIN",
    ),
}

/**
 * Single KMP-safe entitlement bridge synced from Android's SuroPassManager.
 */
data class SuroLiveTasteSession(
    val feature: SuroGatedFeature,
    val label: String,
    val remainingSeconds: Int,
)

object SuroPassGate {
    private val tasteScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val usedTasteFeatures = mutableSetOf<SuroGatedFeature>()
    private var tasteJob: Job? = null
    private var pendingRevert: (() -> Unit)? = null
    var canConsumeDailyTaste: ((SuroGatedFeature) -> Boolean)? = null
    var onConsumeDailyTaste: ((SuroGatedFeature) -> Unit)? = null
    var isTastePaused: ((SuroGatedFeature) -> Boolean)? = null

    private val _hasPassAccess = MutableStateFlow(false)
    val hasPassAccess: StateFlow<Boolean> = _hasPassAccess.asStateFlow()

    private val _pendingUnlockFeature = MutableStateFlow<SuroGatedFeature?>(null)
    val pendingUnlockFeature: StateFlow<SuroGatedFeature?> = _pendingUnlockFeature.asStateFlow()

    private val _activeTaste = MutableStateFlow<SuroLiveTasteSession?>(null)
    val activeTaste: StateFlow<SuroLiveTasteSession?> = _activeTaste.asStateFlow()

    fun updateAccess(hasAccess: Boolean) {
        _hasPassAccess.value = hasAccess
        if (hasAccess) {
            tasteJob?.cancel()
            tasteJob = null
            pendingRevert = null
            _activeTaste.value = null
        }
    }

    /**
     * Grants a one-time-per-session 60-second live taste of a Pass feature (e.g., 16D Audio or Paid Theme),
     * then smoothly reverts and opens the contextual unlock sheet unless Pass was activated in the meantime.
     */
    fun startLiveTaste(
        feature: SuroGatedFeature,
        label: String,
        durationSeconds: Int = 60,
        onApply: () -> Unit,
        onRevert: () -> Unit,
    ): Boolean {
        if (_hasPassAccess.value) {
            onApply()
            return true
        }
        val allowedToday = canConsumeDailyTaste?.invoke(feature) ?: (feature !in usedTasteFeatures)
        if (!allowedToday) {
            _pendingUnlockFeature.value = feature
            return false
        }
        usedTasteFeatures.add(feature)
        onConsumeDailyTaste?.invoke(feature)
        tasteJob?.cancel(); pendingRevert?.invoke(); pendingRevert = onRevert
        onApply()
        val total = durationSeconds.coerceAtLeast(10)
        _activeTaste.value = SuroLiveTasteSession(feature = feature, label = label, remainingSeconds = total)
        tasteJob =
            tasteScope.launch {
                var sec = total
                while (sec >= 1) {
                    if (_hasPassAccess.value) {
                        _activeTaste.value = null
                        return@launch
                    }
                    _activeTaste.value = SuroLiveTasteSession(feature = feature, label = label, remainingSeconds = sec)
                    if (isTastePaused?.invoke(feature) == true) {
                        delay(500L)
                    } else {
                        delay(1000L)
                        sec--
                    }
                }
                _activeTaste.value = null
                if (!_hasPassAccess.value) {
                    onRevert(); pendingRevert = null
                    _pendingUnlockFeature.value = feature
                }
            }
        return true
    }

    /**
     * Returns true when the user has active Pass/Trial/Admin access.
     * Otherwise emits the feature to trigger SuroContextualUnlockSheet without interrupting playback.
     */
    fun requireAccess(feature: SuroGatedFeature): Boolean {
        if (_hasPassAccess.value) return true
        _pendingUnlockFeature.value = feature
        return false
    }

    fun requestUnlock(feature: SuroGatedFeature) {
        _pendingUnlockFeature.value = feature
    }

    private val _showCustomizeStudio = MutableStateFlow(false); val showCustomizeStudio = _showCustomizeStudio.asStateFlow(); fun openCustomizeStudio() { _showCustomizeStudio.value = true }; fun closeCustomizeStudio() { _showCustomizeStudio.value = false }
    fun consumePendingUnlock() {
        _pendingUnlockFeature.value = null
    }
}
