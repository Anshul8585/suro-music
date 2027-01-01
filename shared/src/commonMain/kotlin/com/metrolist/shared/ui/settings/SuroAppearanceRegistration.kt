package com.metrolist.shared.ui.settings

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.suro.SuroPassGate
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.SuroProfileBadgeId

@Composable
internal fun SettingsPageRegistryBuilder.registerSuroPassAppearanceGroup(host: SharedSettingsHost) {
    if (host.onSuroThemeSelected == null) return
    val hasPass = rememberHasSuroPassAccess()
    val activeFont = SuroCustomizationState.activeFont
    val activeIcon = SuroCustomizationState.activeIcon
    val activeBadge = SuroCustomizationState.activeBadge
    val hiddenFonts by com.metrolist.shared.suro.SuroLiveConfig.hiddenFontIds.collectAsState(); val fontChoices = SuroPassFontId.entries.filter { it.id !in hiddenFonts || it == activeFont }.map { f -> SettingsChoice(f.id, if (f.isPassOnly && !hasPass) "${f.displayName} ✦" else f.displayName) }
    val hiddenIcons by com.metrolist.shared.suro.SuroLiveConfig.hiddenIconIds.collectAsState(); val iconChoices = SuroPassIconId.entries.filter { it.id !in hiddenIcons || it == activeIcon }.map { ic -> SettingsChoice(ic.id, if (ic.isPassOnly && !hasPass) "${ic.displayName} ✦" else ic.displayName) }
    val badgeChoices = SuroProfileBadgeId.entries.map { b -> SettingsChoice(b.id, if (b.isPassOnly && !hasPass) "${b.label} ✦" else b.label) }
    group("suroPass", if (hasPass) "Suro Pass ✦" else "Suro Pass") {
        choice(id = "suroProfileBadge", title = "Profile badge", description = "Shown on your Profile menu and Weekly Suro Receipt", valueLabel = activeBadge.label, choices = badgeChoices, selectedChoiceId = activeBadge.id) { id ->
            val b = SuroProfileBadgeId.byId(id)
            if (b.isPassOnly && !hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.PROFILE_FLEX) else host.onSuroBadgeSelected?.invoke(id)
        }
        switch(id = "suroBrassRing", title = if (hasPass) "Brass profile ring" else "Brass profile ring ✦", description = "Warm gold frame around your profile avatar", checked = SuroCustomizationState.brassProfileRingEnabled) { enabled ->
            if (enabled && !SuroPassGate.requireAccess(SuroGatedFeature.PROFILE_FLEX)) return@switch
            host.onSuroBrassRingChanged?.invoke(enabled)
        }
        action(id = "suroResetDefaults", title = "Reset to Suro defaults", description = "Restore Obsidian Olive, Manrope, Obsidian Orbit, and default icon", valueLabel = "Reset") {
            host.onSuroResetDefaults?.invoke()
        }
    }
}

@Composable
internal fun SettingsGroupRegistryBuilder.registerSuroLaunchIntroInMisc(host: SharedSettingsHost) {
    if (host.onSuroIntroSelected == null) return
    val hasPass = rememberHasSuroPassAccess()
    val activeIntro = SuroCustomizationState.activeIntro
    val activeRemoteIntroId = SuroCustomizationState.activeRemoteIntroId
    val remoteIntros by com.metrolist.shared.suro.SuroLiveConfig.remoteIntros.collectAsState()
    val introChoices = SuroPassIntroId.entries.map { i -> SettingsChoice(i.id, if (i.isPassOnly && !hasPass) "${i.displayName} ✦" else i.displayName) } +
        remoteIntros.map { ri -> SettingsChoice(ri.id, if (!hasPass) "${ri.name} ✦" else "${ri.name} (Live)") }
    val selectedIntroId = activeRemoteIntroId ?: activeIntro.id
    val selectedIntroLabel = remoteIntros.firstOrNull { it.id == activeRemoteIntroId }?.name ?: activeIntro.displayName
    choice(id = "suroLaunchIntro", title = "Launch intro", description = "Opening animation when Suro Music starts", valueLabel = selectedIntroLabel, choices = introChoices, selectedChoiceId = selectedIntroId) { id ->
        if (remoteIntros.any { it.id == id }) {
            if (!hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.CLIMATIC_INTROS) else host.onSuroIntroSelected.invoke(id)
        } else {
            val intro = SuroPassIntroId.byId(id)
            if (intro.isPassOnly && !hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.CLIMATIC_INTROS) else host.onSuroIntroSelected.invoke(id)
        }
    }
    action(id = "suroLaunchIntroPreview", title = "Preview launch intro", description = "Play fullscreen 60fps preview of ${activeIntro.displayName}", valueLabel = "Play") {
        host.onSuroIntroPreview?.invoke(activeIntro.id)
    }
}

