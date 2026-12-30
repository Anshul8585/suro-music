package com.metrolist.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.ui.components.drawSuroMedallion
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPassIntroId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

internal object SuroIntroSession {
    var completed: Boolean = false
}

private data class WarpStar(
    val x: Float,
    val y: Float,
    val z: Float,
    val size: Float,
    val hue: Int,
    val bokeh: Boolean,
)

private data class ImpactSpark(
    val angle: Float,
    val speed: Float,
    val len: Float,
    val brass: Boolean,
    val delay: Float,
)

private data class EqSeed(
    val base: Float,
    val freq: Float,
    val phase: Float,
)

private fun clampF(v: Float, a: Float = 0f, b: Float = 1f): Float = v.coerceIn(a, b)

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun invLerpF(a: Float, b: Float, v: Float): Float = clampF((v - a) / (b - a))

private fun easeOutExpo(t: Float): Float = if (t >= 1f) 1f else 1f - 2f.pow(-10f * t)

private fun easeOutQuint(t: Float): Float = 1f - (1f - t).pow(5)

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

private fun springSnap(t: Float): Float =
    when {
        t <= 0f -> 0f
        t >= 1f -> 1f
        else -> 1f - exp(-7.2f * t) * cos(11.5f * t)
    }

private data class ProjPt(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
)

private fun project3D(
    x: Float,
    y: Float,
    z: Float,
    rx: Float,
    ry: Float,
    rz: Float,
): ProjPt {
    val cosRx = cos(rx)
    val sinRx = sin(rx)
    val y1 = y * cosRx - z * sinRx
    val z1 = y * sinRx + z * cosRx

    val cosRy = cos(ry)
    val sinRy = sin(ry)
    val x2 = x * cosRy + z1 * sinRy
    val z2 = -x * sinRy + z1 * cosRy

    val cosRz = cos(rz)
    val sinRz = sin(rz)
    val x3 = x2 * cosRz - y1 * sinRz
    val y3 = x2 * sinRz + y1 * cosRz

    val fov = 520f
    val sc = fov / (fov + z2)
    return ProjPt(x3 * sc, y3 * sc, z2, sc)
}

