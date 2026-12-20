package com.metrolist.shared.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Suro Music v14.1.7 Motion System — calibrated 60fps tactile curves.
 */
object SuroMotion {
    val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EaseOutQuint = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val PressMs = 110
    const val MicroMs = 180
    const val ComponentMs = 240
    const val RevealMs = 280
    const val ScreenMs = 320
    const val SheetMs = 360

    fun <T> pressSpec(): FiniteAnimationSpec<T> = tween(durationMillis = PressMs, easing = EaseOutExpo)

    fun <T> microSpec(): FiniteAnimationSpec<T> = tween(durationMillis = MicroMs, easing = EaseOutExpo)

    fun <T> componentSpec(): FiniteAnimationSpec<T> = tween(durationMillis = ComponentMs, easing = EaseOutExpo)

    fun <T> revealSpec(): FiniteAnimationSpec<T> = tween(durationMillis = RevealMs, easing = EaseOutExpo)

    fun <T> screenSpec(): FiniteAnimationSpec<T> = tween(durationMillis = ScreenMs, easing = EaseOutExpo)

    fun <T> sheetSpec(): FiniteAnimationSpec<T> = tween(durationMillis = SheetMs, easing = EaseOutQuint)
}

@Composable
fun Modifier.suroPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = SuroMotion.pressSpec(),
        label = "suroPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun Modifier.suroRecede(
    receded: Boolean,
    recededScale: Float = 0.96f,
    recededAlpha: Float = 0.65f,
): Modifier {
    val scale by animateFloatAsState(
        targetValue = if (receded) recededScale else 1f,
        animationSpec = SuroMotion.screenSpec(),
        label = "suroRecedeScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (receded) recededAlpha else 1f,
        animationSpec = SuroMotion.screenSpec(),
        label = "suroRecedeAlpha",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}
