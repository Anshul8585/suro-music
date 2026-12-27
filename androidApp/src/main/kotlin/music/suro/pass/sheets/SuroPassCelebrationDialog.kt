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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroCelebrationType
import music.suro.pass.core.SuroFiligreeCorners
import music.suro.pass.core.SuroHandDrawnDivider
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroConicBezelSpin
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 01 (100% Prototype-Identical):
 * - 60fps Acoustic Silk Waves + Gold Leaf & Bokeh Embers backdrop canvases
 * - Rotating conic brass bezel + engraved 4-corner filigree frame
 * - Counter-rotating Astrolabe Crest Stage + acoustic ripple rings + micro vinyl emblem
 * - Hand-drawn flourish divider + exact prototype copy & actions
 * - Companion SuroOwnerLiveAlertBanner (SuroPassV2HostOverlays.kt)
 */
@Composable
fun SuroPassCelebrationDialog(
    type: SuroCelebrationType,
    store: SuroPassStore,
    planLabel: String = "Monthly Pass (30 days)",
    startedAtLabel: String? = null,
    validTillLabel: String? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeLabel = when (type) {
        SuroCelebrationType.PASS_ACTIVATED -> "WELCOME TO SURO PASS ✦"
        SuroCelebrationType.TRIAL_STARTED -> "${SuroPassPricing.FREE_TRIAL_DAYS}-DAY FREE TRIAL ✦"
        SuroCelebrationType.UTR_SUBMITTED -> "UTR SUBMITTED ✦"
        SuroCelebrationType.PASS_EXPIRED -> "PASS EXPIRED"
    }

    val title = when (type) {
        SuroCelebrationType.PASS_ACTIVATED -> "Congratulations! 🎉"
        SuroCelebrationType.TRIAL_STARTED -> "Your 3-Day Taste Begins"
        SuroCelebrationType.UTR_SUBMITTED -> "Verification Queued"
        SuroCelebrationType.PASS_EXPIRED -> "Your Suro Pass Ended"
    }

    val primaryCta = when (type) {
        SuroCelebrationType.PASS_ACTIVATED -> "Start Enjoying Suro Pass ✦"
        SuroCelebrationType.TRIAL_STARTED -> "Open Customize Studio ✦"
        SuroCelebrationType.UTR_SUBMITTED -> "Got It"
        SuroCelebrationType.PASS_EXPIRED -> "Renew Suro Pass ✦"
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // 1. 60fps Acoustic Silk Waves + Gold Leaf Embers behind dialog
        CelebrationBackdropCanvas(modifier = Modifier.fillMaxSize())

        // 2. Sculpted Engraved Dialog Shell with Conic Bezel Glint
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SuroLuxuryColors.ElevatedSurface,
                            SuroLuxuryColors.ObsidianOlive,
                            SuroLuxuryColors.Void
                        )
                    )
                )
                .suroInnerVignette(0.38f)
                .suroConicBezelSpin(cornerRadius = 28.dp, strokeWidth = 1.4.dp)
                .suroBrassHairlineBorder(RoundedCornerShape(28.dp), width = 0.9.dp)
        ) {
            // Engraved 4-corner filigree brackets
            SuroFiligreeCorners(inset = 10.dp, armLength = 18.dp, alpha = 0.65f)

            // Close button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(30.dp)
                    .suroPressScale()
                    .clip(CircleShape)
                    .background(SuroLuxuryColors.Void.copy(alpha = 0.65f))
                    .suroBrassHairlineBorder(CircleShape, width = 0.7.dp)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✕",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Astrolabe Crest Stage (counter-rotating rings + ripples + emblem core)
                AstrolabeCrestStage(modifier = Modifier.size(92.dp))

                Spacer(modifier = Modifier.height(14.dp))

                // Badge pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.14f))
                        .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.8.dp)
                        .padding(horizontal = 13.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        color = SuroLuxuryColors.RimGold,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = title,
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                SuroHandDrawnDivider(modifier = Modifier.padding(horizontal = 12.dp))

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = buildAnnotatedString {
                        when (type) {
                            SuroCelebrationType.PASS_ACTIVATED -> {
                                append("Thank you for supporting Suro Music. Your ")
                                withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                                    append(planLabel)
                                }
                                append(" is now active!")
                            }
                            SuroCelebrationType.TRIAL_STARTED -> {
                                append("Every Pass theme, font, 16D stage, and Indian-craft intro is unlocked for ")
                                withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                                    append("${SuroPassPricing.FREE_TRIAL_DAYS} days")
                                }
                                append(". Official defaults stay one tap away.")
                            }
                            SuroCelebrationType.UTR_SUBMITTED -> {
                                append("We're verifying your 12-digit UPI reference. Your ")
                                withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                                    append(planLabel)
                                }
                                append(" activates automatically once matched.")
                            }
                            SuroCelebrationType.PASS_EXPIRED -> {
                                append("You're safely back on official Suro Music defaults. Renew anytime from ")
                                withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                                    append("${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)} / 30d")
                                }
                                append(".")
                            }
                        }
                    },
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center
                )

                if (!startedAtLabel.isNullOrBlank() && !validTillLabel.isNullOrBlank()) { Spacer(modifier = Modifier.height(12.dp)); Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SuroLuxuryColors.Void.copy(alpha = 0.72f)).suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.75.dp).padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text("STARTED", color = SuroLuxuryColors.WarmBrass, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(startedAtLabel, color = SuroLuxuryColors.BoneWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium) }; Column(horizontalAlignment = Alignment.End) { Text("VALID TILL", color = SuroLuxuryColors.BotanicalSage, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(validTillLabel, color = SuroLuxuryColors.Champagne, fontSize = 11.sp, fontWeight = FontWeight.Medium) } } }
                Spacer(modifier = Modifier.height(22.dp))

                SuroBrassPrimaryButton(
                    text = primaryCta,
                    onClick = {
                        when (type) {
                            SuroCelebrationType.PASS_EXPIRED ->
                                store.dispatchOverlay(SuroOverlayEvent.OpenUpgradeSheet())
                            SuroCelebrationType.TRIAL_STARTED ->
                                store.dispatchOverlay(SuroOverlayEvent.OpenCustomizeStudio())
                            else -> onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (type == SuroCelebrationType.UTR_SUBMITTED) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Need help? Contact ${SuroPassPricing.SUPPORT_HANDLE}",
                        color = SuroLuxuryColors.BotanicalSage,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .suroPressScale()
                            .clickable {
                                store.dispatchOverlay(SuroOverlayEvent.OpenSupportSheet("UTR Pending"))
                            }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Companion Owner Live Alert Banner (SuroPassV2HostOverlays.kt) from Tab 01 prototype.
 */
@Composable
fun SuroOwnerLiveAlertBanner(
    pendingUtrCount: Int,
    openSupportCount: Int,
    onOpenAdmin: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "owner_beacon")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(1_400), RepeatMode.Reverse),
        label = "beacon_pulse"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .suroPressScale()
            .clip(RoundedCornerShape(18.dp))
            .background(SuroLuxuryColors.ElevatedSurface.copy(alpha = 0.96f))
            .suroBrassHairlineBorder(RoundedCornerShape(18.dp), width = 0.9.dp)
            .clickable(onClick = onOpenAdmin)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = SuroLuxuryColors.WarmBrass.copy(alpha = (1.5f - pulse).coerceIn(0f, 0.35f)),
                    radius = (size.minDimension / 2f) * pulse
                )
                drawCircle(
                    color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f),
                    radius = size.minDimension * 0.44f
                )
            }
            Text("✦", color = SuroLuxuryColors.RimGold, fontSize = 13.sp)
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Owner Live Alert ✦",
                color = SuroLuxuryColors.Champagne,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$pendingUtrCount pending UTR • $openSupportCount open support msgs — Tap to open",
                color = SuroLuxuryColors.MutedBone,
                fontSize = SuroLuxuryTypography.MinLegibleFloor
            )
        }

        Text(
            text = "✕",
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.sp,
            modifier = Modifier
                .clickable(onClick = onDismiss)
                .padding(6.dp)
        )
    }
}

