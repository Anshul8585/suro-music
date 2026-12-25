package com.metrolist.android.suro.pass.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.R
import com.metrolist.android.suro.pass.SuroCustomizationStore
import com.metrolist.android.suro.pass.SuroPassHaptics
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomVibeSlot
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroDayNightSchedule
import com.metrolist.shared.ui.theme.SuroHapticStyle
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.SuroProfileBadgeId
import com.metrolist.shared.ui.theme.SuroThemePalette
import com.metrolist.shared.ui.theme.SuroVibePresets
import com.metrolist.shared.ui.theme.suroDisplayFontFamily
import com.metrolist.shared.ui.theme.suroPressScale
import com.metrolist.shared.ui.theme.suroUiFontFamily

private enum class StudioTab(val label: String) {
    VIBES("Vibes"),
    THEMES("Themes"),
    ICONS("App Icons"),
    FONTS("Fonts"),
    FLEX("Profile Flex"),
}

@Composable
fun SuroCustomizeStudioSheet(
    hasPassAccess: Boolean,
    userDisplayName: String,
    ogBadgeText: String? = null,
    onRequestUnlock: (SuroGatedFeature) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var activeTab by remember { mutableStateOf(StudioTab.VIBES) }
    var previewTheme by remember { mutableStateOf(SuroCustomizationState.activeTheme) }
    var previewFont by remember { mutableStateOf(SuroCustomizationState.activeFont) }
    var previewIntro by remember { mutableStateOf(SuroCustomizationState.activeIntro) }
    var previewIcon by remember { mutableStateOf(SuroCustomizationState.activeIcon) }
    var previewBadge by remember { mutableStateOf(SuroCustomizationState.activeBadge) }
    var previewRing by remember { mutableStateOf(SuroCustomizationState.brassProfileRingEnabled) }
    var previewHaptic by remember { mutableStateOf(SuroCustomizationState.activeHapticStyle) }
    var previewPresetId by remember { mutableStateOf<String?>(null) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showCustomSlotsExpanded by remember { mutableStateOf(false) }
    var slotNameDraft by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var justApplied by remember { mutableStateOf(false) }; androidx.compose.runtime.LaunchedEffect(justApplied) { if (justApplied) { kotlinx.coroutines.delay(1400L); justApplied = false } }
    var committedTheme by remember { mutableStateOf(SuroCustomizationState.activeTheme) }; var committedFont by remember { mutableStateOf(SuroCustomizationState.activeFont) }; var committedBadge by remember { mutableStateOf(SuroCustomizationState.activeBadge) }; var committedRing by remember { mutableStateOf(SuroCustomizationState.brassProfileRingEnabled) }; var liveTasteStarted by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(previewTheme, previewFont, previewBadge, previewRing) { SuroCustomizationState.activeTheme = previewTheme; SuroCustomizationState.activeFont = previewFont; SuroCustomizationState.activeBadge = previewBadge; SuroCustomizationState.brassProfileRingEnabled = previewRing }
    val schedule = SuroCustomizationState.dayNightSchedule
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (!liveTasteStarted) { SuroCustomizationState.activeTheme = committedTheme; SuroCustomizationState.activeFont = committedFont; SuroCustomizationState.activeBadge = committedBadge; SuroCustomizationState.brassProfileRingEnabled = committedRing } } }
    val customSlots = SuroCustomizationState.customVibeSlots

    val previewUsesPass =
        previewTheme.isPassOnly ||
            previewFont.isPassOnly ||
            previewIntro.isPassOnly ||
            previewIcon.isPassOnly ||
            previewBadge.isPassOnly ||
            previewRing ||
            previewHaptic.isPassOnly

    SuroPassSheetContainer(onDismiss = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                        .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SuroPassSheetHeader(
                title = "Customize Suro ✦",
                subtitle = if (hasPassAccess) "Suro Pass Active • Live Studio" else "Preview free • Apply Pass items with Suro Pass",
                badgeText = if (hasPassAccess) "PASS" else "PREVIEW",
                onClose = onDismiss,
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { Text(text = "Tap any item to preview live • Apply to save", color = SuroColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f)); Surface(modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { SuroCustomizationStore.resetToDefault(context); committedTheme = SuroPaidThemes.ObsidianOlive; committedFont = SuroPassFontId.MANROPE_DEFAULT; committedBadge = SuroProfileBadgeId.NONE; committedRing = false; previewTheme = SuroPaidThemes.ObsidianOlive; previewFont = SuroPassFontId.MANROPE_DEFAULT; previewIntro = SuroPassIntroId.OBSIDIAN_ORBIT; previewIcon = SuroPassIconId.DEFAULT; previewBadge = SuroProfileBadgeId.NONE; previewRing = false; previewHaptic = SuroHapticStyle.OFF; previewPresetId = null; editingSlotIndex = null; statusNotice = "Restored Suro defaults. App icon resets on next reopen." }, shape = RoundedCornerShape(999.dp), color = SuroColors.SurfaceRaised, border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.5f))) { Text(text = "Set as Default", color = SuroColors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) } }

            // Top Live Mini-Preview Card
            StudioLivePreviewCard(
                theme = previewTheme,
                font = previewFont,
                intro = previewIntro,
                icon = previewIcon,
                badge = previewBadge,
                brassRing = previewRing,
                userDisplayName = userDisplayName.ifBlank { "Suro Listener" },
                ogBadgeText = ogBadgeText,
            )

            // 5 Clean Tabs
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val interaction = remember { MutableInteractionSource() }
                    val bg by animateColorAsState(
                        targetValue = if (selected) SuroColors.SurfaceHighest else SuroColors.Surface,
                        animationSpec = SuroPassMotion.colorSpec(),
                        label = "studioTabBg",
                    )
                    val border by animateColorAsState(
                        targetValue = if (selected) SuroColors.Brass else SuroColors.Divider.copy(alpha = 0.6f),
                        animationSpec = SuroPassMotion.colorSpec(),
                        label = "studioTabBorder",
                    )
                    Surface(
                        modifier =
                            Modifier
                                .suroPressScale(interaction)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(interactionSource = interaction, indication = null) {
                                    SuroPassHaptics.performControlTick(view)
                                    activeTab = tab
                                    statusNotice = null
                                },
                        shape = RoundedCornerShape(999.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border),
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {

            // Tab Body with silky crossfade/slide transition
            SuroPassAnimatedTabContent(
                targetState = activeTab,
                label = "studioTabBody",
            ) { currentTab ->
                when (currentTab) {
                StudioTab.VIBES -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AutoDayNightShiftCard(
                            schedule = schedule,
                            hasPassAccess = hasPassAccess,
                            onToggle = {
                                SuroPassHaptics.performControlTick(view)
                                if (!hasPassAccess) {
                                    onRequestUnlock(SuroGatedFeature.AUTO_DAY_NIGHT_VIBE)
                                } else {
                                    val next = schedule.copy(enabled = !schedule.enabled)
                                    SuroCustomizationStore.updateDayNightSchedule(context, next, hasPassAccess = true)
                                    previewTheme = SuroCustomizationState.activeTheme
                                    previewFont = SuroCustomizationState.activeFont
                                    previewIntro = SuroCustomizationState.activeIntro
                                    statusNotice =
                                        if (next.enabled) {
                                            "Auto Day / Night Shift enabled (6 AM & 8 PM)."
                                        } else {
                                            "Auto Day / Night Shift paused."
                                        }
                                }
                            },
                            onCycleDayPreset = {
                                SuroPassHaptics.performControlTick(view)
                                if (!hasPassAccess) {
                                    onRequestUnlock(SuroGatedFeature.AUTO_DAY_NIGHT_VIBE)
                                } else {
                                    val presets = SuroVibePresets.all
                                    val cur = presets.indexOfFirst { it.presetId == schedule.dayPresetId }.coerceAtLeast(0)
                                    val nextPreset = presets[(cur + 1) % presets.size]
                                    SuroCustomizationStore.updateDayNightSchedule(
                                        context,
                                        schedule.copy(dayPresetId = nextPreset.presetId),
                                        hasPassAccess = true,
                                    )
                                    statusNotice = "Day Vibe set to ${nextPreset.name}."
                                }
                            },
                            onCycleNightPreset = {
                                SuroPassHaptics.performControlTick(view)
                                if (!hasPassAccess) {
                                    onRequestUnlock(SuroGatedFeature.AUTO_DAY_NIGHT_VIBE)
                                } else {
                                    val presets = SuroVibePresets.all
                                    val cur = presets.indexOfFirst { it.presetId == schedule.nightPresetId }.coerceAtLeast(0)
                                    val nextPreset = presets[(cur + 1) % presets.size]
                                    SuroCustomizationStore.updateDayNightSchedule(
                                        context,
                                        schedule.copy(nightPresetId = nextPreset.presetId),
                                        hasPassAccess = true,
                                    )
                                    statusNotice = "Night Vibe set to ${nextPreset.name}."
                                }
                            },
                        )

                        SuroPassSectionDivider()

                        val savedCount = customSlots.count { it.isSaved }
                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        SuroPassHaptics.performControlTick(view)
                                        showCustomSlotsExpanded = !showCustomSlotsExpanded
                                    },
                            shape = RoundedCornerShape(16.dp),
                            color = SuroColors.SurfaceRaised,
                            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "My Custom Vibes (3 Slots)",
                                        color = SuroColors.GoldLight,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (savedCount > 0) "$savedCount saved • Tap to switch or update" else "Save your own setups for 1-tap switching",
                                        color = SuroColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                                Text(
                                    text = if (showCustomSlotsExpanded) "Hide ▲" else "Manage ▼",
                                    color = SuroColors.Brass,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = showCustomSlotsExpanded,
                            enter = fadeIn() + expandVertically(animationSpec = SuroPassMotion.dampedSpring()),
                            exit = fadeOut() + shrinkVertically(animationSpec = SuroPassMotion.dampedSpring()),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                customSlots.forEach { slot ->
                            CustomVibeSlotCard(
                                slot = slot,
                                hasPassAccess = hasPassAccess,
                                isEditingName = editingSlotIndex == slot.slotIndex,
                                nameDraft = slotNameDraft,
                                onNameDraftChange = { slotNameDraft = it },
                                onStartSave = {
                                    SuroPassHaptics.performControlTick(view)
                                    if (!hasPassAccess) {
                                        onRequestUnlock(SuroGatedFeature.CUSTOM_VIBE_SLOTS)
                                    } else {
                                        editingSlotIndex = slot.slotIndex
                                        slotNameDraft = slot.name
                                    }
                                },
                                onConfirmSave = {
                                    SuroPassHaptics.performPrimaryPulse(view)
                                    SuroCustomizationStore.saveCustomVibeSlot(context, slot.slotIndex, slotNameDraft)
                                    statusNotice = "Saved current vibe to \"${slotNameDraft.trim().ifBlank { slot.name }}\"."
                                    editingSlotIndex = null
                                },
                                onCancelSave = { editingSlotIndex = null },
                                onApplySlot = {
                                    SuroPassHaptics.performPrimaryPulse(view)
                                    if (!hasPassAccess) {
                                        onRequestUnlock(SuroGatedFeature.CUSTOM_VIBE_SLOTS)
                                    } else {
                                        val applied = SuroCustomizationStore.applyCustomVibeSlot(context, slot.slotIndex)
                                        if (applied != null) {
                                            previewPresetId = null
                                            previewTheme = SuroCustomizationState.activeTheme
                                            previewFont = SuroCustomizationState.activeFont
                                            previewIntro = SuroCustomizationState.activeIntro
                                            previewIcon = SuroCustomizationState.activeIcon
                                            previewBadge = SuroCustomizationState.activeBadge
                                            previewRing = SuroCustomizationState.brassProfileRingEnabled
                                            statusNotice = "Switched to \"${applied.name}\"!"
                                        }
                                    }
                                },
                            )
                        }
                            }
                        }

                        SuroPassSectionDivider()

                        Text(
                            text = "CURATED 1-TAP VIBE PRESETS",
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                        )
                        SuroVibePresets.all.forEach { preset ->
                            val presetTheme = SuroPaidThemes.byId(preset.themeId)
                            val isSelected = previewPresetId == preset.presetId
                            StudioOptionRow(
                                title = preset.name,
                                subtitle = "${presetTheme.displayName} • ${preset.defaultStage.lowercase().replaceFirstChar { it.uppercase() }} Stage",
                                selected = isSelected,
                                locked = !hasPassAccess,
                                leading = {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(presetTheme.bg, presetTheme.accentPrimary),
                                                    ),
                                                ).border(1.dp, presetTheme.accentLight.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                    )
                                },
                                onClick = {
                                    previewPresetId = preset.presetId
                                    previewTheme = presetTheme
                                    previewFont = SuroPassFontId.byId(preset.fontId)
                                    previewIntro = SuroPassIntroId.byId(preset.introId)
                                    previewIcon = SuroPassIconId.byId(preset.iconId)
                                    previewBadge = SuroProfileBadgeId.byId(preset.badgeId)
                                    previewRing = true
                                },
                            )
                        }
                    }
                }

                StudioTab.THEMES -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SuroPaidThemes.allThemes.forEach { theme ->
                            StudioOptionRow(
                                title = theme.displayName,
                                subtitle = theme.tagline,
                                selected = previewTheme.id == theme.id,
                                locked = theme.isPassOnly && !hasPassAccess,
                                leading = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(theme.bg)
                                                    .border(1.dp, theme.divider, CircleShape),
                                        )
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(theme.accentPrimary),
                                        )
                                    }
                                },
                                onClick = {
                                    previewPresetId = null
                                    previewTheme = theme
                                },
                            )
                        }
                    }
                }

                StudioTab.ICONS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "LAUNCHER APP ICONS",
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                        )
                        SuroPassIconId.entries.forEach { icon ->
                            StudioOptionRow(
                                title = icon.displayName,
                                subtitle = if (icon.isPassOnly) "1024px adaptive launcher icon" else "Signature Suro default icon",
                                selected = previewIcon == icon,
                                locked = icon.isPassOnly && !hasPassAccess,
                                leading = {
                                    Image(
                                        painter = painterResource(id = passIconDrawableRes(icon)),
                                        contentDescription = icon.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier =
                                            Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, SuroColors.Divider, RoundedCornerShape(10.dp)),
                                    )
                                },
                                onClick = {
                                    previewPresetId = null
                                    previewIcon = icon
                                },
                            )
                        }

                        SuroPassSectionDivider()

                        Text(
                            text = "CLIMATIC LAUNCH INTROS (60FPS)",
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                        )
                        SuroIntroMiniPreviewCard(intro = previewIntro)
                        SuroPassIntroId.entries.forEach { intro ->
                            StudioOptionRow(
                                title = intro.displayName,
                                subtitle = if (intro.isPassOnly) "5-beat motion choreography + docked pill" else "Default Obsidian Orbit choreography",
                                selected = previewIntro == intro,
                                locked = intro.isPassOnly && !hasPassAccess,
                                leading = {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.radialGradient(
                                                        listOf(Color(intro.primaryHex), Color(intro.bgHex)),
                                                    ),
                                                ).border(1.dp, Color(intro.lightHex).copy(alpha = 0.6f), CircleShape),
                                    )
                                },
                                onClick = {
                                    previewPresetId = null
                                    previewIntro = intro
                                },
                            )
                        }
                    }
                }

                StudioTab.FONTS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SuroPassFontId.entries.forEach { font ->
                            val sampleFamily = suroDisplayFontFamily(font)
                            StudioOptionRow(
                                title = font.displayName,
                                subtitle = font.pairingNote,
                                selected = previewFont == font,
                                locked = font.isPassOnly && !hasPassAccess,
                                leading = {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(SuroColors.SurfaceRaised),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Aa",
                                            fontFamily = sampleFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = SuroColors.GoldLight,
                                        )
                                    }
                                },
                                onClick = {
                                    previewPresetId = null
                                    previewFont = font
                                },
                            )
                        }
                    }
                }

                StudioTab.FLEX -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudioOptionRow(
                            title = "Warm Brass Profile Ring",
                            subtitle = if (previewRing) "Glowing brass halo enabled on your avatar" else "Subtle default border",
                            selected = previewRing,
                            locked = !hasPassAccess,
                            leading = {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(SuroColors.SurfaceRaised)
                                            .border(
                                                width = if (previewRing) 2.dp else 1.dp,
                                                color = if (previewRing) SuroColors.Brass else SuroColors.Divider,
                                                shape = CircleShape,
                                            ),
                                )
                            },
                            onClick = {
                                previewPresetId = null
                                previewRing = !previewRing
                            },
                        )

                        SuroProfileBadgeId.entries.forEach { badge ->
                            StudioOptionRow(
                                title = badge.label,
                                subtitle = if (badge.isPassOnly) "Displayed next to your Profile name" else "Hide supporter badge",
                                selected = previewBadge == badge,
                                locked = badge.isPassOnly && !hasPassAccess,
                                leading = {
                                    SuroPassBrassBadge(
                                        text = if (badge == SuroProfileBadgeId.NONE) "OFF" else badge.id,
                                    )
                                },
                                onClick = {
                                    SuroPassHaptics.performControlTick(view)
                                    previewPresetId = null
                                    previewBadge = badge
                                },
                            )
                        }

                        SuroPassSectionDivider()

                        Text(
                            text = "TACTILE STUDIO (CUSTOM HAPTICS)",
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                        )
                        SuroHapticStyle.entries.forEach { style ->
                            StudioOptionRow(
                                title = style.displayName,
                                subtitle = style.tagline,
                                selected = previewHaptic == style,
                                locked = style.isPassOnly && !hasPassAccess,
                                leading = {
                                    SuroPassBrassBadge(
                                        text =
                                            when (style) {
                                                SuroHapticStyle.OFF -> "OFF"
                                                SuroHapticStyle.VINYL_CLICK -> "CLICK"
                                                SuroHapticStyle.SOFT_PULSE -> "PULSE"
                                            },
                                    )
                                },
                                onClick = {
                                    SuroPassHaptics.performControlTick(view, overrideStyle = style)
                                    previewPresetId = null
                                    previewHaptic = style
                                },
                            )
                        }
                    }
                }
                }
            }

            }
            if (statusNotice != null) {
                Text(
                    text = statusNotice.orEmpty(),
                    color = SuroColors.Sage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            SuroPassSectionDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (previewTheme.isPassOnly && !hasPassAccess) {
                    val smoothDismiss = LocalSuroSheetDismiss.current ?: onDismiss
                    SuroPassSecondaryButton(
                        text = "Try 60s Live ✦",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val chosenTheme = previewTheme
                            val started =
                                com.metrolist.shared.suro.SuroPassGate.startLiveTaste(
                                    feature = SuroGatedFeature.PAID_THEMES,
                                    label = chosenTheme.displayName,
                                    onApply = { SuroCustomizationState.activeTheme = chosenTheme },
                                    onRevert = {
                                        if (!com.metrolist.shared.suro.SuroPassGate.hasPassAccess.value) {
                                            SuroCustomizationState.activeTheme = SuroPaidThemes.ObsidianOlive
                                        }
                                    },
                                )
                            if (started) { liveTasteStarted = true
                                smoothDismiss()
                            }
                        },
                    )
                } else {
                    SuroPassSecondaryButton(
                        text = "Reset Default",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            SuroCustomizationStore.resetToDefault(context); committedTheme = SuroPaidThemes.ObsidianOlive; committedFont = SuroPassFontId.MANROPE_DEFAULT; committedBadge = SuroProfileBadgeId.NONE; committedRing = false
                            previewTheme = SuroPaidThemes.ObsidianOlive
                            previewFont = SuroPassFontId.MANROPE_DEFAULT
                            previewIntro = SuroPassIntroId.OBSIDIAN_ORBIT
                            previewIcon = SuroPassIconId.DEFAULT
                            previewBadge = SuroProfileBadgeId.NONE
                            previewRing = false
                            previewHaptic = SuroHapticStyle.OFF
                            previewPresetId = null
                            editingSlotIndex = null
                            statusNotice = "Restored Obsidian Olive defaults."
                        },
                    )
                }
                SuroPassPrimaryButton(
                    text = when { previewUsesPass                     text = if (previewUsesPass && !hasPassAccess) "Unlock & Apply ✦" else "Apply Changes",                    text = if (previewUsesPass && !hasPassAccess) "Unlock & Apply ✦" else "Apply Changes", !hasPassAccess -> "Unlock & Apply ✦"; justApplied -> "✓ Applied!"; else -> "Apply Changes" },
                    modifier = Modifier.weight(1.35f),
                    onClick = {
                        if (previewUsesPass && !hasPassAccess) {
                            val gated =
                                when (activeTab) {
                                    StudioTab.VIBES -> SuroGatedFeature.VIBE_PRESETS
                                    StudioTab.THEMES -> SuroGatedFeature.PAID_THEMES
                                    StudioTab.ICONS ->
                                        if (previewIntro.isPassOnly) SuroGatedFeature.CLIMATIC_INTROS else SuroGatedFeature.CUSTOM_ICONS
                                    StudioTab.FONTS -> SuroGatedFeature.CUSTOM_FONTS
                                    StudioTab.FLEX ->
                                        if (previewHaptic.isPassOnly) SuroGatedFeature.TACTILE_HAPTICS else SuroGatedFeature.PROFILE_FLEX
                                }
                            onRequestUnlock(gated)
                            return@SuroPassPrimaryButton
                        }
                        val preset = SuroVibePresets.all.firstOrNull { it.presetId == previewPresetId }
                        if (preset != null) {
                            SuroCustomizationStore.applyVibePreset(context, preset, updateLauncherIcon = false); committedTheme = SuroCustomizationState.activeTheme; committedFont = SuroCustomizationState.activeFont; committedBadge = SuroCustomizationState.activeBadge; committedRing = SuroCustomizationState.brassProfileRingEnabled
                            statusNotice = "✓ Applied ${preset.name} vibe live!"
                            justApplied = true; android.widget.Toast.makeText(context, statusNotice, android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            SuroCustomizationStore.applyTheme(context, previewTheme)
                            SuroCustomizationStore.applyFont(context, previewFont)
                            SuroCustomizationStore.applyIntro(context, previewIntro)
                            val iconChanged = previewIcon != SuroCustomizationState.activeIcon; if (iconChanged) SuroCustomizationStore.applyIcon(context, previewIcon); committedTheme = previewTheme; committedFont = previewFont; committedBadge = previewBadge; committedRing = previewRing
                            SuroCustomizationStore.applyProfileFlex(context, previewBadge, previewRing)
                            SuroCustomizationStore.applyHapticStyle(context, previewHaptic)
                            SuroPassHaptics.performPrimaryPulse(view, overrideStyle = previewHaptic)
                            statusNotice = "✓ Applied live! Your new Suro look is saved."
                            justApplied = true; android.widget.Toast.makeText(context, statusNotice, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StudioLivePreviewCard(
    theme: SuroThemePalette,
    font: SuroPassFontId,
    intro: SuroPassIntroId,
    icon: SuroPassIconId,
    badge: SuroProfileBadgeId,
    brassRing: Boolean,
    userDisplayName: String,
    ogBadgeText: String? = null,
) {
    val displayFont = suroDisplayFontFamily(font)
    val uiFont = suroUiFontFamily(font)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = theme.bg,
        border = BorderStroke(1.dp, theme.divider),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(theme.surface, theme.bg),
                        ),
                    ).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(id = passIconDrawableRes(icon)),
                        contentDescription = icon.displayName,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (brassRing) 2.dp else 1.dp,
                                    color = if (brassRing) theme.accentPrimary else theme.divider,
                                    shape = CircleShape,
                                ),
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = userDisplayName,
                                fontFamily = displayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = theme.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (badge != SuroProfileBadgeId.NONE) {
                                Box(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(theme.accentPrimary.copy(alpha = 0.22f))
                                            .border(1.dp, theme.accentPrimary.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = badge.label,
                                        fontFamily = uiFont,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.accentLight,
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${theme.displayName} • ${font.displayName}",
                            fontFamily = uiFont,
                            fontSize = 11.sp,
                            color = theme.textSecondary,
                        )
                        if (!ogBadgeText.isNullOrBlank()) {
                            Text(
                                text = ogBadgeText,
                                fontFamily = uiFont,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.accentPrimary,
                            )
                        }
                    }
                }
            }

            // Mini player & intro pill preview
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceRaised)
                        .border(1.dp, theme.divider.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Raat Bhar • Studio Master",
                        fontFamily = displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = theme.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Intro: ${intro.displayName}",
                        fontFamily = uiFont,
                        fontSize = 11.sp,
                        color = theme.textSecondary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(theme.accentPrimary)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "PLAY",
                        fontFamily = uiFont,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = theme.onAccentPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    locked: Boolean,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) SuroColors.SurfaceHighest else SuroColors.Surface,
        animationSpec = SuroPassMotion.colorSpec(),
        label = "studioOptBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) SuroColors.Brass else SuroColors.Divider.copy(alpha = 0.55f),
        animationSpec = SuroPassMotion.colorSpec(),
        label = "studioOptBorder",
    )

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .suroPressScale(interaction)
                .clip(RoundedCornerShape(18.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            leading()
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        color = SuroColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                    if (locked) {
                        SuroPassBrassBadge(text = "PASS ✦")
                    }
                }
                Text(
                    text = subtitle,
                    color = SuroColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (selected) SuroColors.Brass else Color.Transparent)
                        .border(1.5.dp, if (selected) SuroColors.GoldLight else SuroColors.Divider, CircleShape),
            )
        }
    }
}

