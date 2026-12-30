package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.suro.SuroPassGate
import com.metrolist.shared.ui.theme.suroPressScale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SuroPlayerMode(val label: String) {
    MODERN("Modern"),
    VINTAGE("Vintage"),
    CASSETTE("Cassette"),
}

object SuroPlayerModeStore {
    private val _mode = MutableStateFlow(SuroPlayerMode.MODERN)
    val mode: StateFlow<SuroPlayerMode> = _mode.asStateFlow()

    fun setMode(mode: SuroPlayerMode) {
        _mode.value = mode
    }
}

@Composable
fun SuroPlayerModePill(
    mode: SuroPlayerMode,
    onSelect: (SuroPlayerMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberMetrolistHaptics()
    val hasPassAccess by SuroPassGate.hasPassAccess.collectAsState()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = SuroColors.SurfaceGlass,
        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.8f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SuroPlayerMode.entries.forEach { entry ->
                val selected = entry == mode
                val interactionSource = remember { MutableInteractionSource() }
                val bg by animateColorAsState(
                    targetValue = if (selected) SuroColors.SurfaceRaised else Color.Transparent,
                    animationSpec = SuroMotion.microSpec(),
                    label = "suroModeBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                    animationSpec = SuroMotion.microSpec(),
                    label = "suroModeFg",
                )
                Row(
                    modifier =
                        Modifier
                            .suroPressScale(interactionSource)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    haptics.perform(HapticEvent.PRESS)
                                    val gatedFeature =
                                        when (entry) {
                                            SuroPlayerMode.MODERN -> null
                                            SuroPlayerMode.VINTAGE -> SuroGatedFeature.STAGE_VINTAGE
                                            SuroPlayerMode.CASSETTE -> SuroGatedFeature.STAGE_CASSETTE
                                        }
                                    if (gatedFeature == null || SuroPassGate.requireAccess(gatedFeature)) {
                                        onSelect(entry)
                                    }
                                },
                            ).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selected) {
                        Box(
                            modifier =
                                Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(SuroColors.Accent),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    val locked = entry != SuroPlayerMode.MODERN && !hasPassAccess
                    Text(
                        text = if (locked) "${entry.label} ✦" else entry.label,
                        color = fg,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                letterSpacing = 0.3.sp,
                            ),
                    )
                }
            }
        }
    }
}

/**
 * 60fps Vintage Vinyl Turntable stage with realistic spin-up (~0.45s) & coast-down (~0.65s) inertia,
 * platter ambient occlusion shadow, and pivoting brushed-brass tonearm with soft cast shadow.
 */
