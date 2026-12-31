package music.suro.pass.sheets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroFiligreeCorners
import music.suro.pass.core.SuroHandDrawnDivider
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroTrialState
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroConicBezelSpin
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 03 (100% Prototype-Identical): Locked Feature Unlock Jewel-Box Sheet.
 * Matches:
 * - Rotating conic brass bezel shell + Top pills ("SURO PASS ✦" & "₹39 / 30d")
 * - Adaptive Living Jewel-Box Hero Stage with 4 filigree corner brackets, 60fps bespoke Canvas world,
 *   and artisanal keyhole lock seal
 * - Category eyebrow ("STUDIO CRAFT"), Feature Title, benefit copy, hand-drawn flourish divider
 * - Animated EQ "Try 60s Live Taste" button with "FREE PREVIEW" tag + Trial / Get Suro Pass / Maybe Later
 */
@Composable
fun SuroContextualUnlockSheet(
    featureName: String = "16D Ultra Spatial Audio",
    featureCategory: String = "STUDIO CRAFT",
    featureBenefit: String = "Step inside a sculpted 360° binaural theatre with live orbital acoustics and zero-distortion studio warmth.",
    store: SuroPassStore,
    onTryLiveTaste: () -> Unit,
    onStartFreeTrial: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    val isTrialEligible = uiState.trialState == SuroTrialState.ELIGIBLE

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SuroLuxuryColors.ElevatedSurface,
                        SuroLuxuryColors.ObsidianOlive,
                        SuroLuxuryColors.Void
                    )
                )
            )
            .suroInnerVignette(0.36f)
            .suroConicBezelSpin(cornerRadius = 28.dp, strokeWidth = 1.4.dp)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Drag handle
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(SuroLuxuryColors.MutedBone.copy(alpha = 0.35f))
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Top Pills: SURO PASS ✦ & Price
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f))
                    .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.8.dp)
                    .padding(horizontal = 11.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "SURO PASS ✦",
                    color = SuroLuxuryColors.RimGold,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.7.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)} / 30d",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Adaptive Living Jewel-Box Hero Stage
        JewelBoxHeroStage(featureName = featureName, 
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = featureCategory,
            color = SuroLuxuryColors.WarmBrass,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = featureName,
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        SuroHandDrawnDivider(modifier = Modifier.padding(horizontal = 16.dp))

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = featureBenefit,
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Animated EQ "Try 60s Live Taste" + FREE PREVIEW pill
        LiveTasteEqButton(
            onClick = {
                onTryLiveTaste()
                onDismiss()
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (isTrialEligible) {
            SuroBrassPrimaryButton(
                text = "Start ${SuroPassPricing.FREE_TRIAL_DAYS}-Day Free Trial",
                onClick = onStartFreeTrial,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .suroPressScale()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.85.dp)
                    .clickable { store.dispatchOverlay(SuroOverlayEvent.OpenUpgradeSheet()) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Get Suro Pass — ${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            SuroBrassPrimaryButton(
                text = "Get Suro Pass — ${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}",
                onClick = { store.dispatchOverlay(SuroOverlayEvent.OpenUpgradeSheet()) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Maybe Later",
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.sp,
            modifier = Modifier
                .suroPressScale()
                .clickable(onClick = onDismiss)
                .padding(vertical = 8.dp, horizontal = 18.dp)
        )
    }
}

@Composable
private fun JewelBoxHeroStage(featureName: String = "", modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "jewel_hero")
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing)),
        label = "jewel_orbit"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A2420),
                        SuroLuxuryColors.Void
                    )
                )
            )
            .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.85.dp),
        contentAlignment = Alignment.Center
    ) {
        // 60fps Orbital Spatial Acoustics Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fn = featureName.lowercase(); if (fn.contains("theme") || fn.contains("hex") || fn.contains("vibe")) { listOf(0xFFE5B869L, 0xFFD8C7A8L, 0xFF7EC8A4L, 0xFF90B8F8L, 0xFFA7C3DBL, 0xFFE88F9FL).forEachIndexed { idx, hex -> val x = size.width * (0.14f + idx * 0.144f); val y = center.y + sin((orbit * PI / 180.0) + idx).toFloat() * 10f; drawCircle(Color(hex), radius = 14.dp.toPx(), center = Offset(x, y)); drawCircle(SuroLuxuryColors.RimGold.copy(alpha = 0.6f), radius = 14.dp.toPx(), center = Offset(x, y), style = Stroke(1.2.dp.toPx())) }; return@Canvas } else if (fn.contains("vinyl") || fn.contains("stage") || fn.contains("cassette")) { for (g in 1..5) { drawCircle(SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f + g * 0.06f), radius = (14 + g * 9).dp.toPx(), center = center, style = Stroke(1.1.dp.toPx())) }; rotate(orbit) { drawLine(SuroLuxuryColors.RimGold, center, Offset(center.x + 54.dp.toPx(), center.y - 18.dp.toPx()), strokeWidth = 2.dp.toPx()) }; return@Canvas } else if (fn.contains("icon")) { listOf(0xFF1D150DL, 0xFF0F221AL, 0xFF101A30L).forEachIndexed { idx, bg -> val cx = size.width * (0.25f + idx * 0.25f); val sz = 36.dp.toPx(); drawRoundRect(Color(bg), topLeft = Offset(cx - sz / 2f, center.y - sz / 2f), size = androidx.compose.ui.geometry.Size(sz, sz), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx())); drawRoundRect(SuroLuxuryColors.RimGold.copy(alpha = 0.65f), topLeft = Offset(cx - sz / 2f, center.y - sz / 2f), size = androidx.compose.ui.geometry.Size(sz, sz), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.2.dp.toPx())) }; return@Canvas }
            val rx = size.width * 0.34f
            val ry = size.height * 0.34f
            for (i in 0 until 3) {
                rotate(degrees = orbit * (if (i % 2 == 0) 1f else -0.7f) + i * 42f) {
                    drawOval(
                        color = if (i == 1) SuroLuxuryColors.BotanicalSage.copy(alpha = 0.28f)
                        else SuroLuxuryColors.WarmBrass.copy(alpha = 0.34f),
                        topLeft = Offset(center.x - rx, center.y - ry * 0.65f),
                        size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 1.3f),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }
            // Orbiting sound bead
            val rad = (orbit * PI / 180.0)
            drawCircle(
                color = SuroLuxuryColors.RimGold,
                radius = 3.dp.toPx(),
                center = Offset(
                    center.x + (rx * cos(rad)).toFloat(),
                    center.y + (ry * 0.65f * sin(rad)).toFloat()
                )
            )
        }

        // Engraved 4-corner filigree brackets
        SuroFiligreeCorners(inset = 8.dp, armLength = 14.dp, alpha = 0.72f)

        // Artisanal Keyhole Lock Seal
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(SuroLuxuryColors.Champagne, SuroLuxuryColors.WarmBrass)
                    )
                )
                .suroBrassHairlineBorder(CircleShape, width = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("✦", color = SuroLuxuryColors.Void, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LiveTasteEqButton(onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "taste_eq")
    val bar1 by transition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val bar2 by transition.animateFloat(1f, 0.3f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b2")
    val bar3 by transition.animateFloat(0.45f, 0.95f, infiniteRepeatable(tween(490), RepeatMode.Reverse), label = "b3")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .suroPressScale()
            .clip(RoundedCornerShape(15.dp))
            .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.12f))
            .suroBrassHairlineBorder(RoundedCornerShape(15.dp), width = 0.9.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                modifier = Modifier.height(14.dp)
            ) {
                listOf(bar1, bar2, bar3).forEach { h ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((14f * h).dp)
                            .clip(RoundedCornerShape(50))
                            .background(SuroLuxuryColors.BotanicalSage)
                    )
                }
            }
            Text(
                text = "Try ${SuroPassPricing.LIVE_TASTE_SECONDS}s Live Taste",
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.18f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = "FREE PREVIEW",
                color = SuroLuxuryColors.BotanicalSage,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
    }
}