private fun passIconDrawableRes(icon: SuroPassIconId): Int =
    when (icon) {
        SuroPassIconId.DEFAULT -> R.drawable.ic_launcher_foreground
        SuroPassIconId.AURUM_NOIR -> R.drawable.ic_pass_aurum_noir
        SuroPassIconId.LIQUID_MERCURY -> R.drawable.ic_pass_liquid_mercury
        SuroPassIconId.MONOLITH_CERAMIC -> R.drawable.ic_pass_monolith_ceramic
        SuroPassIconId.RAAT_RESHAM -> R.drawable.ic_pass_raat_resham
        SuroPassIconId.STUDIO_HARDWARE -> R.drawable.ic_pass_studio_hardware
        SuroPassIconId.ZENITH_PRISM -> R.drawable.ic_pass_zenith_prism
    }


@Composable
private fun AutoDayNightShiftCard(
    schedule: SuroDayNightSchedule,
    hasPassAccess: Boolean,
    onToggle: () -> Unit,
    onCycleDayPreset: () -> Unit,
    onCycleNightPreset: () -> Unit,
) {
    val dayName = SuroVibePresets.all.firstOrNull { it.presetId == schedule.dayPresetId }?.name ?: "Analog Vinyl Cafe"
    val nightName = SuroVibePresets.all.firstOrNull { it.presetId == schedule.nightPresetId }?.name ?: "Late-Night Velvet"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (schedule.enabled && hasPassAccess) SuroColors.SurfaceHighest else SuroColors.Surface,
        border =
            BorderStroke(
                1.dp,
                if (schedule.enabled && hasPassAccess) SuroColors.Brass else SuroColors.Divider.copy(alpha = 0.65f),
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Auto Day / Night Shift",
                            color = SuroColors.GoldLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!hasPassAccess) {
                            SuroPassBrassBadge(text = "PASS ✦")
                        }
                    }
                    Text(
                        text = "Shifts vibe automatically at 6 AM & 8 PM without restarting",
                        color = SuroColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                Surface(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggle),
                    shape = RoundedCornerShape(999.dp),
                    color = if (schedule.enabled && hasPassAccess) SuroColors.Brass else SuroColors.SurfaceRaised,
                    border = BorderStroke(1.dp, if (schedule.enabled && hasPassAccess) SuroColors.GoldLight else SuroColors.Divider),
                ) {
                    Text(
                        text = if (schedule.enabled && hasPassAccess) "ON" else "OFF",
                        color = if (schedule.enabled && hasPassAccess) SuroColors.Background else SuroColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCycleDayPreset),
                    shape = RoundedCornerShape(12.dp),
                    color = SuroColors.SurfaceRaised,
                    border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "DAY (6 AM–8 PM)",
                            color = SuroColors.TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = dayName,
                            color = SuroColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCycleNightPreset),
                    shape = RoundedCornerShape(12.dp),
                    color = SuroColors.SurfaceRaised,
                    border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "NIGHT (8 PM–6 AM)",
                            color = SuroColors.TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = nightName,
                            color = SuroColors.GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomVibeSlotCard(
    slot: SuroCustomVibeSlot,
    hasPassAccess: Boolean,
    isEditingName: Boolean,
    nameDraft: String,
    onNameDraftChange: (String) -> Unit,
    onStartSave: () -> Unit,
    onConfirmSave: () -> Unit,
    onCancelSave: () -> Unit,
    onApplySlot: () -> Unit,
) {
    val slotTheme = SuroPaidThemes.byId(slot.themeId)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SuroColors.Surface,
        border = BorderStroke(1.dp, if (slot.isSaved) SuroColors.Brass.copy(alpha = 0.55f) else SuroColors.Divider.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (slot.isSaved) {
                                    Brush.linearGradient(listOf(slotTheme.bg, slotTheme.accentPrimary))
                                } else {
                                    Brush.linearGradient(listOf(SuroColors.SurfaceRaised, SuroColors.SurfaceHighest))
                                },
                            ).border(1.dp, SuroColors.Divider, RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = slot.name,
                            color = SuroColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!hasPassAccess) {
                            SuroPassBrassBadge(text = "PASS ✦")
                        }
                    }
                    Text(
                        text =
                            if (slot.isSaved) {
                                "${slotTheme.displayName} • ${SuroPassFontId.byId(slot.fontId).displayName} • ${slot.stageName.lowercase().replaceFirstChar { it.uppercase() }} • ${slot.audioModeName}"
                            } else {
                                "Empty slot • Save your active setup for 1-tap switch"
                            },
                        color = SuroColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (slot.isSaved) {
                    Surface(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onApplySlot),
                        shape = RoundedCornerShape(999.dp),
                        color = SuroColors.Brass,
                    ) {
                        Text(
                            text = "Apply",
                            color = SuroColors.Background,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                Surface(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onStartSave),
                    shape = RoundedCornerShape(999.dp),
                    color = SuroColors.SurfaceRaised,
                    border = BorderStroke(1.dp, SuroColors.Divider),
                ) {
                    Text(
                        text = if (slot.isSaved) "Update" else "Save",
                        color = SuroColors.GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            if (isEditingName) {
                SuroPassTextField(
                    value = nameDraft,
                    onValueChange = onNameDraftChange,
                    label = "Slot Name (e.g. Late Night Drive, Gym)",
                    placeholder = "Enter vibe name",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuroPassSecondaryButton(
                        text = "Cancel",
                        modifier = Modifier.weight(1f),
                        onClick = onCancelSave,
                    )
                    SuroPassPrimaryButton(
                        text = "Save Current Look",
                        modifier = Modifier.weight(1.4f),
                        onClick = onConfirmSave,
                    )
                }
            }
        }
    }
}
