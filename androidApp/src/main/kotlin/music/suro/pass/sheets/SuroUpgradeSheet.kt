package music.suro.pass.sheets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassMotion
import music.suro.pass.core.SuroPassPlan
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 04 (v3 Artisan Edition): Suro Upgrade Sheet.
 * Features:
 * - Interactive Sliding Vinyl Sleeve ("the monthly pressing" / "the quarterly pressing")
 * - Numbered A1–A5 vinyl tracklist of Pass perks
 * - Perforated ticket-stub UPI QR section (₹39 / ₹89, suromusic@upi, Copy UPI ID, Pay UPI)
 * - 12-digit UTR input with 12 animated brass progress ticks -> "Sent for verification ✓"
 * - Inline Pass Key redeem + "Payment issue? Get help" directly opening Tab 09 (Support)
 */
@Composable
fun SuroUpgradeSheet(
    store: SuroPassStore,
    onLaunchUpiApp: (upiDeepLink: String) -> Unit,
    onSaveQrPng: (upiDeepLink: String) -> Unit,
    onRedeemPassKey: (passKey: String) -> Unit,
    onSubmitUtr: (plan: SuroPassPlan, utr: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    qrRenderer: @Composable (upiPayload: String, modifier: Modifier) -> Unit = { _, mod ->
        DefaultUpiQrPlaceholder(mod)
    },
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    val selectedPlan = uiState.activePlan
    val clipboard = LocalClipboardManager.current

    var utrInput by remember { mutableStateOf("") }
    var utrSubmitted by remember { mutableStateOf(false) }
    var passKeyInput by remember { mutableStateOf("") }
    var copiedUpi by remember { mutableStateOf(false) }

    val upiDeepLink = remember(selectedPlan) { SuroPassPricing.buildUpiDeepLink(selectedPlan) }
    val isUtrReady = SuroPassPricing.isValidUtr(utrInput)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SuroLuxuryColors.ElevatedSurface,
                        SuroLuxuryColors.Void
                    )
                )
            )
            .suroInnerVignette(0.35f)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "SURO PASS",
                    color = SuroLuxuryColors.WarmBrass,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "Choose Your Pressing",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .suroPressScale()
                    .clip(CircleShape)
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = SuroLuxuryColors.MutedBone, fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Plan Toggle (₹39 Monthly / ₹89 Quarterly)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(16.dp), width = 0.75.dp)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SuroPassPlan.entries.forEach { plan ->
                val isSelected = plan == selectedPlan
                val bg by animateColorAsState(
                    targetValue = if (isSelected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f) else Color.Transparent,
                    animationSpec = tween(240),
                    label = "plan_bg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .suroPressScale()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .then(
                            if (isSelected) Modifier.suroBrassHairlineBorder(RoundedCornerShape(12.dp), 0.9.dp)
                            else Modifier
                        )
                        .clickable {
                            copiedUpi = false
                            store.selectPlan(plan)
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = SuroPassPricing.formatPrice(SuroPassPricing.priceFor(plan)),
                                color = if (isSelected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "/ ${plan.durationDays}d",
                                color = SuroLuxuryColors.MutedBone,
                                fontSize = SuroLuxuryTypography.MinLegibleFloor
                            )
                        }
                        if (plan.badgeText != null) {
                            Text(
                                text = plan.badgeText,
                                color = SuroLuxuryColors.BotanicalSage,
                                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "Monthly",
                                color = SuroLuxuryColors.MutedBone,
                                fontSize = SuroLuxuryTypography.MinLegibleFloor
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Interactive Sliding Vinyl Sleeve + A1–A5 Tracklist
        SlidingVinylSleeveCard(plan = selectedPlan)

        Spacer(modifier = Modifier.height(16.dp))

        // Perforated Ticket-Stub UPI QR Block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.85.dp)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                qrRenderer(
                    upiDeepLink,
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SuroLuxuryColors.BoneWhite)
                        .padding(6.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pay ${SuroPassPricing.formatPrice(SuroPassPricing.priceFor(selectedPlan))} via UPI",
                        color = SuroLuxuryColors.BoneWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = SuroPassPricing.UPI_ID,
                        color = SuroLuxuryColors.Champagne,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallOutlineChip(
                            label = if (copiedUpi) "Copied ✓" else "Copy UPI ID",
                            onClick = {
                                clipboard.setText(AnnotatedString(SuroPassPricing.UPI_ID))
                                copiedUpi = true
                            }
                        )
                        SmallOutlineChip(
                            label = "Save QR",
                            onClick = { onSaveQrPng(upiDeepLink) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Perforated dashed ticket divider
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
            ) {
                drawLine(
                    color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.35f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            SuroBrassPrimaryButton(
                text = "Pay ${SuroPassPricing.formatPrice(SuroPassPricing.priceFor(selectedPlan))} in UPI App ✦",
                onClick = { onLaunchUpiApp(upiDeepLink) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 12-Digit UTR Input with 12 Animated Brass Progress Ticks
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(18.dp), width = 0.75.dp)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Enter 12-Digit UTR",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${utrInput.length}/12",
                    color = if (isUtrReady) SuroLuxuryColors.BotanicalSage else SuroLuxuryColors.MutedBone,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 12 Animated Brass Ticks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(12) { index ->
                    val filled = index < utrInput.length
                    val tickColor by animateColorAsState(
                        targetValue = if (filled) SuroLuxuryColors.WarmBrass else SuroLuxuryColors.MutedBone.copy(alpha = 0.2f),
                        animationSpec = tween(180),
                        label = "utr_tick_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(tickColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SuroLuxuryColors.Void)
                        .suroBrassHairlineBorder(RoundedCornerShape(12.dp), width = 0.7.dp)
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    if (utrInput.isEmpty()) {
                        Text(
                            text = "e.g. 436120984512",
                            color = SuroLuxuryColors.MutedBone.copy(alpha = 0.5f),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    BasicTextField(
                        value = utrInput,
                        onValueChange = { raw ->
                            utrSubmitted = false
                            utrInput = SuroPassPricing.sanitizeUtrInput(raw)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(
                            color = SuroLuxuryColors.BoneWhite,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        ),
                        cursorBrush = SolidColor(SuroLuxuryColors.WarmBrass),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .suroPressScale(enabled = isUtrReady && !utrSubmitted)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (utrSubmitted) SuroLuxuryColors.BotanicalSage.copy(alpha = 0.2f)
                            else if (isUtrReady) SuroLuxuryColors.WarmBrass
                            else SuroLuxuryColors.ElevatedSurface
                        )
                        .clickable(enabled = isUtrReady && !utrSubmitted) {
                            utrSubmitted = true
                            store.onUtrSubmitted(utrInput)
                            onSubmitUtr(selectedPlan, utrInput)
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = if (utrSubmitted) "Sent ✓" else "Submit UTR",
                        color = if (utrSubmitted) SuroLuxuryColors.BotanicalSage
                        else if (isUtrReady) SuroLuxuryColors.Void
                        else SuroLuxuryColors.MutedBone.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Inline Pass Key Redeem Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.7.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (passKeyInput.isEmpty()) {
                    Text(
                        text = "Have a Pass Key? Enter code...",
                        color = SuroLuxuryColors.MutedBone.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                }
                BasicTextField(
                    value = passKeyInput,
                    onValueChange = { passKeyInput = it.uppercase().take(24) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = SuroLuxuryColors.Champagne,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush = SolidColor(SuroLuxuryColors.WarmBrass),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SmallOutlineChip(
                label = "Activate",
                onClick = {
                    if (passKeyInput.isNotBlank()) onRedeemPassKey(passKeyInput.trim())
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Direct route to Tab 09 (SuroSupportSheet)
        Text(
            text = "Payment issue? Get help →",
            color = SuroLuxuryColors.BotanicalSage,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .suroPressScale()
                .clickable {
                    store.dispatchOverlay(SuroOverlayEvent.OpenSupportSheet("UTR Pending"))
                }
                .padding(vertical = 6.dp, horizontal = 12.dp)
        )
    }
}

@Composable
private fun SlidingVinylSleeveCard(plan: SuroPassPlan) {
    val isQuarterly = plan == SuroPassPlan.QUARTERLY
    val discOffsetX by animateDpAsState(
        targetValue = if (isQuarterly) 44.dp else 26.dp,
        animationSpec = tween(420, easing = SuroPassMotion.LuxuryEase),
        label = "vinyl_sleeve_slide"
    )
    val discRotation by animateFloatAsState(
        targetValue = if (isQuarterly) 28f else 0f,
        animationSpec = tween(480, easing = SuroPassMotion.LuxuryEase),
        label = "vinyl_sleeve_rot"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SuroLuxuryColors.ObsidianOlive)
            .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.85.dp)
            .padding(16.dp)
    ) {
        // Peeking vinyl disc behind sleeve
        Canvas(
            modifier = Modifier
                .size(92.dp)
                .align(Alignment.CenterEnd)
                .offset(x = -discOffsetX + 38.dp)
                .graphicsLayer { rotationZ = discRotation }
        ) {
            val r = size.minDimension / 2f
            drawCircle(color = Color(0xFF0E0E10), radius = r)
            drawCircle(
                color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f),
                radius = r * 0.82f,
                style = Stroke(width = 1.5f)
            )
            drawCircle(
                color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f),
                radius = r * 0.64f,
                style = Stroke(width = 1.2f)
            )
            drawCircle(color = SuroLuxuryColors.WarmBrass, radius = r * 0.30f)
            drawCircle(color = SuroLuxuryColors.Void, radius = r * 0.08f)
        }

        Column(modifier = Modifier.fillMaxWidth(0.76f)) {
            Text(
                text = plan.pressingLabel.uppercase(),
                color = SuroLuxuryColors.Champagne,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            SuroPassPricing.vinylTracklistPerks.forEach { (trackNo, perk) ->
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = trackNo,
                        color = SuroLuxuryColors.WarmBrass,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(24.dp)
                    )
                    Text(
                        text = perk,
                        color = SuroLuxuryColors.BoneWhite,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallOutlineChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .suroPressScale()
            .clip(RoundedCornerShape(10.dp))
            .background(SuroLuxuryColors.ElevatedSurface)
            .suroBrassHairlineBorder(RoundedCornerShape(10.dp), width = 0.7.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = SuroLuxuryColors.Champagne,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun DefaultUpiQrPlaceholder(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = size.width / 7f
            for (row in 0 until 7) {
                for (col in 0 until 7) {
                    val isFinder = (row < 2 && col < 2) || (row < 2 && col > 4) || (row > 4 && col < 2)
                    val isDot = isFinder || ((row * 3 + col * 5) % 2 == 0)
                    if (isDot) {
                        drawRect(
                            color = SuroLuxuryColors.Void,
                            topLeft = Offset(col * step + 1f, row * step + 1f),
                            size = androidx.compose.ui.geometry.Size(step - 2f, step - 2f)
                        )
                    }
                }
            }
        }
    }
}