@Composable
private fun AstrolabeCrestStage(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "astrolabe")
    val outerRot by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
        label = "astro_outer"
    )
    val innerRot by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing)),
        label = "astro_inner"
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_400, easing = LinearEasing)),
        label = "astro_ripple"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            // Warm radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SuroLuxuryColors.WarmBrass.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    radius = r * 1.1f
                )
            )
            // Acoustic expanding ripple rings
            drawCircle(
                color = SuroLuxuryColors.WarmBrass.copy(alpha = (1f - ripple) * 0.32f),
                radius = r * (0.45f + ripple * 0.55f),
                style = Stroke(width = 1.dp.toPx())
            )
            // Outer dashed astrolabe ring
            rotate(outerRot) {
                drawCircle(
                    color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.55f),
                    radius = r * 0.90f,
                    style = Stroke(
                        width = 1.1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                )
                for (i in 0 until 8) {
                    val a = (i * 45.0) * PI / 180.0
                    val dotPos = Offset(
                        center.x + (r * 0.90f * cos(a)).toFloat(),
                        center.y + (r * 0.90f * sin(a)).toFloat()
                    )
                    drawCircle(SuroLuxuryColors.RimGold, radius = 1.6.dp.toPx(), center = dotPos)
                }
            }
            // Inner counter-rotating ring
            rotate(innerRot) {
                drawCircle(
                    color = SuroLuxuryColors.BotanicalSage.copy(alpha = 0.45f),
                    radius = r * 0.68f,
                    style = Stroke(width = 0.9.dp.toPx())
                )
            }
            // Center emblem core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SuroLuxuryColors.Champagne, SuroLuxuryColors.WarmBrass)
                ),
                radius = r * 0.34f
            )
        }
        Text(
            text = "✦",
            color = SuroLuxuryColors.Void,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CelebrationBackdropCanvas(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "tab01_bg_fx")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing)),
        label = "wave_phase"
    )
    val embers = remember {
        List(18) { i ->
            Triple(
                ((i * 53) % 100) / 100f,
                ((i * 37) % 100) / 100f,
                2.2f + (i % 4) * 1.1f
            )
        }
    }

    Canvas(modifier = modifier) {
        // Acoustic Silk Waves
        for (w in 0 until 3) {
            val path = Path()
            val baseY = size.height * (0.28f + w * 0.22f)
            val amp = 18.dp.toPx() + w * 8.dp.toPx()
            val steps = 36
            for (s in 0..steps) {
                val x = (size.width / steps) * s
                val norm = s.toFloat() / steps
                val y = baseY + sin(norm * PI * 2.5 + phase + w * 1.1).toFloat() * amp
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = if (w == 1) SuroLuxuryColors.BotanicalSage.copy(alpha = 0.10f)
                else SuroLuxuryColors.WarmBrass.copy(alpha = 0.12f),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Gold Leaf & Bokeh Embers
        embers.forEachIndexed { idx, (fx, fy, rad) ->
            val driftY = (fy - (phase / (2f * PI).toFloat()) * (0.25f + (idx % 3) * 0.1f) + 1f) % 1f
            val driftX = (fx + sin(phase + idx).toFloat() * 0.02f).coerceIn(0f, 1f)
            drawCircle(
                color = if (idx % 3 == 0) SuroLuxuryColors.RimGold.copy(alpha = 0.28f)
                else SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f),
                radius = rad.dp.toPx(),
                center = Offset(driftX * size.width, driftY * size.height)
            )
        }
    }
}