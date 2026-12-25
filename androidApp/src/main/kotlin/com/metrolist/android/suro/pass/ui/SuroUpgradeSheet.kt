package com.metrolist.android.suro.pass.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroOrderSubmitResult
import com.metrolist.android.suro.pass.SuroPassKeyResult
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroPassPlan
import com.metrolist.android.suro.pass.SuroPassSnapshot
import com.metrolist.android.suro.pass.SuroQrGenerator
import com.metrolist.android.suro.pass.SuroUtrValidator
import com.metrolist.android.suro.pass.UtrRejectionReason
import com.metrolist.android.suro.pass.UtrValidationResult
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroDisplayFontFamily
import com.metrolist.shared.ui.theme.suroPressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuroUpgradeSheet(
    snapshot: SuroPassSnapshot,
    onRequireSignIn: () -> Unit,
    onCelebration: (kind: SuroCelebrationKind, detail: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val config = snapshot.config

    var selectedPlan by remember { mutableStateOf(SuroPassPlan.QUARTERLY) }
    var utrInput by remember { mutableStateOf("") }
    var passKeyInput by remember { mutableStateOf("") }
    var showPassKeySection by remember { mutableStateOf(false) }
    var isSubmittingUtr by remember { mutableStateOf(false) }
    var isRedeemingKey by remember { mutableStateOf(false) }
    var copiedUpi by remember { mutableStateOf(false) }
    var savedQr by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }

    val amountInr = selectedPlan.priceInr(config)
    val qrBitmap =
        remember(config.upiId, config.upiPayeeName, amountInr) {
            runCatching {
                SuroQrGenerator.generateUpiQrBitmap(
                    upiId = config.upiId,
                    payeeName = config.upiPayeeName,
                    amountInr = amountInr,
                )
            }.getOrNull()
        }

    LaunchedEffect(copiedUpi) {
        if (copiedUpi) {
            delay(1800)
            copiedUpi = false
        }
    }
    LaunchedEffect(savedQr) {
        if (savedQr) {
            delay(1800)
            savedQr = false
        }
    }

    val liveUtrValidation = remember(utrInput) { if (utrInput.isEmpty()) null else SuroUtrValidator.validate(utrInput) }
    val inCooldown = snapshot.isInCooldown()
    val hasPendingOrder = snapshot.pendingOrder != null
    var showSupportDialog by remember { mutableStateOf(false) };128s/Color(0xCC060908)/Color(0xD9020303)/;181s/MOST POPULAR/ONLY ₹1/DAY • SAVE 24%/;185a            SuroFairBillingGuaranteeCard();311a                            Surface(modifier = Modifier.padding(top = 6.dp).clickable { showSupportDialog = true }, shape = RoundedCornerShape(999.dp), color = SuroColors.SurfaceRaised, border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.55f))) { Text(text = "Need Help? Contact Support ✦", color = SuroColors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) };430a                                        if (com.metrolist.android.suro.pass.SuroPassV2Repository.isDuplicateUtr(utrInput)) {
                                            isSubmittingUtr = false
                                            statusError = "This 12-digit UTR was already submitted. Need help? Tap Need Help? below."
                                            return@launch
                                        };549a            Surface(modifier = Modifier.fillMaxWidth().clickable { showSupportDialog = true }, shape = RoundedCornerShape(14.dp), color = SuroColors.SurfaceRaised, border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f))) { Row(modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.Center) { Text(text = "Payment issue or question? Need Help? ✦", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) } };551a    if (showSupportDialog) {
        SuroSupportDialog(
            userEmail = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email.orEmpty(),
            prefilledUtr = snapshot.pendingOrder?.utr ?: utrInput,
            onDismiss = { showSupportDialog = false },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SuroColors.Surface,
        scrimColor = Color(0xCC060908),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { SuroPassDragHandle() },
    ) {
        SuroPassSheetSurface(
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unlock Suro Pass",
                        fontFamily = suroDisplayFontFamily(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuroColors.TextPrimary,
                    )
                    Text(
                        text = "Scan UPI QR & enter your 12-digit UTR for verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SuroColors.TextSecondary,
                    )
                }
                SuroPassBadge(text = "UPI DIRECT")
            }

            // Two 18dp elevated plan selector cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val monthlyPerDay = config.monthlyPriceInr.toDouble() / config.monthlyDays.coerceAtLeast(1)
                val quarterlyPerDay = config.quarterlyPriceInr.toDouble() / config.quarterlyDays.coerceAtLeast(1)
                val quarterlySavings = ((config.monthlyPriceInr * 3) - config.quarterlyPriceInr).coerceAtLeast(0)
                val quarterlyPerDayText = String.format(java.util.Locale.US, "%.2f", kotlin.math.floor(quarterlyPerDay * 100.0) / 100.0)
                val monthlyPerDayText = String.format(java.util.Locale.US, "%.2f", monthlyPerDay)
                SuroPlanCard(
                    title = "Monthly Pass",
                    subtitle = "${config.monthlyDays} days · ₹$monthlyPerDayText/day · All themes, 16D & 3 phones",
                    priceLabel = "₹${config.monthlyPriceInr}",
                    badge = null,
                    selected = selectedPlan == SuroPassPlan.MONTHLY,
                    onClick = { selectedPlan = SuroPassPlan.MONTHLY },
                )
                SuroPlanCard(
                    title = "Quarterly Pass",
                    subtitle =
                        if (quarterlySavings > 0) {
                            "${config.quarterlyDays} days · Only ₹$quarterlyPerDayText/day • Save ₹$quarterlySavings"
                        } else {
                            "${config.quarterlyDays} days · Only ₹$quarterlyPerDayText/day • Best value"
                        },
                    priceLabel = "₹${config.quarterlyPriceInr}",
                    badge = "MOST POPULAR",
                    selected = selectedPlan == SuroPassPlan.QUARTERLY,
                    onClick = { selectedPlan = SuroPassPlan.QUARTERLY },
                )
            }

            // OG Founder Scarcity Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = SuroColors.Brass.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "✦ Early supporters lock a permanent OG Member #001–#100 badge on their profile & receipts",
                    style = MaterialTheme.typography.labelMedium,
                    color = SuroColors.GoldLight,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }

            // Local In-App UPI QR Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.SurfaceRaised.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.75f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (qrBitmap != null) {
                        Box(
                            modifier =
                                Modifier
                                    .size(196.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFF5F0E6))
                                    .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Suro Pass UPI QR Code",
                                modifier = Modifier.size(180.dp),
                            )
                        }
                    }

                    Text(
                        text = "${config.upiPayeeName}  •  ₹$amountInr",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SuroColors.GoldLight,
                    )
                    Text(
                        text = config.upiId,
                        style = MaterialTheme.typography.bodySmall,
                        color = SuroColors.TextSecondary,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SuroSecondaryPillButton(
                            text = if (savedQr) "Saved ✓" else "Save QR",
                            accentSuccess = savedQr,
                            enabled = qrBitmap != null,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val bmp = qrBitmap ?: return@SuroSecondaryPillButton
                                scope.launch {
                                    val result =
                                        withContext(Dispatchers.IO) {
                                            SuroQrGenerator.saveQrBitmapToGallery(
                                                context = context,
                                                bitmap = bmp,
                                                fileName = "SuroPass_QR_${amountInr}INR.png",
                                            )
                                        }
                                    if (result.isSuccess) {
                                        savedQr = true
                                    } else {
                                        statusError = "Could not save QR image to Gallery."
                                    }
                                }
                            },
                        )
                        SuroSecondaryPillButton(
                            text = if (copiedUpi) "Copied ✓" else "Copy UPI ID",
                            accentSuccess = copiedUpi,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Suro UPI ID", config.upiId))
                                copiedUpi = true
                            },
                        )
                    }
                }
            }

            // Pending order or 24h cooldown notice OR 12-digit UTR input
            when {
                hasPendingOrder -> {
                    val order = snapshot.pendingOrder!!
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SuroColors.SurfaceHighest.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.65f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Order Pending Verification",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SuroColors.GoldLight,
                            )
                            Text(
                                text = "UTR ${order.utr} (₹${order.amountInr}) is in queue. Your package will start between 7:00 AM and 11:00 PM IST — please wait for your verification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuroColors.TextSecondary,
                            )
                        }
                    }
                }

                inCooldown -> {
                    val hoursLeft =
                        ((snapshot.cooldownUntilMs - System.currentTimeMillis()).coerceAtLeast(0L) / (60 * 60 * 1000L)) + 1L
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF331818),
                        border = BorderStroke(1.dp, SuroColors.Error.copy(alpha = 0.7f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "UTR Submissions Temporarily Paused",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SuroColors.Error,
                            )
                            Text(
                                text = "A previous UTR could not be verified. Please retry in ~$hoursLeft hour(s) with a valid payment reference.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuroColors.TextPrimary,
                            )
                        }
                    }
                }

                else -> {
                    val deniedMsg = snapshot.lastDeniedOrderMessage
                    if (!deniedMsg.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = SuroColors.SurfaceRaised,
                            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = deniedMsg,
                                color = SuroColors.GoldLight,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SuroColors.Surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "12-Digit UPI UTR / Ref No.",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SuroColors.TextPrimary,
                                )
                                Text(
                                    text = "${utrInput.length} / 12",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color =
                                        if (liveUtrValidation is UtrValidationResult.Valid) {
                                            SuroColors.Sage
                                        } else {
                                            SuroColors.TextSecondary
                                        },
                                )
                            }

                            SuroRecessedTextField(
                                value = utrInput,
                                onValueChange = { raw ->
                                    utrInput = raw.filter(Char::isDigit).take(12)
                                    statusError = null
                                },
                                placeholder = "Enter 12-digit UTR number",
                                isError = liveUtrValidation is UtrValidationResult.Invalid && utrInput.length == 12,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )

                            val inlineError =
                                statusError
                                    ?: (liveUtrValidation as? UtrValidationResult.Invalid)
                                        ?.takeIf { utrInput.length == 12 }
                                        ?.reason
                                        ?.toReadableMessage()
                            if (inlineError != null) {
                                Text(
                                    text = inlineError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.Error,
                                )
                            }

                            SuroPrimaryCtaButton(
                                text = "Submit UTR for Verification",
                                loading = isSubmittingUtr,
                                enabled = liveUtrValidation is UtrValidationResult.Valid,
                                onClick = {
                                    if (!snapshot.isSignedIn) {
                                        onRequireSignIn()
                                        return@SuroPrimaryCtaButton
                                    }
                                    statusError = null
                                    scope.launch {
                                        isSubmittingUtr = true
                                        when (val res = SuroPassManager.submitUtrOrder(context, selectedPlan, utrInput)) {
                                            is SuroOrderSubmitResult.Submitted -> {
                                                isSubmittingUtr = false
                                                utrInput = ""
                                                onCelebration(
                                                    SuroCelebrationKind.UTR_SUBMITTED,
                                                    "UTR ${res.order.utr} received for ₹${res.order.amountInr}. Your package will start between 7:00 AM and 11:00 PM IST. Please wait for your verification.",
                                                )
                                            }
                                            is SuroOrderSubmitResult.InvalidUtr -> {
                                                isSubmittingUtr = false
                                                statusError = res.reason.toReadableMessage()
                                            }
                                            SuroOrderSubmitResult.PendingOrderExists -> {
                                                isSubmittingUtr = false
                                                statusError = "You already have a pending UTR order awaiting verification."
                                            }
                                            is SuroOrderSubmitResult.CooldownActive -> {
                                                isSubmittingUtr = false
                                                statusError = "UTR submission is in 24-hour cooldown. Please try again later."
                                            }
                                            is SuroOrderSubmitResult.Failure -> {
                                                isSubmittingUtr = false
                                                statusError = res.message
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Collapsible "Have a Pass Key?" section
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.Surface.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { showPassKeySection = !showPassKeySection },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Have a Pass Key?",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SuroColors.Accent,
                        )
                        Text(
                            text = if (showPassKeySection) "Hide" else "Redeem",
                            style = MaterialTheme.typography.labelMedium,
                            color = SuroColors.GoldLight,
                        )
                    }

                    AnimatedVisibility(
                        visible = showPassKeySection,
                        enter = fadeIn(SuroPassMotion.sheetRevealTween()) + expandVertically(SuroPassMotion.dampedSpring()),
                        exit = fadeOut(tween(SuroMotion.MicroMs)) + shrinkVertically(SuroPassMotion.dampedSpring()),
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SuroRecessedTextField(
                                value = passKeyInput,
                                onValueChange = {
                                    passKeyInput = it.uppercase()
                                    statusError = null
                                },
                                placeholder = "SURO-PASS-XXXX",
                            )
                            SuroSecondaryPillButton(
                                text = if (isRedeemingKey) "Redeeming..." else "Activate Pass Key",
                                enabled = passKeyInput.trim().length >= 4 && !isRedeemingKey,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (!snapshot.isSignedIn) {
                                        onRequireSignIn()
                                        return@SuroSecondaryPillButton
                                    }
                                    statusError = null
                                    scope.launch {
                                        isRedeemingKey = true
                                        when (val res = SuroPassManager.redeemPassKey(context, passKeyInput)) {
                                            is SuroPassKeyResult.Redeemed -> {
                                                isRedeemingKey = false
                                                passKeyInput = ""
                                                onCelebration(
                                                    SuroCelebrationKind.PASS_KEY_REDEEMED,
                                                    "Added ${res.durationDays} days of Suro Pass to your account.",
                                                )
                                            }
                                            is SuroPassKeyResult.InvalidKey -> {
                                                isRedeemingKey = false
                                                statusError = res.message
                                            }
                                            is SuroPassKeyResult.Failure -> {
                                                isRedeemingKey = false
                                                statusError = res.message
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SuroPlanCard(
    title: String,
    subtitle: String,
    priceLabel: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) SuroColors.SurfaceHighest else SuroColors.Surface.copy(alpha = 0.82f),
        animationSpec = tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo),
        label = "suroPlanBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) SuroColors.Brass.copy(alpha = 0.85f) else SuroColors.Divider.copy(alpha = 0.6f),
        animationSpec = tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo),
        label = "suroPlanBorder",
    )

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .suroPressScale(interactionSource, pressedScale = 0.985f)
                .clip(RoundedCornerShape(18.dp))
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SuroRadioDot(selected = selected)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = SuroColors.TextPrimary,
                    )
                    if (badge != null) {
                        SuroPassBadge(text = badge)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SuroColors.TextSecondary,
                )
            }
            Text(
                text = priceLabel,
                fontFamily = suroDisplayFontFamily(),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) SuroColors.GoldLight else SuroColors.TextPrimary,
            )
        }
    }
}

private fun UtrRejectionReason.toReadableMessage(): String =
    when (this) {
        UtrRejectionReason.NOT_TWELVE_DIGITS -> "UTR must be exactly 12 numeric digits."
        UtrRejectionReason.ALL_IDENTICAL_DIGITS -> "Invalid UTR — identical repeated digits are not accepted."
        UtrRejectionReason.SEQUENTIAL_RUN -> "Invalid UTR — sequential number runs are not accepted."
        UtrRejectionReason.REPEATING_PATTERN -> "Invalid UTR — repeating digit patterns are not accepted."
    }
