package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroCustomizationStore
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroHapticStyle as SharedHaptic
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId as SharedFont
import com.metrolist.shared.ui.theme.SuroPassIconId as SharedIcon
import com.metrolist.shared.ui.theme.SuroPassIntroId as SharedIntro
import com.metrolist.shared.ui.theme.SuroProfileBadgeId as SharedBadge
import music.suro.pass.core.SuroHapticStyle as V3Haptic
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassFontId as V3Font
import music.suro.pass.core.SuroPassIconId as V3Icon
import music.suro.pass.core.SuroPassIntroId as V3Intro
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassThemeId as V3Theme
import music.suro.pass.core.SuroPassUiState
import music.suro.pass.core.SuroProfileBadgeId as V3Badge
import music.suro.pass.sheets.SuroCustomizeStudioSheet as SuroCustomizeStudioV3

@Composable
fun SuroCustomizeStudioSheet(
    hasPassAccess: Boolean,
    userDisplayName: String,
    ogBadgeText: String? = null,
    onRequestUnlock: (SuroGatedFeature) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun toV3Theme(name: String) = V3Theme.entries.firstOrNull { it.name.replace("_", " ").equals(name, true) } ?: V3Theme.OBSIDIAN_OLIVE
    fun toSharedTheme(t: V3Theme) = listOf(SuroPaidThemes.ObsidianOlive, SuroPaidThemes.RaatResham, SuroPaidThemes.AMOLEDTitanium, SuroPaidThemes.KyotoEspresso, SuroPaidThemes.MidnightSapphire, SuroPaidThemes.HardwareSlate, SuroPaidThemes.CrimsonVelvet).firstOrNull { it.displayName.equals(t.name.replace("_", " "), true) } ?: SuroPaidThemes.ObsidianOlive
    fun toV3Font(f: SharedFont) = V3Font.entries.firstOrNull { f.displayName.contains(it.name.substringBefore("_"), true) } ?: V3Font.MANROPE_DEFAULT
    fun toSharedFont(f: V3Font) = SharedFont.entries.firstOrNull { it.displayName.contains(f.name.substringBefore("_"), true) } ?: SharedFont.MANROPE_DEFAULT
    fun toV3Intro(i: SharedIntro) = V3Intro.entries.firstOrNull { it.name.equals(i.displayName, true) } ?: V3Intro.OBSIDIAN_ORBIT
    fun toSharedIntro(i: V3Intro) = SharedIntro.entries.firstOrNull { it.displayName.equals(i.name, true) } ?: SharedIntro.OBSIDIAN_ORBIT
    fun toV3Icon(i: SharedIcon) = V3Icon.entries.firstOrNull { it.name.equals(i.displayName, true) } ?: V3Icon.DEFAULT
    fun toSharedIcon(i: V3Icon) = SharedIcon.entries.firstOrNull { it.displayName.equals(i.name, true) } ?: SharedIcon.DEFAULT
    fun toV3Badge(b: SharedBadge) = V3Badge.entries.firstOrNull { it.name == b.name } ?: V3Badge.NONE
    fun toSharedBadge(b: V3Badge) = SharedBadge.entries.firstOrNull { it.name == b.name } ?: SharedBadge.NONE
    fun toV3Haptic(h: SharedHaptic) = when (h) { SharedHaptic.OFF -> V3Haptic.OFF; SharedHaptic.VINYL_CLICK -> V3Haptic.ANALOG_DETENT; SharedHaptic.SOFT_PULSE -> V3Haptic.VELVET_PULSE }
    fun toSharedHaptic(h: V3Haptic) = when (h) { V3Haptic.OFF -> SharedHaptic.OFF; V3Haptic.ANALOG_DETENT -> SharedHaptic.VINYL_CLICK; V3Haptic.VELVET_PULSE -> SharedHaptic.SOFT_PULSE }
    val store = remember(scope, hasPassAccess) {
        SuroPassStore(scope = scope, initialState = SuroPassUiState(isPassActive = hasPassAccess, selectedThemeId = toV3Theme(SuroCustomizationState.activeTheme.displayName), selectedFontId = toV3Font(SuroCustomizationState.activeFont), selectedIntroId = toV3Intro(SuroCustomizationState.activeIntro), selectedIconId = toV3Icon(SuroCustomizationState.activeIcon), profileBadge = toV3Badge(SuroCustomizationState.activeBadge), brassRingEnabled = SuroCustomizationState.brassProfileRingEnabled, hapticStyle = toV3Haptic(SuroCustomizationState.activeHapticStyle)))
    }
    val ui by store.state.collectAsState()
    LaunchedEffect(ui.selectedThemeId) { if (hasPassAccess || ui.selectedThemeId == V3Theme.OBSIDIAN_OLIVE) SuroCustomizationStore.applyTheme(context, toSharedTheme(ui.selectedThemeId)) }
    LaunchedEffect(ui.selectedFontId) { if (hasPassAccess || ui.selectedFontId == V3Font.MANROPE_DEFAULT) SuroCustomizationStore.applyFont(context, toSharedFont(ui.selectedFontId)) }
    LaunchedEffect(ui.selectedIntroId) { if (hasPassAccess || ui.selectedIntroId == V3Intro.OBSIDIAN_ORBIT) SuroCustomizationStore.applyIntro(context, toSharedIntro(ui.selectedIntroId)) }
    LaunchedEffect(ui.profileBadge, ui.brassRingEnabled) { if (hasPassAccess || (ui.profileBadge == V3Badge.NONE && !ui.brassRingEnabled)) SuroCustomizationStore.applyProfileFlex(context, toSharedBadge(ui.profileBadge), ui.brassRingEnabled) }
    LaunchedEffect(ui.hapticStyle) { if (hasPassAccess || ui.hapticStyle == V3Haptic.OFF) SuroCustomizationStore.applyHapticStyle(context, toSharedHaptic(ui.hapticStyle)) }
    LaunchedEffect(store) {
        store.events.collect { ev ->
            if (ev is SuroOverlayEvent.OpenContextualUnlock || ev is SuroOverlayEvent.OpenUpgradeSheet) onRequestUnlock(SuroGatedFeature.entries.first())
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.navigationBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroCustomizeStudioV3(
                    store = store,
                    onApplyAppIcon = { icon -> if (hasPassAccess || icon == V3Icon.DEFAULT) SuroCustomizationStore.applyIcon(context, toSharedIcon(icon)) else onRequestUnlock(SuroGatedFeature.entries.first()) },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}
