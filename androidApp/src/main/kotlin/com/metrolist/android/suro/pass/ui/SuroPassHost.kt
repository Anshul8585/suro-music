package com.metrolist.android.suro.pass.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.BuildConfig
import com.metrolist.android.suro.pass.SuroAuthManager
import com.metrolist.android.suro.pass.SuroPassDebugSheet
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroCustomizationStore
import com.metrolist.android.suro.pass.SuroPassMigration
import com.metrolist.android.suro.pass.SuroPassTier
import com.metrolist.android.suro.pass.SuroPassPromptCadence
import com.metrolist.android.suro.pass.SuroTrialResult
import com.metrolist.android.ui.SuroIntroHandoffState
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.suro.SuroPassGate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Centralized UI trigger controller for all Suro Pass sheets (Free vs Pass,
 * Customize Studio, Dual Auth, UPI/UTR Upgrade, and Owner Admin Console).
 */
object SuroPassUiController {
    private val _showFreeVsPass = MutableStateFlow(false)
    val showFreeVsPass = _showFreeVsPass.asStateFlow()

    private val _showCustomizeStudio = MutableStateFlow(false)
    val showCustomizeStudio = _showCustomizeStudio.asStateFlow()

    private val _showUpgrade = MutableStateFlow(false)
    val showUpgrade = _showUpgrade.asStateFlow()

    private val _showAuth = MutableStateFlow(false)
    val showAuth = _showAuth.asStateFlow()

    private val _showAdmin = MutableStateFlow(false)
    val showAdmin = _showAdmin.asStateFlow()

    private val _showDebugTools = MutableStateFlow(false)
    val showDebugTools = _showDebugTools.asStateFlow()

    private val _showReceipt = MutableStateFlow(false)
    val showReceipt = _showReceipt.asStateFlow()

    fun openFreeVsPass() {
        _showFreeVsPass.value = true
    }

    fun openCustomizeStudio() {
        _showCustomizeStudio.value = true
    }

    fun openUpgrade() {
        _showUpgrade.value = true
    }

    fun openAuth() {
        _showAuth.value = true
    }

    fun openAdmin() {
        _showAdmin.value = true
    }

    fun openDebugTools() {
        if (BuildConfig.DEBUG) _showDebugTools.value = true
    }

    fun openReceipt() {
        _showReceipt.value = true
    }

    fun dismissFreeVsPass() {
        _showFreeVsPass.value = false
    }

    fun dismissCustomizeStudio() {
        _showCustomizeStudio.value = false
    }

    fun dismissUpgrade() {
        _showUpgrade.value = false
    }

    fun dismissAuth() {
        _showAuth.value = false
    }

    fun dismissAdmin() {
        _showAdmin.value = false
    }

    fun dismissDebugTools() {
        _showDebugTools.value = false
    }

    fun dismissReceipt() {
        _showReceipt.value = false
    }
}

/**
 * Mounts once inside MetrolistApp to hydrate Suro Pass state, sync SuroPassGate,
 * evaluate working-day morning prompt cadence, and render all Suro Pass sheets
 * without interrupting audio playback.
 */
