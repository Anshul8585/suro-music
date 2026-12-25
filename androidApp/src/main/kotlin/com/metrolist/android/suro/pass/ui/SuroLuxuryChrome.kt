package com.metrolist.android.suro.pass.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun SuroLuxuryBackdropDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(smoothClose: () -> Unit) -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { shown = true }

    val smoothClose: () -> Unit = {
        scope.launch {
            shown = false
            delay(210)
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = smoothClose,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(260, easing = SuroMotion.EaseOutExpo)),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xD9020303))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { smoothClose() },
                )
            }
            AnimatedVisibility(
                visible = shown,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 20.dp),
                enter =
                    fadeIn(tween(260, easing = SuroMotion.EaseOutExpo)) +
                        scaleIn(initialScale = 0.92f, animationSpec = SuroPassMotion.dampedSpring()),
                exit =
                    fadeOut(tween(180)) +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(180)),
            ) {
                SuroShimmerGoldCard(
                    highlighted = true,
                    cornerRadius = 24.dp,
                ) {
                    content(smoothClose)
                }
            }
        }
    }
}

@Composable
internal fun SuroShimmerGoldCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = true,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "suroGoldShimmer")
    val shift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerShift",
    )
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush =
        if (highlighted) {
            Brush.linearGradient(
                colors =
                    listOf(
                        SuroColors.Brass.copy(alpha = 0.32f),
                        SuroColors.GoldLight.copy(alpha = 0.92f),
                        SuroColors.Brass.copy(alpha = 0.32f),
                    ),
                start = Offset(shift - 300f, 0f),
                end = Offset(shift, 300f),
            )
        } else {
            Brush.linearGradient(
                colors =
                    listOf(
                        SuroColors.Divider.copy(alpha = 0.72f),
                        SuroColors.Brass.copy(alpha = 0.35f),
                    ),
            )
        }
    val bgBrush =
        Brush.verticalGradient(
            colors = listOf(Color(0xFF171C19), Color(0xFF0E1210)),
        )
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bgBrush)
                .border(1.2.dp, borderBrush, shape)
                .padding(18.dp),
        content = content,
    )
}

@Composable
internal fun SuroMetallicPassPill(
    text: String = "PASS ✦",
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            SuroColors.Brass.copy(alpha = 0.28f),
                            SuroColors.GoldLight.copy(alpha = 0.34f),
                            SuroColors.Brass.copy(alpha = 0.28f),
                        ),
                    ),
                ).border(1.dp, SuroColors.GoldLight.copy(alpha = 0.78f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = SuroColors.GoldLight,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun SuroSmoothSectionReveal(
    visible: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter =
            fadeIn(tween(260, easing = SuroMotion.EaseOutExpo)) +
                expandVertically(animationSpec = SuroPassMotion.dampedSpring()),
        exit =
            fadeOut(tween(180)) +
                shrinkVertically(animationSpec = SuroPassMotion.dampedSpring()),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}
