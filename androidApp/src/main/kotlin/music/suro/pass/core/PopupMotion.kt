package music.suro.pass.core

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tab 23 (100% Prototype-Identical): PopupMotion.kt
 * Exact global zero-snap popup & sheet physics shared by all 22 tabs:
 * - Cubic (0.22, 1.0, 0.36, 1.0)
 * - 520ms Silky Entrance / 380ms Smooth Exit
 * - Receding backdrop: scale(0.93f) + blur(5.dp)
 */
object PopupMotion {
    val SilkyEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    const val SHEET_ENTRANCE_MS: Int = 520
    const val SHEET_EXIT_MS: Int = 380
    const val BACKDROP_RECEDE_SCALE: Float = 0.93f
    val BACKDROP_RECEDE_BLUR: Dp = 5.dp

    val modalEnter = scaleIn(
        initialScale = 0.92f,
        animationSpec = tween(SHEET_ENTRANCE_MS, easing = SilkyEase)
    ) + fadeIn(animationSpec = tween(SHEET_ENTRANCE_MS, easing = SilkyEase))

    val modalExit = scaleOut(
        targetScale = 0.94f,
        animationSpec = tween(SHEET_EXIT_MS, easing = SilkyEase)
    ) + fadeOut(animationSpec = tween(SHEET_EXIT_MS, easing = SilkyEase))

    val bottomSheetEnter = slideInVertically(
        initialOffsetY = { fullHeight -> (fullHeight * 0.25f).toInt() },
        animationSpec = tween(SHEET_ENTRANCE_MS, easing = SilkyEase)
    ) + fadeIn(animationSpec = tween(SHEET_ENTRANCE_MS, easing = SilkyEase))

    val bottomSheetExit = slideOutVertically(
        targetOffsetY = { fullHeight -> (fullHeight * 0.22f).toInt() },
        animationSpec = tween(SHEET_EXIT_MS, easing = SilkyEase)
    ) + fadeOut(animationSpec = tween(SHEET_EXIT_MS, easing = SilkyEase))
}

@Composable
fun SuroZeroSnapPopup(
    visible: Boolean,
    isBottomSheet: Boolean = true,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (isBottomSheet) PopupMotion.bottomSheetEnter else PopupMotion.modalEnter,
        exit = if (isBottomSheet) PopupMotion.bottomSheetExit else PopupMotion.modalExit
    ) {
        content()
    }
}