@Composable
fun SuroVinylStage(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    trackTitle: String = "Now Playing",
    artistName: String = "Suro Music",
    positionFlow: StateFlow<Long>? = null,
    durationMs: Long = 0L,
    onSeekToMs: ((Long) -> Unit)? = null,
    artworkContent: @Composable () -> Unit,
) {
    SuroV3PlayerHooks.vinylStageRenderer?.let { renderer ->
        val posMs = positionFlow?.collectAsState()?.value ?: 0L
        val progress = if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        renderer(
            isPlaying,
            trackTitle,
            artistName,
            progress,
            { frac -> if (durationMs > 0L) onSeekToMs?.invoke((frac.coerceIn(0f, 1f) * durationMs).toLong()) },
            modifier,
        )
        return
    }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var angularVelocity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        val targetVelocity = if (isPlaying) 22f else 0f
        var lastNanos = 0L
        while (true) {
            if (!isPlaying && angularVelocity < 0.08f) {
                angularVelocity = 0f
                break
            }
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    // Smooth ~0.45s spin-up and ~0.65s coast-down inertia
                    val rate = if (isPlaying) 5.2f else 3.4f
                    angularVelocity += (targetVelocity - angularVelocity) * (deltaSec * rate).coerceAtMost(1f)
                    rotationDeg = (rotationDeg + deltaSec * angularVelocity) % 360f
                }
                lastNanos = now
            }
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 22f else 0f,
        animationSpec = SuroMotion.sheetSpec(),
        label = "suroTonearmAngle",
    )

    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(SuroColors.SurfaceRaised.copy(alpha = 0.58f), SuroColors.Background),
                    ),
                ).border(1.dp, SuroColors.Divider.copy(alpha = 0.72f), RoundedCornerShape(28.dp))
                .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Platter ambient occlusion contact shadow
        Canvas(modifier = Modifier.fillMaxSize(0.95f)) {
            val r = size.minDimension / 2f
            drawCircle(
                brush =
                    Brush.radialGradient(
                        0.72f to Color(0x99020504),
                        0.92f to Color(0x55020504),
                        1.0f to Color.Transparent,
                        center = Offset(center.x + 2.dp.toPx(), center.y + 5.dp.toPx()),
                        radius = r,
                    ),
                radius = r,
                center = Offset(center.x + 2.dp.toPx(), center.y + 5.dp.toPx()),
            )
        }

        // Spinning Vinyl Platter + Grooves + Center Artwork Label
        Box(
            modifier =
                Modifier
                    .fillMaxSize(0.92f)
                    .graphicsLayer { rotationZ = rotationDeg },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = center

                // Base vinyl disc
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1A221E), Color(0xFF0B100E), Color(0xFF141B17)),
                            center = c,
                            radius = r,
                        ),
                    radius = r,
                    center = c,
                )

                // Outer metallic bevel rim
                drawCircle(
                    color = SuroColors.Divider.copy(alpha = 0.88f),
                    radius = r - 1.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Etched concentric vinyl grooves
                val grooveCount = 12
                for (i in 1..grooveCount) {
                    val frac = 0.44f + (i.toFloat() / grooveCount) * 0.50f
                    drawCircle(
                        color =
                            if (i % 3 == 0) {
                                SuroColors.Accent.copy(alpha = 0.12f)
                            } else {
                                Color.White.copy(alpha = 0.05f)
                            },
                        radius = r * frac,
                        center = c,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                }

                // Specular diagonal vinyl sheen
                drawArc(
                    brush =
                        Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.08f to SuroColors.GoldLight.copy(alpha = 0.16f),
                            0.18f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.58f to SuroColors.Accent.copy(alpha = 0.13f),
                            0.68f to Color.Transparent,
                            1.0f to Color.Transparent,
                        ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(c.x - r * 0.96f, c.y - r * 0.96f),
                    size = Size(r * 1.92f, r * 1.92f),
                )
            }

            // Circular Center Artwork Label
            Box(
                modifier =
                    Modifier
                        .fillMaxSize(0.46f)
                        .clip(CircleShape)
                        .border(2.dp, SuroColors.Brass.copy(alpha = 0.88f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                artworkContent()
                // Center Spindle Hole
                Box(
                    modifier =
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(SuroColors.Background)
                            .border(1.5.dp, SuroColors.GoldLight.copy(alpha = 0.85f), CircleShape),
                )
            }
        }

        // Pivoting Brushed-Brass Tonearm (top-right corner) with soft cast shadow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.86f, size.height * 0.14f)
            val armLength = size.minDimension * 0.44f
            val elbow = Offset(pivot.x - 4.dp.toPx(), pivot.y + armLength * 0.72f)
            val tip = Offset(pivot.x - 24.dp.toPx(), pivot.y + armLength)

            // Soft rotating tonearm shadow
            rotate(degrees = tonearmAngle, pivot = pivot) {
                val shadowOffset = Offset(4.dp.toPx(), 6.dp.toPx())
                drawLine(
                    color = Color(0x66000000),
                    start = pivot + shadowOffset,
                    end = elbow + shadowOffset,
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(0x55000000),
                    start = elbow + shadowOffset,
                    end = tip + shadowOffset,
                    strokeWidth = 4.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Tonearm pivot base
            drawCircle(
                color = SuroColors.SurfaceRaised,
                radius = 15.dp.toPx(),
                center = pivot,
            )
            drawCircle(
                color = SuroColors.Brass.copy(alpha = 0.92f),
                radius = 15.dp.toPx(),
                center = pivot,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            drawCircle(
                color = SuroColors.Copper,
                radius = 6.dp.toPx(),
                center = pivot,
            )

            rotate(degrees = tonearmAngle, pivot = pivot) {
                // Counterweight behind pivot
                drawLine(
                    color = SuroColors.Copper,
                    start = Offset(pivot.x, pivot.y - 12.dp.toPx()),
                    end = Offset(pivot.x, pivot.y - 3.dp.toPx()),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Metallic brushed-brass shaft gradient
                val shaftBrush =
                    Brush.linearGradient(
                        colors = listOf(SuroColors.Copper, SuroColors.Brass, SuroColors.GoldLight),
                        start = pivot,
                        end = tip,
                    )
                drawLine(
                    brush = shaftBrush,
                    start = pivot,
                    end = elbow,
                    strokeWidth = 3.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    brush = shaftBrush,
                    start = elbow,
                    end = tip,
                    strokeWidth = 3.1.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Headshell cartridge + gold stylus sheen
                drawRoundRect(
                    color = SuroColors.Copper,
                    topLeft = Offset(tip.x - 6.dp.toPx(), tip.y - 3.dp.toPx()),
                    size = Size(12.dp.toPx(), 16.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
                drawCircle(
                    color = SuroColors.GoldLight,
                    radius = 2.4.dp.toPx(),
                    center = Offset(tip.x, tip.y + 11.dp.toPx()),
                )
            }
        }
    }
}

/**
 * Obsidian & Brushed-Brass Audiophile Cassette Deck stage with dual synchronized
 * inertia-driven reels, frosted album-art tape window, and warm brass studio typography.
 */
@Composable
fun SuroCassetteStage(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    trackTitle: String = "Now Playing",
    artistName: String = "Suro Music",
    positionFlow: StateFlow<Long>? = null,
    durationMs: Long = 0L,
    onSeekToMs: ((Long) -> Unit)? = null,
    artworkContent: @Composable () -> Unit,
) {
    SuroV3PlayerHooks.cassetteStageRenderer?.let { renderer ->
        val posMs = positionFlow?.collectAsState()?.value ?: 0L
        val progress = if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        renderer(
            isPlaying,
            trackTitle,
            artistName,
            progress,
            { frac -> if (durationMs > 0L) onSeekToMs?.invoke((frac.coerceIn(0f, 1f) * durationMs).toLong()) },
            modifier,
        )
        return
    }
    var reelAngle by remember { mutableFloatStateOf(0f) }
    var reelVelocity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        val targetVelocity = if (isPlaying) 64f else 0f
        var lastNanos = 0L
        while (true) {
            if (!isPlaying && reelVelocity < 0.2f) {
                reelVelocity = 0f
                break
            }
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val rate = if (isPlaying) 5.6f else 3.8f
                    reelVelocity += (targetVelocity - reelVelocity) * (deltaSec * rate).coerceAtMost(1f)
                    reelAngle = (reelAngle + deltaSec * reelVelocity) % 360f
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1A251F), SuroColors.Background, Color(0xFF131915)),
                    ),
                ).border(1.dp, SuroColors.Divider.copy(alpha = 0.78f), RoundedCornerShape(28.dp))
                .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Outer Cassette Shell
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.42f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF202D26), Color(0xFF121A16), Color(0xFF1A221C)),
                        ),
                    ).border(1.5.dp, SuroColors.Brass.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Brushed-Brass Label Strip
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    SuroColors.Brass.copy(alpha = 0.24f),
                                    SuroColors.GoldLight.copy(alpha = 0.14f),
                                    SuroColors.Copper.copy(alpha = 0.22f),
                                ),
                            ),
                        ).border(0.8.dp, SuroColors.GoldLight.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SIDE A  •  SURO HI-RES",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = SuroColors.GoldLight,
                )
                Text(
                    text = if (isPlaying) "● PLAY" else "II PAUSE",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                    color = if (isPlaying) SuroColors.Accent else SuroColors.TextSecondary,
                )
            }

            // Center Frosted Tape Window with Album Art + Twin Rotating Reels
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A0F0D))
                        .border(1.dp, SuroColors.Divider.copy(alpha = 0.85f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                // Soft frosted artwork backdrop inside tape window
                Box(modifier = Modifier.fillMaxSize().alpha(0.36f)) {
                    artworkContent()
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x660B100E),
                                        Color(0x330B100E),
                                        Color(0x880B100E),
                                    ),
                                ),
                            ),
                )

                // Twin Synchronized Rotating Brass-Toothed Tape Reels
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val leftCenter = Offset(size.width * 0.28f, size.height * 0.5f)
                    val rightCenter = Offset(size.width * 0.72f, size.height * 0.5f)
                    val reelRadius = size.minDimension * 0.34f
                    val hubRadius = reelRadius * 0.44f

                    // Magnetic tape bridge between reels
                    drawLine(
                        color = Color(0xAA2E241C),
                        start = Offset(leftCenter.x, leftCenter.y + reelRadius * 0.75f),
                        end = Offset(rightCenter.x, rightCenter.y + reelRadius * 0.75f),
                        strokeWidth = 2.2.dp.toPx(),
                    )

                    listOf(leftCenter to 1.0f, rightCenter to 0.86f).forEach { (centerPt, spoolScale) ->
                        // Dark tape pack around reel
                        drawCircle(
                            color = Color(0xDD171310),
                            radius = reelRadius * spoolScale,
                            center = centerPt,
                        )
                        drawCircle(
                            color = SuroColors.Brass.copy(alpha = 0.42f),
                            radius = reelRadius * spoolScale,
                            center = centerPt,
                            style = Stroke(width = 1.2.dp.toPx()),
                        )

                        // Rotating brass hub + 6 sprocket teeth
                        rotate(degrees = reelAngle, pivot = centerPt) {
                            drawCircle(
                                color = SuroColors.SurfaceRaised,
                                radius = hubRadius,
                                center = centerPt,
                            )
                            drawCircle(
                                color = SuroColors.GoldLight.copy(alpha = 0.9f),
                                radius = hubRadius,
                                center = centerPt,
                                style = Stroke(width = 1.6.dp.toPx()),
                            )
                            for (tooth in 0 until 6) {
                                val rad = (tooth * 60.0) * PI / 180.0
                                val start =
                                    Offset(
                                        centerPt.x + (cos(rad) * (hubRadius * 0.36f)).toFloat(),
                                        centerPt.y + (sin(rad) * (hubRadius * 0.36f)).toFloat(),
                                    )
                                val end =
                                    Offset(
                                        centerPt.x + (cos(rad) * (hubRadius * 0.92f)).toFloat(),
                                        centerPt.y + (sin(rad) * (hubRadius * 0.92f)).toFloat(),
                                    )
                                drawLine(
                                    color = SuroColors.Brass,
                                    start = start,
                                    end = end,
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                            drawCircle(
                                color = Color(0xFF0B100E),
                                radius = hubRadius * 0.32f,
                                center = centerPt,
                            )
                        }
                    }
                }
            }

            // Bottom Capstan Trapezoid Bridge
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth(0.68f)
                        .height(18.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(Color(0xFF0E1411))
                        .border(
                            0.8.dp,
                            SuroColors.Divider.copy(alpha = 0.7f),
                            RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                        ),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(SuroColors.Brass.copy(alpha = 0.75f)))
                Box(Modifier.size(width = 24.dp, height = 3.dp).clip(CircleShape).background(SuroColors.Divider))
                Box(Modifier.size(5.dp).clip(CircleShape).background(SuroColors.Brass.copy(alpha = 0.75f)))
            }
        }
    }
}
