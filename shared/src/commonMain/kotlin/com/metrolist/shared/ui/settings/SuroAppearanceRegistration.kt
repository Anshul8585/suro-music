package com.metrolist.shared.ui.settings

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
    val fontChoices = SuroPassFontId.entries.map { f -> SettingsChoice(f.id, if (f.isPassOnly && !hasPass) "${f.displayName} ✦" else f.displayName) }
    val iconChoices = SuroPassIconId.entries.map { ic -> SettingsChoice(ic.id, if (ic.isPassOnly && !hasPass) "${ic.displayName} ✦" else ic.displayName) }
    val badgeChoices = SuroProfileBadgeId.entries.map { b -> SettingsChoice(b.id, if (b.isPassOnly && !hasPass) "${b.label} ✦" else b.label) }
    group("suroPass", if (hasPass) "Suro Pass ✦" else "Suro Pass") {
        custom(id = "suroThemes", title = "Suro themes", description = "Handcrafted Suro palettes") {
            SuroThemesSwatchControl { theme ->
                Settings.shared.materialYouEnabled = false
                host.onSuroThemeSelected.invoke(theme.id)
            }
        }; custom(id = "suroVibePresets", title = "1-tap vibe presets", description = "Apply matching theme, font, and intro together") { SuroVibePresetsControl { t, f, i -> Settings.shared.materialYouEnabled = false; host.onSuroThemeSelected.invoke(t); host.onSuroFontSelected?.invoke(f); host.onSuroIntroSelected?.invoke(i) } }
        switch(id = "suroAutoDayNight", title = if (hasPass) "Auto Day / Night" else "Auto Day / Night ✦", description = "Gently shifts your Suro palette between day and midnight", checked = SuroCustomizationState.dayNightSchedule.enabled) { enabled ->
            if (enabled && !SuroPassGate.requireAccess(SuroGatedFeature.AUTO_DAY_NIGHT_VIBE)) return@switch
            host.onSuroDayNightChanged?.invoke(enabled)
        }
        choice(id = "suroFonts", title = "Suro fonts", description = "Curated UI typography (Lyrics stays untouched)", valueLabel = activeFont.displayName, choices = fontChoices, selectedChoiceId = activeFont.id) { id ->
            val f = SuroPassFontId.byId(id)
            if (f.isPassOnly && !hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.CUSTOM_FONTS) else host.onSuroFontSelected?.invoke(id)
        }
        choice(id = "suroCollectorIcons", title = "Collector app icons", description = "Handcrafted launcher icons (applies on exit)", valueLabel = activeIcon.displayName, choices = iconChoices, selectedChoiceId = activeIcon.id) { id ->
            val ic = SuroPassIconId.byId(id)
            if (ic.isPassOnly && !hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.CUSTOM_ICONS) else host.onSuroIconSelected?.invoke(id)
        }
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
    val introChoices = SuroPassIntroId.entries.map { i -> SettingsChoice(i.id, if (i.isPassOnly && !hasPass) "${i.displayName} ✦" else i.displayName) }
    choice(id = "suroLaunchIntro", title = "Launch intro", description = "Opening animation when Suro Music starts", valueLabel = activeIntro.displayName, choices = introChoices, selectedChoiceId = activeIntro.id) { id ->
        val intro = SuroPassIntroId.byId(id)
        if (intro.isPassOnly && !hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.CLIMATIC_INTROS) else host.onSuroIntroSelected.invoke(id)
    }
    action(id = "suroLaunchIntroPreview", title = "Preview launch intro", description = "Play fullscreen 60fps preview of ${activeIntro.displayName}", valueLabel = "Play") {
        host.onSuroIntroPreview?.invoke(activeIntro.id)
    }
}
