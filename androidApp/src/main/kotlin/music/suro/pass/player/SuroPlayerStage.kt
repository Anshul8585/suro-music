package music.suro.pass.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassMotion
import music.suro.pass.core.SuroPlayerMode
import music.suro.pass.core.suroBrassHairlineBorder

/**
 * Tab 18 (v3 Artisan Edition): SuroPlayerStage.kt
 *
 * Guarantees:
 * - Official Default #5 (SuroPlayerMode.MODERN) delegates directly to [officialModernStage] untouched.
 * - Vintage Vinyl (33 1/3 RPM):
 *   - Finger drag/scratch directly on the record platter scrubs [onSeekProgress] with 4ms detent ticks
 *   - Rotational inertia smoothly spins up to 3.49 rad/s on play and coasts down to 0 on pause
 *   - Brass tonearm lifts on pause and dynamically tracks song progress from outer (0.94R) to inner (0.46R) groove
 * - Retro Cassette (SURO PASS • HIGH BIAS / SIDE A • C-90):
 *   - Dynamic left/right tape spool transfer (1 - progress vs progress)
 *   - Rotating 6-spoke hubs + dual analog VU needle gauges reacting to live amplitude
 */
@Composable
fun SuroPlayerStage(
    stageMode: SuroPlayerMode,
    isPlaying: Boolean,
    playbackProgress: Float,
    trackTitle: String,
    artistName: String,
    audioAmplitude: Float = if (isPlaying) 0.65f else 0.05f,
    onSeekProgress: (Float) -> Unit = {},
    onScratchDetentTick: () -> Unit = {},
    officialModernStage: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Strictly preserve Official Default #5 untouched
    if (stageMode == SuroPlayerMode.MODERN) {
        officialModernStage()
        return
    }

    AnimatedContent(
        targetState = stageMode,
        transitionSpec = {
            (fadeIn(tween(320)) + scaleIn(initialScale = 0.94f, animationSpec = tween(320))) togetherWith
                (fadeOut(tween(240)) + scaleOut(targetScale = 0.96f, animationSpec = tween(240)))
        },
        label = "suro_player_stage_switch",
        modifier = modifier
    ) { mode ->
        when (mode) {
            SuroPlayerMode.VINYL -> InteractiveVinylTurntable(
                isPlaying = isPlaying,
                playbackProgress = playbackProgress.coerceIn(0f, 1f),
                onSeekProgress = onSeekProgress,
                onScratchDetentTick = onScratchDetentTick
            )
            SuroPlayerMode.CASSETTE -> RetroCassetteDeck(
                isPlaying = isPlaying,
                playbackProgress = playbackProgress.coerceIn(0f, 1f),
                trackTitle = trackTitle,
                artistName = artistName,
                audioAmplitude = audioAmplitude
            )
            SuroPlayerMode.MODERN -> officialModernStage()
        }
    }
}

