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

@Composable
internal fun StudioLivePreviewCard(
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
internal fun StudioOptionRow(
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

internal fun passIconDrawableRes(icon: SuroPassIconId): Int =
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
internal fun AutoDayNightShiftCard(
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
internal fun CustomVibeSlotCard(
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
