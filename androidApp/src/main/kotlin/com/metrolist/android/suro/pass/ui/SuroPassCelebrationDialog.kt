package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroPassManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import music.suro.pass.chrome.SuroGoldConfettiOverlay
import music.suro.pass.core.SuroCelebrationType
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassUiState
import music.suro.pass.sheets.SuroPassCelebrationDialog as SuroPassCelebrationDialogV3

enum class SuroCelebrationKind {
    TRIAL_ACTIVATED,
    PASS_KEY_REDEEMED,
    UTR_SUBMITTED,
    PASS_ACTIVATED,
}

@Composable
fun SuroPassCelebrationDialog(
    kind: SuroCelebrationKind,
    detailLine: String,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snapshot by SuroPassManager.passState.collectAsState()
    val store = remember(snapshot.hasPassAccess) {
        SuroPassStore(scope = scope, initialState = SuroPassUiState(isPassActive = snapshot.hasPassAccess))
    }
    LaunchedEffect(store) {
        store.events.collect {
            if (it is SuroOverlayEvent.OpenCustomizeStudio) { onDismiss(); SuroPassUiController.openCustomizeStudio() }
            else if (it is SuroOverlayEvent.OpenUpgradeSheet) { onDismiss(); SuroPassUiController.openUpgrade() }
        }
    }
    val v3Type = if (kind == SuroCelebrationKind.TRIAL_ACTIVATED) SuroCelebrationType.TRIAL_STARTED else if (kind == SuroCelebrationKind.UTR_SUBMITTED) SuroCelebrationType.UTR_SUBMITTED else SuroCelebrationType.PASS_ACTIVATED
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val startedLabel = remember(kind) { if (kind == SuroCelebrationKind.UTR_SUBMITTED) null else fmt.format(Date()) }
    val validTillLabel = remember(kind, snapshot.expiryTimestampMs) { if (kind == SuroCelebrationKind.UTR_SUBMITTED || snapshot.expiryTimestampMs == 0L) null else fmt.format(Date(snapshot.expiryTimestampMs)) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f))) {
            SuroPassCelebrationDialogV3(type = v3Type, store = store, planLabel = detailLine.ifBlank { "Suro Pass" }, startedAtLabel = startedLabel, validTillLabel = validTillLabel, onDismiss = onDismiss)
            if (kind != SuroCelebrationKind.UTR_SUBMITTED) { SuroGoldConfettiOverlay(triggerKey = 1) }
        }
    }
}
