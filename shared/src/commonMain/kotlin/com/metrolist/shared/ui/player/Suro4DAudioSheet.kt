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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import com.metrolist.shared.settings.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.LinearProgressIndicator
import com.metrolist.shared.equalizer.ai.SuroAiPackOption
import com.metrolist.shared.equalizer.ai.SuroAiUltraPreset
import com.metrolist.shared.equalizer.ai.SuroAudioModeSelection
import com.metrolist.shared.equalizer.ai.SuroUltraAiRegistry
import com.metrolist.shared.equalizer.ai.SuroUltraAiState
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
    val ultraController by SuroUltraAiRegistry.controllerFlow.collectAsState()
    val ultraSelected = SuroUltraAiRegistry.isUltraAiSelected
    val ultraState = ultraController?.state?.collectAsState()?.value ?: SuroUltraAiState.Idle
    val ultraPreset = ultraController?.ultraPreset?.collectAsState()?.value ?: SuroAiUltraPreset.DEFAULT
    val ultraBanner = ultraController?.banner?.collectAsState()?.value
    var ultraStage by remember { mutableStateOf(UltraSheetStage.MAIN_MODES) }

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
                        tint = if (activeMode.isEnabled || ultraSelected) SuroColors.GoldLight else SuroColors.Accent,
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
                            if (ultraSelected) {
                                listOfNotNull("16D AI Ultra • Active", streamFormat).joinToString(" • ")
                            } else if (activeMode.isEnabled) {
                                listOfNotNull("${activeMode.title} • Active", streamFormat).joinToString(" • ")
                            } else {
                                streamFormat ?: "Best experienced with headphones"
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeMode.isEnabled || ultraSelected) SuroColors.GoldLight else SuroColors.TextSecondary,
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
                Suro4DLiveBars(active = activeMode.isEnabled || ultraSelected)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Frosted Ready Pill Banner (~2.8s auto-dismiss from controller.banner)
        AnimatedVisibility(
            visible = ultraBanner != null,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
        ) {
            ultraBanner?.let { banner ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(SuroColors.Brass.copy(alpha = 0.22f))
                            .border(1.dp, SuroColors.GoldLight.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = banner.message,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SuroColors.GoldLight,
                    )
                }
            }
        }

        // Smooth slide/back transition between 5 main modes and 16D AI Ultra sub-presets / 3-pack sheet
        AnimatedContent(
            targetState = ultraStage,
            modifier = Modifier.animateContentSize(animationSpec = tween(240)),
            transitionSpec = {
                if (targetState.ordinal > initialState.ordinal) {
                    (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(260)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180)))
                }
            },
            label = "suroUltraSubMenuTransition",
        ) { stage ->
            when (stage) {
                UltraSheetStage.MAIN_MODES -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Mode cards
        Suro4DMode.entries.forEach { mode ->
            val selected = !ultraSelected && activeMode == mode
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
                                SuroUltraAiRegistry.setUltraAiSelected(false)
                                ultraController?.selectMode(
                                    when (mode) {
                                        Suro4DMode.OFF -> SuroAudioModeSelection.NORMAL
                                        Suro4DMode.STUDIO -> SuroAudioModeSelection.STUDIO_4D
                                        Suro4DMode.THEATRE -> SuroAudioModeSelection.THEATRE_16D
                                        Suro4DMode.LIVE -> SuroAudioModeSelection.LIVE_16D
                                    },
                                )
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


            // 5th Main Card: 16D AI Ultra (exact same style & spacing)
            run {
                val interactionSource = remember { MutableInteractionSource() }
                val containerColor by animateColorAsState(
                    targetValue = if (ultraSelected) SuroColors.SurfaceHighest else SuroColors.Surface.copy(alpha = 0.82f),
                    animationSpec = tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo),
                    label = "suroUltraCardBg",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (ultraSelected) SuroColors.Brass.copy(alpha = 0.85f) else SuroColors.Divider.copy(alpha = 0.55f),
                    animationSpec = tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo),
                    label = "suroUltraCardBorder",
                )
                val locked = !hasPassAccess && activeTaste?.feature != SuroGatedFeature.AUDIO_16D_AI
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
                                if (hasPassAccess || activeTaste?.feature == SuroGatedFeature.AUDIO_16D_AI) {
                                    if (!Settings.shared.hasSeen16DAiNotice) {
                                        ultraStage = UltraSheetStage.ULTRA_NOTICE
                                    } else {
                                        SuroUltraAiRegistry.setUltraAiSelected(true)
                                        ultraController?.selectMode(SuroAudioModeSelection.ULTRA_AI_16D)
                                        ultraStage = UltraSheetStage.ULTRA_SUB_MENU
                                    }
                                } else {
                                    val previousMode = Suro4DAudioState.currentMode.let { prev ->
                                        if (prev == Suro4DMode.THEATRE || prev == Suro4DMode.LIVE) Suro4DMode.STUDIO else prev
                                    }
                                    SuroPassGate.startLiveTaste(
                                        feature = SuroGatedFeature.AUDIO_16D_AI,
                                        label = "16D AI",
                                        onApply = {
                                            if (!Settings.shared.hasSeen16DAiNotice) {
                                                ultraStage = UltraSheetStage.ULTRA_NOTICE
                                            } else {
                                                SuroUltraAiRegistry.setUltraAiSelected(true)
                                                ultraController?.selectMode(SuroAudioModeSelection.ULTRA_AI_16D)
                                                ultraStage = UltraSheetStage.ULTRA_SUB_MENU
                                            }
                                        },
                                        onRevert = {
                                            if (!SuroPassGate.hasPassAccess.value) {
                                                SuroUltraAiRegistry.setUltraAiSelected(false)
                                                ultraController?.selectMode(SuroAudioModeSelection.STUDIO_4D)
                                                Suro4DAudioState.setMode(previousMode)
                                                ultraStage = UltraSheetStage.MAIN_MODES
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
                                    .background(if (ultraSelected) SuroColors.Brass.copy(alpha = 0.25f) else SuroColors.BgSecondary)
                                    .border(
                                        1.dp,
                                        if (ultraSelected) SuroColors.GoldLight.copy(alpha = 0.5f) else SuroColors.Divider.copy(alpha = 0.4f),
                                        RoundedCornerShape(10.dp),
                                    ).padding(horizontal = 9.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (locked) "16D AI ✦" else "16D AI",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = if (ultraSelected) SuroColors.GoldLight else SuroColors.Accent,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "16D AI Ultra",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (ultraSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = SuroColors.TextPrimary,
                            )
                            Text(
                                text = "AI stem-separated 360° spatial sound",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuroColors.TextSecondary,
                                maxLines = 2,
                            )
                        }
                        Text(
                            text = "›",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (ultraSelected) SuroColors.GoldLight else SuroColors.TextSecondary,
                        )
                    }
                }
            }

                }
                }
                UltraSheetStage.ULTRA_NOTICE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptics.perform(HapticEvent.PRESS)
                                        ultraStage = UltraSheetStage.MAIN_MODES
                                    }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "←",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SuroColors.GoldLight,
                            )
                            Text(
                                text = "Before You Start · 16D AI Ultra",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SuroColors.TextPrimary,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SuroColors.Surface.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "• 100% Offline On-Device AI — Optional packs download once; all stem separation runs locally on your phone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.TextPrimary,
                                )
                                Text(
                                    text = "• Battery & Warmth — Separating new tracks uses extra CPU & battery. ~52 MB is balanced for daily use; ~203 MB 6-Stem is best for 8 GB+ RAM.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.TextSecondary,
                                )
                                Text(
                                    text = "• Smart 250 MB Cache — Cached songs play instantly with lower battery use. Clear anytime in Settings → Storage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.TextSecondary,
                                )
                                Text(
                                    text = "• Headphones Recommended — Use wired or Bluetooth headphones for full 360° 16D depth.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.TextSecondary,
                                )
                            }
                        }
                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.perform(HapticEvent.PRESS)
                                        Settings.shared.hasSeen16DAiNotice = true
                                        SuroUltraAiRegistry.setUltraAiSelected(true)
                                        ultraController?.selectMode(SuroAudioModeSelection.ULTRA_AI_16D)
                                        ultraStage = UltraSheetStage.ULTRA_SUB_MENU
                                    },
                            shape = RoundedCornerShape(14.dp),
                            color = SuroColors.Brass.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, SuroColors.GoldLight.copy(alpha = 0.65f)),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Got it, Continue",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SuroColors.GoldLight,
                                )
                            }
                        }
                    }
                }
                UltraSheetStage.ULTRA_SUB_MENU -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Smooth Back Header
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics.perform(HapticEvent.PRESS)
                                    ultraStage = UltraSheetStage.MAIN_MODES
                                }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "←",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SuroColors.GoldLight,
                        )
                        Text(
                            text = "16D AI Ultra",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SuroColors.TextPrimary,
                        )
                    }

                    when (val st = ultraState) {
                        is SuroUltraAiState.NeedsPackDownload -> {
                            Text(
                                text = "Choose an AI audio pack to download in-app",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuroColors.TextSecondary,
                            )
                            st.options.forEach { option: SuroAiPackOption ->
                                val sizeMb = ((option.remainingBytes.takeIf { it > 0L } ?: option.packBytes) / (1024L * 1024L)).coerceAtLeast(1L)
                                Surface(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptics.perform(HapticEvent.PRESS)
                                                ultraController?.downloadTierAndEnable(option.tier)
                                            },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (option.recommended) SuroColors.SurfaceHighest else SuroColors.Surface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, if (option.recommended) SuroColors.Brass.copy(alpha = 0.8f) else SuroColors.Divider.copy(alpha = 0.55f)),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = option.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SuroColors.TextPrimary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (option.recommended) {
                                                Text(
                                                    text = "Recommended",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SuroColors.GoldLight,
                                                    modifier =
                                                        Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(SuroColors.Brass.copy(alpha = 0.25f))
                                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "~ MB" + (option.note?.let { " • " } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SuroColors.TextSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        is SuroUltraAiState.DownloadingPack -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = st.detail.ifBlank { "Downloading AI pack..." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.GoldLight,
                                )
                                LinearProgressIndicator(
                                    progress = { st.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                    color = SuroColors.GoldLight,
                                    trackColor = SuroColors.SurfaceRaised,
                                )
                            }
                        }

                        is SuroUltraAiState.SplittingWithFallback -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = st.detail.ifBlank { "Preparing 16D AI Ultra stems..." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.GoldLight,
                                )
                                LinearProgressIndicator(
                                    progress = { st.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                    color = SuroColors.GoldLight,
                                    trackColor = SuroColors.SurfaceRaised,
                                )
                            }
                        }

                        is SuroUltraAiState.Error -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = st.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuroColors.TextSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (st.canRetry) {
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SuroColors.GoldLight,
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { ultraController?.selectMode(SuroAudioModeSelection.ULTRA_AI_16D) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }

                    // 4 Sub-Presets (shown when pack is ready or not blocking download)
                    if (ultraState !is SuroUltraAiState.NeedsPackDownload) {
                        val presetMeta =
                            listOf(
                                Triple(SuroAiUltraPreset.DEFAULT, "Default", "Main AI Ultra sound • ~13.8 s orbit"),
                                Triple(SuroAiUltraPreset.BALANCED, "Balanced", "Slower ~17.5 s orbit • softer bass"),
                                Triple(SuroAiUltraPreset.EXTREME_360, "Extreme 360°", "Fastest 360° rotation • ~10.8 s orbit"),
                                Triple(SuroAiUltraPreset.DREAMY_HALL, "Dreamy Hall", "Slowest ~19 s orbit • spacious hall feel"),
                            )
                        presetMeta.forEach { (preset, title, subtitle) ->
                            val isSelected = ultraPreset == preset
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            haptics.perform(HapticEvent.PRESS)
                                            SuroUltraAiRegistry.setUltraAiSelected(true)
                                            ultraController?.selectUltraPreset(preset)
                                        },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) SuroColors.SurfaceHighest else SuroColors.Surface.copy(alpha = 0.82f),
                                border = BorderStroke(1.dp, if (isSelected) SuroColors.Brass.copy(alpha = 0.85f) else SuroColors.Divider.copy(alpha = 0.55f)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = SuroColors.TextPrimary,
                                        )
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SuroColors.TextSecondary,
                                        )
                                    }
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) SuroColors.GoldLight else Color.Transparent)
                                                .border(1.5.dp, if (isSelected) Color.Transparent else SuroColors.Divider, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Headphone-tuned • Auto-pauses on phone speaker",
            style = MaterialTheme.typography.labelSmall,
            color = SuroColors.TextSecondary.copy(alpha = 0.72f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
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

private enum class UltraSheetStage {
    MAIN_MODES,
    ULTRA_NOTICE,
    ULTRA_SUB_MENU,
}
