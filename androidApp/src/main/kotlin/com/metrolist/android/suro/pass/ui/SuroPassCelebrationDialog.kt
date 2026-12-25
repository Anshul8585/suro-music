package com.metrolist.android.suro.pass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroDisplayFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SuroCelebrationKind {
    TRIAL_ACTIVATED,
    PASS_KEY_REDEEMED,
    UTR_SUBMITTED,
    PASS_ACTIVATED,
}

@Composable
fun SuroPassCelebrationDialog(
    kind: SuroCelebrationKind,
    detailLine: String,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(false) }
    var dismissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    fun requestSmoothDismiss() {
        if (dismissing) return
        dismissing = true
        visible = false
        scope.launch {
            delay(190L)
            onDismiss()
        }
    }

    val cardAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 190, easing = SuroMotion.EaseOutExpo),
        label = "suroCelebrationAlpha",
    )
    val cardScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = SuroPassMotion.dampedSpring(),
        label = "suroCelebrationCardScale",
    )
    val emblemScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = SuroPassMotion.dampedSpring(),
        label = "suroCelebrationEmblem",
    )

    val badgeText =
        when (kind) {
            SuroCelebrationKind.TRIAL_ACTIVATED -> "3-DAY TRIAL ACTIVE ✦"
            SuroCelebrationKind.PASS_KEY_REDEEMED -> "SURO PASS ACTIVE ✦"
            SuroCelebrationKind.UTR_SUBMITTED -> "UTR SUBMITTED ✓"
            SuroCelebrationKind.PASS_ACTIVATED -> "SURO PASS UNLOCKED ✦"
        }
    val title =
        when (kind) {
            SuroCelebrationKind.TRIAL_ACTIVATED -> "Welcome to Suro Pass"
            SuroCelebrationKind.PASS_KEY_REDEEMED -> "Pass Key Activated"
            SuroCelebrationKind.UTR_SUBMITTED -> "Verification Underway"
            SuroCelebrationKind.PASS_ACTIVATED -> "Welcome to Suro Pass"
        }
    val ctaLabel =
        when (kind) {
            SuroCelebrationKind.UTR_SUBMITTED -> "Got It"
            else -> "Start Listening"
        }

    Dialog(onDismissRequest = ::requestSmoothDismiss) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = cardAlpha
                        scaleX = cardScale
                        scaleY = cardScale
                    },
            shape = RoundedCornerShape(24.dp),
            color = SuroColors.Surface,
            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.65f)),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    SuroColors.SurfaceRaised.copy(alpha = 0.7f),
                                    SuroColors.Background,
                                ),
                            ),
                        ).padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(60.dp)
                            .graphicsLayer {
                                scaleX = emblemScale
                                scaleY = emblemScale
                            }.clip(CircleShape)
                            .background(SuroColors.Brass.copy(alpha = 0.22f))
                            .border(1.5.dp, SuroColors.GoldLight.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (kind == SuroCelebrationKind.UTR_SUBMITTED) "✓" else "✦",
                        color = SuroColors.GoldLight,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                SuroPassBadge(text = badgeText)

                Text(
                    text = title,
                    fontFamily = suroDisplayFontFamily(),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SuroColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(6.dp))

                SuroPrimaryCtaButton(
                    text = ctaLabel,
                    onClick = ::requestSmoothDismiss,
                )
            }
        }
    }
}
