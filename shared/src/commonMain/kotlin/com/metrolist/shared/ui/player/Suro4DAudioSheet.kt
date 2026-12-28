/*
 * Suro Music — 4D / 16D Ultra Audio Modal Sheet
 * Built natively with SuroColors, SuroMotion, and suroPressScale.
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.suro.SuroPassGate
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroPressScale

@Composable
internal fun Suro4DAudioSheetContent(
    onDismiss: () -> Unit,
) {
    val activeMode by Suro4DAudioState.mode.collectAsState()
    val hasPassAccess by SuroPassGate.hasPassAccess.collectAsState()
    val activeTaste by SuroPassGate.activeTaste.collectAsState()
    val haptics = rememberMetrolistHaptics()
    var abSavedMode by remember { mutableStateOf<Suro4DMode?>(null) }
    val streamFormat by SuroAudioFormatState.label.collectAsState()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            SuroColors.SurfaceGlass,
                            SuroColors.Background,
                        ),
                    ),
                ).padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header row with subtle live acoustic shimmer badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (activeMode.isEnabled) {
                                    SuroColors.Brass.copy(alpha = 0.22f)
                                } else {
                                    SuroColors.SurfaceRaised
                                },
                            ).border(
                                1.dp,
                                if (activeMode.isEnabled) SuroColors.GoldLight.copy(alpha = 0.55f) else SuroColors.Divider,
                                CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Headphones,
                        contentDescription = null,
                        tint = if (activeMode.isEnabled) SuroColors.GoldLight else SuroColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column {
                    Text(
                        text = "Suro Spatial Audio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SuroColors.TextPrimary,
                    )
                    Text(
                        text =
                            if (activeMode.isEnabled) {
                                listOfNotNull("${activeMode.title} • Active", streamFormat).joinToString(" • ")
                            } else {
                                streamFormat ?: "Best experienced with headphones"
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeMode.isEnabled) SuroColors.GoldLight else SuroColors.TextSecondary,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeMode.isEnabled || abSavedMode != null) {
                    val comparingRaw = abSavedMode != null
                    Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (comparingRaw) SuroColors.Brass.copy(alpha = 0.25f) else SuroColors.SurfaceRaised).border(1.dp, if (comparingRaw) SuroColors.GoldLight else SuroColors.Divider, RoundedCornerShape(10.dp)).clickable { haptics.perform(HapticEvent.PRESS); val saved = abSavedMode; if (saved != null) { abSavedMode = null; Suro4DAudioState.setMode(saved) } else if (activeMode.isEnabled) { abSavedMode = activeMode; Suro4DAudioState.setMode(Suro4DMode.OFF) } }.padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(text = if (comparingRaw) "A/B RAW" else "A/B", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = if (comparingRaw) SuroColors.GoldLight else SuroColors.TextSecondary)
                    }
                }
                Suro4DLiveBars(active = activeMode.isEnabled)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Mode cards
        Suro4DMode.entries.forEach { mode ->
            val selected = activeMode == mode
            val interactionSource = remember { MutableInteractionSource() }
            val containerColor by animateColorAsState(
                targetValue =
                    if (selected) {
                        if (mode.isEnabled) SuroColors.SurfaceHighest else SuroColors.SurfaceRaised
                    } else {
                        SuroColors.Surface.copy(alpha = 0.82f)
                    },
                animationSpec = tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo),
                label = "suro4dCardBg",
            )
            val borderColor by animateColorAsState(
                targetValue =
                    if (selected) {
                        if (mode.isEnabled) SuroColors.Brass.copy(alpha = 0.85f) else SuroColors.Accent.copy(alpha = 0.55f)
                    } else {
                        SuroColors.Divider.copy(alpha = 0.55f)
                    },
                animationSpec = tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo),
                label = "suro4dCardBorder",
            )

            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .suroPressScale(interactionSource, pressedScale = 0.985f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            haptics.perform(HapticEvent.PRESS)
                            abSavedMode = null
                            val gatedFeature =
                                when (mode) {
                                    Suro4DMode.OFF, Suro4DMode.STUDIO -> null
                                    Suro4DMode.THEATRE -> SuroGatedFeature.AUDIO_16D
                                    Suro4DMode.LIVE -> SuroGatedFeature.AUDIO_LIVE
                                }
                            if (gatedFeature == null || hasPassAccess) {
                                Suro4DAudioState.setMode(mode)
                            } else {
                                val previousMode = Suro4DAudioState.currentMode.let { prev ->
                                    if (prev == Suro4DMode.THEATRE || prev == Suro4DMode.LIVE) Suro4DMode.STUDIO else prev
                                }
                                SuroPassGate.startLiveTaste(
                                    feature = gatedFeature,
                                    label = mode.badge,
                                    onApply = { Suro4DAudioState.setMode(mode) },
                                    onRevert = {
                                        if (!SuroPassGate.hasPassAccess.value) {
                                            Suro4DAudioState.setMode(previousMode)
                                        }
                                    },
                                )
                            }
                        },
                shape = RoundedCornerShape(18.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected && mode.isEnabled) {
                                        SuroColors.Brass.copy(alpha = 0.25f)
                                    } else {
                                        SuroColors.BgSecondary
                                    },
                                ).border(
                                    1.dp,
                                    if (selected && mode.isEnabled) SuroColors.GoldLight.copy(alpha = 0.5f) else SuroColors.Divider.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp),
                                ).padding(horizontal = 9.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val locked = (mode == Suro4DMode.THEATRE || mode == Suro4DMode.LIVE) && !hasPassAccess
                        Text(
                            text = if (locked) "${mode.badge} ✦" else mode.badge,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = if (selected && mode.isEnabled) SuroColors.GoldLight else SuroColors.Accent,
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = SuroColors.TextPrimary,
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SuroColors.TextSecondary,
                            maxLines = 2,
                        )
                    }

                    // Active dot indicator
                    Box(
                        modifier =
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        selected && mode.isEnabled -> SuroColors.GoldLight
                                        selected -> SuroColors.Accent
                                        else -> Color.Transparent
                                    },
                                ).border(
                                    width = 1.5.dp,
                                    color = if (selected) Color.Transparent else SuroColors.Divider,
                                    shape = CircleShape,
                                ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Headphone-tuned • Auto-pauses on phone speaker",
            style = MaterialTheme.typography.labelSmall,
            color = SuroColors.TextSecondary.copy(alpha = 0.72f),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun Suro4DLiveBars(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "suro4dBars")
    val p1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(640, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val p2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val p3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(18.dp),
    ) {
        listOf(p1, p2, p3).forEach { fraction ->
            val h = if (active) (6f + 12f * fraction).dp else 5.dp
            Box(
                modifier =
                    Modifier
                        .width(3.dp)
                        .height(h)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) SuroColors.Brass else SuroColors.Divider),
            )
        }
    }
}
