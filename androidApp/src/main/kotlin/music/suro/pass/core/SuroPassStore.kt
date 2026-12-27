package music.suro.pass.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/* =========================================================================
 * STRICTLY DEFAULT-LOCKED ENUMS (10 OFFICIAL SURO MUSIC DEFAULTS UNTOUCHED)
 * Every enum's default value maps 1:1 to the existing official Suro Music
 * experience. Pass-only v3 designs live strictly in non-default branches.
 * ========================================================================= */

/** Default #1: Obsidian Olive Theme (Untouched) + 6 Exact Prototype Themes (Tab 13) */
enum class SuroPassThemeId {
    OBSIDIAN_OLIVE,  // Official default — never modified
    ROYAL_AMBER,     // #0D0A07 / #18120C / #D49A5B / #F7E9C8
    MIDNIGHT_VELVET, // #070912 / #101526 / #8FA4FF / #EAEEFF
    JADE_SANCTUARY,  // #060D0A / #0E1D17 / #58C99E / #E6F7F0
    CRIMSON_VINYL,   // #110608 / #210D12 / #E06B7D / #FCE9EC
    CHAMPAGNE_NOIR,  // #0E0D0B / #1B1915 / #E5CFA0 / #FAF4E6
    ARCTIC_SLATE     // #080C10 / #111A22 / #8ECAE6 / #EDF6FA
}

/** Default #2: Manrope Font (Untouched); Default #10: Lyrics ALWAYS locked to MANROPE_DEFAULT */
enum class SuroPassFontId {
    MANROPE_DEFAULT, // Official default — never modified
    FRAUNCES,
    PLAYFAIR,
    SPACE_GROTESK,
    CORMORANT,
    SYNE
}

/** Default #3: Obsidian Orbit Launch Intro (Untouched) + 6 Indian-Craft v3 Intros */
enum class SuroPassIntroId(val climaxHapticPatternMs: LongArray) {
    OBSIDIAN_ORBIT(longArrayOf()), // Official default — never modified
    TAAR(longArrayOf(30)),
    NAAD(longArrayOf(12, 40, 30)),
    SYAHI(longArrayOf(18)),
    NAKSHATRA(longArrayOf(10, 30, 10, 30, 40)),
    RESHAM(longArrayOf(40, 20, 20)),
    PAARA(longArrayOf(8, 20, 8, 20, 30))
}

/** Default #4: Signature Suro Default App Icon (Untouched) + 6 Indian-Craft Collector Logos */
enum class SuroPassIconId(val androidAliasSuffix: String?, val iosAlternateName: String?) {
    DEFAULT(null, null), // Official default — never modified
    TAAR(".IconTaarAlias", "AppIconTaar"),
    NAAD(".IconNaadAlias", "AppIconNaad"),
    SYAHI(".IconSyahiAlias", "AppIconSyahi"),
    NAKSHATRA(".IconNakshatraAlias", "AppIconNakshatra"),
    RESHAM(".IconReshamAlias", "AppIconResham"),
    PAARA(".IconPaaraAlias", "AppIconPaara")
}

/** Default #5: Modern Player Stage (Untouched) */
enum class SuroPlayerMode {
    MODERN,   // Official default — never modified
    VINYL,    // Tab 18 interactive turntable
    CASSETTE  // Tab 18 retro dual-spool cassette deck
}

/** Default #6: Spatial Audio OFF / 4D (Untouched) */
enum class SuroSpatialMode {
    OFF_OR_4D,    // Official default — never modified
    ORBITAL_16D,
    LIVE_CONCERT,
    STUDIO_FOCUS
}

/** Default #7: Obsidian Glass Share Card (Untouched) */
enum class SuroShareCardStyle {
    OBSIDIAN_GLASS, // Official default — never modified
    VINYL_SLEEVE,   // Tab 20 1080x1920 Sleeve
    POLAROID_PRINT  // Tab 20 1080x1920 Polaroid
}

/** Default #8: No Profile Badge & Brass Ring OFF (Untouched) */
enum class SuroProfileBadgeId {
    NONE, // Official default — never modified
    FOUNDER,
    VINYL,
    STUDIO,
    ROYAL
}