@Composable
fun SuroPassHost(
    userDisplayName: String,
    isPlaybackActive: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snapshot by SuroPassManager.passState.collectAsState()
    val isIntroVisible by SuroIntroHandoffState.isIntroOverlayActive.collectAsState()
    val pendingFeature by SuroPassGate.pendingUnlockFeature.collectAsState()

    val showFreeVsPass by SuroPassUiController.showFreeVsPass.collectAsState()
    val showCustomizeStudio by SuroPassUiController.showCustomizeStudio.collectAsState()
    val showUpgrade by SuroPassUiController.showUpgrade.collectAsState()
    val showAuth by SuroPassUiController.showAuth.collectAsState()
    val showAdmin by SuroPassUiController.showAdmin.collectAsState()
    val showDebugTools by SuroPassUiController.showDebugTools.collectAsState()
    val showReceipt by SuroPassUiController.showReceipt.collectAsState()

    var pendingTrialAfterAuth by remember { mutableStateOf(false) }
    var celebrationState by remember { mutableStateOf<Pair<SuroCelebrationKind, String>?>(null) }

    LaunchedEffect(Unit) {
        SuroPassManager.initialize(context)
        SuroPassManager.refresh(context)
    }
    LaunchedEffect(snapshot.config) {
        music.suro.pass.core.SuroPassPricing.syncFromRemote(snapshot.config.monthlyPriceInr, snapshot.config.quarterlyPriceInr, snapshot.config.trialDays, snapshot.config.upiId, snapshot.config.upiPayeeName)
        com.metrolist.shared.ui.player.SuroV3PlayerHooks.vinylStageRenderer = { playing, mod -> music.suro.pass.player.SuroPlayerStage(stageMode = music.suro.pass.core.SuroPlayerMode.VINYL, isPlaying = playing, playbackProgress = 0.42f, trackTitle = "Now Playing", artistName = "Suro Music", modifier = mod) }
        com.metrolist.shared.ui.player.SuroV3PlayerHooks.cassetteStageRenderer = { playing, mod -> music.suro.pass.player.SuroPlayerStage(stageMode = music.suro.pass.core.SuroPlayerMode.CASSETTE, isPlaying = playing, playbackProgress = 0.42f, trackTitle = "Now Playing", artistName = "Suro Music", modifier = mod) }
    }

    LaunchedEffect(snapshot.hasPassAccess) {
        SuroPassGate.updateAccess(snapshot.hasPassAccess)
        SuroPassMigration.enforceEntitlementState(context, snapshot.hasPassAccess)
        SuroCustomizationStore.evaluateDayNightShiftIfNeeded(context, snapshot.hasPassAccess)
    }

    LaunchedEffect(snapshot.hasPassAccess, com.metrolist.shared.ui.theme.SuroCustomizationState.dayNightSchedule.enabled) {
        while (snapshot.hasPassAccess && com.metrolist.shared.ui.theme.SuroCustomizationState.dayNightSchedule.enabled) {
            SuroCustomizationStore.evaluateDayNightShiftIfNeeded(context, true)
            delay(60_000L)
        }
    }

    LaunchedEffect(snapshot.tier, snapshot.expiryTimestampMs, snapshot.isAdmin, isIntroVisible) {
        if (!isIntroVisible && snapshot.tier == SuroPassTier.ACTIVE_PASS && !snapshot.isAdmin && snapshot.expiryTimestampMs > 0L) {
            delay(450L)
            val prefs = context.applicationContext.getSharedPreferences("suro_pass_ui_prefs", Context.MODE_PRIVATE)
            val lastCelebrated = prefs.getLong("last_celebrated_expiry_ms", 0L)
            if (snapshot.expiryTimestampMs > lastCelebrated) {
                prefs.edit().putLong("last_celebrated_expiry_ms", snapshot.expiryTimestampMs).apply()
                celebrationState =
                    SuroCelebrationKind.PASS_ACTIVATED to
                    "${snapshot.daysLeft.coerceAtLeast(1)} days of Suro Pass are now active."
            }
        }
    }

    LaunchedEffect(snapshot.tier, snapshot.isAdmin, isIntroVisible, isPlaybackActive) {
        if (
            !snapshot.hasPassAccess &&
            SuroPassPromptCadence.shouldShowNow(
                context = context,
                snapshot = snapshot,
                isPlaybackActive = isPlaybackActive,
                isIntroVisible = isIntroVisible,
                isOnboardingVisible = false,
            )
        ) {
            delay(450L)
            SuroPassPromptCadence.recordPromptShown(context)
            SuroPassUiController.openFreeVsPass()
        }
    }

    fun startFreeTrialFlow() {
        if (SuroAuthManager.currentUserOrNull(context) == null) {
            pendingTrialAfterAuth = true
            SuroPassUiController.openAuth()
            return
        }
        scope.launch {
            when (val result = SuroPassManager.activateFreeTrial(context)) {
                is SuroTrialResult.Activated -> {
                    celebrationState =
                        SuroCelebrationKind.TRIAL_ACTIVATED to
                        "${snapshot.config.trialDays} days of full Suro Pass unlocked."
                }

                else -> {
                    SuroPassUiController.openUpgrade()
                }
            }
        }
    }

    if (showFreeVsPass && !snapshot.hasPassAccess) {
        SuroFreeVsPassSheet(
            snapshot = snapshot,
            onStartTrial = {
                SuroPassUiController.dismissFreeVsPass()
                startFreeTrialFlow()
            },
            onUpgradeClick = {
                SuroPassUiController.dismissFreeVsPass()
                SuroPassUiController.openUpgrade()
            },
            onDismiss = { SuroPassUiController.dismissFreeVsPass() },
        )
    }

    val gatedFeature: SuroGatedFeature? = pendingFeature
    if (gatedFeature != null) {
        SuroContextualUnlockSheet(
            featureTitle = gatedFeature.title,
            featureBenefit = gatedFeature.subtitle,
            snapshot = snapshot,
            onStartTrial = {
                SuroPassGate.consumePendingUnlock()
                startFreeTrialFlow()
            },
            onUpgradeClick = {
                SuroPassGate.consumePendingUnlock()
                SuroPassUiController.openUpgrade()
            },
            onDismiss = { SuroPassGate.consumePendingUnlock() },
        )
    }

    SuroFeedbackOverlaysHost(); SuroHtmlNoticeOverlay(); if (showCustomizeStudio) {
        SuroCustomizeStudioSheet(
            hasPassAccess = snapshot.hasPassAccess,
            userDisplayName = userDisplayName,
            ogBadgeText = snapshot.ogBadgeText,
            onRequestUnlock = { feature -> SuroPassGate.requestUnlock(feature) },
            onDismiss = { SuroPassUiController.dismissCustomizeStudio() },
        )
    }

    if (showUpgrade) {
        SuroUpgradeSheet(
            snapshot = snapshot,
            onRequireSignIn = {
                SuroPassUiController.dismissUpgrade()
                SuroPassUiController.openAuth()
            },
            onCelebration = { kind, detail ->
                SuroPassUiController.dismissUpgrade()
                celebrationState = kind to detail
            },
            onDismiss = { SuroPassUiController.dismissUpgrade() },
        )
    }

    if (showAuth) {
        SuroAuthSheet(
            onAuthenticated = {
                SuroPassUiController.dismissAuth()
                scope.launch {
                    SuroPassManager.refresh(context)
                    if (pendingTrialAfterAuth) {
                        pendingTrialAfterAuth = false
                        startFreeTrialFlow()
                    }
                }
            },
            onDismiss = {
                pendingTrialAfterAuth = false
                SuroPassUiController.dismissAuth()
            },
        )
    }

    if (showAdmin && snapshot.isAdmin) {
        SuroAdminDashboardSheet(
            onDismiss = { SuroPassUiController.dismissAdmin() },
        )
    }

    if (BuildConfig.DEBUG && showDebugTools) {
        SuroPassDebugSheet(
            onDismiss = { SuroPassUiController.dismissDebugTools() },
        )
    }

    if (showReceipt) {
        SuroReceiptSheet(
            hasPassAccess = snapshot.hasPassAccess,
            listenerName = userDisplayName,
            ogBadgeText = snapshot.ogBadgeText,
            onRequestUnlock = { feature ->
                SuroPassUiController.dismissReceipt()
                scope.launch {
                    delay(180L)
                    SuroPassGate.requestUnlock(feature)
                }
            },
            onDismiss = { SuroPassUiController.dismissReceipt() },
        )
    }

    celebrationState?.let { (kind, detail) ->
        SuroPassCelebrationDialog(
            kind = kind,
            detailLine = detail,
            onDismiss = { celebrationState = null },
        )
    }
    SuroPassV2RuntimeOverlays(snapshot = snapshot, onOpenAdmin = { SuroPassUiController.openAdmin() }, onOpenUpgrade = { SuroPassUiController.openUpgrade() })
}
