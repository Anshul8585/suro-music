package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroPassSnapshot
import com.metrolist.android.suro.pass.SuroPassTier
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassUiState
import music.suro.pass.core.SuroTrialState
import music.suro.pass.sheets.SuroContextualUnlockSheet as SuroContextualUnlockSheetV3

@Composable
fun SuroContextualUnlockSheet(
    featureTitle: String,
    featureBenefit: String,
    snapshot: SuroPassSnapshot,
    onStartTrial: () -> Unit,
    onUpgradeClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val trialState = if (snapshot.tier == SuroPassTier.TRIAL) SuroTrialState.ACTIVE else if (snapshot.trialClaimed) SuroTrialState.USED else SuroTrialState.ELIGIBLE
    val store = remember(snapshot.hasPassAccess, trialState) {
        SuroPassStore(scope = scope, initialState = SuroPassUiState(isPassActive = snapshot.hasPassAccess, trialState = trialState))
    }
    LaunchedEffect(store) {
        store.events.collect { if (it is SuroOverlayEvent.OpenUpgradeSheet) onUpgradeClick() }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.navigationBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroContextualUnlockSheetV3(featureName = featureTitle, featureBenefit = featureBenefit, store = store, onTryLiveTaste = onStartTrial, onStartFreeTrial = onStartTrial, onDismiss = onDismiss)
            }
        }
    }
}