/** Default #9: Haptics OFF (Untouched) */
enum class SuroHapticStyle {
    OFF, // Official default — never modified
    ANALOG_DETENT,
    VELVET_PULSE
}

enum class SuroTrialState {
    ELIGIBLE,
    ACTIVE,
    EXPIRED,
    USED
}

enum class SuroCelebrationType {
    PASS_ACTIVATED,
    TRIAL_STARTED,
    UTR_SUBMITTED,
    PASS_EXPIRED
}

@Immutable
data class SuroPlaylistMoodPin(
    val playlistId: String,
    val stageMode: SuroPlayerMode,
    val spatialMode: SuroSpatialMode
)

@Immutable
data class SuroVibePreset(
    val id: String,
    val title: String,
    val themeId: SuroPassThemeId,
    val fontId: SuroPassFontId,
    val stageMode: SuroPlayerMode,
    val introId: SuroPassIntroId,
    val spatialMode: SuroSpatialMode
)

@Immutable
sealed interface SuroPillState {
    data object CollapsedNotch : SuroPillState
    data class PassActivated(val label: String = "Suro Pass Active ✦") : SuroPillState
    data class SpatialModeToast(val mode: SuroSpatialMode) : SuroPillState
    data class LiveTasteCountdown(val featureLabel: String, val secondsLeft: Int) : SuroPillState
    data class NowPlayingEq(val trackTitle: String) : SuroPillState
}

@Immutable
data class SuroPassUiState(
    val isPassActive: Boolean = false,
    val trialState: SuroTrialState = SuroTrialState.ELIGIBLE,
    val activePlan: SuroPassPlan = SuroPassPlan.MONTHLY,
    val hasSeenCelebration: Boolean = false,
    val pendingUtrCode: String? = null,

    // Strictly initialized to official Suro Music defaults:
    val selectedThemeId: SuroPassThemeId = SuroPassThemeId.OBSIDIAN_OLIVE,
    val selectedFontId: SuroPassFontId = SuroPassFontId.MANROPE_DEFAULT,
    val selectedIntroId: SuroPassIntroId = SuroPassIntroId.OBSIDIAN_ORBIT,
    val selectedIconId: SuroPassIconId = SuroPassIconId.DEFAULT,
    val selectedStageMode: SuroPlayerMode = SuroPlayerMode.MODERN,
    val spatialMode: SuroSpatialMode = SuroSpatialMode.OFF_OR_4D,
    val spatialOrbitSpeed: Float = 0.55f,
    val spatialRoomDepth: Float = 0.45f,
    val preferredShareCard: SuroShareCardStyle = SuroShareCardStyle.OBSIDIAN_GLASS,
    val profileBadge: SuroProfileBadgeId = SuroProfileBadgeId.NONE,
    val brassRingEnabled: Boolean = false,
    val hapticStyle: SuroHapticStyle = SuroHapticStyle.OFF,
    val lyricsLockedToOfficialManrope: Boolean = true,

    val liveTasteFeatureLabel: String? = null,
    val liveTasteSecondsLeft: Int = 0,
    val playlistPins: Map<String, SuroPlaylistMoodPin> = emptyMap(),
    val pillState: SuroPillState = SuroPillState.CollapsedNotch
) {
    val hasPassEntitlement: Boolean
        get() = isPassActive || trialState == SuroTrialState.ACTIVE

    val isLiveTasteActive: Boolean
        get() = liveTasteSecondsLeft > 0 && liveTasteFeatureLabel != null

    val isLiveTasteUrgent: Boolean
        get() = liveTasteSecondsLeft in 1..SuroPassPricing.LIVE_TASTE_URGENCY_THRESHOLD_SECONDS
}

sealed interface SuroOverlayEvent {
    data class ShowCelebration(val type: SuroCelebrationType) : SuroOverlayEvent
    data object OpenFreeVsPass : SuroOverlayEvent
    data class OpenContextualUnlock(val featureName: String, val featureKey: String) : SuroOverlayEvent
    data class OpenUpgradeSheet(val preselectedPlan: SuroPassPlan = SuroPassPlan.QUARTERLY) : SuroOverlayEvent
    data object OpenAuthSheet : SuroOverlayEvent
    data class OpenCustomizeStudio(val initialTabIndex: Int = 0) : SuroOverlayEvent
    data class OpenPlaylistMoodSheet(val playlistId: String) : SuroOverlayEvent
    data class OpenSupportSheet(val prefilledIssue: String? = null) : SuroOverlayEvent
    data object OpenAboutScreen : SuroOverlayEvent
    data object OpenSpatialAudioSheet : SuroOverlayEvent
    data object OpenShareSheet : SuroOverlayEvent
    data object OpenReceiptSheet : SuroOverlayEvent
    data object TriggerGoldConfetti : SuroOverlayEvent
    data object DismissActiveOverlay : SuroOverlayEvent
}

