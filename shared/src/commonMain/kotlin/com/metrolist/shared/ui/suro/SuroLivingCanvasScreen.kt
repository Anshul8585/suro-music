package com.metrolist.shared.ui.suro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.suro.SuroLyricArtDirector.drawInvisiblePenLyric
import com.metrolist.shared.ui.suro.SuroVectorCraft.drawSuroLivingWorld
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SuroWorldSnapshot(
    val baked: SuroBakedWorldBitmaps,
    val blueprint: SuroSongBlueprint,
    val frame: SuroDirectorFrame,
)

/**
 * Suro — Living Story Canvas (v14.1.5 100% KMP Android + iOS Pro Cinema Screen).
 *
 * Pure edge-to-edge full-screen anime cinema mode:
 * - Zero cluttered side controls or inspector panels.
 * - Adaptive Lifecycle & Battery Guard (pauses clock when screen off/backgrounded;
 *   halves particle density and paces frames cleanly in Android Power Saver / iOS Low Power Mode).
 * - 1.2s Song-to-Song Ink/Moonlight Veil Crossfade between worlds.
 * - Zero-Button Cinema Gestures (swipe down to close, swipe left/right to skip,
 *   double-tap left/right for -10s/+10s seek, double-tap center to toggle HUD,
 *   single-tap anywhere for Zone-Aware Touch).
 * - 2.5s Poetic "World Whisper" intro pill on song start/change.
 * - 1-Tap 9:16 "Memory Card" Share (Android Share Sheet + iOS UIActivityViewController).
 */