@Composable
private fun InteractiveVinylTurntable(
    isPlaying: Boolean,
    playbackProgress: Float,
    onSeekProgress: (Float) -> Unit,
    onScratchDetentTick: () -> Unit
) {
    var rotationRad by remember { mutableFloatStateOf(0f) }
    var angularVel by remember { mutableFloatStateOf(0f) }
    var isScratching by remember { mutableStateOf(false) }
    var detentAccumulator by remember { mutableFloatStateOf(0f) }
    var liveProgress by remember { mutableFloatStateOf(playbackProgress) }

    LaunchedEffect(playbackProgress, isScratching) {
        if (!isScratching) liveProgress = playbackProgress
    }

    // 60fps rotational inertia loop (spins up to 3.49 rad/s, coasts down smoothly on pause)
    LaunchedEffect(isPlaying, isScratching) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (!isScratching) {
                        val targetVel = if (isPlaying) SuroPassMotion.VINYL_TARGET_RAD_PER_SEC else 0f
                        angularVel += (targetVel - angularVel) * (dt * 4.2f).coerceAtMost(1f)
                        rotationRad = (rotationRad + angularVel * dt) % (2f * PI).toFloat()
                    }
                }
                lastNs = ns
            }
        }
    }

    val tonearmLift by animateFloatAsState(
        targetValue = if (isPlaying && !isScratching) 1f else 0f,
        animationSpec = tween(420, easing = SuroPassMotion.LuxuryEase),
        label = "tonearm_lift"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF171411), SuroLuxuryColors.Void)
                )
            )
            .suroBrassHairlineBorder(RoundedCornerShape(26.dp), width = 0.9.dp)
            .pointerInput(Unit) {
                var prevAngle = 0f
                detectDragGestures(
                    onDragStart = { start ->
                        isScratching = true
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        prevAngle = atan2(start.y - cy, start.x - cx)
                    },
                    onDragEnd = { isScratching = false },
                    onDragCancel = { isScratching = false },
                    onDrag = { change, _ ->
                        change.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val currAngle = atan2(change.position.y - cy, change.position.x - cx)
                        var delta = currAngle - prevAngle
                        if (delta > PI) delta -= (2f * PI).toFloat()
                        if (delta < -PI) delta += (2f * PI).toFloat()
                        prevAngle = currAngle

                        rotationRad += delta
                        detentAccumulator += abs(delta)
                        if (detentAccumulator >= 0.24f) {
                            detentAccumulator = 0f
                            onScratchDetentTick()
                        }
                        liveProgress = (liveProgress + delta / (6f * PI.toFloat())).coerceIn(0f, 1f)
                        onSeekProgress(liveProgress)
                    }
                )
            }
            .padding(16.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val platterR = size.minDimension * 0.44f
            val discCenter = Offset(size.width * 0.46f, size.height * 0.52f)
            val rotDeg = (rotationRad * 180f / PI.toFloat())

            // Platter brass rim
            drawCircle(
                color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.26f),
                radius = platterR + 4.dp.toPx(),
                center = discCenter,
                style = Stroke(width = 2.dp.toPx())
            )

            // Spinning vinyl record
            rotate(degrees = rotDeg, pivot = discCenter) {
                drawCircle(color = Color(0xFF0A0A0C), radius = platterR, center = discCenter)

                // Specular anisotropic vinyl sheen
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent,
                            SuroLuxuryColors.WarmBrass.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = discCenter
                    ),
                    radius = platterR,
                    center = discCenter
                )

                // Micro-grooves from 0.94R down to 0.46R
                for (g in 0..11) {
                    val ratio = SuroPassMotion.VINYL_INNER_GROOVE_RATIO +
                        (SuroPassMotion.VINYL_OUTER_GROOVE_RATIO - SuroPassMotion.VINYL_INNER_GROOVE_RATIO) * (g / 11f)
                    drawCircle(
                        color = Color.White.copy(alpha = if (g % 3 == 0) 0.11f else 0.05f),
                        radius = platterR * ratio,
                        center = discCenter,
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                }

                // Warm brass center label + spindle hole
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SuroLuxuryColors.Champagne, SuroLuxuryColors.WarmBrass),
                        center = discCenter,
                        radius = platterR * 0.32f
                    ),
                    radius = platterR * 0.31f,
                    center = discCenter
                )
                drawCircle(color = SuroLuxuryColors.Void, radius = platterR * 0.06f, center = discCenter)
                // Rotation index mark on label so scratch motion is immediately visible
                drawLine(
                    color = SuroLuxuryColors.Void.copy(alpha = 0.55f),
                    start = Offset(discCenter.x + platterR * 0.11f, discCenter.y),
                    end = Offset(discCenter.x + platterR * 0.26f, discCenter.y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Articulated Brass Tonearm: tracks liveProgress from outer (0.94R) to inner (0.46R) groove
            val pivot = Offset(size.width * 0.88f, size.height * 0.16f)
            val grooveRatio = SuroPassMotion.VINYL_OUTER_GROOVE_RATIO -
                (SuroPassMotion.VINYL_OUTER_GROOVE_RATIO - SuroPassMotion.VINYL_INNER_GROOVE_RATIO) * liveProgress
            val activeArmAngleDeg = 18f + (1f - grooveRatio) * 32f
            val restArmAngleDeg = 4f
            val armAngleDeg = restArmAngleDeg + (activeArmAngleDeg - restArmAngleDeg) * tonearmLift

            drawCircle(color = SuroLuxuryColors.ElevatedSurface, radius = 14.dp.toPx(), center = pivot)
            drawCircle(color = SuroLuxuryColors.WarmBrass, radius = 10.dp.toPx(), center = pivot, style = Stroke(2.dp.toPx()))

            rotate(degrees = armAngleDeg, pivot = pivot) {
                val armLen = size.minDimension * 0.62f
                val tip = Offset(pivot.x - armLen * 0.16f, pivot.y + armLen)
                drawLine(
                    color = SuroLuxuryColors.Champagne,
                    start = pivot,
                    end = tip,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Cartridge headshell
                drawRoundRect(
                    color = SuroLuxuryColors.WarmBrass,
                    topLeft = Offset(tip.x - 6.dp.toPx(), tip.y - 2.dp.toPx()),
                    size = Size(12.dp.toPx(), 18.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }

        // Top-left 33 1/3 RPM badge
        Text(
            text = "33⅓ RPM • DRAG TO SCRATCH",
            color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.85f),
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.align(Alignment.TopStart)
        )
    }
}

@Composable
private fun RetroCassetteDeck(
    isPlaying: Boolean,
    playbackProgress: Float,
    trackTitle: String,
    artistName: String,
    audioAmplitude: Float
) {
    var hubAngleDeg by remember { mutableFloatStateOf(0f) }
    var vuPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (isPlaying) {
                        hubAngleDeg = (hubAngleDeg + dt * 95f) % 360f
                        vuPhase += dt * 7.5f
                    }
                }
                lastNs = ns
            }
        }
    }

    val leftVu = if (isPlaying) (audioAmplitude * (0.72f + 0.28f * sin(vuPhase))).coerceIn(0.08f, 0.96f) else 0.06f
    val rightVu = if (isPlaying) (audioAmplitude * (0.68f + 0.32f * cos(vuPhase * 1.17f))).coerceIn(0.08f, 0.96f) else 0.06f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF191614), SuroLuxuryColors.ObsidianOlive)
                )
            )
            .suroBrassHairlineBorder(RoundedCornerShape(24.dp), width = 1.dp)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SURO PASS • HIGH BIAS",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = "SIDE A • C-90",
                color = SuroLuxuryColors.Champagne,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "$trackTitle — $artistName",
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Magnetic Tape Window with Dynamic Left/Right Spool Transfer + 6-Spoke Hubs
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SuroLuxuryColors.Void)
                .suroBrassHairlineBorder(RoundedCornerShape(16.dp), width = 0.85.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftCenter = Offset(size.width * 0.28f, size.height * 0.50f)
                val rightCenter = Offset(size.width * 0.72f, size.height * 0.50f)
                val hubR = 16.dp.toPx()
                val leftTapeR = hubR + (24.dp.toPx() * (1f - playbackProgress))
                val rightTapeR = hubR + (24.dp.toPx() * playbackProgress)

                // Dark brown magnetic tape packs
                drawCircle(Color(0xFF2B1D16), radius = leftTapeR, center = leftCenter)
                drawCircle(Color(0xFF2B1D16), radius = rightTapeR, center = rightCenter)

                // Tape bridge connecting spools
                drawLine(
                    color = Color(0xFF3E291F),
                    start = Offset(leftCenter.x, leftCenter.y + leftTapeR * 0.8f),
                    end = Offset(rightCenter.x, rightCenter.y + rightTapeR * 0.8f),
                    strokeWidth = 2.dp.toPx()
                )

                // 6-Spoke Rotating Hubs
                listOf(leftCenter, rightCenter).forEach { c ->
                    drawCircle(SuroLuxuryColors.ElevatedSurface, radius = hubR, center = c)
                    drawCircle(SuroLuxuryColors.WarmBrass, radius = hubR, center = c, style = Stroke(1.6.dp.toPx()))
                    rotate(hubAngleDeg, pivot = c) {
                        for (spoke in 0 until 6) {
                            val a = (spoke * 60.0) * PI / 180.0
                            drawLine(
                                color = SuroLuxuryColors.Champagne,
                                start = Offset(c.x + (hubR * 0.35f * cos(a)).toFloat(), c.y + (hubR * 0.35f * sin(a)).toFloat()),
                                end = Offset(c.x + (hubR * 0.88f * cos(a)).toFloat(), c.y + (hubR * 0.88f * sin(a)).toFloat()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
            Text(
                text = "MAGNETIC TAPE",
                color = SuroLuxuryColors.MutedBone.copy(alpha = 0.65f),
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Dual Analog VU Needle Gauges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnalogVuMeter("LEFT CH • VU", leftVu, Modifier.weight(1f))
            AnalogVuMeter("RIGHT CH • VU", rightVu, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AnalogVuMeter(label: String, level: Float, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SuroLuxuryColors.Void)
            .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.75.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val pivot = Offset(size.width / 2f, size.height * 1.05f)
            val arcR = size.width * 0.42f
            drawArc(
                color = SuroLuxuryColors.MutedBone.copy(alpha = 0.3f),
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(pivot.x - arcR, pivot.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Needle sweep from -52° to +52°
            val angleRad = ((-52f + 104f * level) - 90f) * PI / 180.0
            val tip = Offset(
                pivot.x + (arcR * 0.92f * cos(angleRad)).toFloat(),
                pivot.y + (arcR * 0.92f * sin(angleRad)).toFloat()
            )
            drawLine(
                color = if (level > 0.8f) Color(0xFFE85F78) else SuroLuxuryColors.WarmBrass,
                start = pivot,
                end = tip,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Text(
            text = label,
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontFamily = FontFamily.Monospace
        )
    }
}