interface SuroPassPersistence {
    suspend fun saveState(state: SuroPassUiState)
}

object NoOpSuroPassPersistence : SuroPassPersistence {
    override suspend fun saveState(state: SuroPassUiState) = Unit
}

class SuroPassStore(
    private val scope: CoroutineScope,
    private val persistence: SuroPassPersistence = NoOpSuroPassPersistence,
    initialState: SuroPassUiState = SuroPassUiState()
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<SuroPassUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SuroOverlayEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SuroOverlayEvent> = _events.asSharedFlow()

    private var liveTasteJob: Job? = null
    private var pillCollapseJob: Job? = null
    private var preLiveTasteSnapshot: SuroPassUiState? = null

    fun dispatchOverlay(event: SuroOverlayEvent) {
        _events.tryEmit(event)
    }

    fun selectPlan(plan: SuroPassPlan) = updateAndPersist { it.copy(activePlan = plan) }
    fun setTheme(themeId: SuroPassThemeId) = updateAndPersist { it.copy(selectedThemeId = themeId) }
    fun setFont(fontId: SuroPassFontId) = updateAndPersist {
        it.copy(selectedFontId = fontId, lyricsLockedToOfficialManrope = true)
    }
    fun setIntro(introId: SuroPassIntroId) = updateAndPersist { it.copy(selectedIntroId = introId) }
    fun setAppIcon(iconId: SuroPassIconId) = updateAndPersist { it.copy(selectedIconId = iconId) }
    fun setPlayerStage(mode: SuroPlayerMode) = updateAndPersist { it.copy(selectedStageMode = mode) }

    fun setSpatialAudio(
        mode: SuroSpatialMode,
        orbitSpeed: Float = _state.value.spatialOrbitSpeed,
        roomDepth: Float = _state.value.spatialRoomDepth,
        showPillToast: Boolean = true
    ) {
        updateAndPersist {
            it.copy(
                spatialMode = mode,
                spatialOrbitSpeed = orbitSpeed.coerceIn(0f, 1f),
                spatialRoomDepth = roomDepth.coerceIn(0f, 1f)
            )
        }
        if (showPillToast) showTransientPill(SuroPillState.SpatialModeToast(mode))
    }

    fun setProfileFlex(badge: SuroProfileBadgeId, brassRingEnabled: Boolean) = updateAndPersist {
        it.copy(profileBadge = badge, brassRingEnabled = brassRingEnabled)
    }

    fun setHapticStyle(style: SuroHapticStyle) = updateAndPersist { it.copy(hapticStyle = style) }

    /** Tab 14: Atomic Vibe Preset transaction (Theme + Font + Stage + Intro + Spatial). */
    fun applyVibePreset(preset: SuroVibePreset) {
        updateAndPersist {
            it.copy(
                selectedThemeId = preset.themeId,
                selectedFontId = preset.fontId,
                selectedStageMode = preset.stageMode,
                selectedIntroId = preset.introId,
                spatialMode = preset.spatialMode,
                lyricsLockedToOfficialManrope = true
            )
        }
        showTransientPill(SuroPillState.SpatialModeToast(preset.spatialMode))
    }

    fun pinPlaylistMood(pin: SuroPlaylistMoodPin) = updateAndPersist {
        it.copy(playlistPins = it.playlistPins + (pin.playlistId to pin))
    }

    fun clearPlaylistMood(playlistId: String) = updateAndPersist {
        it.copy(playlistPins = it.playlistPins - playlistId)
    }

    fun startLiveTaste(
        featureLabel: String,
        applyPreviewMutation: (SuroPassUiState) -> SuroPassUiState,
        onExpired: () -> Unit = {}
    ) {
        liveTasteJob?.cancel()
        if (preLiveTasteSnapshot == null) preLiveTasteSnapshot = _state.value
        _state.update { current ->
            applyPreviewMutation(current).copy(
                liveTasteFeatureLabel = featureLabel,
                liveTasteSecondsLeft = SuroPassPricing.LIVE_TASTE_SECONDS,
                pillState = SuroPillState.LiveTasteCountdown(featureLabel, SuroPassPricing.LIVE_TASTE_SECONDS)
            )
        }
        liveTasteJob = scope.launch {
            var remaining = SuroPassPricing.LIVE_TASTE_SECONDS
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _state.update {
                    it.copy(
                        liveTasteSecondsLeft = remaining,
                        pillState = if (remaining > 0) {
                            SuroPillState.LiveTasteCountdown(featureLabel, remaining)
                        } else {
                            SuroPillState.CollapsedNotch
                        }
                    )
                }
            }
            revertLiveTasteToSnapshot()
            onExpired()
        }
    }

    fun cancelLiveTasteAndRevert() {
        liveTasteJob?.cancel()
        revertLiveTasteToSnapshot()
    }

    fun resetToOfficialDefaults() {
        liveTasteJob?.cancel()
        preLiveTasteSnapshot = null
        updateAndPersist { current ->
            current.copy(
                selectedThemeId = SuroPassThemeId.OBSIDIAN_OLIVE,
                selectedFontId = SuroPassFontId.MANROPE_DEFAULT,
                selectedIntroId = SuroPassIntroId.OBSIDIAN_ORBIT,
                selectedIconId = SuroPassIconId.DEFAULT,
                selectedStageMode = SuroPlayerMode.MODERN,
                spatialMode = SuroSpatialMode.OFF_OR_4D,
                preferredShareCard = SuroShareCardStyle.OBSIDIAN_GLASS,
                profileBadge = SuroProfileBadgeId.NONE,
                brassRingEnabled = false,
                hapticStyle = SuroHapticStyle.OFF,
                lyricsLockedToOfficialManrope = true,
                liveTasteFeatureLabel = null,
                liveTasteSecondsLeft = 0,
                pillState = SuroPillState.CollapsedNotch
            )
        }
    }

    fun onPassActivated() {
        liveTasteJob?.cancel()
        preLiveTasteSnapshot = null
        updateAndPersist {
            it.copy(isPassActive = true, pendingUtrCode = null, liveTasteFeatureLabel = null, liveTasteSecondsLeft = 0)
        }
        showTransientPill(SuroPillState.PassActivated())
        dispatchOverlay(SuroOverlayEvent.TriggerGoldConfetti)
        dispatchOverlay(SuroOverlayEvent.ShowCelebration(SuroCelebrationType.PASS_ACTIVATED))
    }

    fun onUtrSubmitted(utr: String) {
        val cleanUtr = SuroPassPricing.sanitizeUtrInput(utr)
        if (!SuroPassPricing.isValidUtr(cleanUtr)) return
        updateAndPersist { it.copy(pendingUtrCode = cleanUtr) }
        dispatchOverlay(SuroOverlayEvent.ShowCelebration(SuroCelebrationType.UTR_SUBMITTED))
    }

    private fun revertLiveTasteToSnapshot() {
        val snapshot = preLiveTasteSnapshot ?: return
        preLiveTasteSnapshot = null
        _state.update {
            snapshot.copy(liveTasteFeatureLabel = null, liveTasteSecondsLeft = 0, pillState = SuroPillState.CollapsedNotch)
        }
    }

    private fun showTransientPill(pill: SuroPillState) {
        pillCollapseJob?.cancel()
        _state.update { it.copy(pillState = pill) }
        pillCollapseJob = scope.launch {
            delay(SuroPassMotion.DYNAMIC_PILL_HOLD_MS)
            _state.update { current ->
                if (current.pillState == pill) current.copy(pillState = SuroPillState.CollapsedNotch) else current
            }
        }
    }

    private fun updateAndPersist(transform: (SuroPassUiState) -> SuroPassUiState) {
        var updated: SuroPassUiState? = null
        _state.update { current -> transform(current).also { updated = it } }
        updated?.let { nextState -> scope.launch { persistence.saveState(nextState) } }
    }
}