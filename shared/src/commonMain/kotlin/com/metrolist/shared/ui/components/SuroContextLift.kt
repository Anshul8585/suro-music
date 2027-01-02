package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.ui.theme.SuroMotion

/**
 * Physical context-menu lift on graphicsLayer (draw phase only, zero list relayout).
 * Press subtly tucks the row (0.985x); long-press lifts it to 1.05x with elevation shadow.
 */
@Composable
fun Modifier.suroContextLift(
    interactionSource: InteractionSource,
    lifted: Boolean,
    shape: Shape = RectangleShape,
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val isPressed by interactionSource.collectIsPressedAsState()

    val targetScale =
        when {
            reducedMotion -> 1f
            lifted -> 1.05f
            isPressed -> 0.985f
            else -> 1f
        }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (lifted) SuroMotion.normalSpring() else SuroMotion.quickSpring(),
        label = "suroContextLiftScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (!reducedMotion && lifted) 16.dp else 0.dp,
        animationSpec = SuroMotion.normalSpring(),
        label = "suroContextLiftElevation",
    )

    return this
        .zIndex(if (lifted) 1f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            shadowElevation = elevation.toPx()
            this.shape = shape
            clip = false
        }
}
