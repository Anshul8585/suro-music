package music.suro.pass.core

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized Suro Pass v3 motion system & timing contracts.
 * Keeps all 23 screens aligned on zero-snap curves, backdrop depth, and tactile press scales.
 */
object SuroPassMotion {
    // Primary luxury deceleration curve matching Suro_Music_Premium_v3.html
    val LuxuryEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val SoftSettleEase = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)

    // Backdrop depth when any sheet or dialog is open
    const val BACKDROP_SCALE_OPEN: Float = 0.93f
    val BACKDROP_BLUR_OPEN: Dp = 5.dp
    const val BACKDROP_ANIM_MS: Int = 360

    // Tactile press feedback (global v3 spec)
    const val PRESS_SCALE_DOWN: Float = 0.965f

    // Sheet & Dialog durations
    const val SHEET_ENTER_MS: Int = 520
    const val SHEET_EXIT_MS: Int = 380
    const val DIALOG_ENTER_MS: Int = 300
    const val DIALOG_EXIT_MS: Int = 220

    // Tab 12 (SuroIntroOverlay) exact timing contract
    const val INTRO_MAIN_DURATION_MS: Long = 3_050L
    const val INTRO_BG_FADE_MS: Long = 700L
    const val INTRO_DOCK_GLIDE_MS: Long = 950L
    const val INTRO_HOME_REVEAL_PROGRESS: Float = 0.72f
    const val INTRO_TOP_LEFT_HOLD_MS: Long = 10_000L
    const val INTRO_NAV_SAFETY_FADE_MS: Long = 180L
    const val INTRO_FINAL_DISSOLVE_MS: Long = 870L
    const val INTRO_FAST_FORWARD_MULTIPLIER: Float = 6.0f
    const val INTRO_AUDIO_CUE_MS: Long = 150L
    const val INTRO_CLIMAX_IMPACT_MS: Long = 2_200L

    // Tab 18 (SuroPlayerStage) vinyl rotational physics
    const val VINYL_TARGET_RAD_PER_SEC: Float = 3.49f // 33 1/3 RPM
    const val VINYL_OUTER_GROOVE_RATIO: Float = 0.94f
    const val VINYL_INNER_GROOVE_RATIO: Float = 0.46f
    const val VINYL_SCRATCH_DETENT_MS: Long = 4L

    // Tab 22 Dynamic Pill auto-collapse timeout
    const val DYNAMIC_PILL_HOLD_MS: Long = 3_000L

    fun <T> luxuryTween(durationMillis: Int = SHEET_ENTER_MS) =
        tween<T>(durationMillis = durationMillis, easing = LuxuryEase)

    fun <T> pillSpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    val sheetEnter = slideInVertically(
        initialOffsetY = { fullHeight -> (fullHeight * 0.22f).toInt() },
        animationSpec = tween(SHEET_ENTER_MS, easing = LuxuryEase)
    ) + fadeIn(animationSpec = tween(SHEET_ENTER_MS, easing = FastOutSlowInEasing))

    val sheetExit = slideOutVertically(
        targetOffsetY = { fullHeight -> (fullHeight * 0.18f).toInt() },
        animationSpec = tween(SHEET_EXIT_MS, easing = FastOutSlowInEasing)
    ) + fadeOut(animationSpec = tween(SHEET_EXIT_MS))

    val dialogEnter = scaleIn(
        initialScale = 0.92f,
        animationSpec = tween(DIALOG_ENTER_MS, easing = LuxuryEase)
    ) + fadeIn(animationSpec = tween(DIALOG_ENTER_MS))

    val dialogExit = scaleOut(
        targetScale = 0.94f,
        animationSpec = tween(DIALOG_EXIT_MS)
    ) + fadeOut(animationSpec = tween(DIALOG_EXIT_MS))
}

/**
 * Smoothly scales and blurs the main app root behind any open Suro Pass overlay
 * without touching individual screens.
 */
fun Modifier.suroBackdropScaleBlur(isOverlayOpen: Boolean): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (isOverlayOpen) SuroPassMotion.BACKDROP_SCALE_OPEN else 1f,
        animationSpec = tween(SuroPassMotion.BACKDROP_ANIM_MS, easing = SuroPassMotion.LuxuryEase),
        label = "suro_backdrop_scale"
    )
    val blurRadius by animateDpAsState(
        targetValue = if (isOverlayOpen) SuroPassMotion.BACKDROP_BLUR_OPEN else 0.dp,
        animationSpec = tween(SuroPassMotion.BACKDROP_ANIM_MS, easing = SuroPassMotion.LuxuryEase),
        label = "suro_backdrop_blur"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
}

/**
 * Tactile 0.965x press feedback used across all v3 buttons and interactive cards.
 */
fun Modifier.suroPressScale(
    pressedScale: Float = SuroPassMotion.PRESS_SCALE_DOWN,
    enabled: Boolean = true
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "suro_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
}

@Composable
fun SuroSheetTransition(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = SuroPassMotion.sheetEnter,
        exit = SuroPassMotion.sheetExit
    ) {
        content()
    }
}

@Composable
fun SuroDialogTransition(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = SuroPassMotion.dialogEnter,
        exit = SuroPassMotion.dialogExit
    ) {
        content()
    }
}