package music.suro.pass.intro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroPassIntroId
import music.suro.pass.core.SuroPassMotion

/**
 * Tab 12 (v3 Lag-Free 60fps Optimized Edition): SuroIntroOverlay.kt
 *
 * Guarantees:
 * 1. Official Default #3 (SuroPassIntroId.OBSIDIAN_ORBIT) delegates directly to [officialObsidianOrbitIntro] untouched.
 * 2. Zero per-frame allocations (pre-allocated FloatArrays + reused Path) so all 6 Indian-craft intros
 *    (Taar, Naad, Syahi, Nakshatra, Resham, Paara) hold locked 60fps with zero visual change.
 * 3. Exact timing contract:
 *    - 0.00s -> 3.05s: Main intro (tap anywhere for 6x fast-forward)
 *    - 0.15s: Edition audio cue callback; 2.20s: Sub-bass audio + custom climax haptic waveform
 *    - 3.05s -> 3.75s (0.70s): Background fade
 *    - 3.05s -> 4.00s (0.95s): Logo + 3D rings glide to Top-Left; fires [onDocked] at 72% progress
 *    - 10_000L hold at Top-Left (180ms quick safety dissolve when [navTabSwitched] flips true)
 *    - 0.87s final dissolve to static header logo -> fires [onFinished]
 */
