package com.metrolist.android.suro.pass

import android.content.Context
import com.metrolist.android.utils.IconUtils
import com.metrolist.shared.ui.player.SuroPlayerMode
import com.metrolist.shared.ui.player.SuroPlayerModeStore
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.SuroProfileBadgeId
import com.metrolist.shared.ui.theme.SuroThemePalette
import com.metrolist.shared.ui.theme.SuroVibePreset

/**
 * Local persistence for Suro Pass customizations (Theme, Font, Intro, App Icon, Profile Flex).
 * Automatically falls back to Free Defaults if Pass access lapses, while retaining saved IDs
 * so returning supporters immediately get their vibe back.
 */
object SuroCustomizationStore {
    private const val PREFS_NAME = "suro_pass_customization"
    private const val KEY_THEME_ID = "theme_id"
    private const val KEY_FONT_ID = "font_id"
    private const val KEY_INTRO_ID = "intro_id"
    private const val KEY_ICON_ID = "icon_id"
    private const val KEY_BADGE_ID = "badge_id"
    private const val KEY_BRASS_RING = "brass_ring"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hydrate(
        context: Context,
        hasPassAccess: Boolean,
    ) {
        val p = prefs(context)
        val savedTheme = SuroPaidThemes.byId(p.getString(KEY_THEME_ID, SuroPaidThemes.ObsidianOlive.id))
        val savedFont = SuroPassFontId.byId(p.getString(KEY_FONT_ID, SuroPassFontId.MANROPE_DEFAULT.id))
        val savedIntro = SuroPassIntroId.byId(p.getString(KEY_INTRO_ID, SuroPassIntroId.OBSIDIAN_ORBIT.id))
        val savedIcon = SuroPassIconId.byId(p.getString(KEY_ICON_ID, SuroPassIconId.DEFAULT.id))
        val savedBadge = SuroProfileBadgeId.byId(p.getString(KEY_BADGE_ID, SuroProfileBadgeId.NONE.id))
        val savedRing = p.getBoolean(KEY_BRASS_RING, false)

        if (hasPassAccess) {
            SuroCustomizationState.activeTheme = savedTheme
            SuroCustomizationState.activeFont = savedFont
            SuroCustomizationState.activeIntro = savedIntro
            SuroCustomizationState.activeIcon = savedIcon
            SuroCustomizationState.activeBadge = savedBadge
            SuroCustomizationState.brassProfileRingEnabled = savedRing
        } else {
            SuroCustomizationState.activeTheme =
                if (savedTheme.isPassOnly) SuroPaidThemes.ObsidianOlive else savedTheme
            SuroCustomizationState.activeFont =
                if (savedFont.isPassOnly) SuroPassFontId.MANROPE_DEFAULT else savedFont
            SuroCustomizationState.activeIntro =
                if (savedIntro.isPassOnly) SuroPassIntroId.OBSIDIAN_ORBIT else savedIntro
            SuroCustomizationState.activeIcon = SuroPassIconId.DEFAULT
            SuroCustomizationState.activeBadge = SuroProfileBadgeId.NONE
            SuroCustomizationState.brassProfileRingEnabled = false
        }
    }

    fun applyTheme(
        context: Context,
        theme: SuroThemePalette,
    ) {
        prefs(context).edit().putString(KEY_THEME_ID, theme.id).apply()
        SuroCustomizationState.activeTheme = theme
    }

    fun applyFont(
        context: Context,
        font: SuroPassFontId,
    ) {
        prefs(context).edit().putString(KEY_FONT_ID, font.id).apply()
        SuroCustomizationState.activeFont = font
    }

    fun applyIntro(
        context: Context,
        intro: SuroPassIntroId,
    ) {
        prefs(context).edit().putString(KEY_INTRO_ID, intro.id).apply()
        SuroCustomizationState.activeIntro = intro
    }

    fun applyIcon(
        context: Context,
        icon: SuroPassIconId,
    ) {
        prefs(context).edit().putString(KEY_ICON_ID, icon.id).apply()
        SuroCustomizationState.activeIcon = icon
        runCatching { IconUtils.setPassIconAlias(context, icon.manifestAlias) }
    }

    fun applyProfileFlex(
        context: Context,
        badge: SuroProfileBadgeId,
        brassRing: Boolean,
    ) {
        prefs(context)
            .edit()
            .putString(KEY_BADGE_ID, badge.id)
            .putBoolean(KEY_BRASS_RING, brassRing)
            .apply()
        SuroCustomizationState.activeBadge = badge
        SuroCustomizationState.brassProfileRingEnabled = brassRing
    }

    fun applyVibePreset(
        context: Context,
        preset: SuroVibePreset,
    ) {
        val theme = SuroPaidThemes.byId(preset.themeId)
        val font = SuroPassFontId.byId(preset.fontId)
        val intro = SuroPassIntroId.byId(preset.introId)
        val icon = SuroPassIconId.byId(preset.iconId)
        val badge = SuroProfileBadgeId.byId(preset.badgeId)
        val stage =
            when (preset.defaultStage.uppercase()) {
                "VINTAGE" -> SuroPlayerMode.VINTAGE
                "CASSETTE" -> SuroPlayerMode.CASSETTE
                else -> SuroPlayerMode.MODERN
            }

        applyTheme(context, theme)
        applyFont(context, font)
        applyIntro(context, intro)
        applyIcon(context, icon)
        applyProfileFlex(context, badge, brassRing = true)
        SuroPlayerModeStore.setMode(stage)
    }

    fun resetToDefault(context: Context) {
        prefs(context).edit().clear().apply()
        SuroCustomizationState.resetToDefault()
        SuroPlayerModeStore.setMode(SuroPlayerMode.MODERN)
        runCatching { IconUtils.setPassIconAlias(context, null) }
    }
}
