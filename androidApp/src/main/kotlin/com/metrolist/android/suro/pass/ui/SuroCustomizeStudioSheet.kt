package com.metrolist.android.suro.pass.ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.R
import com.metrolist.android.suro.pass.SuroCustomizationStore
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomizationState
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
    onRequestUnlock: (SuroGatedFeature) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(StudioTab.VIBES) }
    var previewTheme by remember { mutableStateOf(SuroCustomizationState.activeTheme) }
    var previewFont by remember { mutableStateOf(SuroCustomizationState.activeFont) }
    var previewIntro by remember { mutableStateOf(SuroCustomizationState.activeIntro) }
    var previewIcon by remember { mutableStateOf(SuroCustomizationState.activeIcon) }
    var previewBadge by remember { mutableStateOf(SuroCustomizationState.activeBadge) }
    var previewRing by remember { mutableStateOf(SuroCustomizationState.brassProfileRingEnabled) }
    var previewPresetId by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val previewUsesPass =
        previewTheme.isPassOnly ||
            previewFont.isPassOnly ||
            previewIntro.isPassOnly ||
            previewIcon.isPassOnly ||
            previewBadge.isPassOnly ||
            previewRing

    SuroPassSheetContainer(onDismiss = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SuroPassSheetHeader(
                title = "Customize Suro ✦",
                subtitle = if (hasPassAccess) "Suro Pass Active • Live Studio" else "Preview free • Apply Pass items with Suro Pass",
                badgeText = if (hasPassAccess) "PASS" else "PREVIEW",
                onClose = onDismiss,
            )

            // Top Live Mini-Preview Card
            StudioLivePreviewCard(
                theme = previewTheme,
                font = previewFont,
                intro = previewIntro,
                icon = previewIcon,
                badge = previewBadge,
                brassRing = previewRing,
                userDisplayName = userDisplayName.ifBlank { "Suro Listener" },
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

            // Tab Body
            when (activeTab) {
                StudioTab.VIBES -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                subtitle = if (icon.isPassOnly) "1024px adaptive launcher icon" else "Signature v14.1.9 default icon",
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
                                    previewPresetId = null
                                    previewBadge = badge
                                },
                            )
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
                SuroPassSecondaryButton(
                    text = "Reset Default",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        SuroCustomizationStore.resetToDefault(context)
                        previewTheme = SuroPaidThemes.ObsidianOlive
                        previewFont = SuroPassFontId.MANROPE_DEFAULT
                        previewIntro = SuroPassIntroId.OBSIDIAN_ORBIT
                        previewIcon = SuroPassIconId.DEFAULT
                        previewBadge = SuroProfileBadgeId.NONE
                        previewRing = false
                        previewPresetId = null
                        statusNotice = "Restored Obsidian Olive defaults."
                    },
                )
                SuroPassPrimaryButton(
                    text = if (previewUsesPass && !hasPassAccess) "Unlock & Apply ✦" else "Apply Changes",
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
                                    StudioTab.FLEX -> SuroGatedFeature.PROFILE_FLEX
                                }
                            onRequestUnlock(gated)
                            return@SuroPassPrimaryButton
                        }
                        val preset = SuroVibePresets.all.firstOrNull { it.presetId == previewPresetId }
                        if (preset != null) {
                            SuroCustomizationStore.applyVibePreset(context, preset)
                            statusNotice = "Applied ${preset.name} vibe!"
                        } else {
                            SuroCustomizationStore.applyTheme(context, previewTheme)
                            SuroCustomizationStore.applyFont(context, previewFont)
                            SuroCustomizationStore.applyIntro(context, previewIntro)
                            SuroCustomizationStore.applyIcon(context, previewIcon)
                            SuroCustomizationStore.applyProfileFlex(context, previewBadge, previewRing)
                            statusNotice = "Saved your Suro Studio look."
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