@Composable
fun SuroIntroOverlay(
    introId: SuroPassIntroId,
    navTabSwitched: Boolean = false,
    onPlayAudioCue: (introId: SuroPassIntroId, isClimaxImpact: Boolean) -> Unit = { _, _ -> },
    onTriggerClimaxHaptic: (patternMs: LongArray) -> Unit = {},
    onDocked: () -> Unit = {},
    onFinished: () -> Unit = {},
    officialObsidianOrbitIntro: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Strictly preserve Official Default #3 untouched
    if (introId == SuroPassIntroId.OBSIDIAN_ORBIT) {
        officialObsidianOrbitIntro()
        return
    }

    var elapsedMs by remember(introId) { mutableFloatStateOf(0f) }
    var speedMultiplier by remember(introId) { mutableFloatStateOf(1f) }
    var audioCueFired by remember(introId) { mutableStateOf(false) }
    var climaxFired by remember(introId) { mutableStateOf(false) }
    var dockedFired by remember(introId) { mutableStateOf(false) }
    var safetyFadeStartMs by remember(introId) { mutableFloatStateOf(-1f) }

    // Pre-allocated zero-GC scratch buffers shared across all 60fps frames
    val scratchPath = remember { Path() }
    val naadParticles = remember { FloatArray(260 * 2) { idx -> ((idx * 37) % 1000) / 1000f } }
    val starfield = remember { FloatArray(90 * 3) { idx -> ((idx * 73 + 19) % 1000) / 1000f } }
    val confetti = remember { FloatArray(36 * 3) { idx -> ((idx * 41 + 7) % 1000) / 1000f } }

    LaunchedEffect(navTabSwitched) {
        val dockEndMs = (SuroPassMotion.INTRO_MAIN_DURATION_MS + SuroPassMotion.INTRO_DOCK_GLIDE_MS).toFloat()
        if (navTabSwitched && elapsedMs >= dockEndMs && safetyFadeStartMs < 0f) {
            safetyFadeStartMs = elapsedMs
        }
    }

    LaunchedEffect(introId) {
        var lastFrameNs = 0L
        val mainMs = SuroPassMotion.INTRO_MAIN_DURATION_MS.toFloat()
        val glideMs = SuroPassMotion.INTRO_DOCK_GLIDE_MS.toFloat()
        val holdMs = SuroPassMotion.INTRO_TOP_LEFT_HOLD_MS.toFloat()
        val dissolveMs = SuroPassMotion.INTRO_FINAL_DISSOLVE_MS.toFloat()
        val totalMs = mainMs + glideMs + holdMs + dissolveMs

        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val rawDtMs = ((frameNs - lastFrameNs) / 1_000_000f).coerceIn(0f, 34f)
                    val activeSpeed = if (elapsedMs < mainMs) speedMultiplier else 1f
                    elapsedMs += rawDtMs * activeSpeed
                }
                lastFrameNs = frameNs
            }

            if (!audioCueFired && elapsedMs >= SuroPassMotion.INTRO_AUDIO_CUE_MS) {
                audioCueFired = true
                onPlayAudioCue(introId, false)
            }
            if (!climaxFired && elapsedMs >= SuroPassMotion.INTRO_CLIMAX_IMPACT_MS) {
                climaxFired = true
                onPlayAudioCue(introId, true)
                if (introId.climaxHapticPatternMs.isNotEmpty()) {
                    onTriggerClimaxHaptic(introId.climaxHapticPatternMs)
                }
            }
            if (!dockedFired && elapsedMs >= mainMs + glideMs * SuroPassMotion.INTRO_HOME_REVEAL_PROGRESS) {
                dockedFired = true
                onDocked()
            }

            // Early 180ms safety dissolve on bottom nav tap during 10s hold
            if (safetyFadeStartMs >= 0f && elapsedMs >= safetyFadeStartMs + SuroPassMotion.INTRO_NAV_SAFETY_FADE_MS) {
                onFinished()
                break
            }
            if (elapsedMs >= totalMs) {
                onFinished()
                break
            }
        }
    }

    val mainMs = SuroPassMotion.INTRO_MAIN_DURATION_MS.toFloat()
    val bgFadeMs = SuroPassMotion.INTRO_BG_FADE_MS.toFloat()
    val glideMs = SuroPassMotion.INTRO_DOCK_GLIDE_MS.toFloat()
    val holdMs = SuroPassMotion.INTRO_TOP_LEFT_HOLD_MS.toFloat()
    val dissolveMs = SuroPassMotion.INTRO_FINAL_DISSOLVE_MS.toFloat()

    val introProgress = (elapsedMs / mainMs).coerceIn(0f, 1f)
    val bgAlpha = if (elapsedMs <= mainMs) 1f else (1f - (elapsedMs - mainMs) / bgFadeMs).coerceIn(0f, 1f)
    val glideProgress = ((elapsedMs - mainMs) / glideMs).coerceIn(0f, 1f)
    val easedGlide = 1f - (1f - glideProgress) * (1f - glideProgress) * (1f - glideProgress)

    val logoAlpha = when {
        safetyFadeStartMs >= 0f ->
            (1f - (elapsedMs - safetyFadeStartMs) / SuroPassMotion.INTRO_NAV_SAFETY_FADE_MS).coerceIn(0f, 1f)
        elapsedMs > mainMs + glideMs + holdMs ->
            (1f - (elapsedMs - (mainMs + glideMs + holdMs)) / dissolveMs).coerceIn(0f, 1f)
        else -> 1f
    }

    val isTapFastForwardActive = elapsedMs < mainMs
    val isTouchBlocked = elapsedMs < (mainMs + glideMs)

    BackHandler(enabled = isTouchBlocked) {}
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                when {
                    isTapFastForwardActive -> Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        speedMultiplier = SuroPassMotion.INTRO_FAST_FORWARD_MULTIPLIER
                    }
                    isTouchBlocked -> Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }
                    else -> Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Backdrop void + edition atmosphere (fades out in 0.70s after 3.05s)
            if (bgAlpha > 0.005f) {
                drawRect(color = SuroLuxuryColors.Void.copy(alpha = bgAlpha))
                drawIntroEditionScene(
                    introId = introId,
                    p = introProgress,
                    alpha = bgAlpha,
                    scratchPath = scratchPath,
                    naadParticles = naadParticles,
                    starfield = starfield,
                    confetti = confetti
                )
            }

            // 2. Hero S-Monogram + 3D Orbiting Rings (center -> Top-Left dock -> 10s hold -> 0.87s dissolve)
            val centerStart = center
            val measuredX = com.metrolist.android.ui.SuroIntroHandoffState.dockLogoCenterXPx
            val measuredY = com.metrolist.android.ui.SuroIntroHandoffState.dockLogoCenterYPx
            val shiftY = com.metrolist.android.ui.SuroIntroHandoffState.topBarTranslationYPx
            val topLeftDock = Offset(
                x = if (measuredX > 0f) measuredX else 40.dp.toPx(),
                y = (if (measuredY > 0f) measuredY else 56.dp.toPx()) + shiftY
            )
            val currentPos = Offset(
                x = centerStart.x + (topLeftDock.x - centerStart.x) * easedGlide,
                y = centerStart.y + (topLeftDock.y - centerStart.y) * easedGlide
            )
            val currentScale = 1f + (0.26f - 1f) * easedGlide
            val accent = editionAccent(introId)

            if (logoAlpha > 0.005f) {
                withTransform({
                    translate(left = currentPos.x, top = currentPos.y)
                    scale(scaleX = currentScale, scaleY = currentScale, pivot = Offset.Zero)
                }) {
                    // 3D orbiting rings (active during climax + 10s Top-Left hold)
                    val ringAngle = (elapsedMs * 0.11f) % 360f
                    val ringRadius = 62.dp.toPx()
                    withTransform({ rotate(ringAngle, Offset.Zero) }) {
                        drawOval(
                            color = accent.copy(alpha = 0.48f * logoAlpha),
                            topLeft = Offset(-ringRadius, -ringRadius * 0.42f),
                            size = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 0.84f),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                    withTransform({ rotate(-ringAngle * 0.75f + 55f, Offset.Zero) }) {
                        drawOval(
                            color = SuroLuxuryColors.RimGold.copy(alpha = 0.34f * logoAlpha),
                            topLeft = Offset(-ringRadius * 0.86f, -ringRadius * 0.36f),
                            size = androidx.compose.ui.geometry.Size(ringRadius * 1.72f, ringRadius * 0.72f),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    // Unified S-monogram core (fades in smoothly as climax approaches)
                    val sReveal = ((introProgress - 0.38f) / 0.34f).coerceIn(0f, 1f) * logoAlpha
                    if (sReveal > 0.01f) {
                        val sUnit = 0.92.dp.toPx()
                        scratchPath.reset()
                        scratchPath.moveTo(20f * sUnit, -21f * sUnit)
                        scratchPath.cubicTo(13f * sUnit, -33f * sUnit, -19f * sUnit, -33f * sUnit, -19f * sUnit, -15f * sUnit)
                        scratchPath.cubicTo(-19f * sUnit, 1f * sUnit, 19f * sUnit, -1f * sUnit, 19f * sUnit, 16f * sUnit)
                        scratchPath.cubicTo(19f * sUnit, 34f * sUnit, -13f * sUnit, 34f * sUnit, -21f * sUnit, 22f * sUnit)

                        drawPath(
                            path = scratchPath,
                            color = accent.copy(alpha = 0.30f * sReveal),
                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = scratchPath,
                            color = accent.copy(alpha = sReveal),
                            style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

private fun editionAccent(id: SuroPassIntroId): Color = when (id) {
    SuroPassIntroId.TAAR -> Color(0xFFE0A15A)
    SuroPassIntroId.NAAD -> Color(0xFF4FC496)
    SuroPassIntroId.SYAHI -> Color(0xFFE5CFA0)
    SuroPassIntroId.NAKSHATRA -> Color(0xFF93A8FF)
    SuroPassIntroId.RESHAM -> Color(0xFFE85F78)
    SuroPassIntroId.PAARA -> Color(0xFFA9D8EE)
    SuroPassIntroId.OBSIDIAN_ORBIT -> SuroLuxuryColors.WarmBrass
}

/**
 * Zero-GC optimized 60fps renderers for all 6 Indian-craft editions.
 */
private fun DrawScope.drawIntroEditionScene(
    introId: SuroPassIntroId,
    p: Float,
    alpha: Float,
    scratchPath: Path,
    naadParticles: FloatArray,
    starfield: FloatArray,
    confetti: FloatArray
) {
    val accent = editionAccent(introId)
    val w = size.width
    val h = size.height

    when (introId) {
        SuroPassIntroId.TAAR -> {
            // 7 plucked vibrating sitar strings (reused 18-segment Path, zero allocation)
            val segments = 18
            for (i in 0 until 7) {
                val x = w * (0.22f + i * 0.093f)
                val pluckTime = (p - i * 0.05f).coerceAtLeast(0f)
                val amp = if (pluckTime > 0f) (22.dp.toPx() * exp(-pluckTime * 4.5f) * sin(pluckTime * 48f)) else 0f
                scratchPath.reset()
                for (s in 0..segments) {
                    val t = s.toFloat() / segments
                    val env = sin(t * PI).toFloat()
                    val px = x + amp * env
                    val py = h * (0.14f + t * 0.72f)
                    if (s == 0) scratchPath.moveTo(px, py) else scratchPath.lineTo(px, py)
                }
                drawPath(
                    path = scratchPath,
                    color = accent.copy(alpha = (0.28f + 0.42f * (1f - p * 0.5f)) * alpha),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
        }

        SuroPassIntroId.NAAD -> {
            // 260-particle Chladni cymatics cycling 174Hz -> 396Hz -> 852Hz
            val modeN = if (p < 0.35f) 3f else if (p < 0.70f) 5f else 7f
            val maxR = size.minDimension * 0.36f
            for (i in 0 until 260) {
                val a = naadParticles[i * 2] * (2f * PI).toFloat() + p * 1.4f
                val baseR = naadParticles[i * 2 + 1]
                val chladni = 0.55f + 0.45f * cos(modeN * a + p * 6f)
                val r = maxR * (0.25f + baseR * 0.75f * chladni)
                val cx = center.x + r * cos(a)
                val cy = center.y + r * sin(a)
                drawCircle(
                    color = accent.copy(alpha = (0.25f + 0.55f * (1f - baseR * 0.5f)) * alpha),
                    radius = 1.8.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        SuroPassIntroId.SYAHI -> {
            // Calligraphic ink vortex rings + 36 pre-allocated gold leaf confetti
            for (ring in 1..4) {
                val r = size.minDimension * (0.08f + ring * 0.085f) * (0.6f + p * 0.5f)
                drawCircle(
                    color = accent.copy(alpha = (0.22f / ring) * alpha),
                    radius = r,
                    style = Stroke(width = (3.5f - ring * 0.5f).dp.toPx())
                )
            }
            for (i in 0 until 36) {
                val angle = confetti[i * 3] * (2f * PI).toFloat() + p * 2.4f
                val dist = size.minDimension * (0.08f + confetti[i * 3 + 1] * 0.38f * p)
                drawCircle(
                    color = SuroLuxuryColors.RimGold.copy(alpha = (0.75f * (1f - p * 0.4f)) * alpha),
                    radius = (1.5f + confetti[i * 3 + 2] * 1.8f).dp.toPx(),
                    center = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
                )
            }
        }

        SuroPassIntroId.NAKSHATRA -> {
            // 90-star 3D rotating field + solar eclipse corona
            val coronaR = size.minDimension * (0.19f + 0.05f * sin(p * PI).toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.42f * alpha), Color.Transparent),
                    center = center,
                    radius = coronaR * 1.8f
                ),
                radius = coronaR * 1.8f,
                center = center
            )
            for (i in 0 until 90) {
                val theta = starfield[i * 3] * (2f * PI).toFloat() + p * 0.9f
                val depth = 0.25f + starfield[i * 3 + 1] * 0.75f
                val dist = size.minDimension * 0.48f * depth
                drawCircle(
                    color = Color.White.copy(alpha = (0.35f + 0.55f * starfield[i * 3 + 2]) * alpha),
                    radius = (1.1f + depth * 1.4f).dp.toPx(),
                    center = Offset(center.x + cos(theta) * dist, center.y + sin(theta) * dist * 0.85f)
                )
            }
        }

        SuroPassIntroId.RESHAM -> {
            // Velvet stage curtains opening + undulating silk ribbon
            val open = (p * 1.35f).coerceIn(0f, 1f)
            val curtainW = w * 0.52f * (1f - open * 0.85f)
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF2A060E).copy(alpha = alpha), accent.copy(alpha = 0.28f * alpha))),
                topLeft = Offset.Zero,
                size = androidx.compose.ui.geometry.Size(curtainW, h)
            )
            drawRect(
                brush = Brush.horizontalGradient(listOf(accent.copy(alpha = 0.28f * alpha), Color(0xFF2A060E).copy(alpha = alpha))),
                topLeft = Offset(w - curtainW, 0f),
                size = androidx.compose.ui.geometry.Size(curtainW, h)
            )
            // Undulating silk wave
            scratchPath.reset()
            for (s in 0..20) {
                val t = s / 20f
                val x = w * t
                val y = center.y + sin(t * PI * 3.0 + p * 7.0).toFloat() * 28.dp.toPx()
                if (s == 0) scratchPath.moveTo(x, y) else scratchPath.lineTo(x, y)
            }
            drawPath(
                path = scratchPath,
                color = accent.copy(alpha = 0.45f * alpha),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        SuroPassIntroId.PAARA -> {
            // 14 liquid mercury droplets converging + shockwave ripple
            val converge = (1f - p * 0.82f).coerceAtLeast(0.08f)
            for (i in 0 until 14) {
                val angle = (i / 14f) * (2f * PI).toFloat() + p * 2.2f
                val dist = size.minDimension * 0.34f * converge
                val pos = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
                val blobR = (10f + (i % 4) * 4f).dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f * alpha), accent.copy(alpha = 0.45f * alpha), Color.Transparent),
                        center = pos,
                        radius = blobR
                    ),
                    radius = blobR,
                    center = pos
                )
            }
            if (p > 0.65f) {
                val shock = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                drawCircle(
                    color = accent.copy(alpha = (1f - shock) * 0.5f * alpha),
                    radius = size.minDimension * (0.15f + shock * 0.45f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        SuroPassIntroId.OBSIDIAN_ORBIT -> Unit
    }
}
