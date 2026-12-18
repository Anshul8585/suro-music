package com.metrolist.shared.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

val LocalSuroLivingCanvasOpener = staticCompositionLocalOf<(() -> Unit)?> { null }

object SuroPlayerIcons {
    /**
     * Original Suro Living Canvas emblem:
     * A crisp monochrome aurora horizon arc + luminous 4-point star + tiny companion spark.
     */
    val LivingCanvas: ImageVector by lazy {
        ImageVector
            .Builder(
                name = "SuroLivingCanvas",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                // Soft flowing horizon wave
                path(
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.9f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(3f, 16.5f)
                    curveTo(6.2f, 13.4f, 9.6f, 13.4f, 12.2f, 16.0f)
                    curveTo(14.8f, 18.6f, 17.8f, 18.4f, 21f, 15.2f)
                }
                // Secondary ambient water shimmer line
                path(
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round,
                ) {
                    moveTo(6.5f, 20.2f)
                    curveTo(9.8f, 19.0f, 14.2f, 19.0f, 17.5f, 20.2f)
                }
                // Luminous 4-point aurora star (upper-left)
                path(
                    fill = SolidColor(Color.Black),
                    pathFillType = PathFillType.NonZero,
                ) {
                    moveTo(9.5f, 3.0f)
                    lineTo(10.6f, 6.4f)
                    lineTo(14.0f, 7.5f)
                    lineTo(10.6f, 8.6f)
                    lineTo(9.5f, 12.0f)
                    lineTo(8.4f, 8.6f)
                    lineTo(5.0f, 7.5f)
                    lineTo(8.4f, 6.4f)
                    close()
                }
                // Companion twinkle spark (upper-right)
                path(
                    fill = SolidColor(Color.Black),
                    pathFillType = PathFillType.NonZero,
                ) {
                    moveTo(17.8f, 5.2f)
                    lineTo(18.4f, 7.0f)
                    lineTo(20.2f, 7.6f)
                    lineTo(18.4f, 8.2f)
                    lineTo(17.8f, 10.0f)
                    lineTo(17.2f, 8.2f)
                    lineTo(15.4f, 7.6f)
                    lineTo(17.2f, 7.0f)
                    close()
                }
            }.build()
    }

    /**
     * Original Suro Blend emblem:
     * Two clean intersecting vibe rings matching History / Jam monochrome stroke weight.
     */
    val Blend: ImageVector by lazy {
        ImageVector
            .Builder(
                name = "SuroBlend",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                // Left ring
                path(
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.9f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(9.2f, 6.5f)
                    arcTo(5.5f, 5.5f, 0f, true, true, 9.19f, 6.5f)
                    close()
                }
                // Right intersecting ring
                path(
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.9f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(14.8f, 6.5f)
                    arcTo(5.5f, 5.5f, 0f, true, true, 14.79f, 6.5f)
                    close()
                }
                // Center harmonic dot
                path(
                    fill = SolidColor(Color.Black),
                    pathFillType = PathFillType.NonZero,
                ) {
                    moveTo(12.0f, 10.7f)
                    arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 10.7f)
                    close()
                }
            }.build()
    }
}