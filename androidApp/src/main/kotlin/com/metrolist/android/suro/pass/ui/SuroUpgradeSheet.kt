package com.metrolist.android.suro.pass.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroAuthManager
import com.metrolist.android.suro.pass.SuroOrderSubmitResult
import com.metrolist.android.suro.pass.SuroPassKeyResult
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroPassPlan as BackendPlan
import com.metrolist.android.suro.pass.SuroPassSnapshot
import com.metrolist.android.suro.pass.SuroPassV2Repository
import com.metrolist.android.suro.pass.SuroQrGenerator
import kotlinx.coroutines.launch
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.sheets.SuroUpgradeSheet as SuroUpgradeSheetV3

@Composable
fun SuroUpgradeSheet(
    snapshot: SuroPassSnapshot,
    onRequireSignIn: () -> Unit,
    onCelebration: (kind: SuroCelebrationKind, detail: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg = snapshot.config
    val store = remember(scope) { SuroPassStore(scope = scope) }
    LaunchedEffect(cfg) {
        SuroPassPricing.syncFromRemote(cfg.monthlyPriceInr, cfg.quarterlyPriceInr, cfg.trialDays, cfg.upiId, cfg.upiPayeeName)
    }
    fun parseAmount(uriStr: String): Int = runCatching { Uri.parse(uriStr).getQueryParameter("am")?.toDoubleOrNull()?.toInt() }.getOrNull() ?: cfg.monthlyPriceInr
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.navigationBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroUpgradeSheetV3(
                    store = store,
                    onLaunchUpiApp = { upiUri -> runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(upiUri)), "Pay with UPI")) }.onFailure { Toast.makeText(context, "No UPI app found. Scan or save QR.", Toast.LENGTH_SHORT).show() } },
                    onSaveQrPng = { upiUri ->
                        val amt = parseAmount(upiUri)
                        val bmp = SuroQrGenerator.generateUpiQrBitmap(cfg.upiId, cfg.upiPayeeName, amt)
                        val ok = SuroQrGenerator.saveQrBitmapToGallery(context, bmp, "suro_pass_qr_$amt.png").isSuccess
                        Toast.makeText(context, if (ok) "UPI QR saved to Gallery" else "Could not save QR", Toast.LENGTH_SHORT).show()
                    },
                    onSubmitUtr = { plan, utr ->
                        if (SuroAuthManager.currentUserOrNull(context) == null) { onRequireSignIn(); return@SuroUpgradeSheetV3 }
                        scope.launch {
                            if (SuroPassV2Repository.isDuplicateUtr(utr)) { Toast.makeText(context, "This UTR was already submitted", Toast.LENGTH_SHORT).show(); return@launch }
                            val bp = if (plan.name == "QUARTERLY") BackendPlan.QUARTERLY else BackendPlan.MONTHLY
                            val msg = when (val res = SuroPassManager.submitUtrOrder(context, bp, utr)) {
                                is SuroOrderSubmitResult.Submitted -> "UTR submitted! Verification underway."
                                is SuroOrderSubmitResult.PendingOrderExists -> "You already have a pending order"
                                is SuroOrderSubmitResult.InvalidUtr -> "Please enter a valid 12-digit UTR"
                                is SuroOrderSubmitResult.CooldownActive -> "Please wait before submitting again"
                                is SuroOrderSubmitResult.Failure -> res.reason.ifBlank { "Could not submit UTR right now" }
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onRedeemPassKey = { code ->
                        if (SuroAuthManager.currentUserOrNull(context) == null) { onRequireSignIn(); return@SuroUpgradeSheetV3 }
                        scope.launch {
                            when (SuroPassManager.redeemPassKey(context, code)) {
                                is SuroPassKeyResult.Redeemed -> onCelebration(SuroCelebrationKind.PASS_ACTIVATED, "Pass Key redeemed! Welcome to Suro Pass.")
                                else -> Toast.makeText(context, "Invalid or expired Pass Key", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDismiss = onDismiss,
                    qrRenderer = { upiUri, mod ->
                        val amt = parseAmount(upiUri)
                        val bmp = remember(upiUri, cfg.upiId, cfg.upiPayeeName) { SuroQrGenerator.generateUpiQrBitmap(cfg.upiId, cfg.upiPayeeName, amt) }
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "Suro Pass UPI QR", modifier = mod)
                    },
                )
            }
        }
    }
}
