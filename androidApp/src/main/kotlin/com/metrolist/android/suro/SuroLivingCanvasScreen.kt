package com.metrolist.android.suro

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.PlayerViewModel
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class TouchRipple(
    val x: Float,
    val y: Float,
    val createdAtMs: Long,
)

private data class AmbientParticle(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float,
    val drift: Float,
)

@Composable
fun SuroLivingCanvasScreen(
    playerViewModel: PlayerViewModel,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerSession = LocalPlayerSession.current
    val uiState by playerViewModel.uiState.collectAsState()
    val sessionSong =
        if (playerSession != null) {
            playerSession.currentSong.collectAsState().value
        } else {
            null
        }
    val isPlaying =
        if (playerSession != null) {
            playerSession.isPlaying.collectAsState().value
        } else {
            uiState.isPlaying
        }

    val currentSongModel = uiState.currentSong
    val songId = currentSongModel?.id ?: sessionSong?.id.orEmpty()
    val songTitle = currentSongModel?.title ?: sessionSong?.title ?: "Suro Ambient"
    val artistName =
        currentSongModel?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
            ?: sessionSong?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
            ?: ""

    // Auto-load real synced lyrics whenever a song is playing and lyrics aren't loaded yet
    LaunchedEffect(songId) {
        if (currentSongModel != null && uiState.lyrics.isEmpty() && !uiState.isLyricsLoading) {
            playerViewModel.loadLyrics(currentSongModel)
        }
    }

    // Live 20fps position clock for frame-accurate synced lyrics + gentle world evolution
    var positionMs by remember { mutableLongStateOf(playerSession?.currentPositionMs() ?: 0L) }
    var evolutionStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(playerSession, isPlaying, songId) {
        var tick = 0
        while (true) {
            positionMs = playerSession?.currentPositionMs() ?: 0L
            tick++
            if (tick % 240 == 0 && isPlaying) {
                evolutionStep++
            }
            delay(50L)
        }
    }

    val lyrics = uiState.lyrics
    val effectivePosMs = positionMs + uiState.lyricsOffsetMs
    val activeLyricIndex =
        remember(lyrics, effectivePosMs) {
            findActiveLyricIndex(lyrics, effectivePosMs)
        }
    val activeLyricText =
        lyrics
            .getOrNull(activeLyricIndex)
            ?.let { it.romanizedText?.takeIf(String::isNotBlank) ?: it.text }
            .orEmpty()
    val prevLyricText =
        if (activeLyricIndex > 0) {
            lyrics[activeLyricIndex - 1].let { it.romanizedText?.takeIf(String::isNotBlank) ?: it.text }
        } else {
            ""
        }
    val nextLyricText =
        if (activeLyricIndex >= 0 && activeLyricIndex + 1 < lyrics.size) {
            lyrics[activeLyricIndex + 1].let { it.romanizedText?.takeIf(String::isNotBlank) ?: it.text }
        } else {
            ""
        }

    // Continuous non-fixed Living World target
    val worldTarget =
        remember(songId, songTitle, artistName, activeLyricText, uiState.dominantColor, evolutionStep) {
            SuroLivingStoryEngine.resolveLivingWorld(
                songKey = songId,
                songTitle = songTitle,
                artist = artistName,
                activeLyric = activeLyricText,
                dominantColor = uiState.dominantColor,
                evolutionStep = evolutionStep,
            )
        }

    // Smooth ~2.6s organic morphing for every atmospheric parameter (zero hard cuts)
    val morphColorSpec = tween<Color>(durationMillis = 2600, easing = FastOutSlowInEasing)
    val morphFloatSpec = tween<Float>(durationMillis = 2600, easing = FastOutSlowInEasing)

    val skyTop by animateColorAsState(worldTarget.skyTop, morphColorSpec, label = "skyTop")
    val skyMid by animateColorAsState(worldTarget.skyMid, morphColorSpec, label = "skyMid")
    val skyHorizon by animateColorAsState(worldTarget.skyHorizon, morphColorSpec, label = "skyHorizon")
    val waterTint by animateColorAsState(worldTarget.waterTint, morphColorSpec, label = "waterTint")
    val accentGlow by animateColorAsState(worldTarget.accentGlow, morphColorSpec, label = "accentGlow")
    val secondaryGlow by animateColorAsState(worldTarget.secondaryGlow, morphColorSpec, label = "secondaryGlow")

    val celestialElevation by animateFloatAsState(worldTarget.celestialElevation, morphFloatSpec, label = "celestialY")
    val celestialWarmth by animateFloatAsState(worldTarget.celestialWarmth, morphFloatSpec, label = "warmth")
    val auroraIntensity by animateFloatAsState(worldTarget.auroraIntensity, morphFloatSpec, label = "aurora")
    val rainIntensity by animateFloatAsState(worldTarget.rainIntensity, morphFloatSpec, label = "rain")
    val fireflyIntensity by animateFloatAsState(worldTarget.fireflyIntensity, morphFloatSpec, label = "fireflies")
    val lanternIntensity by animateFloatAsState(worldTarget.lanternIntensity, morphFloatSpec, label = "lanterns")
    val petalIntensity by animateFloatAsState(worldTarget.petalIntensity, morphFloatSpec, label = "petals")
    val starDensity by animateFloatAsState(worldTarget.starDensity, morphFloatSpec, label = "stars")
    val cloudDensity by animateFloatAsState(worldTarget.cloudDensity, morphFloatSpec, label = "clouds")
    val mistOpacity by animateFloatAsState(worldTarget.mistOpacity, morphFloatSpec, label = "mist")
    val mountainScale by animateFloatAsState(worldTarget.mountainScale, morphFloatSpec, label = "mountains")

    // Continuous 60fps master animation phase
    val infinite = rememberInfiniteTransition(label = "suro_living_world")
    val masterPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart),
        label = "master_phase",
    )
    val fastPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "fast_phase",
    )

    val stars =
        remember {
            List(72) {
                AmbientParticle(
                    x = Random.nextFloat(),
                    y = Random.nextFloat() * 0.62f,
                    speed = 0.5f + Random.nextFloat() * 1.5f,
                    size = 1.0f + Random.nextFloat() * 2.2f,
                    phase = Random.nextFloat() * (2f * PI.toFloat()),
                    drift = 0f,
                )
            }
        }
    val fireflies =
        remember {
            List(34) {
                AmbientParticle(
                    x = Random.nextFloat(),
                    y = Random.nextFloat(),
                    speed = 0.14f + Random.nextFloat() * 0.28f,
                    size = 2.6f + Random.nextFloat() * 4.4f,
                    phase = Random.nextFloat() * (2f * PI.toFloat()),
                    drift = 0.03f + Random.nextFloat() * 0.05f,
                )
            }
        }
    val rainDrops =
        remember {
            List(58) {
                AmbientParticle(
                    x = Random.nextFloat(),
                    y = Random.nextFloat(),
                    speed = 1.6f + Random.nextFloat() * 1.4f,
                    size = 14f + Random.nextFloat() * 22f,
                    phase = Random.nextFloat(),
                    drift = 0.06f,
                )
            }
        }
    val touchRipples = remember { mutableStateListOf<TouchRipple>() }
    var exporting by remember { mutableStateOf(false) }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(skyTop)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val now = System.currentTimeMillis()
                        touchRipples.removeAll { now - it.createdAtMs > 1800L }
                        touchRipples.add(TouchRipple(pos.x, pos.y, now))
                    }
                }.pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        val now = System.currentTimeMillis()
                        if (touchRipples.size < 18) {
                            touchRipples.add(TouchRipple(change.position.x, change.position.y, now))
                        }
                    }
                },
    ) {
        // 5-Layer Continuously Morphing Living World Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.72f
            val tau = (2.0 * PI).toFloat()
            val t = masterPhase * tau
            val tFast = fastPhase * tau

            // LAYER 1: Breathing Ambient Sky
            drawRect(
                brush =
                    Brush.verticalGradient(
                        0.0f to skyTop,
                        0.46f to skyMid,
                        0.72f to skyHorizon,
                        1.0f to waterTint,
                    ),
            )

            // Silk-like Aurora Borealis Ribbons
            if (auroraIntensity > 0.05f) {
                drawAuroraRibbon(
                    width = w,
                    baseY = h * 0.25f,
                    amplitude = h * 0.055f,
                    phase = t,
                    color = accentGlow.copy(alpha = 0.22f * auroraIntensity),
                    bandHeight = h * 0.14f,
                )
                drawAuroraRibbon(
                    width = w,
                    baseY = h * 0.34f,
                    amplitude = h * 0.045f,
                    phase = -t * 0.8f + 1.4f,
                    color = secondaryGlow.copy(alpha = 0.18f * auroraIntensity),
                    bandHeight = h * 0.12f,
                )
            }

            // Twinkling Starfield + Periodic Shooting Star
            val starCount = (stars.size * starDensity).toInt().coerceAtLeast(10)
            for (i in 0 until starCount) {
                val s = stars[i]
                val twinkle = 0.30f + 0.70f * ((sin(tFast * s.speed + s.phase) + 1f) * 0.5f)
                drawCircle(
                    color = Color.White.copy(alpha = twinkle * 0.75f * starDensity),
                    radius = s.size,
                    center = Offset(s.x * w, s.y * h),
                )
            }
            if (starDensity > 0.55f && fastPhase < 0.22f) {
                val p = fastPhase / 0.22f
                val sx = w * (0.15f + p * 0.55f)
                val sy = h * (0.09f + p * 0.14f)
                val alpha = sin(p * PI.toFloat()) * 0.75f
                drawLine(
                    brush =
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = alpha)),
                            start = Offset(sx - 90f, sy - 24f),
                            end = Offset(sx, sy),
                        ),
                    start = Offset(sx - 90f, sy - 24f),
                    end = Offset(sx, sy),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
            }

            // Radiant Celestial Orb (Moon <-> Golden Sun morph)
            val orbCenter = Offset(w * (0.74f + 0.05f * sin(t * 0.5f)), h * celestialElevation)
            val orbCore = lerp(Color(0xFFF8FAFC), Color(0xFFFFE5A3), celestialWarmth)
            val orbHalo = lerp(accentGlow, Color(0xFFF59E0B), celestialWarmth * 0.7f)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(orbHalo.copy(alpha = 0.34f), orbHalo.copy(alpha = 0.10f), Color.Transparent),
                        center = orbCenter,
                        radius = w * 0.42f,
                    ),
                radius = w * 0.42f,
                center = orbCenter,
            )
            drawCircle(
                color = orbCore.copy(alpha = 0.94f),
                radius = w * 0.068f,
                center = orbCenter,
            )

            // LAYER 2: Drifting Translucent Ambient Clouds
            if (cloudDensity > 0.15f) {
                for (c in 0 until 4) {
                    val cx = ((c * 0.31f + masterPhase * (0.28f + c * 0.06f)) % 1.4f - 0.2f) * w
                    val cy = h * (0.18f + c * 0.09f)
                    val cw = w * (0.42f + (c % 2) * 0.16f)
                    val ch = h * 0.075f
                    drawOval(
                        brush =
                            Brush.radialGradient(
                                listOf(
                                    skyHorizon.copy(alpha = 0.24f * cloudDensity),
                                    Color.Transparent,
                                ),
                                center = Offset(cx, cy),
                                radius = cw * 0.6f,
                            ),
                        topLeft = Offset(cx - cw / 2f, cy - ch / 2f),
                        size = Size(cw, ch),
                    )
                }
            }

            // 3-Layer Parallax Misty Mountain Silhouettes
            drawMountainLayer(
                width = w,
                horizonY = horizonY,
                heightScale = h * 0.14f * mountainScale,
                phaseOffset = masterPhase * 0.4f,
                freq = 2.2f,
                color = lerp(skyMid, Color(0xFF060B18), 0.42f).copy(alpha = 0.72f),
            )
            drawMountainLayer(
                width = w,
                horizonY = horizonY,
                heightScale = h * 0.095f * mountainScale,
                phaseOffset = masterPhase * 0.7f + 1.8f,
                freq = 3.1f,
                color = lerp(skyTop, Color(0xFF040814), 0.60f).copy(alpha = 0.85f),
            )
            drawMountainLayer(
                width = w,
                horizonY = horizonY,
                heightScale = h * 0.052f * mountainScale,
                phaseOffset = masterPhase * 1.1f + 3.4f,
                freq = 4.4f,
                color = Color(0xFF040711).copy(alpha = 0.92f),
            )

            // Soft Horizon Mist Bloom
            drawRect(
                brush =
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            skyHorizon.copy(alpha = 0.36f * mistOpacity),
                            Color.Transparent,
                        ),
                        startY = horizonY - h * 0.09f,
                        endY = horizonY + h * 0.07f,
                    ),
                topLeft = Offset(0f, horizonY - h * 0.09f),
                size = Size(w, h * 0.16f),
            )

            // LAYER 4: Shimmering Liquid Mirror Lake (Bottom 28%)
            drawRect(
                brush =
                    Brush.verticalGradient(
                        listOf(
                            lerp(waterTint, skyHorizon, 0.25f),
                            waterTint,
                            Color(0xFF02040A),
                        ),
                        startY = horizonY,
                        endY = h,
                    ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY),
            )

            // Liquid Shimmer Column reflecting the Moon/Sun
            for (row in 0 until 22) {
                val frac = row / 22f
                val ry = horizonY + 8f + frac * (h - horizonY - 16f)
                val waveShift = sin(tFast * 1.3f + row * 0.65f) * (10f + frac * 18f)
                val halfSpan = (18f + frac * 84f) * (0.75f + 0.25f * sin(t + row))
                val shimmerAlpha = (0.30f * (1f - frac * 0.72f))
                drawLine(
                    color = orbHalo.copy(alpha = shimmerAlpha),
                    start = Offset(orbCenter.x - halfSpan + waveShift, ry),
                    end = Offset(orbCenter.x + halfSpan + waveShift, ry),
                    strokeWidth = (2.2f + frac * 2.4f),
                    cap = StrokeCap.Round,
                )
            }

            // LAYER 3: Lyric-Reactive Fireflies, Floating Lanterns, Petals & Glass Rain
            if (fireflyIntensity > 0.08f || lanternIntensity > 0.08f) {
                val count = (fireflies.size * maxOf(fireflyIntensity, lanternIntensity)).toInt()
                for (i in 0 until count) {
                    val p = fireflies[i]
                    val py = ((p.y - masterPhase * p.speed * 1.6f) % 1f + 1f) % 1f
                    val px = (p.x + sin(t + p.phase) * p.drift).coerceIn(0.02f, 0.98f)
                    val pulse = 0.42f + 0.58f * ((sin(tFast * 1.4f + p.phase) + 1f) * 0.5f)
                    val isLantern = lanternIntensity > 0.35f && i % 3 == 0
                    val pColor =
                        if (isLantern) {
                            lerp(Color(0xFFFBBF24), Color(0xFFF472B6), (i % 5) / 5f)
                        } else {
                            lerp(accentGlow, secondaryGlow, (i % 4) / 4f)
                        }
                    val radius = if (isLantern) p.size * 1.65f else p.size
                    val center = Offset(px * w, py * h * 0.92f)
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                listOf(pColor.copy(alpha = 0.72f * pulse), Color.Transparent),
                                center = center,
                                radius = radius * 3.8f,
                            ),
                        radius = radius * 3.8f,
                        center = center,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f * pulse),
                        radius = radius * 0.45f,
                        center = center,
                    )
                }
            }

            if (petalIntensity > 0.25f) {
                val pCount = (18 * petalIntensity).toInt()
                for (i in 0 until pCount) {
                    val p = fireflies[(i * 2) % fireflies.size]
                    val py = ((p.y + masterPhase * p.speed * 1.3f) % 1f) * horizonY
                    val px = ((p.x + sin(t * 1.2f + p.phase) * 0.08f) % 1f + 1f) % 1f * w
                    drawOval(
                        color = accentGlow.copy(alpha = 0.42f * petalIntensity),
                        topLeft = Offset(px, py),
                        size = Size(8f, 4.5f),
                    )
                }
            }

            if (rainIntensity > 0.08f) {
                val rCount = (rainDrops.size * rainIntensity).toInt()
                for (i in 0 until rCount) {
                    val r = rainDrops[i]
                    val ry = ((r.y + fastPhase * r.speed) % 1f) * horizonY
                    val rx = ((r.x - fastPhase * r.drift) % 1f + 1f) % 1f * w
                    drawLine(
                        color = Color(0xFFBFE9FF).copy(alpha = 0.34f * rainIntensity),
                        start = Offset(rx, ry),
                        end = Offset(rx - 5f, ry + r.size),
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round,
                    )
                }
                // Expanding Lake Rain Ripples
                for (k in 0 until 6) {
                    val rp = (fastPhase + k * 0.17f) % 1f
                    val rx = ((k * 0.19f + 0.11f) % 0.82f + 0.09f) * w
                    val ry = horizonY + (0.14f + (k % 3) * 0.24f) * (h - horizonY)
                    val rw = 12f + rp * 72f
                    val rh = 4f + rp * 16f
                    drawOval(
                        color = accentGlow.copy(alpha = (1f - rp) * 0.36f * rainIntensity),
                        topLeft = Offset(rx - rw / 2f, ry - rh / 2f),
                        size = Size(rw, rh),
                        style = Stroke(width = 1.4f),
                    )
                }
            }

            // LAYER 5: Touch-to-Magic Luminous Stardust Ripples
            val nowMs = System.currentTimeMillis()
            touchRipples.forEach { rip ->
                val age = (nowMs - rip.createdAtMs) / 1600f
                if (age in 0f..1f) {
                    val alpha = (1f - age) * 0.65f
                    val radius = 16f + age * 145f
                    drawCircle(
                        color = accentGlow.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(rip.x, rip.y),
                        style = Stroke(width = 2f * (1f - age * 0.5f)),
                    )
                    for (sp in 0 until 6) {
                        val ang = sp * (tau / 6f) + age * 1.4f
                        val sx = rip.x + cos(ang) * radius * 0.72f
                        val sy = rip.y + sin(ang) * radius * 0.72f - age * 22f
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.9f),
                            radius = 2.6f * (1f - age * 0.6f),
                            center = Offset(sx, sy),
                        )
                    }
                }
            }
        }

        // 100% Minimal Top HUD: Back + Real Song Title/Artist + Save Video
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SuroExpressiveCanvasButton(
                    onClick = onClose,
                    size = 40.dp,
                    baseCorner = 20.dp,
                    pressedCorner = 12.dp,
                    containerColor = Color(0x38050A18),
                    borderColor = Color(0x2EFFFFFF),
                ) {
                    Text("←", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = songTitle,
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (artistName.isNotBlank()) {
                        Text(
                            text = artistName,
                            color = Color.White.copy(alpha = 0.66f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            SuroExpressiveCanvasPill(
                enabled = !exporting,
                onClick = {
                    if (exporting) return@SuroExpressiveCanvasPill
                    scope.launch {
                        exporting = true
                        val ok =
                            exportLivingCanvasMp4(
                                context = context,
                                songTitle = songTitle,
                                activeLyric = activeLyricText.ifBlank { artistName },
                                skyTop = skyTop,
                                skyMid = skyMid,
                                skyHorizon = skyHorizon,
                                accentGlow = accentGlow,
                            )
                        exporting = false
                        Toast
                            .makeText(
                                context,
                                if (ok) "Saved to Movies/Suro" else "Could not export clip",
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                },
                containerColor = Color(0x42050A18),
                borderColor = Color(0x34FFFFFF),
            ) {
                Text(
                    text = if (exporting) "Saving…" else "↓ Save",
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Center Hero Synced Lyrics Stage (or Ambient Poetic Mode when unsynced)
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp)
                    .padding(bottom = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (activeLyricText.isNotBlank()) {
                if (prevLyricText.isNotBlank()) {
                    Text(
                        text = prevLyricText,
                        color = Color.White.copy(alpha = 0.34f),
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }

                AnimatedContent(
                    targetState = activeLyricText,
                    transitionSpec = {
                        (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 3 }) togetherWith
                            (fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it / 4 })
                    },
                    label = "active_lyric_line",
                ) { line ->
                    Text(
                        text = line,
                        color = Color.White.copy(alpha = 0.97f),
                        fontSize = 27.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                        style =
                            TextStyle(
                                shadow =
                                    Shadow(
                                        color = accentGlow.copy(alpha = 0.55f),
                                        offset = Offset(0f, 3f),
                                        blurRadius = 18f,
                                    ),
                            ),
                    )
                }

                if (nextLyricText.isNotBlank()) {
                    Text(
                        text = nextLyricText,
                        color = Color.White.copy(alpha = 0.38f),
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            } else if (uiState.isLyricsLoading) {
                Text(
                    text = "Tuning into the lyrics…",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center,
                )
            } else {
                // Clean Ambient Poetic Mode (when song is instrumental or has no synced lyrics)
                Text(
                    text = songTitle,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center,
                    style =
                        TextStyle(
                            shadow =
                                Shadow(
                                    color = accentGlow.copy(alpha = 0.50f),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 18f,
                                ),
                        ),
                )
                if (artistName.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = artistName,
                        color = Color.White.copy(alpha = 0.58f),
                        fontSize = 14.sp,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Bottom Tactile Animated Playback Controls (Matching Player Expressive Morph Animation)
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SuroExpressiveCanvasButton(
                    onClick = { playerSession?.skipToPrevious() },
                    size = 46.dp,
                    baseCorner = 23.dp,
                    pressedCorner = 13.dp,
                    containerColor = Color(0x46060B18),
                    borderColor = Color(0x2EFFFFFF),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                SuroExpressiveCanvasButton(
                    onClick = {
                        val target = ((playerSession?.currentPositionMs() ?: 0L) - 10_000L).coerceAtLeast(0L)
                        playerSession?.seekTo(target)
                    },
                    size = 46.dp,
                    baseCorner = 23.dp,
                    pressedCorner = 13.dp,
                    containerColor = Color(0x46060B18),
                    borderColor = Color(0x2EFFFFFF),
                ) {
                    Text("-10", color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                // Hero Play/Pause button morphs between rounded squircle (playing) and circle (paused)
                val playBaseCorner by animateDpAsState(
                    targetValue = if (isPlaying) 20.dp else 32.dp,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
                    label = "play_morph_corner",
                )
                SuroExpressiveCanvasButton(
                    onClick = { playerSession?.togglePlayPause() },
                    size = 64.dp,
                    baseCorner = playBaseCorner,
                    pressedCorner = 14.dp,
                    containerColor = accentGlow,
                    borderColor = Color.White.copy(alpha = 0.35f),
                ) {
                    Icon(
                        imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFF050A18),
                        modifier = Modifier.size(30.dp),
                    )
                }

                SuroExpressiveCanvasButton(
                    onClick = {
                        val dur = playerSession?.duration?.value ?: uiState.duration
                        val nextPos = (playerSession?.currentPositionMs() ?: 0L) + 10_000L
                        playerSession?.seekTo(if (dur > 0L) nextPos.coerceAtMost(dur) else nextPos)
                    },
                    size = 46.dp,
                    baseCorner = 23.dp,
                    pressedCorner = 13.dp,
                    containerColor = Color(0x46060B18),
                    borderColor = Color(0x2EFFFFFF),
                ) {
                    Text("+10", color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                SuroExpressiveCanvasButton(
                    onClick = { playerSession?.skipToNext() },
                    size = 46.dp,
                    baseCorner = 23.dp,
                    pressedCorner = 13.dp,
                    containerColor = Color(0x46060B18),
                    borderColor = Color(0x2EFFFFFF),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "• Suro",
                    color = Color.White.copy(alpha = 0.42f),
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SuroExpressiveCanvasButton(
    onClick: () -> Unit,
    size: Dp,
    baseCorner: Dp,
    pressedCorner: Dp,
    containerColor: Color,
    borderColor: Color,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.87f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
        label = "canvas_btn_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) pressedCorner else baseCorner,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f),
        label = "canvas_btn_corner",
    )

    Box(
        modifier =
            Modifier
                .size(size)
                .scale(scale)
                .clip(RoundedCornerShape(corner))
                .background(containerColor)
                .border(1.dp, borderColor, RoundedCornerShape(corner))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SuroExpressiveCanvasPill(
    onClick: () -> Unit,
    containerColor: Color,
    borderColor: Color,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
        label = "canvas_pill_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 12.dp else 999.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "canvas_pill_corner",
    )

    Box(
        modifier =
            Modifier
                .scale(scale)
                .clip(RoundedCornerShape(corner))
                .background(containerColor)
                .border(1.dp, borderColor, RoundedCornerShape(corner))
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ).padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun findActiveLyricIndex(
    lyrics: List<LyricsEntry>,
    positionMs: Long,
): Int {
    if (lyrics.isEmpty()) return -1
    var active = -1
    for (i in lyrics.indices) {
        if (lyrics[i].time <= positionMs) {
            active = i
        } else {
            break
        }
    }
    return if (active >= 0) active else 0
}

private fun DrawScope.drawAuroraRibbon(
    width: Float,
    baseY: Float,
    amplitude: Float,
    phase: Float,
    color: Color,
    bandHeight: Float,
) {
    val path = Path()
    val steps = 20
    path.moveTo(0f, baseY)
    for (i in 0..steps) {
        val x = (i / steps.toFloat()) * width
        val y = baseY + sin(phase + i * 0.48f) * amplitude
        path.lineTo(x, y)
    }
    for (i in steps downTo 0) {
        val x = (i / steps.toFloat()) * width
        val y = baseY + sin(phase + i * 0.48f + 0.6f) * amplitude + bandHeight
        path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        brush =
            Brush.verticalGradient(
                colors = listOf(Color.Transparent, color, Color.Transparent),
                startY = baseY - amplitude,
                endY = baseY + amplitude + bandHeight,
            ),
    )
}

private fun DrawScope.drawMountainLayer(
    width: Float,
    horizonY: Float,
    heightScale: Float,
    phaseOffset: Float,
    freq: Float,
    color: Color,
) {
    val path = Path()
    val steps = 28
    path.moveTo(0f, horizonY)
    for (i in 0..steps) {
        val frac = i / steps.toFloat()
        val x = frac * width
        val ridge =
            (sin(frac * freq * PI.toFloat() + phaseOffset) * 0.55f +
                cos(frac * freq * 1.9f * PI.toFloat() - phaseOffset * 0.6f) * 0.45f)
        val y = horizonY - ((ridge + 1f) * 0.5f) * heightScale
        path.lineTo(x, y)
    }
    path.lineTo(width, horizonY + 4f)
    path.lineTo(0f, horizonY + 4f)
    path.close()
    drawPath(path = path, color = color)
}

private suspend fun exportLivingCanvasMp4(
    context: Context,
    songTitle: String,
    activeLyric: String,
    skyTop: Color,
    skyMid: Color,
    skyHorizon: Color,
    accentGlow: Color,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val width = 720
            val height = 1280
            val fps = 24
            val totalFrames = fps * 8 // 8-second smooth 9:16 ambient reel
            val outFile = File(context.cacheDir, "suro_living_${System.currentTimeMillis()}.mp4")

            val format =
                MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, 3_200_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }

            val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val textPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textAlign = Paint.Align.CENTER
                    textSize = 44f
                    isFakeBoldText = true
                }
            val subPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(190, 255, 255, 255)
                    textAlign = Paint.Align.CENTER
                    textSize = 26f
                }
            val wmPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(130, 255, 255, 255)
                    textAlign = Paint.Align.RIGHT
                    textSize = 24f
                }

            fun drain(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val idx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (idx >= 0) {
                        val buf = encoder.getOutputBuffer(idx)
                        if (buf != null && bufferInfo.size > 0 && muxerStarted) {
                            buf.position(bufferInfo.offset)
                            buf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, buf, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(idx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val bmpCanvas = android.graphics.Canvas(bmp)

            for (f in 0 until totalFrames) {
                val progress = f / totalFrames.toFloat()
                val angle = progress * (2.0 * PI).toFloat()

                bgPaint.shader =
                    LinearGradient(
                        0f,
                        0f,
                        0f,
                        height.toFloat(),
                        intArrayOf(skyTop.toArgb(), skyMid.toArgb(), skyHorizon.toArgb(), android.graphics.Color.rgb(4, 8, 20)),
                        floatArrayOf(0f, 0.46f, 0.72f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                bmpCanvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                orbPaint.color = accentGlow.copy(alpha = 0.35f).toArgb()
                bmpCanvas.drawCircle(width * 0.74f, height * 0.22f, 120f + sin(angle) * 14f, orbPaint)
                orbPaint.color = android.graphics.Color.WHITE
                bmpCanvas.drawCircle(width * 0.74f, height * 0.22f, 44f, orbPaint)

                for (p in 0 until 22) {
                    val px = ((p * 0.17f + sin(angle + p) * 0.04f) % 1f + 1f) % 1f * width
                    val py = ((p * 0.23f - progress * 0.6f) % 1f + 1f) % 1f * height * 0.85f
                    orbPaint.color = accentGlow.copy(alpha = 0.65f).toArgb()
                    bmpCanvas.drawCircle(px, py, 5f, orbPaint)
                }

                bmpCanvas.drawText(songTitle.take(28), width / 2f, height * 0.12f, subPaint)
                if (activeLyric.isNotBlank()) {
                    bmpCanvas.drawText(activeLyric.take(34), width / 2f, height * 0.50f, textPaint)
                }
                bmpCanvas.drawText("• Suro", width - 36f, height - 42f, wmPaint)

                val surfCanvas = inputSurface.lockCanvas(null)
                surfCanvas.drawBitmap(bmp, 0f, 0f, null)
                inputSurface.unlockCanvasAndPost(surfCanvas)
                drain(false)
            }

            drain(true)
            bmp.recycle()
            encoder.stop()
            encoder.release()
            if (muxerStarted) muxer.stop()
            muxer.release()

            val values =
                ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "Suro_${System.currentTimeMillis()}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Suro")
                    }
                }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    outFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                outFile.delete()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }