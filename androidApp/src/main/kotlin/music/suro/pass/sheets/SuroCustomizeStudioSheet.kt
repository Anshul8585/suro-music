package music.suro.pass.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroHapticStyle
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassFontId
import music.suro.pass.core.SuroPassIconId
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassThemeId
import music.suro.pass.core.SuroPlayerMode
import music.suro.pass.core.SuroProfileBadgeId
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 06 (100% Prototype-Identical): Customize Studio Master Hub.
 * Routes all 6 categories (Themes, Fonts, Stages, Icons, Profile Flex, Haptics)
 * while keeping official defaults cleanly labeled as "Official Default".
 * Free users get live preview; tapping Apply on a locked item opens Tab 03 (Contextual Unlock).
 */
@Composable
fun SuroCustomizeStudioSheet(
    store: SuroPassStore,
    initialTabIndex: Int = 0,
    nowPlayingTitle: String = "Kesariya (Acoustic)",
    nowPlayingArtist: String = "Arijit Singh • Suro Spatial",
    onApplyAppIcon: (SuroPassIconId) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var selectedCategory by remember { mutableIntStateOf(initialTabIndex.coerceIn(0, 5)) }
    var autoDayNight by remember { mutableStateOf(false) }

    val categories = listOf("Themes", "Fonts", "Stages", "Icons", "Profile Flex", "Haptics")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SuroLuxuryColors.ElevatedSurface,
                        SuroLuxuryColors.ObsidianOlive,
                        SuroLuxuryColors.Void
                    )
                )
            )
            .suroInnerVignette(0.32f)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Customize Studio",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (uiState.hasPassEntitlement) SuroLuxuryColors.WarmBrass.copy(alpha = 0.18f)
                            else SuroLuxuryColors.BotanicalSage.copy(alpha = 0.14f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (uiState.hasPassEntitlement) "PASS ACTIVE" else "PREVIEW",
                        color = if (uiState.hasPassEntitlement) SuroLuxuryColors.Champagne else SuroLuxuryColors.BotanicalSage,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .suroPressScale()
                    .clip(CircleShape)
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("×", color = SuroLuxuryColors.MutedBone, fontSize = 16.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Mini Stage Preview Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.85.dp)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(SuroLuxuryColors.WarmBrass, SuroLuxuryColors.Void)
                        )
                    )
                    .then(
                        if (uiState.brassRingEnabled) Modifier.suroBrassHairlineBorder(CircleShape, width = 2.dp)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("✦", color = SuroLuxuryColors.RimGold, fontSize = 16.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nowPlayingTitle,
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = nowPlayingArtist,
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${uiState.selectedThemeId.name.replace('_', ' ')} • ${uiState.selectedStageMode.name}",
                    color = SuroLuxuryColors.WarmBrass,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6 Category Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEachIndexed { idx, label ->
                val active = idx == selectedCategory
                Box(
                    modifier = Modifier
                        .suroPressScale()
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f)
                            else SuroLuxuryColors.ObsidianOlive
                        )
                        .suroBrassHairlineBorder(
                            RoundedCornerShape(50),
                            width = if (active) 1.dp else 0.65.dp
                        )
                        .clickable { selectedCategory = idx }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) SuroLuxuryColors.Champagne else SuroLuxuryColors.MutedBone,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Category Options Grid
        when (selectedCategory) {
            0 -> StudioOptionWrap(
                items = SuroPassThemeId.entries.map { id ->
                    Triple(
                        id.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                        if (id == SuroPassThemeId.OBSIDIAN_OLIVE) "Official Default" else "Suro Pass ✦",
                        id == uiState.selectedThemeId
                    ) to {
                        if (id == SuroPassThemeId.OBSIDIAN_OLIVE || uiState.hasPassEntitlement) {
                            store.setTheme(id)
                        } else {
                            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock(id.name.replace('_', ' '), "theme"))
                        }
                    }
                }
            )
            1 -> StudioOptionWrap(
                items = SuroPassFontId.entries.map { id ->
                    Triple(
                        id.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                        if (id == SuroPassFontId.MANROPE_DEFAULT) "Official Default" else "Display Only (Lyrics Manrope)",
                        id == uiState.selectedFontId
                    ) to {
                        if (id == SuroPassFontId.MANROPE_DEFAULT || uiState.hasPassEntitlement) {
                            store.setFont(id)
                        } else {
                            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock(id.name.replace('_', ' '), "font"))
                        }
                    }
                }
            )
            2 -> StudioOptionWrap(
                items = SuroPlayerMode.entries.map { mode ->
                    Triple(
                        mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        when (mode) {
                            SuroPlayerMode.MODERN -> "Official Default"
                            SuroPlayerMode.VINYL -> "33⅓ RPM Scratch"
                            SuroPlayerMode.CASSETTE -> "Analog Dual-Spool"
                        },
                        mode == uiState.selectedStageMode
                    ) to {
                        if (mode == SuroPlayerMode.MODERN || uiState.hasPassEntitlement) {
                            store.setPlayerStage(mode)
                        } else {
                            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("${mode.name} Stage", "stage"))
                        }
                    }
                }
            )
            3 -> StudioOptionWrap(
                items = SuroPassIconId.entries.map { icon ->
                    Triple(
                        icon.name.lowercase().replaceFirstChar { it.uppercase() },
                        if (icon == SuroPassIconId.DEFAULT) "Official Default" else "Indian-Craft Collector",
                        icon == uiState.selectedIconId
                    ) to {
                        if (icon == SuroPassIconId.DEFAULT || uiState.hasPassEntitlement) {
                            store.setAppIcon(icon)
                            onApplyAppIcon(icon)
                        } else {
                            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("${icon.name} Icon", "icon"))
                        }
                    }
                }
            )
            4 -> StudioOptionWrap(
                items = SuroProfileBadgeId.entries.map { badge ->
                    Triple(
                        badge.name.lowercase().replaceFirstChar { it.uppercase() },
                        if (badge == SuroProfileBadgeId.NONE) "Official Default" else "Profile Badge ✦",
                        badge == uiState.profileBadge
                    ) to {
                        if (badge == SuroProfileBadgeId.NONE || uiState.hasPassEntitlement) {
                            store.setProfileFlex(badge, badge != SuroProfileBadgeId.NONE)
                        } else {
                            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("${badge.name} Badge", "badge"))
                        }
                    }
                }
            )
            else -> StudioOptionWrap(
                items = SuroHapticStyle.entries.map { style ->
                    Triple(
                        style.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                        if (style == SuroHapticStyle.OFF) "Official Default" else "Tactile Engine",
                        style == uiState.hapticStyle
                    ) to {
                        if (style == SuroHapticStyle.OFF || uiState.hasPassEntitlement) {
                            store.setHapticStyle(style)
                        } else {
                            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("Tactile Haptics", "haptics"))
                        }
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Auto Day / Night Card (exact prototype copy)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(16.dp), width = 0.75.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "☀︎  Auto Day / Night",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Day: Royal Amber • Night: Midnight Velvet",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor
                )
            }
            Switch(
                checked = autoDayNight,
                onCheckedChange = { checked ->
                    if (uiState.hasPassEntitlement) autoDayNight = checked
                    else store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("Auto Day / Night", "day_night"))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = SuroLuxuryColors.Void,
                    checkedTrackColor = SuroLuxuryColors.WarmBrass
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bottom Apply Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "All studio changes synced",
                color = SuroLuxuryColors.BotanicalSage,
                fontSize = 12.sp
            )
            SuroBrassPrimaryButton(
                text = "Applied ✦",
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun StudioOptionWrap(
    items: List<Pair<Triple<String, String, Boolean>, () -> Unit>>
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (meta, onClick) ->
                    val (title, subtitle, selected) = meta
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                if (selected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f)
                                else SuroLuxuryColors.ObsidianOlive
                            )
                            .suroBrassHairlineBorder(
                                RoundedCornerShape(15.dp),
                                width = if (selected) 1.1.dp else 0.7.dp
                            )
                            .clickable(onClick = onClick)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = title,
                            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = if (subtitle.contains("Official")) SuroLuxuryColors.BotanicalSage else SuroLuxuryColors.MutedBone,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}