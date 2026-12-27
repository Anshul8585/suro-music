package music.suro.pass.chrome

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassMotion
import music.suro.pass.core.SuroPillState
import music.suro.pass.core.SuroSpatialMode
import music.suro.pass.core.suroBrassHairlineBorder

/**
 * Tab 22 (100% Prototype-Identical):
 * 1. SuroGoldConfettiOverlay — 60fps zero-GC tumbling brass/champagne/sage gold foil ribbons
 * 2. SuroDynamicNotificationPill — Spring-expanding top pill morphing across:
 *    PassActivated, NowPlayingEq, SpatialModeToast, LiveTasteCountdown, and CollapsedNotch
 */
@Composable
fun SuroGoldConfettiOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    if (triggerKey <= 0) return

    var elapsedSec by remember(triggerKey) { mutableFloatStateOf(0f) }
    val count = 56
    // Pre-allocated particle seeds (zero per-frame GC)
    val seeds = remember(triggerKey) {
        FloatArray(count * 4) { idx -> ((idx * 67 + triggerKey * 19) % 1000) / 1000f }
    }

    LaunchedEffect(triggerKey) {
        var lastNs = 0L
        elapsedSec = 0f
        while (elapsedSec < 3.4f) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    elapsedSec += ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
                lastNs = ns
            }
        }
    }

    if (elapsedSec >= 3.4f) return

    val colors = remember {
        listOf(
            SuroLuxuryColors.WarmBrass,
            SuroLuxuryColors.RimGold,
            SuroLuxuryColors.Champagne,
            SuroLuxuryColors.BotanicalSage
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = elapsedSec
        val fade = ((3.4f - t) / 0.8f).coerceIn(0f, 1f)
        for (i in 0 until count) {
            val s0 = seeds[i * 4]
            val s1 = seeds[i * 4 + 1]
            val s2 = seeds[i * 4 + 2]
            val s3 = seeds[i * 4 + 3]

            val angle = -1.57f + (s0 - 0.5f) * 1.9f
            val speed = 420f + s1 * 560f
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val gravity = 680f

            val x = center.x + vx * t + sin(t * 5f + i) * 18f
            val y = size.height * 0.34f + vy * t + 0.5f * gravity * t * t
            if (y > size.height + 40f) continue

            val rot = (s2 * 360f) + t * (160f + s3 * 220f)
            val rw = (5f + s3 * 5f).dp.toPx()
            val rh = (9f + s1 * 7f).dp.toPx() * (0.4f + 0.6f * kotlin.math.abs(cos(t * 7f + i)))

            rotate(degrees = rot, pivot = Offset(x, y)) {
                drawRect(
                    color = colors[i % colors.size].copy(alpha = 0.92f * fade),
                    topLeft = Offset(x - rw / 2f, y - rh / 2f),
                    size = Size(rw, rh)
                )
            }
        }
    }
}

@Composable
fun SuroDynamicNotificationPill(
    pillState: SuroPillState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(top = 10.dp)
            .animateContentSize(animationSpec = SuroPassMotion.pillSpring())
            .clip(RoundedCornerShape(50))
            .background(SuroLuxuryColors.Void.copy(alpha = 0.94f))
            .suroBrassHairlineBorder(
                RoundedCornerShape(50),
                width = if (pillState == SuroPillState.CollapsedNotch) 0.6.dp else 1.dp
            )
            .padding(
                horizontal = if (pillState == SuroPillState.CollapsedNotch) 18.dp else 14.dp,
                vertical = if (pillState == SuroPillState.CollapsedNotch) 5.dp else 8.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = pillState,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "suro_dynamic_pill"
        ) { state ->
            when (state) {
                SuroPillState.CollapsedNotch -> {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.35f))
                    )
                }

                is SuroPillState.PassActivated -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("✦", color = SuroLuxuryColors.RimGold, fontSize = 12.sp)
                        Text(
                            text = state.label,
                            color = SuroLuxuryColors.Champagne,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "LIVE",
                            color = SuroLuxuryColors.BotanicalSage,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is SuroPillState.SpatialModeToast -> {
                    val label = when (state.mode) {
                        SuroSpatialMode.ORBITAL_16D -> "16D Orbital ON"
                        SuroSpatialMode.LIVE_CONCERT -> "Live Concert ON"
                        SuroSpatialMode.STUDIO_FOCUS -> "Studio Focus ON"
                        SuroSpatialMode.OFF_OR_4D -> "Spatial Off / Standard"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("◎", color = SuroLuxuryColors.BotanicalSage, fontSize = 13.sp)
                        Text(
                            text = label,
                            color = SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                is SuroPillState.LiveTasteCountdown -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LIVE TASTE",
                            color = SuroLuxuryColors.WarmBrass,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.featureLabel,
                            color = SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "00:${state.secondsLeft.toString().padStart(2, '0')}",
                            color = if (state.secondsLeft <= 8) SuroLuxuryColors.AmberUrgency else SuroLuxuryColors.Champagne,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is SuroPillState.NowPlayingEq -> {
                    val eqTrans = rememberInfiniteTransition(label = "pill_eq")
                    val b1 by eqTrans.animateFloat(0.3f, 1f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "e1")
                    val b2 by eqTrans.animateFloat(1f, 0.35f, infiniteRepeatable(tween(310), RepeatMode.Reverse), label = "e2")
                    val b3 by eqTrans.animateFloat(0.4f, 0.95f, infiniteRepeatable(tween(430), RepeatMode.Reverse), label = "e3")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.height(12.dp)
                        ) {
                            listOf(b1, b2, b3).forEach { h ->
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height((12f * h).dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(SuroLuxuryColors.WarmBrass)
                                )
                            }
                        }
                        Text(
                            text = state.trackTitle,
                            color = SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}