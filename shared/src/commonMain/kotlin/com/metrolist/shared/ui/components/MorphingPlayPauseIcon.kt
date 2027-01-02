package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.metrolist.shared.ui.theme.SuroMotion

/**
 * Single-shape Play <-> Pause morph using two 4-vertex polygons.
 * Every point in Play maps 1-to-1 to a point in Pause, so fast taps
 * reverse cleanly mid-flight without swapping drawables.
 */
@Composable
fun MorphingPlayPauseIcon(
    isPlaying: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val reducedMotion = rememberReducedMotion()
    val progress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = if (reducedMotion) SuroMotion.reducedSpec() else SuroMotion.quickSpring(),
        label = "playPauseMorph",
    )
    val path = remember { Path() }

    Canvas(
        modifier =
            modifier.semantics {
                this.contentDescription = contentDescription
                this.role = Role.Image
            },
    ) {
        val w = size.width
        val h = size.height
        val t = progress.coerceIn(0f, 1f)

        // Left half of Play triangle -> Left Pause bar (4 matched vertices)
        val l1x = lerp(0.27f, 0.24f, t) * w
        val l1y = lerp(0.18f, 0.20f, t) * h
        val l2x = lerp(0.56f, 0.42f, t) * w
        val l2y = lerp(0.34f, 0.20f, t) * h
        val l3x = lerp(0.56f, 0.42f, t) * w
        val l3y = lerp(0.66f, 0.80f, t) * h
        val l4x = lerp(0.27f, 0.24f, t) * w
        val l4y = lerp(0.82f, 0.80f, t) * h

        // Right half of Play triangle -> Right Pause bar (4 matched vertices)
        val r1x = lerp(0.55f, 0.58f, t) * w
        val r1y = lerp(0.335f, 0.20f, t) * h
        val r2x = lerp(0.84f, 0.76f, t) * w
        val r2y = lerp(0.50f, 0.20f, t) * h
        val r3x = lerp(0.84f, 0.76f, t) * w
        val r3y = lerp(0.50f, 0.80f, t) * h
        val r4x = lerp(0.55f, 0.58f, t) * w
        val r4y = lerp(0.665f, 0.80f, t) * h

        path.reset()
        path.moveTo(l1x, l1y)
        path.lineTo(l2x, l2y)
        path.lineTo(l3x, l3y)
        path.lineTo(l4x, l4y)
        path.close()

        path.moveTo(r1x, r1y)
        path.lineTo(r2x, r2y)
        path.lineTo(r3x, r3y)
        path.lineTo(r4x, r4y)
        path.close()

        drawPath(path = path, color = tint, style = Fill)
    }
}
