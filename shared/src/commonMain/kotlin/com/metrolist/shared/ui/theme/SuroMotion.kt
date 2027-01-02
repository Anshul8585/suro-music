package com.metrolist.shared.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Suro Music Motion System — three shared springs (quick, normal, soft)
 * calibrated for 350–500 ms settle times and interruptible 60/120fps gestures.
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
    const val ReducedMotionMs = 140

    /** ~350 ms settle, no bounce: symbol morphs, press release, crisp state changes. */
    fun <T> quickSpring(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 650f,
            visibilityThreshold = visibilityThreshold,
        )

    /** ~420 ms settle, subtle bounce: lifted context menus, flicked/thrown objects. */
    fun <T> normalSpring(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(
            dampingRatio = 0.85f,
            stiffness = 380f,
            visibilityThreshold = visibilityThreshold,
        )

    /** ~500 ms settle, no bounce: ambient recedes, blur-replace, gentle settles. */
    fun <T> softSpring(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 220f,
            visibilityThreshold = visibilityThreshold,
        )

    /** Short fade fallback when the OS requests reduced motion. */
    fun <T> reducedSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = ReducedMotionMs, easing = EaseOutExpo)

    fun <T> pressSpec(): FiniteAnimationSpec<T> = quickSpring()

    fun <T> microSpec(): FiniteAnimationSpec<T> = quickSpring()

    fun <T> componentSpec(): FiniteAnimationSpec<T> = normalSpring()

    fun <T> revealSpec(): FiniteAnimationSpec<T> = normalSpring()

    fun <T> screenSpec(): FiniteAnimationSpec<T> = softSpring()

    fun <T> sheetSpec(): FiniteAnimationSpec<T> = normalSpring()
}

@Composable
fun Modifier.suroPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = SuroMotion.quickSpring(),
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
        animationSpec = SuroMotion.softSpring(),
        label = "suroRecedeScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (receded) recededAlpha else 1f,
        animationSpec = SuroMotion.softSpring(),
        label = "suroRecedeAlpha",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}
