package com.metrolist.shared.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object SuroPlayerIcons {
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
                    moveTo(12.0f, 11.1f)
                    arcTo(0.9f, 0.9f, 0f, true, true, 11.99f, 11.1f)
                    close()
                }
            }.build()
    }
}