@Composable
internal fun SettingsPageRegistryBuilder.registerSuroFontsInFontsPage(host: SharedSettingsHost) {
    if (host.onSuroFontSelected == null) return
    val hasPass = rememberHasSuroPassAccess()
    val activeFont = SuroCustomizationState.activeFont
    val activeRemoteFontId = SuroCustomizationState.activeRemoteFontId
    val hiddenFonts by com.metrolist.shared.suro.SuroLiveConfig.hiddenFontIds.collectAsState()
    val remoteFonts by com.metrolist.shared.suro.SuroLiveConfig.remoteFonts.collectAsState()
    val fontChoices = SuroPassFontId.entries.filter { it.id !in hiddenFonts || it == activeFont }.map { f ->
        SettingsChoice(f.id, if (f.isPassOnly && !hasPass) "${f.displayName} ✦" else f.displayName)
    } + remoteFonts.map { rf ->
        SettingsChoice(rf.id, if (!hasPass) "${rf.name} ✦" else "${rf.name} (Live)")
    }
    val selectedFontId = activeRemoteFontId ?: activeFont.id
    val selectedFontLabel = remoteFonts.firstOrNull { it.id == activeRemoteFontId }?.name ?: activeFont.displayName
    group("suroFonts", if (hasPass) "Suro Fonts ✦" else "Suro Fonts") {
        choice(
            id = "suroFonts",
            title = "Suro fonts",
            description = "Curated UI typography (Lyrics stays untouched)",
            valueLabel = selectedFontLabel,
            choices = fontChoices,
            selectedChoiceId = selectedFontId,
        ) { id ->
            if (remoteFonts.any { it.id == id }) {
                if (!hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.CUSTOM_FONTS) else host.onSuroFontSelected.invoke(id)
            } else {
                val f = SuroPassFontId.byId(id)
                if (f.isPassOnly && !hasPass) {
                    SuroPassGate.requestUnlock(SuroGatedFeature.CUSTOM_FONTS)
                } else {
                    host.onSuroFontSelected.invoke(id)
                }
            }
        }
    }
}

@Composable
internal fun SettingsGroupRegistryBuilder.registerUnifiedAppIconChoice(host: SharedSettingsHost) {
    val onIconSelected = host.onSuroIconSelected ?: return
    val hasPass = rememberHasSuroPassAccess()
    val activeIcon = SuroCustomizationState.activeIcon
    val hiddenIcons by com.metrolist.shared.suro.SuroLiveConfig.hiddenIconIds.collectAsState(); val iconChoices = SuroPassIconId.entries.filter { it.id !in hiddenIcons || it == activeIcon }.map { ic ->
        SettingsChoice(ic.id, if (ic.isPassOnly && !hasPass) "${ic.displayName} ✦" else ic.displayName)
    }
    choice(
        id = "appIcon",
        title = "App icon & intro",
        description = "Sets matching collector icon and launch intro together",
        valueLabel = activeIcon.displayName,
        choices = iconChoices,
        selectedChoiceId = activeIcon.id,
    ) { id ->
        val ic = SuroPassIconId.byId(id)
        if (ic.isPassOnly && !hasPass) {
            SuroPassGate.requestUnlock(SuroGatedFeature.CUSTOM_ICONS)
        } else {
            host.onSuroIntroSelected?.invoke(ic.pairedIntroId)
            onIconSelected.invoke(id)
        }
    }
}

@Composable
internal fun SettingsGroupRegistryBuilder.registerSuroThemesInThemeGroup(host: SharedSettingsHost) {
    val onThemeSelected = host.onSuroThemeSelected ?: return
    val hasPass = rememberHasSuroPassAccess()
    custom(id = "suroThemes", title = "Suro themes", description = "Handcrafted Suro palettes") {
        SuroThemesSwatchControl { theme ->
            Settings.shared.materialYouEnabled = false
            onThemeSelected.invoke(theme.id)
        }
    }
    val dayNight = SuroCustomizationState.dayNightSchedule
    val dayNightDesc = if (dayNight.enabled) {
        "Active: ${SuroCustomizationState.activeTheme.displayName} • Shifts at ${dayNight.dayStartHour}:00 & ${dayNight.nightStartHour}:00"
    } else {
        "Auto-switches theme: Day (${dayNight.dayStartHour}:00) & Night (${dayNight.nightStartHour}:00)"
    }
    switch(
        id = "suroAutoDayNight",
        title = if (hasPass) "Auto Day / Night" else "Auto Day / Night ✦",
        description = dayNightDesc,
        checked = dayNight.enabled,
    ) { enabled ->
        if (enabled && !SuroPassGate.requireAccess(SuroGatedFeature.AUTO_DAY_NIGHT_VIBE)) return@switch
        if (enabled) Settings.shared.materialYouEnabled = false
        host.onSuroDayNightChanged?.invoke(enabled)
    }
}