@Composable
fun SuroLivingCanvasScreen(
    playerViewModel: PlayerViewModel,
    onClose: () -> Unit,
) {
    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = true,
        onBackCompleted = onClose,
    )

    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()
    val exportTextMeasurer = rememberTextMeasurer(cacheSize = 8)
    val haptics = rememberMetrolistHaptics()
    val handwrittenFonts = rememberSuroHandwrittenFonts()
    val isPowerSaveMode = rememberSuroPowerSaveMode()
    val shareMemoryCard = rememberSuroMemoryCardSharer()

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
    val songTitle = currentSongModel?.title ?: sessionSong?.title ?: "Suro"
    val songArtist =
        currentSongModel?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
            ?: sessionSong?.artists?.joinToString(", ") { it.name }.orEmpty()
    val sessionDuration =
        if (playerSession != null) {
            playerSession.duration.collectAsState().value
        } else {
            uiState.duration
        }
    val durationMs = sessionDuration.takeIf { it > 0L } ?: 220_000L

    // Adaptive Lifecycle Guard: zero animation work when screen is off/backgrounded
    var isScreenResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val lifecycleObserver =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> isScreenResumed = true
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isScreenResumed = false
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose { lifecycleOwner.lifecycle.removeObserver(lifecycleObserver) }
    }

    val particleScale = if (isPowerSaveMode) 0.5f else 1f

    // Auto-load synced lyrics when opening Living Story Canvas
    LaunchedEffect(currentSongModel?.id) {
        if (currentSongModel != null && uiState.lyrics.isEmpty() && !uiState.isLyricsLoading) {
            playerViewModel.loadLyrics(currentSongModel)
        }
    }

    // Build deterministic Song DNA Blueprint (zero repetition across consecutive songs)
    val blueprint =
        remember(songId, songTitle, songArtist, uiState.lyrics.size, uiState.dominantColor) {
            SuroBeyondDirector.buildBlueprint(
                songId = songId,
                title = songTitle,
                artist = songArtist,
                lyrics = uiState.lyrics,
                dominantColor = uiState.dominantColor,
                gradientColors = uiState.gradientColors,
            )
        }

    // Song-to-Song 1.2s Ink/Moonlight Veil Crossfade + Off-Main-Thread Pre-Baking
    var bakedBitmaps by remember { mutableStateOf<SuroBakedWorldBitmaps?>(null) }
    var activeBakedBlueprint by remember { mutableStateOf<SuroSongBlueprint?>(null) }
    var outgoingSnapshot by remember { mutableStateOf<SuroWorldSnapshot?>(null) }
    val crossfadeProgress = remember { Animatable(1f) }

    // Smooth 60fps interpolated playback clock (pauses cleanly when backgrounded; ~30fps in Low Power Mode)
    var smoothPosMs by remember(songId) { mutableLongStateOf(playerSession?.currentPositionMs() ?: 0L) }
    LaunchedEffect(playerSession, isPlaying, songId, isScreenResumed, isPowerSaveMode) {
        if (!isScreenResumed) return@LaunchedEffect
        var lastFrameNs = 0L
        var lastSyncMs = 0L
        var frameToggle = false
        while (isScreenResumed) {
            withFrameNanos { frameNs ->
                if (lastFrameNs == 0L) {
                    lastFrameNs = frameNs
                    smoothPosMs = playerSession?.currentPositionMs() ?: smoothPosMs
                } else {
                    val deltaMs = ((frameNs - lastFrameNs) / 1_000_000L).coerceIn(0L, 64L)
                    lastFrameNs = frameNs
                    frameToggle = !frameToggle
                    if (isPlaying && (!isPowerSaveMode || frameToggle)) {
                        smoothPosMs += if (isPowerSaveMode) deltaMs * 2L else deltaMs
                    }
                    if (frameNs / 1_000_000L - lastSyncMs >= 250L) {
                        lastSyncMs = frameNs / 1_000_000L
                        val actual = playerSession?.currentPositionMs()
                        if (actual != null && abs(actual - smoothPosMs) > 180L) {
                            smoothPosMs = actual
                        }
                    }
                }
            }
        }
    }

    val lyrics = uiState.lyrics
    val effectivePosMs = smoothPosMs + uiState.lyricsOffsetMs
    val activeLyricIndex =
        remember(lyrics, effectivePosMs) {
            SuroLyricArtDirector.findActiveLyricIndex(lyrics, effectivePosMs)
        }
    val activeLyricText =
        if (activeLyricIndex in lyrics.indices) {
            SuroLyricArtDirector.preferredLineText(lyrics[activeLyricIndex])
        } else {
            ""
        }

    val directorFrame =
        SuroBeyondDirector.evaluateFrame(
            positionMs = effectivePosMs,
            durationMs = durationMs,
            activeLyricText = activeLyricText,
        )
    val latestDirectorFrame by rememberUpdatedState(directorFrame)

    LaunchedEffect(blueprint.blueprintKey) {
        val prevBaked = bakedBitmaps
        val prevBp = activeBakedBlueprint
        if (prevBaked != null && prevBp != null && prevBp.blueprintKey != blueprint.blueprintKey) {
            outgoingSnapshot = SuroWorldSnapshot(prevBaked, prevBp, latestDirectorFrame)
            crossfadeProgress.snapTo(0f)
        }
        val result = withContext(Dispatchers.Default) { SuroWorldBaker.bakeWorld(blueprint) }
        bakedBitmaps = result
        activeBakedBlueprint = blueprint
        if (outgoingSnapshot != null) {
            crossfadeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            )
            outgoingSnapshot = null
        }
    }

    // Auto-fading minimal Cinema HUD (hides after 4.2s of inactivity)
    var showHud by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(showHud, hudInteractionTick, isPlaying) {
        if (showHud && isPlaying) {
            delay(4_200L)
            showHud = false
        }
    }

    // 2.5s Poetic "World Whisper" intro pill on song start/change
    var showWorldWhisper by remember { mutableStateOf(false) }
    val worldWhisperText = remember(blueprint.blueprintKey) { SuroBeyondDirector.poeticWorldWhisper(blueprint) }
    LaunchedEffect(blueprint.blueprintKey) {
        showWorldWhisper = true
        delay(2_500L)
        showWorldWhisper = false
    }

    // Brief translucent seek whisper indicator on double-tap left/right
    var seekWhisperText by remember { mutableStateOf<String?>(null) }
    var seekWhisperTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(seekWhisperTick) {
        if (seekWhisperTick > 0L) {
            delay(700L)
            seekWhisperText = null
        }
    }

    var isExportingCard by remember { mutableStateOf(false) }

    val touchRipples = remember { mutableStateListOf<SuroTouchRipple>() }
    val touchSparks = remember { mutableStateListOf<SuroTouchSpark>() }

    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestOnClose by rememberUpdatedState(onClose)
    val swipeHorizontalThresholdPx = with(density) { 88.dp.toPx() }
    val swipeDownThresholdPx = with(density) { 116.dp.toPx() }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF040711)),
    ) {
        // Full-Screen 60fps Anime Studio Living World + Invisible Pen Handwritten Lyrics
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(playerSession) {
                        var totalDragX = 0f
                        var totalDragY = 0f
                        detectDragGestures(
                            onDragStart = {
                                totalDragX = 0f
                                totalDragY = 0f
                            },
                            onDrag = { _, dragAmount ->
                                totalDragX += dragAmount.x
                                totalDragY += dragAmount.y
                            },
                            onDragEnd = {
                                when {
                                    totalDragY > swipeDownThresholdPx && abs(totalDragY) > abs(totalDragX) * 1.25f -> {
                                        haptics.perform(HapticEvent.PRESS)
                                        latestOnClose()
                                    }
                                    totalDragX < -swipeHorizontalThresholdPx && abs(totalDragX) > abs(totalDragY) * 1.25f -> {
                                        haptics.perform(HapticEvent.PRESS)
                                        playerSession?.skipToNext()
                                    }
                                    totalDragX > swipeHorizontalThresholdPx && abs(totalDragX) > abs(totalDragY) * 1.25f -> {
                                        haptics.perform(HapticEvent.PRESS)
                                        playerSession?.skipToPrevious()
                                    }
                                }
                            },
                        )
                    }
                    .pointerInput(blueprint, playerSession) {
                        detectTapGestures(
                            onDoubleTap = { tap ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                haptics.perform(HapticEvent.SEGMENT_TICK)
                                when {
                                    tap.x < w * 0.35f -> {
                                        val target = ((playerSession?.currentPositionMs() ?: smoothPosMs) - 10_000L).coerceAtLeast(0L)
                                        playerSession?.seekTo(target)
                                        smoothPosMs = target
                                        seekWhisperText = "-10s"
                                        seekWhisperTick++
                                    }
                                    tap.x > w * 0.65f -> {
                                        val target = ((playerSession?.currentPositionMs() ?: smoothPosMs) + 10_000L).coerceAtMost(latestDurationMs)
                                        playerSession?.seekTo(target)
                                        smoothPosMs = target
                                        seekWhisperText = "+10s"
                                        seekWhisperTick++
                                    }
                                    else -> {
                                        showHud = !showHud
                                        hudInteractionTick++
                                    }
                                }
                            },
                            onTap = { tap ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val waterY = h * blueprint.waterYFrac
                                val nowSec = latestDirectorFrame.timeSec

                                haptics.perform(HapticEvent.SEGMENT_TICK)

                                if (tap.y < h * 0.14f || tap.y > h * 0.85f) {
                                    showHud = true
                                    hudInteractionTick++
                                }

                                // Zone-Aware Touch!
                                when {
                                    tap.y >= waterY - 8f -> {
                                        touchRipples.add(SuroTouchRipple(tap.x / w, tap.y / h, nowSec))
                                        if (touchRipples.size > 10) touchRipples.removeAt(0)
                                    }
                                    tap.x < w * 0.34f && tap.y < h * 0.22f -> {
                                        repeat(10) {
                                            touchSparks.add(
                                                SuroTouchSpark(
                                                    x = tap.x + (Random.nextFloat() - 0.5f) * 32f,
                                                    y = tap.y + (Random.nextFloat() - 0.5f) * 22f,
                                                    vx = 18f + Random.nextFloat() * 44f,
                                                    vy = 16f + Random.nextFloat() * 34f,
                                                    gravity = 18f,
                                                    size = 2.6f + Random.nextFloat() * 2.4f,
                                                    createdAtSec = nowSec,
                                                    color = blueprint.palette.coolAccent,
                                                    isStar = false,
                                                ),
                                            )
                                        }
                                    }
                                    tap.y >= waterY - 78f -> {
                                        repeat(12) {
                                            touchSparks.add(
                                                SuroTouchSpark(
                                                    x = tap.x + (Random.nextFloat() - 0.5f) * 28f,
                                                    y = tap.y,
                                                    vx = (Random.nextFloat() - 0.5f) * 30f,
                                                    vy = -(38f + Random.nextFloat() * 54f),
                                                    gravity = -6f,
                                                    size = 2.0f + Random.nextFloat() * 2.2f,
                                                    createdAtSec = nowSec,
                                                    color = blueprint.palette.warmAccent,
                                                    isStar = false,
                                                ),
                                            )
                                        }
                                    }
                                    else -> {
                                        repeat(9) { idx ->
                                            val ang = (2.0 * PI * idx / 9.0).toFloat()
                                            val spd = 22f + Random.nextFloat() * 36f
                                            touchSparks.add(
                                                SuroTouchSpark(
                                                    x = tap.x,
                                                    y = tap.y,
                                                    vx = cos(ang) * spd,
                                                    vy = sin(ang) * spd,
                                                    gravity = 0f,
                                                    size = 2.2f + Random.nextFloat() * 2.2f,
                                                    createdAtSec = nowSec,
                                                    color = if (idx % 2 == 0) blueprint.palette.cloudRim else blueprint.palette.warmAccent,
                                                    isStar = true,
                                                ),
                                            )
                                        }
                                    }
                                }
                                while (touchSparks.size > 48) {
                                    touchSparks.removeAt(0)
                                }
                            },
                        )
                    },
        ) {
            val transition = crossfadeProgress.value
            val prevSnap = outgoingSnapshot
            val currentBaked = bakedBitmaps
            val drawOutgoing = prevSnap != null && transition < 0.52f

            if (drawOutgoing && prevSnap != null) {
                drawSuroLivingWorld(
                    baked = prevSnap.baked,
                    blueprint = prevSnap.blueprint,
                    frame = prevSnap.frame,
                    ripples = emptyList(),
                    sparks = emptyList(),
                    particleScale = particleScale,
                )
            } else if (currentBaked != null) {
                drawSuroLivingWorld(
                    baked = currentBaked,
                    blueprint = blueprint,
                    frame = directorFrame,
                    ripples = touchRipples,
                    sparks = touchSparks,
                    particleScale = particleScale,
                )
            }

            // Soft moonlight/ink veil dissolve peak during song-to-song crossfade
            if (prevSnap != null && transition < 0.995f) {
                val veilAlpha = (sin(transition * PI).toFloat() * 0.90f).coerceIn(0f, 0.92f)
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    blueprint.palette.skyTop.copy(alpha = veilAlpha),
                                    blueprint.palette.skyMid.copy(alpha = veilAlpha * 0.92f),
                                    Color(0xFF040711).copy(alpha = veilAlpha),
                                ),
                        ),
                    size = size,
                )
            }

            drawInvisiblePenLyric(
                textMeasurer = textMeasurer,
                fonts = handwrittenFonts,
                blueprint = blueprint,
                frame = directorFrame,
                lyrics = lyrics,
                activeIndex = activeLyricIndex,
                effectivePosMs = effectivePosMs,
                songTitle = songTitle,
            )
        }

        // 2.5s Poetic "World Whisper" Intro Pill (only when HUD is hidden for pure cinema)
        AnimatedVisibility(
            visible = showWorldWhisper && !showHud,
            enter = fadeIn(tween(650)),
            exit = fadeOut(tween(800)),
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 22.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x52060B18))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    text = worldWhisperText,
                    color = Color(0xD8E6F0FF),
                    fontSize = 11.5.sp,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Brief Double-Tap Seek Whisper Indicator (-10s / +10s)
        AnimatedVisibility(
            visible = seekWhisperText != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(340)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x6E070D1D))
                        .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = seekWhisperText.orEmpty(),
                    color = Color(0xFFF6F9FF),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                )
            }
        }

        // Minimal Auto-Fading Top Bar (Back + Song Title/Artist + 1-Tap 9:16 Memory Card Share)
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(tween(350)),
            exit = fadeOut(tween(500)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x99040711), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x55080D1A))
                            .border(1.dp, Color(0x28FFFFFF), CircleShape)
                            .clickable {
                                haptics.perform(HapticEvent.PRESS)
                                onClose()
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "←",
                        color = Color(0xFFF2F6FF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = songTitle,
                        color = Color(0xFFF6F9FF),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (songArtist.isNotBlank()) {
                        Text(
                            text = songArtist,
                            color = Color(0xB8D6E4FF),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 1-Tap 9:16 "Memory Card" Share Button (Android + iOS native share)
                Box(
                    modifier =
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x55080D1A))
                            .border(1.dp, Color(0x28FFFFFF), CircleShape)
                            .clickable(enabled = !isExportingCard && bakedBitmaps != null) {
                                val currentBaked = bakedBitmaps ?: return@clickable
                                hudInteractionTick++
                                haptics.perform(HapticEvent.CONFIRM)
                                isExportingCard = true
                                coroutineScope.launch {
                                    runCatching {
                                        SuroMemoryCardExporter.exportAndShare(
                                            textMeasurer = exportTextMeasurer,
                                            baked = currentBaked,
                                            blueprint = blueprint,
                                            frame = latestDirectorFrame,
                                            fonts = handwrittenFonts,
                                            activeLyric = activeLyricText,
                                            songTitle = songTitle,
                                            songArtist = songArtist,
                                            shareCard = shareMemoryCard,
                                        )
                                    }
                                    isExportingCard = false
                                }
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isExportingCard) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 1.8.dp,
                            color = Color(0xFFF2F6FF),
                        )
                    } else {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Share,
                            contentDescription = "Share Memory Card",
                            tint = Color(0xFFF2F6FF),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Minimal Auto-Fading Bottom Playback Controls (Zero Extra Clutter)
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(tween(350)),
            exit = fadeOut(tween(500)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xA603060E)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CinemaIconCircle(
                    onClick = {
                        hudInteractionTick++
                        haptics.perform(HapticEvent.SEGMENT_TICK)
                        playerSession?.skipToPrevious()
                    },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color(0xFFF2F6FF),
                        modifier = Modifier.size(20.dp),
                    )
                }

                CinemaTextCircle(
                    label = "-10",
                    onClick = {
                        hudInteractionTick++
                        haptics.perform(HapticEvent.SEGMENT_TICK)
                        val target = ((playerSession?.currentPositionMs() ?: smoothPosMs) - 10_000L).coerceAtLeast(0L)
                        playerSession?.seekTo(target)
                        smoothPosMs = target
                    },
                )

                Box(
                    modifier =
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFF5F8FF))
                            .clickable {
                                hudInteractionTick++
                                haptics.perform(HapticEvent.PRESS)
                                playerSession?.togglePlayPause()
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFF070C19),
                        modifier = Modifier.size(26.dp),
                    )
                }

                CinemaTextCircle(
                    label = "+10",
                    onClick = {
                        hudInteractionTick++
                        haptics.perform(HapticEvent.SEGMENT_TICK)
                        val nextPos = (playerSession?.currentPositionMs() ?: smoothPosMs) + 10_000L
                        val clamped = nextPos.coerceAtMost(durationMs)
                        playerSession?.seekTo(clamped)
                        smoothPosMs = clamped
                    },
                )

                CinemaIconCircle(
                    onClick = {
                        hudInteractionTick++
                        haptics.perform(HapticEvent.SEGMENT_TICK)
                        playerSession?.skipToNext()
                    },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color(0xFFF2F6FF),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CinemaIconCircle(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x5A0A1020))
                .border(1.dp, Color(0x28FFFFFF), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun CinemaTextCircle(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x5A0A1020))
                .border(1.dp, Color(0x28FFFFFF), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color(0xFFF2F6FF),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
