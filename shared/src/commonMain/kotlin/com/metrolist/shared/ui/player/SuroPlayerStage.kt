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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroPressScale

enum class SuroPlayerMode(val label: String) {
    MODERN("Modern"),
    VINTAGE("Vintage"),
    CLASSIC("Classic"),
}

@Composable
fun SuroPlayerModePill(
    mode: SuroPlayerMode,
    onSelect: (SuroPlayerMode) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                                onClick = { onSelect(entry) },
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
                    Text(
                        text = entry.label,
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
 * 60fps Vintage Vinyl Turntable stage with smooth pause-in-place platter spin
 * and a pivoting brushed-brass tonearm.
 */
@Composable
fun SuroVinylStage(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    artworkContent: @Composable () -> Unit,
) {
    var rotationDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val deltaSec = (now - lastNanos) / 1_000_000_000f
                    // ~20 deg/sec for calm, studio turntable rotation
                    rotationDeg = (rotationDeg + deltaSec * 20f) % 360f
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
                        colors = listOf(SuroColors.SurfaceRaised.copy(alpha = 0.55f), SuroColors.Background),
                    ),
                ).border(1.dp, SuroColors.Divider.copy(alpha = 0.72f), RoundedCornerShape(28.dp))
                .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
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
                    color = SuroColors.Divider.copy(alpha = 0.85f),
                    radius = r - 1.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Etched concentric vinyl grooves
                val grooveCount = 11
                for (i in 1..grooveCount) {
                    val frac = 0.44f + (i.toFloat() / grooveCount) * 0.50f
                    drawCircle(
                        color =
                            if (i % 3 == 0) {
                                SuroColors.Accent.copy(alpha = 0.11f)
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
                            0.08f to SuroColors.GoldLight.copy(alpha = 0.14f),
                            0.18f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.58f to SuroColors.Accent.copy(alpha = 0.12f),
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
                        .border(2.dp, SuroColors.Brass.copy(alpha = 0.85f), CircleShape),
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
                            .border(1.5.dp, SuroColors.GoldLight.copy(alpha = 0.8f), CircleShape),
                )
            }
        }

        // Pivoting Brushed-Brass Tonearm (top-right corner)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.86f, size.height * 0.14f)
            val armLength = size.minDimension * 0.44f

            // Tonearm pivot base
            drawCircle(
                color = SuroColors.SurfaceRaised,
                radius = 15.dp.toPx(),
                center = pivot,
            )
            drawCircle(
                color = SuroColors.Brass.copy(alpha = 0.9f),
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

                // Brushed brass main arm
                val elbow = Offset(pivot.x - 4.dp.toPx(), pivot.y + armLength * 0.72f)
                val tip = Offset(pivot.x - 24.dp.toPx(), pivot.y + armLength)

                drawLine(
                    color = SuroColors.Brass,
                    start = pivot,
                    end = elbow,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = SuroColors.GoldLight,
                    start = elbow,
                    end = tip,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Headshell cartridge
                drawRoundRect(
                    color = SuroColors.Copper,
                    topLeft = Offset(tip.x - 6.dp.toPx(), tip.y - 3.dp.toPx()),
                    size = Size(12.dp.toPx(), 16.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
                drawCircle(
                    color = SuroColors.GoldLight,
                    radius = 2.dp.toPx(),
                    center = Offset(tip.x, tip.y + 11.dp.toPx()),
                )
            }
        }
    }
}
