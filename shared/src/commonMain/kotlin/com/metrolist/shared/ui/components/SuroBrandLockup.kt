package com.metrolist.shared.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.SuroColors

internal data class SuroCubic(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val x3: Float,
    val y3: Float,
)

internal val SURO_S_CURVES =
    listOf(
        SuroCubic(46f, -56f, 24f, -78f, -36f, -74f, -45f, -40f),
        SuroCubic(-45f, -40f, -53f, -11f, -16f, -3f, 8f, 5f),
        SuroCubic(8f, 5f, 43f, 16f, 53f, 44f, 32f, 65f),
        SuroCubic(32f, 65f, 10f, 86f, -35f, 74f, -49f, 47f),
    )

internal val SURO_S_SAMPLES: List<Pair<Float, Float>> =
    buildList {
        SURO_S_CURVES.forEachIndexed { segIndex, seg ->
            for (i in 0..36) {
                if (segIndex > 0 && i == 0) continue
                val t = i / 36f
                val u = 1f - t
                val x = u * u * u * seg.x0 + 3f * u * u * t * seg.x1 + 3f * u * t * t * seg.x2 + t * t * t * seg.x3
                val y = u * u * u * seg.y0 + 3f * u * u * t * seg.y1 + 3f * u * t * t * seg.y2 + t * t * t * seg.y3
                add(x to y)
            }
        }
    }

/**
 * Draws the sculpted Suro Obsidian Olive medallion + Warm Brass rim + Gold-to-Sage S emblem.
 * Shared across Home TopBar (`SuroBrandLockup`) and the native 60fps launch choreography.
 */
fun DrawScope.drawSuroMedallion(
    center: Offset,
    radius: Float,
    forgeProgress: Float = 1f,
    shimmerShift: Float = 0f,
    alpha: Float = 1f,
) {
    if (alpha <= 0.002f || radius <= 1f) return

    drawCircle(
        brush =
            Brush.radialGradient(
                colorStops =
                    arrayOf(
                        0.0f to Color(0xFF223B32),
                        0.68f to Color(0xFF141D18),
                        1.0f to SuroColors.Background,
                    ),
                center = Offset(center.x - radius * 0.24f, center.y - radius * 0.24f),
                radius = radius * 1.05f,
            ),
        radius = radius,
        center = center,
        alpha = 0.98f * alpha,
    )

    drawCircle(
        color = SuroColors.Brass.copy(alpha = 0.74f * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.042f).coerceAtLeast(1.1f)),
    )

    val sScale = radius / 106f
    val count = (SURO_S_SAMPLES.size * forgeProgress.coerceIn(0f, 1f)).toInt().coerceAtLeast(2)
    val path =
        Path().apply {
            val first = SURO_S_SAMPLES[0]
            moveTo(center.x + first.first * sScale, center.y + first.second * sScale)
            for (i in 1 until count) {
                val pt = SURO_S_SAMPLES[i]
                lineTo(center.x + pt.first * sScale, center.y + pt.second * sScale)
            }
        }

    val gradBrush =
        Brush.linearGradient(
            colorStops =
                arrayOf(
                    0.0f to SuroColors.GoldLight,
                    0.38f to SuroColors.Brass,
                    0.75f to SuroColors.Accent,
                    1.0f to SuroColors.Sage,
                ),
            start = Offset(center.x - 50f * sScale + shimmerShift, center.y - 74f * sScale),
            end = Offset(center.x + 50f * sScale - shimmerShift, center.y + 74f * sScale),
        )

    drawPath(
        path = path,
        brush = gradBrush,
        alpha = alpha,
        style =
            Stroke(
                width = (12.2f * sScale).coerceAtLeast(2.4f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
    )

    drawPath(
        path = path,
        color = SuroColors.TextPrimary.copy(alpha = 0.55f * alpha),
        style =
            Stroke(
                width = (2.5f * sScale).coerceAtLeast(0.8f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
    )
}

@Composable
fun SuroEmblemIcon(
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        drawSuroMedallion(
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            radius = this.size.minDimension * 0.48f,
        )
    }
}

/**
 * Crisp native TopBar brand lockup (`S` medallion + `SURO` serif wordmark)
 * replacing the plain text Home title so it scrolls and hides naturally with FloatingTopAppBar.
 */
@Composable
fun SuroBrandLockup(
    modifier: Modifier = Modifier,
    emblemSize: Dp = 30.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        SuroEmblemIcon(size = emblemSize)
        Spacer(Modifier.width(7.dp))
        Text(
            text = "SURO",
            maxLines = 1,
            softWrap = false,
            style =
                MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = 1.4.sp,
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
        )
    }
}