private fun DrawScope.draw3DRingHalf(
    cx: Float,
    cy: Float,
    radius: Float,
    rx: Float,
    ry: Float,
    rz: Float,
    color: Color,
    lineWidth: Float,
    alpha: Float,
    frontHalf: Boolean,
    specAngle: Float,
) {
    if (alpha <= 0.003f || radius <= 1f) return
    val segs = 64
    var prev: ProjPt? = null
    for (i in 0..segs) {
        val theta = (i.toFloat() / segs) * (2f * PI.toFloat())
        val pt = project3D(cos(theta) * radius, sin(theta) * radius, 0f, rx, ry, rz)
        val p0 = prev
        if (p0 != null) {
            val midZ = (p0.z + pt.z) * 0.5f
            if ((midZ <= 0f) == frontHalf) {
                val depthBoost = clampF(1f - midZ / (radius * 1.4f), 0.38f, 1.2f)
                val spec = max(0f, cos(theta - specAngle)).pow(6)
                val segColor = if (spec > 0.45f) SuroColors.GoldLight else color
                val segAlpha = clampF(alpha * depthBoost + spec * 0.4f * alpha, 0f, 1f)
                val segWidth = max(0.75f, lineWidth * pt.scale * (1f + spec * 0.4f))
                drawLine(
                    color = segColor.copy(alpha = segAlpha),
                    start = Offset(cx + p0.x, cy + p0.y),
                    end = Offset(cx + pt.x, cy + pt.y),
                    strokeWidth = segWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
        prev = pt
    }
}

/**
 * Native 60fps Suro v14.1.7 Living Launch Choreography:
 * 1. Plays the 5-beat Max-Cinematic Motion Graphics intro over Obsidian Olive (#0B100E).
 * 2. Smoothly dissolves all BG clutter while the sculpted S medallion + 3D orbiting rings + SURO
 *    wordmark NEVER STOP animating and glide smoothly into the Top-Left header slot.
 * 3. Keeps the top-left S + 3D rings + SURO alive during 2-step Onboarding over clean Obsidian.
 * 4. Once Home opens (`onboardingComplete == true`), smoothly fades out the 3D rings and hands
 *    off seamlessly to `SuroBrandLockup()` inside `FloatingTopAppBar` (which hides on scroll-down),
 *    then unmounts completely.
 */
object SuroIntroHandoffState {
    var dockLogoCenterXPx: Float = -1f
    var dockLogoCenterYPx: Float = -1f
    var dockWordStartXPx: Float = -1f
    var dockLogoRadiusPx: Float = -1f
    val isIntroOverlayActive = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isHomeRouteVisible = kotlinx.coroutines.flow.MutableStateFlow(true)
    @Volatile var topBarTranslationYPx: Float = 0f
    @Volatile var topBarAlpha: Float = 1f
}

@Composable
fun SuroIntroOverlay(
    onboardingComplete: Boolean = true,
    onDocked: () -> Unit = {},
    previewIntro: SuroPassIntroId? = null,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shouldSkip = remember(previewIntro) { previewIntro == null && (SuroIntroSession.completed || runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)) }
    if (shouldSkip) {
        LaunchedEffect(Unit) { onDocked() }
        return
    }
    val remoteHtmlUrl = remember(previewIntro) {
        if (previewIntro == null && com.metrolist.shared.suro.SuroPassGate.hasPassAccess.value) {
            com.metrolist.android.suro.pass.SuroCustomizationStore.activeRemoteIntroUrl(ctx)
        } else null
    }
    if (!remoteHtmlUrl.isNullOrBlank()) {
        var htmlDone by remember(remoteHtmlUrl) { mutableStateOf(false) }
        androidx.compose.runtime.DisposableEffect(remoteHtmlUrl, htmlDone) {
            if (!htmlDone) SuroIntroHandoffState.isIntroOverlayActive.value = true
            onDispose { SuroIntroHandoffState.isIntroOverlayActive.value = false }
        }
        if (htmlDone) return
        fun finishHtmlIntro() {
            if (!htmlDone) {
                htmlDone = true
                SuroIntroHandoffState.isIntroOverlayActive.value = false
                SuroIntroSession.completed = true
                onDocked()
            }
        }
        LaunchedEffect(remoteHtmlUrl) {
            kotlinx.coroutines.delay(5500L)
            finishHtmlIntro()
        }
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0E0C))) {
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    android.webkit.WebView(c).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        webViewClient = android.webkit.WebViewClient()
                        addJavascriptInterface(
                            object {
                                @android.webkit.JavascriptInterface
                                fun finish() { post { finishHtmlIntro() } }
                            },
                            "SuroIntro",
                        )
                        loadUrl(remoteHtmlUrl)
                    }
                },
            )
            androidx.compose.material3.Text(
                text = "Skip",
                color = Color(0xFFE6D2A2),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 48.dp, end = 20.dp)
                    .clickable { finishHtmlIntro() },
            )
        }
        return
    }

    val resolvedIntro = remember(previewIntro) { previewIntro ?: SuroCustomizationState.activeIntro }
    if (resolvedIntro != SuroPassIntroId.OBSIDIAN_ORBIT) {
        val isHomeNow by SuroIntroHandoffState.isHomeRouteVisible.collectAsState()
        var v3Done by remember(resolvedIntro) { mutableStateOf(false) }
        androidx.compose.runtime.DisposableEffect(resolvedIntro, v3Done) { if (previewIntro == null && !v3Done) SuroIntroHandoffState.isIntroOverlayActive.value = true; onDispose { if (previewIntro == null) SuroIntroHandoffState.isIntroOverlayActive.value = false } }
        if (v3Done) return
        val v3Intro = if (resolvedIntro.id == "intro_pass_aurum_noir") music.suro.pass.core.SuroPassIntroId.TAAR else if (resolvedIntro.id == "intro_pass_liquid_mercury") music.suro.pass.core.SuroPassIntroId.PAARA else if (resolvedIntro.id == "intro_pass_monolith_ceramic") music.suro.pass.core.SuroPassIntroId.SYAHI else if (resolvedIntro.id == "intro_pass_raat_resham") music.suro.pass.core.SuroPassIntroId.RESHAM else if (resolvedIntro.id == "intro_pass_studio_hardware") music.suro.pass.core.SuroPassIntroId.NAAD else music.suro.pass.core.SuroPassIntroId.NAKSHATRA
        music.suro.pass.intro.SuroIntroOverlay(introId = v3Intro, navTabSwitched = !isHomeNow, onDocked = { onDocked() }, onFinished = { if (previewIntro == null) { SuroIntroHandoffState.isIntroOverlayActive.value = false; SuroIntroSession.completed = true }; v3Done = true })
        return
    }

    var tIntro by remember { mutableFloatStateOf(0f) }
    var bgClutter by remember { mutableFloatStateOf(1f) }
    var morphT by remember { mutableFloatStateOf(0f) }
    var ringsAlpha by remember { mutableFloatStateOf(1f) }
    var dockedNotified by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }

    val morphDone = morphT >= 0.98f

    val warpStars =
        remember {
            val rnd = Random(1417)
            List(96) { i ->
                val a = rnd.nextFloat() * 2f * PI.toFloat()
                val r = 0.08f + rnd.nextFloat().pow(0.72f) * 1.12f
                WarpStar(
                    x = cos(a) * r,
                    y = sin(a) * r,
                    z = 0.15f + rnd.nextFloat() * 1.85f,
                    size = 0.9f + rnd.nextFloat() * 2.1f,
                    hue = if (i % 3 == 0) 0 else if (i % 5 == 0) 1 else 2,
                    bokeh = i % 9 == 0,
                )
            }
        }
    val impactSparks =
        remember {
            val rnd = Random(2026)
            List(36) { i ->
                ImpactSpark(
                    angle = (i.toFloat() / 36f) * 2f * PI.toFloat() + (rnd.nextFloat() - 0.5f) * 0.18f,
                    speed = 75f + rnd.nextFloat() * 155f,
                    len = 6f + rnd.nextFloat() * 16f,
                    brass = i % 2 == 0,
                    delay = rnd.nextFloat() * 0.04f,
                )
            }
        }
    val eqSeeds =
        remember {
            List(52) { i ->
                EqSeed(
                    base = 0.25f + 0.75f * abs(sin(i * 0.42f + 0.5f)),
                    freq = 2.2f + (i % 7) * 0.55f,
                    phase = i * 0.31f,
                )
            }
        }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (!finished) {
            withFrameNanos { frameNanos ->
                val dt =
                    if (lastNanos == 0L) {
                        0.016f
                    } else {
                        ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    }
                lastNanos = frameNanos
                tIntro += dt

                if (tIntro >= 3.05f) {
                    bgClutter = max(0f, bgClutter - dt * 1.45f)
                    morphT = min(1f, morphT + dt * 1.05f)
                    if (!dockedNotified && morphT >= 0.72f) {
                        dockedNotified = true
                        onDocked()
                    }
                }
            }
        }
    }

    // Fix 2: If the user switches away from Home during the 10-second docked window,
    // immediately fade out in ~180ms and unmount so the logo never overlaps other screens.
    val isHomeRouteVisible by SuroIntroHandoffState.isHomeRouteVisible.collectAsState()
    LaunchedEffect(onboardingComplete, morphDone, isHomeRouteVisible) {
        if (onboardingComplete && morphDone && !isHomeRouteVisible && !finished) {
            var lastNanos = 0L
            while (ringsAlpha > 0.004f) {
                withFrameNanos { frameNanos ->
                    val dt =
                        if (lastNanos == 0L) {
                            0.016f
                        } else {
                            ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        }
                    lastNanos = frameNanos
                    ringsAlpha = max(0f, ringsAlpha - dt * 5.55f)
                }
            }
            SuroIntroSession.completed = true
            SuroIntroHandoffState.isIntroOverlayActive.value = false
            finished = true
        }
    }

    // Wait 10 seconds on Home while 3D rings keep orbiting in Top-Left pill, then smoothly fade rings out
    LaunchedEffect(onboardingComplete, morphDone) {
        if (onboardingComplete && morphDone && !finished) {
            kotlinx.coroutines.delay(10_000L)
            var lastNanos = 0L
            while (ringsAlpha > 0.004f) {
                withFrameNanos { frameNanos ->
                    val dt =
                        if (lastNanos == 0L) {
                            0.016f
                        } else {
                            ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        }
                    lastNanos = frameNanos
                    ringsAlpha = max(0f, ringsAlpha - dt * 1.15f)
                }
            }
            SuroIntroSession.completed = true
            finished = true
        }
    }

    if (finished) return

    val density = LocalDensity.current
    val statusTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    androidx.compose.runtime.DisposableEffect(Unit) {
        SuroIntroHandoffState.topBarTranslationYPx = 0f
        SuroIntroHandoffState.topBarAlpha = 1f
        SuroIntroHandoffState.isIntroOverlayActive.value = true
        onDispose {
            SuroIntroHandoffState.isIntroOverlayActive.value = false
            SuroIntroHandoffState.topBarTranslationYPx = 0f
            SuroIntroHandoffState.topBarAlpha = 1f
        }
    }
    val homeDocked = onboardingComplete && morphDone
    val homeShiftY = if (homeDocked) SuroIntroHandoffState.topBarTranslationYPx else 0f
    val homeAlpha = if (homeDocked) SuroIntroHandoffState.topBarAlpha.coerceIn(0f, 1f) else 1f
    val dockLogoXPx = if (SuroIntroHandoffState.dockLogoCenterXPx > 0f) SuroIntroHandoffState.dockLogoCenterXPx else with(density) { 40.dp.toPx() }
    val dockLogoYPx = (if (SuroIntroHandoffState.dockLogoCenterYPx > 0f) SuroIntroHandoffState.dockLogoCenterYPx else statusTopPx + with(density) { 28.dp.toPx() }) + homeShiftY
    val dockWordStartPx = if (SuroIntroHandoffState.dockWordStartXPx > 0f) SuroIntroHandoffState.dockWordStartXPx else with(density) { 62.dp.toPx() }
    val dockLogoRadiusPx = if (SuroIntroHandoffState.dockLogoRadiusPx > 0f) SuroIntroHandoffState.dockLogoRadiusPx else with(density) { 14.4.dp.toPx() }

    val p = clampF(tIntro / 3.05f)
    val m = easeInOutCubic(morphT)
    val clutter = easeInOutCubic(bgClutter)
    val ringsFade = easeInOutCubic(ringsAlpha)

    BackHandler(enabled = !dockedNotified) {}
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .zIndex(99f)
                .then(
                    if (!dockedNotified) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .onSizeChanged { stageSize = it },
    ) {
        val lockedIntro = remember(previewIntro) { previewIntro ?: SuroCustomizationState.activeIntro }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val unit = min(w, h) / 390f

            val activeIntro = lockedIntro
            val introBg = Color(activeIntro.bgHex)
            val introPrimary = Color(activeIntro.primaryHex)
            val introLight = Color(activeIntro.lightHex)
            val introDeep = Color(activeIntro.deepHex)
            val introMicro = Color(activeIntro.microHex)

            // Opaque backdrop ONLY during intro -> dissolves smoothly so Onboarding & Home are visible & tappable!
            if (clutter > 0.002f) {
                drawRect(
                    color = introBg.copy(alpha = clutter),
                    size = Size(w, h),
                )
            }

            val shakeEnv =
                if (p >= 0.38f) max(0f, 1f - invLerpF(0.38f, 0.48f, p)) * clutter else 0f
            val shakeX = sin(tIntro * 120f) * 3.4f * unit * shakeEnv
            val shakeY = cos(tIntro * 105f) * 2.8f * unit * shakeEnv

            val heroX = w * 0.5f + shakeX
            val heroY = h * 0.43f + shakeY

            val curLogoX = lerpF(heroX, dockLogoXPx, m)
            val curLogoY = lerpF(heroY, dockLogoYPx, m)
            val targetLogoScale = (dockLogoRadiusPx / (66f * unit)).coerceIn(0.16f, 0.45f)
            val curLogoScale = lerpF(1.0f, targetLogoScale, m)

            // ==================== UNWARRANTED BG ELEMENTS (dissolve via clutter) ====================
            if (clutter > 0.004f) {
                // 1. Studio ambient aura
                val auraIn = easeOutExpo(invLerpF(0.0f, 0.28f, p)) * clutter
                if (auraIn > 0.002f) {
                    val rad = 270f * unit * lerpF(0.65f, 1.15f, easeOutQuint(p))
                    drawRect(
                        brush =
                            Brush.radialGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to introMicro.copy(alpha = 0.17f * auraIn),
                                        0.38f to introPrimary.copy(alpha = 0.095f * auraIn),
                                        0.7f to introDeep.copy(alpha = 0.07f * auraIn),
                                        1.0f to Color.Transparent,
                                    ),
                                center = Offset(heroX, heroY),
                                radius = rad,
                            ),
                        size = Size(w, h),
                    )
                }

                // 2. Z-Warp 3D Starfield
                val warpSpeed = lerpF(1.5f, 0.14f, easeOutExpo(invLerpF(0.05f, 0.52f, p)))
                val starVis = easeOutExpo(invLerpF(0.02f, 0.22f, p)) * clutter
                if (starVis > 0.002f) {
                    for (s in warpStars) {
                        val z = ((s.z - tIntro * warpSpeed * 0.55f) % 1.9f + 1.9f) % 1.9f + 0.12f
                        val prevZ = z + warpSpeed * 0.08f
                        val sx = heroX + (s.x / z) * 205f * unit
                        val sy = heroY + (s.y / z) * 205f * unit
                        val px = heroX + (s.x / prevZ) * 205f * unit
                        val py = heroY + (s.y / prevZ) * 205f * unit
                        val dA = clampF((1.95f - z) / 1.8f) * starVis
                        val col =
                            when (s.hue) {
                                0 -> introPrimary
                                1 -> introLight
                                else -> introMicro
                            }
                        if (warpSpeed > 0.35f) {
                            drawLine(
                                color = col.copy(alpha = dA * 0.5f),
                                start = Offset(px, py),
                                end = Offset(sx, sy),
                                strokeWidth = (s.size * 0.65f / z) * unit,
                            )
                        }
                        drawCircle(
                            color = col.copy(alpha = dA * if (s.bokeh) 0.15f else 0.62f),
                            radius = (if (s.bokeh) s.size * 1.8f else s.size * 0.7f) * (0.7f / z) * unit,
                            center = Offset(sx, sy),
                        )
                    }
                }

                // 3. Beat 1 Anamorphic Laser Blade
                val fA =
                    easeOutExpo(invLerpF(0.0f, 0.12f, p)) *
                        (1f - easeOutExpo(invLerpF(0.11f, 0.32f, p))) * clutter
                if (fA > 0.003f) {
                    val hw = w * 0.55f * easeOutExpo(invLerpF(0.0f, 0.18f, p))
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Transparent,
                                        0.5f to SuroColors.TextPrimary.copy(alpha = 0.95f * fA),
                                        1.0f to Color.Transparent,
                                    ),
                                startX = heroX - hw,
                                endX = heroX + hw,
                            ),
                        topLeft = Offset(heroX - hw, heroY - 1.5f * unit),
                        size = Size(hw * 2f, 3f * unit),
                        blendMode = BlendMode.Plus,
                    )
                }

                // 4. Dual Opposing Harmonic Ribbons
                val ribEnter = invLerpF(0.14f, 0.40f, p)
                val ribFade = (1f - easeOutExpo(invLerpF(0.39f, 0.56f, p))) * clutter
                if (ribEnter > 0f && ribFade > 0.003f) {
                    val reach = easeOutExpo(ribEnter)
                    listOf(
                        Triple(-1f, introMicro, 0f),
                        Triple(1f, introPrimary, 0.8f),
                    ).forEach { (side, col, ph) ->
                        val sx0 = if (side < 0f) -20f else w + 20f
                        val ex = lerpF(sx0, heroX, reach)
                        val ribPath = Path()
                        for (i in 0..36) {
                            val t = i / 36f
                            val x = lerpF(sx0, ex, t)
                            val env = sin(t * PI.toFloat()) * (1f - t * 0.45f)
                            val y = heroY + sin(x * 0.028f + p * 24f * -side + ph) * 22f * unit * env
                            if (i == 0) ribPath.moveTo(x, y) else ribPath.lineTo(x, y)
                        }
                        drawPath(
                            path = ribPath,
                            color = col.copy(alpha = 0.62f * ribFade),
                            style = Stroke(width = 2.5f * unit, cap = StrokeCap.Round),
                            blendMode = BlendMode.Plus,
                        )
                    }
                }

                // 5. Collision Shockwaves & Sparks
                val impP = invLerpF(0.38f, 0.68f, p)
                if (impP > 0f && impP < 1f) {
                    listOf(0f, 0.045f, 0.09f).forEachIndexed { idx, d ->
                        val sp = easeOutExpo(invLerpF(0.38f + d, 0.68f + d, p))
                        if (sp in 0.001f..0.999f) {
                            drawCircle(
                                color =
                                    (if (idx == 1) introMicro else introLight)
                                        .copy(alpha = (1f - sp) * (if (idx == 0) 0.62f else 0.3f) * clutter),
                                radius = lerpF(12f * unit, (170f + idx * 30f) * unit, sp),
                                center = Offset(heroX, heroY),
                                style = Stroke(width = lerpF(3.2f, 0.7f, sp) * unit),
                                blendMode = BlendMode.Plus,
                            )
                        }
                    }
                    for (sk in impactSparks) {
                        val sp = easeOutExpo(invLerpF(0.38f + sk.delay, 0.64f + sk.delay, p))
                        if (sp in 0.001f..0.999f) {
                            val dist = sp * sk.speed * unit
                            val d0 = max(0f, dist - sk.len * unit)
                            drawLine(
                                color = (if (sk.brass) introLight else introMicro).copy(alpha = (1f - sp) * 0.82f * clutter),
                                start = Offset(heroX + cos(sk.angle) * d0, heroY + sin(sk.angle) * d0),
                                end = Offset(heroX + cos(sk.angle) * dist, heroY + sin(sk.angle) * dist),
                                strokeWidth = 1.5f * unit,
                                cap = StrokeCap.Round,
                                blendMode = BlendMode.Plus,
                            )
                        }
                    }
                }

                // 6. 52-Bar Circular EQ Corona
                val eqVis = easeOutQuint(invLerpF(0.38f, 0.50f, p)) * clutter
                if (eqVis > 0.002f) {
                    val eqPulse = sin(clampF(invLerpF(0.40f, 0.68f, p)) * PI.toFloat())
                    val eqIdle = 0.26f + 0.14f * sin(tIntro * 3.2f)
                    val barR = 76f * unit * springSnap(invLerpF(0.38f, 0.60f, p))
                    eqSeeds.forEachIndexed { i, sd ->
                        val ang = (i.toFloat() / eqSeeds.size) * 2f * PI.toFloat() - PI.toFloat() / 2f
                        val dyn = 0.5f + 0.5f * sin(tIntro * sd.freq + sd.phase)
                        val bl = (4f + sd.base * (eqPulse * 22f + eqIdle * 10f) * dyn) * unit
                        drawLine(
                            color = (if (i % 4 == 0) introPrimary else introMicro).copy(alpha = (0.34f + eqPulse * 0.42f) * eqVis),
                            start = Offset(heroX + cos(ang) * barR, heroY + sin(ang) * barR),
                            end = Offset(heroX + cos(ang) * (barR + bl), heroY + sin(ang) * (barR + bl)),
                            strokeWidth = 1.6f * unit,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // 7. Intro Brass Rule (dissolves cleanly with clutter)
                val hudP = easeOutExpo(invLerpF(0.68f, 0.90f, p)) * clutter
                if (hudP > 0.002f) {
                    val ruleY = heroY + 164f * unit
                    val hr = 62f * unit * hudP
                    drawLine(
                        brush =
                            Brush.horizontalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Transparent,
                                        0.5f to introLight.copy(alpha = 0.88f * hudP),
                                        1.0f to Color.Transparent,
                                    ),
                                startX = w * 0.5f - hr,
                                endX = w * 0.5f + hr,
                            ),
                        start = Offset(w * 0.5f - hr, ruleY),
                        end = Offset(w * 0.5f + hr, ruleY),
                        strokeWidth = 1.2f * unit,
                    )
                }
            }

            // ==================== LIVING HERO ELEMENTS (NEVER STOP ANIMATING!) ====================
            val ringEnter = springSnap(invLerpF(0.15f, 0.50f, p))
            val baseRingAlpha = easeOutQuint(invLerpF(0.15f, 0.34f, p)) * ringsFade * homeAlpha
            val r1Rx = lerpF(1.35f, 0.44f, ringEnter) + sin(tIntro * 1.05f) * 0.10f
            val r1Ry = lerpF(-1.2f, 0.28f, ringEnter) + tIntro * 0.58f
            val r2Rx = lerpF(-1.4f, -0.36f, ringEnter) + cos(tIntro * 0.92f) * 0.09f
            val r2Ry = lerpF(1.3f, -0.32f, ringEnter) - tIntro * 0.48f
            val r3Rx = lerpF(0.9f, 0.16f, ringEnter)
            val r3Ry = lerpF(-0.8f, 0.14f, ringEnter) + tIntro * 0.34f

            val ringR1 = 122f * unit * ringEnter * curLogoScale
            val ringR2 = 104f * unit * ringEnter * curLogoScale
            val ringR3 = 138f * unit * ringEnter * curLogoScale
            val ringStrokeScale = lerpF(1.0f, 0.58f, m)

            // Back half of 3D rings
            if (baseRingAlpha > 0.003f) {
                draw3DRingHalf(curLogoX, curLogoY, ringR1, r1Rx, r1Ry, 0.25f, introPrimary, 1.85f * unit * ringStrokeScale, 0.58f * baseRingAlpha, false, tIntro * 1.4f)
                draw3DRingHalf(curLogoX, curLogoY, ringR2, r2Rx, r2Ry, -0.4f, introMicro, 1.55f * unit * ringStrokeScale, 0.54f * baseRingAlpha, false, -tIntro * 1.1f)
                draw3DRingHalf(curLogoX, curLogoY, ringR3, r3Rx, r3Ry, 0.6f, introDeep, 1.1f * unit * ringStrokeScale, 0.42f * baseRingAlpha, false, tIntro * 0.8f)
            }

            // Sculpted Suro Medallion + S (shared math with SuroBrandLockup!)
            val discP = springSnap(invLerpF(0.38f, 0.60f, p))
            val discAlpha = easeOutQuint(invLerpF(0.36f, 0.48f, p))
            val forge = easeOutExpo(invLerpF(0.38f, 0.68f, p))
            val breathe = lerpF(1f + sin(tIntro * 2.2f) * 0.018f, 1f, m)
            val rDisc = 66f * unit * discP * curLogoScale * breathe
            val shimmerShift = sin(tIntro * 1.4f) * (rDisc * 0.14f)
            drawSuroMedallion(
                center = Offset(curLogoX, curLogoY),
                radius = rDisc,
                forgeProgress = forge,
                shimmerShift = shimmerShift,
                alpha = discAlpha * homeAlpha,
            )

            // Front half of 3D rings (over medallion — fades out smoothly when Home opens!)
            if (baseRingAlpha > 0.003f) {
                draw3DRingHalf(curLogoX, curLogoY, ringR1, r1Rx, r1Ry, 0.25f, introPrimary, 2.0f * unit * ringStrokeScale, 0.78f * baseRingAlpha, true, tIntro * 1.4f)
                draw3DRingHalf(curLogoX, curLogoY, ringR2, r2Rx, r2Ry, -0.4f, introMicro, 1.7f * unit * ringStrokeScale, 0.72f * baseRingAlpha, true, -tIntro * 1.1f)
                draw3DRingHalf(curLogoX, curLogoY, ringR3, r3Rx, r3Ry, 0.6f, introLight, 1.15f * unit * ringStrokeScale, 0.48f * baseRingAlpha, true, tIntro * 0.8f)
            }
        }

        // Crisp Fraunces Bold "SURO" Wordmark gliding from Center Hero -> Exact Top-Left Home Header!
        val wordAlpha = clampF(invLerpF(0.58f, 0.82f, p) * 1.35f)
        if (wordAlpha > 0.01f && stageSize.width > 0) {
            val w = stageSize.width.toFloat()
            val h = stageSize.height.toFloat()
            val unit = min(w, h) / 390f
            var wordSize by remember { mutableStateOf(IntSize.Zero) }

            val heroWordCenterX = w * 0.5f
            val heroWordCenterY = h * 0.43f + 132f * unit
            val targetCenterX = dockWordStartPx + wordSize.width * 0.5f
            val targetCenterY = dockLogoYPx

            val curCenterX = lerpF(heroWordCenterX, targetCenterX, m)
            val curCenterY = lerpF(heroWordCenterY, targetCenterY, m)
            val wordScale = lerpF(1.95f, 1.0f, m)
            val ySlide = lerpF(22f * unit, 0f, easeOutQuint(invLerpF(0.58f, 0.84f, p))) * (1f - m)

            Text(
                text = "SURO",
                maxLines = 1,
                style =
                    MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        letterSpacing = lerpF(6.0f, 1.4f, m).sp,
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to SuroColors.GoldLight,
                                        0.55f to SuroColors.TextPrimary,
                                        1.0f to SuroColors.Accent,
                                    ),
                            ),
                    ),
                modifier =
                    Modifier
                        .onSizeChanged { wordSize = it }
                        .graphicsLayer {
                            translationX = curCenterX - wordSize.width * 0.5f
                            translationY = curCenterY - wordSize.height * 0.5f + ySlide
                            scaleX = wordScale
                            scaleY = wordScale
                            alpha = wordAlpha * homeAlpha
                        },
            )
        }

        // Intro Tagline ("FEEL EVERY FREQUENCY") — dissolves cleanly with BG clutter
        val tagAlpha = easeOutExpo(invLerpF(0.70f, 0.90f, p)) * clutter
        if (tagAlpha > 0.01f && stageSize.width > 0) {
            val w = stageSize.width.toFloat()
            val h = stageSize.height.toFloat()
            val unit = min(w, h) / 390f
            var tagSize by remember { mutableStateOf(IntSize.Zero) }
            Text(
                text = "FEEL  EVERY  FREQUENCY",
                maxLines = 1,
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 2.6.sp,
                        color = SuroColors.Accent,
                    ),
                modifier =
                    Modifier
                        .onSizeChanged { tagSize = it }
                        .graphicsLayer {
                            translationX = w * 0.5f - tagSize.width * 0.5f
                            translationY = h * 0.43f + 178f * unit
                            alpha = 0.82f * tagAlpha
                        },
            )
        }
    }
}
