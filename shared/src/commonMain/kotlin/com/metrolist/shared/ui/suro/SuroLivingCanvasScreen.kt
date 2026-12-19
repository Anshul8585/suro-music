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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontFamily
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
import com.metrolist.shared.ui.suro.SuroArchetypeRenderer.drawArchetypeWorld
import com.metrolist.shared.ui.suro.SuroLyricArtDirector.drawInvisiblePenLyric
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class SuroArchetypeSnapshot(
    val baked: SuroBakedArchetypeScene,
    val blueprint: SuroSceneBlueprint,
    val timeSec: Float,
    val worldField: SuroWorldField,
    val choreography: SuroActiveChoreography,
)

/**
 * Suro — Living Story Canvas V3 (v14.1.6 — Phases 1, 2 & 3, 100% Pure KMP Android + iOS).
 *
 * - Phase 1: 6 Independent Scene Archetypes with Full-Song Scene Lock (never flips on 1 keyword).
 * - Phase 2: Context-Aware Lyric Choreography (8 semantic groups, confidence gating, 2.8s cooldown)
 *            + deterministic seek-safe Visual Event Memory.
 * - Phase 3: Unified Playback Clock (`T_lyrics = T_player + O_track + O_user`), per-song LRU-200
 *            Preferences sync offset (`±100ms` tap / `±20ms` long-press / Reset), and Hidden Sync
 *            Diagnostics (5 taps on song title within 1.8s; auto-hides on exit).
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
    val isBuffering =
        if (playerSession != null) {
            playerSession.isPlaybackLoading.collectAsState().value
        } else {
            false
        }
    val playbackSpeed =
        if (playerSession != null) {
            playerSession.playbackSpeedFlow.collectAsState().value.coerceIn(0.25f, 3.0f)
        } else {
            1.0f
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

    val performanceGovernor = remember { AdaptivePerformanceGovernor() }
    val eventDirector = remember { EmotionalEventDirector() }
    var qualityTier by remember {
        mutableStateOf(if (isPowerSaveMode) SuroQualityTier.CONSERVATIVE else SuroQualityTier.HIGH)
    }

    // Auto-load synced lyrics when opening Living Story Canvas
    LaunchedEffect(currentSongModel?.id) {
        if (currentSongModel != null && uiState.lyrics.isEmpty() && !uiState.isLyricsLoading) {
            playerViewModel.loadLyrics(currentSongModel)
        }
    }

    val lyrics = uiState.lyrics

    // Phase 1: Full-Song Scene Lock Blueprint across 6 independent visual worlds
    val blueprint =
        remember(songId, songTitle, songArtist, lyrics.size, uiState.dominantColor) {
            SuroSceneDirector.buildSceneBlueprint(
                songId = songId,
                title = songTitle,
                artist = songArtist,
                lyrics = lyrics,
                dominantColor = uiState.dominantColor,
                gradientColors = uiState.gradientColors,
            )
        }

    // Phase 2: Precompute seek-safe Lyric Choreography Timeline
    val choreographyTimeline =
        remember(blueprint.songKey, lyrics) {
            SuroLyricChoreographer.precomputeTimeline(lyrics)
        }
    val sectionSpans =
        remember(blueprint.songKey, lyrics, durationMs) {
            SuroSongTimelineResolver.resolve(lyrics, durationMs)
        }

    // Phase 3: Per-song user offset (O_user) stored strictly separate from built-in LRC O_track
    var userOffsetMs by remember(blueprint.songKey) {
        mutableLongStateOf(SuroSyncOffsetStore.getUserOffsetMs(blueprint.songKey))
    }
    val trackOffsetMs = uiState.lyricsOffsetMs.toLong()

    // Hidden Sync Diagnostics (5 taps on song title within 1.8s; auto-hides on screen exit)
    val fiveTapGate = remember { SuroFiveTapGate(requiredTaps = 5, windowMs = 1_800L) }
    var showDiagnostics by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            showDiagnostics = false
            fiveTapGate.reset()
        }
    }

    // Song-to-Song 1.2s Veil Crossfade + Off-Main-Thread Pre-Baking
    var bakedScene by remember { mutableStateOf<SuroBakedArchetypeScene?>(null) }
    var activeBakedBlueprint by remember { mutableStateOf<SuroSceneBlueprint?>(null) }
    var outgoingSnapshot by remember { mutableStateOf<SuroArchetypeSnapshot?>(null) }
    val crossfadeProgress = remember { Animatable(1f) }

    // Phase 3: Authoritative Unified Playback Clock (<= 35ms drift snap, instant seek/pause response)
    var smoothPosMs by remember(songId) { mutableLongStateOf(playerSession?.currentPositionMs() ?: 0L) }
    var rawPlayerPosMs by remember(songId) { mutableLongStateOf(playerSession?.currentPositionMs() ?: 0L) }
    var monotonicClockMs by remember { mutableLongStateOf(0L) }
    var liveFps by remember { mutableIntStateOf(60) }
    var liveFrameTimeMs by remember { mutableFloatStateOf(16.6f) }
    var slowFrames by remember(songId) { mutableIntStateOf(0) }

    LaunchedEffect(playerSession, isPlaying, isBuffering, playbackSpeed, songId, isScreenResumed, isPowerSaveMode) {
        if (!isScreenResumed) return@LaunchedEffect
        var lastFrameNs = 0L
        var lastRawPolled = playerSession?.currentPositionMs() ?: smoothPosMs
        var frameToggle = false
        var fpsWindowStartNs = 0L
        var fpsFrameCount = 0

        while (isScreenResumed) {
            withFrameNanos { frameNs ->
                monotonicClockMs = frameNs / 1_000_000L
                if (lastFrameNs == 0L) {
                    lastFrameNs = frameNs
                    fpsWindowStartNs = frameNs
                    val nowPlayer = playerSession?.currentPositionMs() ?: smoothPosMs
                    rawPlayerPosMs = nowPlayer
                    smoothPosMs = nowPlayer
                    lastRawPolled = nowPlayer
                } else {
                    val rawDeltaMs = (frameNs - lastFrameNs) / 1_000_000f
                    if (rawDeltaMs > 28f && !isPowerSaveMode) {
                        slowFrames++
                    }
                    liveFrameTimeMs = liveFrameTimeMs * 0.85f + rawDeltaMs.coerceIn(4f, 120f) * 0.15f
                    val nextTier = performanceGovernor.observeFrame(rawDeltaMs, isPowerSaveMode)
                    if (nextTier != qualityTier) {
                        qualityTier = nextTier
                    }
                    fpsFrameCount++
                    val windowElapsedNs = frameNs - fpsWindowStartNs
                    if (windowElapsedNs >= 500_000_000L) {
                        liveFps = ((fpsFrameCount * 1_000_000_000.0) / windowElapsedNs).roundToInt().coerceIn(1, 120)
                        fpsFrameCount = 0
                        fpsWindowStartNs = frameNs
                    }

                    val deltaMs = ((frameNs - lastFrameNs) / 1_000_000L).coerceIn(0L, 64L)
                    lastFrameNs = frameNs
                    frameToggle = !frameToggle

                    val actual = playerSession?.currentPositionMs()
                    if (actual != null) {
                        rawPlayerPosMs = actual
                        val jumped = abs(actual - lastRawPolled) > 300L
                        val drift = abs(actual - smoothPosMs)
                        if (!isPlaying || isBuffering) {
                            smoothPosMs = actual
                        } else if (jumped || drift > 35L) {
                            // Authoritative snap on seek, resume, buffering recovery, or >35ms drift
                            smoothPosMs = actual
                        } else if (!isPowerSaveMode || frameToggle) {
                            val stepMs = ((if (isPowerSaveMode) deltaMs * 2L else deltaMs) * playbackSpeed).toLong()
                            smoothPosMs += stepMs
                        }
                        lastRawPolled = actual
                    } else if (isPlaying && (!isPowerSaveMode || frameToggle)) {
                        smoothPosMs += if (isPowerSaveMode) deltaMs * 2L else deltaMs
                    }
                }
            }
        }
    }

    // Authoritative formula: T_lyrics = T_player + O_track + O_user
    val correctedPosMs = (smoothPosMs + trackOffsetMs + userOffsetMs).coerceAtLeast(0L)
    val timeSec = correctedPosMs / 1000f

    val activeLyricIndex =
        remember(lyrics, correctedPosMs) {
            SuroLyricArtDirector.findActiveLyricIndex(lyrics, correctedPosMs)
        }
    val activeLyricText =
        if (activeLyricIndex in lyrics.indices) {
            SuroLyricArtDirector.preferredLineText(lyrics[activeLyricIndex])
        } else {
            ""
        }
    val nextLyricTimestampMs =
        if (activeLyricIndex + 1 in lyrics.indices) {
            lyrics[activeLyricIndex + 1].time
        } else {
            null
        }

    // Deterministic seek-safe choreography + visual memory evaluation
    val activeChoreography =
        remember(choreographyTimeline, correctedPosMs / 40L) {
            choreographyTimeline.evaluateAt(correctedPosMs)
        }
    val directedState =
        remember(sectionSpans, activeChoreography, blueprint.emotion, correctedPosMs / 50L) {
            eventDirector.evaluate(
                correctedPosMs = correctedPosMs,
                durationMs = durationMs,
                spans = sectionSpans,
                choreography = activeChoreography,
                emotion = blueprint.emotion,
            )
        }
    val latestChoreography by rememberUpdatedState(activeChoreography)
    val latestWorldField by rememberUpdatedState(directedState.field)
    val latestTimeSec by rememberUpdatedState(timeSec)

    LaunchedEffect(blueprint.blueprintKey) {
        val prevBaked = bakedScene
        val prevBp = activeBakedBlueprint
        if (prevBaked != null && prevBp != null && prevBp.blueprintKey != blueprint.blueprintKey) {
            outgoingSnapshot = SuroArchetypeSnapshot(prevBaked, prevBp, latestTimeSec, latestWorldField, latestChoreography)
            crossfadeProgress.snapTo(0f)
        }
        val result = withContext(Dispatchers.Default) { SuroArchetypeBaker.bakeScene(blueprint) }
        bakedScene = result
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
    val worldWhisperText = blueprint.whisperLabel
    LaunchedEffect(blueprint.blueprintKey) {
        showWorldWhisper = true
        delay(2_500L)
        showWorldWhisper = false
    }

    // Brief translucent seek/sync whisper indicator
    var seekWhisperText by remember { mutableStateOf<String?>(null) }
    var seekWhisperTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(seekWhisperTick) {
        if (seekWhisperTick > 0L) {
            delay(750L)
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

    fun adjustUserOffset(deltaMs: Long) {
        hudInteractionTick++
        haptics.perform(HapticEvent.SEGMENT_TICK)
        val updated = SuroSyncOffsetStore.setUserOffsetMs(blueprint.songKey, userOffsetMs + deltaMs)
        userOffsetMs = updated
        seekWhisperText = "Sync ${SuroSyncOffsetStore.formatOffsetLabel(updated)}"
        seekWhisperTick++
    }

    fun resetUserOffset() {
        hudInteractionTick++
        haptics.perform(HapticEvent.CONFIRM)
        userOffsetMs = SuroSyncOffsetStore.setUserOffsetMs(blueprint.songKey, 0L)
        seekWhisperText = "Sync 0ms"
        seekWhisperTick++
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF040711)),
    ) {
        // Full-Screen 60fps 6-Archetype Living World + Choreographed Events + Invisible Pen Lyrics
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
                                val nowSec = latestTimeSec

                                haptics.perform(HapticEvent.SEGMENT_TICK)

                                if (tap.y < h * 0.14f || tap.y > h * 0.85f) {
                                    showHud = true
                                    hudInteractionTick++
                                }

                                // Zone-Aware Touch adapted to the active archetype
                                if (tap.y >= h * 0.64f) {
                                    touchRipples.add(SuroTouchRipple(tap.x / w, tap.y / h, nowSec))
                                    if (touchRipples.size > 10) touchRipples.removeAt(0)
                                } else {
                                    repeat(9) { idx ->
                                        val ang = (2.0 * PI * idx / 9.0).toFloat()
                                        val spd = 22f + Random.nextFloat() * 36f
                                        touchSparks.add(
                                            SuroTouchSpark(
                                                x = tap.x,
                                                y = tap.y,
                                                vx = cos(ang) * spd,
                                                vy = sin(ang) * spd,
                                                gravity = 6f,
                                                size = 2.2f + Random.nextFloat() * 2.2f,
                                                createdAtSec = nowSec,
                                                color = if (idx % 2 == 0) blueprint.palette.cloudRim else blueprint.palette.warmAccent,
                                                isStar = true,
                                            ),
                                        )
                                    }
                                    while (touchSparks.size > 48) {
                                        touchSparks.removeAt(0)
                                    }
                                }
                            },
                        )
                    },
        ) {
            val transition = crossfadeProgress.value
            val prevSnap = outgoingSnapshot
            val currentBaked = bakedScene
            val drawOutgoing = prevSnap != null && transition < 0.52f

            if (drawOutgoing && prevSnap != null) {
                drawArchetypeWorld(
                    baked = prevSnap.baked,
                    blueprint = prevSnap.blueprint,
                    timeSec = prevSnap.timeSec,
                    worldField = prevSnap.worldField,
                    choreography = prevSnap.choreography,
                    ripples = emptyList(),
                    sparks = emptyList(),
                    qualityTier = qualityTier,
                )
            } else if (currentBaked != null) {
                drawArchetypeWorld(
                    baked = currentBaked,
                    blueprint = blueprint,
                    timeSec = timeSec,
                    worldField = directedState.field,
                    choreography = activeChoreography,
                    ripples = touchRipples,
                    sparks = touchSparks,
                    qualityTier = qualityTier,
                )
            }

            // Soft veil dissolve peak during song-to-song crossfade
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
                choreography = activeChoreography,
                timeSec = timeSec,
                lyrics = lyrics,
                activeIndex = activeLyricIndex,
                effectivePosMs = correctedPosMs,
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

        // Brief Double-Tap Seek / Sync Whisper Indicator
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

        // Developer-Only Hidden Sync Diagnostics Overlay (5 taps on song title within 1.8s)
        AnimatedVisibility(
            visible = showDiagnostics,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 14.dp, top = 76.dp, end = 14.dp),
        ) {
            val diag =
                SuroSyncDiagnosticsSnapshot(
                    playerPositionMs = rawPlayerPosMs,
                    trackOffsetMs = trackOffsetMs,
                    userOffsetMs = userOffsetMs,
                    correctedPositionMs = correctedPosMs,
                    activeLyricIndex = activeLyricIndex,
                    activeLyricPreview = activeLyricText.take(36),
                    nextLyricTimestampMs = nextLyricTimestampMs,
                    activeEventLabel = activeChoreography.primary.label,
                    sceneArchetypeLabel = blueprint.archetype.displayTitle,
                    sectionLabel = directedState.section.label,
                    qualityTierLabel = qualityTier.label,
                    fps = liveFps,
                    frameTimeMs = liveFrameTimeMs,
                    slowFrames = slowFrames,
                )
            SyncDiagnosticsCard(
                snapshot = diag,
                onDismiss = { showDiagnostics = false },
            )
        }

        // Minimal Auto-Fading Top Bar (Back + Song Title [5-tap diagnostics] + 1-Tap Memory Card Share)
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

                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        hudInteractionTick++
                                        if (fiveTapGate.registerTap(monotonicClockMs)) {
                                            haptics.perform(HapticEvent.CONFIRM)
                                            showDiagnostics = !showDiagnostics
                                        }
                                    },
                                )
                            },
                ) {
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
                            .clickable(enabled = !isExportingCard && bakedScene != null) {
                                val currentBaked = bakedScene ?: return@clickable
                                hudInteractionTick++
                                haptics.perform(HapticEvent.CONFIRM)
                                isExportingCard = true
                                coroutineScope.launch {
                                    runCatching {
                                        SuroMemoryCardExporter.exportAndShare(
                                            textMeasurer = exportTextMeasurer,
                                            baked = currentBaked,
                                            blueprint = blueprint,
                                            timeSec = latestTimeSec,
                                            worldField = latestWorldField,
                                            choreography = latestChoreography,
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

        // Minimal Auto-Fading Bottom Playback Controls + Compact Fine Sync Strip
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(tween(350)),
            exit = fadeOut(tween(500)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xB303060E)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Phase 3 Compact Fine Sync Strip (Tap ±100ms, Long-Press ±20ms, Tap Pill to Reset)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SyncNudgePill(
                        label = "-100ms",
                        onTap = { adjustUserOffset(-100L) },
                        onLongPress = { adjustUserOffset(-20L) },
                    )
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x5A0A1020))
                                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(50))
                                .clickable { resetUserOffset() }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        val label =
                            if (userOffsetMs == 0L) {
                                "Sync 0ms"
                            } else {
                                "Sync ${SuroSyncOffsetStore.formatOffsetLabel(userOffsetMs)} · Reset"
                            }
                        Text(
                            text = label,
                            color = Color(0xDCE6F0FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    SyncNudgePill(
                        label = "+100ms",
                        onTap = { adjustUserOffset(100L) },
                        onLongPress = { adjustUserOffset(20L) },
                    )
                }

                Row(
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
}

@Composable
private fun SyncNudgePill(
    label: String,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x5A0A1020))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(50))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { latestOnTap() },
                        onLongPress = { latestOnLongPress() },
                    )
                }
                .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = Color(0xFFF2F6FF),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SyncDiagnosticsCard(
    snapshot: SuroSyncDiagnosticsSnapshot,
    onDismiss: () -> Unit,
) {
    val frameMsRounded = (snapshot.frameTimeMs * 10f).roundToInt() / 10f
    Column(
        modifier =
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xCC060A14))
                .border(1.dp, Color(0x3888C0FF), RoundedCornerShape(12.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "SURO SYNC DIAGNOSTICS (tap to hide)",
            color = Color(0xFF9AC8FF),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = "Scene: ${snapshot.sceneArchetypeLabel} (${snapshot.sectionLabel}) | Event: ${snapshot.activeEventLabel}",
            color = Color(0xFFE6F0FF),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = "Player: ${snapshot.playerPositionMs}ms | O_track: ${snapshot.trackOffsetMs}ms | O_user: ${snapshot.userOffsetMs}ms",
            color = Color(0xFFE6F0FF),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = "T_lyrics: ${snapshot.correctedPositionMs}ms | Next: ${snapshot.nextLyricTimestampMs ?: "-"}ms",
            color = Color(0xFFE6F0FF),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = "Lyric [#${snapshot.activeLyricIndex}]: ${snapshot.activeLyricPreview.ifBlank { "-" }}",
            color = Color(0xFFFFE4B5),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Perf: ${snapshot.fps} FPS | ${frameMsRounded}ms | Slow>28ms: ${snapshot.slowFrames} | Tier: ${snapshot.qualityTierLabel}",
            color = Color(0xFFA6F2C2),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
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
