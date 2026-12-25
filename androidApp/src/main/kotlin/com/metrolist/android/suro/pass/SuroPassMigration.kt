package com.metrolist.android.suro.pass

import android.content.Context
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.ui.player.SuroPlayerMode
import com.metrolist.shared.ui.player.SuroPlayerModeStore
import com.metrolist.shared.ui.player.SuroStoryCardStyle
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.SuroProfileBadgeId
import com.metrolist.shared.ui.theme.SuroThemePalette

/**
 * Snapshot of Pass-gated preference values used by SuroPassMigrationPolicy.
 * Pure data structure so upgrade/expiry fallback rules can be exhaustively unit-tested.
 */
data class SuroMigratablePrefs(
    val stage: SuroPlayerMode = SuroPlayerMode.MODERN,
    val audioMode: Suro4DMode = Suro4DMode.OFF,
    val shareCardStyle: SuroStoryCardStyle = SuroStoryCardStyle.OBSIDIAN,
    val theme: SuroThemePalette = SuroPaidThemes.ObsidianOlive,
    val font: SuroPassFontId = SuroPassFontId.MANROPE_DEFAULT,
    val intro: SuroPassIntroId = SuroPassIntroId.OBSIDIAN_ORBIT,
    val icon: SuroPassIconId = SuroPassIconId.DEFAULT,
    val badge: SuroProfileBadgeId = SuroProfileBadgeId.NONE,
    val brassProfileRing: Boolean = false,
)

/**
 * Pure, idempotent normalization rules for v14.1.9 -> v14.2.0 upgrades and Pass/Trial expiry.
 */
object SuroPassMigrationPolicy {
    fun normalize(
        current: SuroMigratablePrefs,
        hasPassAccess: Boolean,
    ): SuroMigratablePrefs {
        if (hasPassAccess) return current

        val normalizedStage =
            when (current.stage) {
                SuroPlayerMode.MODERN -> SuroPlayerMode.MODERN
                SuroPlayerMode.VINTAGE, SuroPlayerMode.CASSETTE -> SuroPlayerMode.MODERN
            }

        // Preserve OFF if the user explicitly turned spatial audio off; downgrade 16D/LIVE to Free 4D.
        val normalizedAudio =
            when (current.audioMode) {
                Suro4DMode.OFF -> Suro4DMode.OFF
                Suro4DMode.STUDIO -> Suro4DMode.STUDIO
                Suro4DMode.THEATRE, Suro4DMode.LIVE -> Suro4DMode.STUDIO
            }

        val normalizedShareCard =
            when (current.shareCardStyle) {
                SuroStoryCardStyle.OBSIDIAN -> SuroStoryCardStyle.OBSIDIAN
                SuroStoryCardStyle.VINYL, SuroStoryCardStyle.POLAROID -> SuroStoryCardStyle.OBSIDIAN
            }

        val normalizedTheme =
            if (current.theme.isPassOnly) SuroPaidThemes.ObsidianOlive else current.theme

        val normalizedFont =
            if (current.font.isPassOnly) SuroPassFontId.MANROPE_DEFAULT else current.font

        val normalizedIntro =
            if (current.intro.isPassOnly) SuroPassIntroId.OBSIDIAN_ORBIT else current.intro

        val normalizedIcon =
            if (current.icon.isPassOnly) SuroPassIconId.DEFAULT else current.icon

        val normalizedBadge =
            if (current.badge.isPassOnly) SuroProfileBadgeId.NONE else current.badge

        return SuroMigratablePrefs(
            stage = normalizedStage,
            audioMode = normalizedAudio,
            shareCardStyle = normalizedShareCard,
            theme = normalizedTheme,
            font = normalizedFont,
            intro = normalizedIntro,
            icon = normalizedIcon,
            badge = normalizedBadge,
            brassProfileRing = false,
        )
    }
}

/**
 * Runtime v14.1.9 -> v14.2.0 upgrade migration and entitlement fallback guard.
 * Preserves playlists, liked songs, offline downloads, queue, Blend data, and all core settings.
 */
object SuroPassMigration {
    private const val PREFS_NAME = "suro_pass_migration"
    private const val KEY_MIGRATION_VERSION = "migration_version"
    private const val CURRENT_MIGRATION_VERSION = 1420

    fun enforceEntitlementState(
        context: Context,
        hasPassAccess: Boolean,
    ) {
        // Hydrate saved customization choices first (keeps saved choices intact if Pass is active).
        SuroCustomizationStore.hydrate(context, hasPassAccess)

        val current =
            SuroMigratablePrefs(
                stage = SuroPlayerModeStore.mode.value,
                audioMode = Suro4DAudioState.mode.value,
                shareCardStyle = SuroStoryCardStyle.OBSIDIAN,
                theme = SuroCustomizationState.activeTheme,
                font = SuroCustomizationState.activeFont,
                intro = SuroCustomizationState.activeIntro,
                icon = SuroCustomizationState.activeIcon,
                badge = SuroCustomizationState.activeBadge,
                brassProfileRing = SuroCustomizationState.brassProfileRingEnabled,
            )

        val normalized = SuroPassMigrationPolicy.normalize(current, hasPassAccess)

        if (normalized.stage != current.stage) {
            SuroPlayerModeStore.setMode(normalized.stage)
        }
        if (normalized.audioMode != current.audioMode) {
            Suro4DAudioState.setMode(normalized.audioMode)
        }

        SuroCustomizationState.activeTheme = normalized.theme
        SuroCustomizationState.activeFont = normalized.font
        SuroCustomizationState.activeIntro = normalized.intro
        SuroCustomizationState.activeIcon = normalized.icon
        SuroCustomizationState.activeBadge = normalized.badge
        SuroCustomizationState.brassProfileRingEnabled = normalized.brassProfileRing

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_MIGRATION_VERSION, 0) < CURRENT_MIGRATION_VERSION) {
            prefs.edit().putInt(KEY_MIGRATION_VERSION, CURRENT_MIGRATION_VERSION).apply()
        }
    }
}
