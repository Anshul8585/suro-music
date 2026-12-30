package com.metrolist.android.suro.pass

import android.content.Context
import kotlinx.coroutines.launch
import com.metrolist.android.utils.IconUtils
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.ui.player.SuroPlayerMode
import com.metrolist.shared.ui.player.SuroPlayerModeStore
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
import com.metrolist.shared.ui.theme.SuroVibePreset
import com.metrolist.shared.ui.theme.SuroVibePresets
import java.util.Calendar

/**
 * Local persistence for Suro Pass customizations (Theme, Font, Intro, App Icon, Profile Flex,
 * Tactile Haptics, Auto Day/Night Vibe Shift, and 3 Custom Vibe Slots).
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
    private const val KEY_HAPTIC_STYLE = "haptic_style"
    private const val KEY_DAY_NIGHT_ENABLED = "day_night_enabled"
    private const val KEY_DAY_PRESET_ID = "day_preset_id"
    private const val KEY_NIGHT_PRESET_ID = "night_preset_id"
    private const val KEY_DAY_START_HOUR = "day_start_hour"
    private const val KEY_NIGHT_START_HOUR = "night_start_hour"
    private const val KEY_LAST_AUTO_SHIFT_BUCKET = "last_auto_shift_bucket"
    private const val KEY_PENDING_ICON_ALIAS = "pending_icon_alias"
    private const val KEY_HAS_PENDING_ICON_SWITCH = "has_pending_icon_switch"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hydrateImmediate(context: Context) { val p = prefs(context); p.getString(KEY_THEME_ID, null)?.let { SuroCustomizationState.activeTheme = SuroPaidThemes.byId(it) }; p.getString(KEY_FONT_ID, null)?.let { SuroCustomizationState.activeFont = SuroPassFontId.byId(it) }; p.getString(KEY_INTRO_ID, null)?.let { SuroCustomizationState.activeIntro = SuroPassIntroId.byId(it) }; p.getString(KEY_ICON_ID, null)?.let { SuroCustomizationState.activeIcon = SuroPassIconId.byId(it) }; p.getString(KEY_BADGE_ID, null)?.let { SuroCustomizationState.activeBadge = SuroProfileBadgeId.byId(it) }; SuroCustomizationState.brassProfileRingEnabled = p.getBoolean(KEY_BRASS_RING, false); p.getString(KEY_HAPTIC_STYLE, null)?.let { SuroCustomizationState.activeHapticStyle = SuroHapticStyle.byId(it) }; p.getString("remote_font_id", null)?.let { rid -> SuroCustomizationState.activeRemoteFontId = rid; runCatching { val f = java.io.File(java.io.File(context.filesDir, "suro_fonts"), "$rid.ttf"); if (f.exists() && f.length() >= 1024L) SuroCustomizationState.activeRemoteFontFamily = androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.createFromFile(f)) } }; p.getString("remote_intro_id", null)?.let { SuroCustomizationState.activeRemoteIntroId = it } }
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
        val savedHaptic = SuroHapticStyle.byId(p.getString(KEY_HAPTIC_STYLE, SuroHapticStyle.OFF.id))
        val savedSchedule =
            SuroDayNightSchedule(
                enabled = p.getBoolean(KEY_DAY_NIGHT_ENABLED, false),
                dayPresetId = p.getString(KEY_DAY_PRESET_ID, "preset_kyoto_espresso") ?: "preset_kyoto_espresso",
                nightPresetId = p.getString(KEY_NIGHT_PRESET_ID, "preset_raat_resham") ?: "preset_raat_resham",
                dayStartHour = p.getInt(KEY_DAY_START_HOUR, 6).coerceIn(0, 23),
                nightStartHour = p.getInt(KEY_NIGHT_START_HOUR, 20).coerceIn(0, 23),
            )
        val savedSlots = loadCustomVibeSlots(p)

        SuroCustomizationState.customVibeSlots = savedSlots

        if (hasPassAccess) {
            SuroCustomizationState.activeTheme = savedTheme
            SuroCustomizationState.activeFont = savedFont
            SuroCustomizationState.activeIntro = savedIntro
            SuroCustomizationState.activeIcon = savedIcon
            SuroCustomizationState.activeBadge = savedBadge
            SuroCustomizationState.brassProfileRingEnabled = savedRing
            SuroCustomizationState.activeHapticStyle = savedHaptic
            SuroCustomizationState.dayNightSchedule = savedSchedule
            evaluateDayNightShiftIfNeeded(context, hasPassAccess = true)
        } else {
            SuroCustomizationState.activeTheme =
                if (savedTheme.isPassOnly) SuroPaidThemes.ObsidianOlive else savedTheme
            SuroCustomizationState.activeFont =
                if (savedFont.isPassOnly) SuroPassFontId.MANROPE_DEFAULT else savedFont
            SuroCustomizationState.activeIntro =
                if (savedIntro.isPassOnly) SuroPassIntroId.OBSIDIAN_ORBIT else savedIntro
            SuroCustomizationState.activeIcon = SuroPassIconId.DEFAULT
            /* Never toggle launcher alias during cold-start hydrate */
            SuroCustomizationState.activeBadge = SuroProfileBadgeId.NONE
            SuroCustomizationState.brassProfileRingEnabled = false
            SuroCustomizationState.activeHapticStyle = SuroHapticStyle.OFF
            SuroCustomizationState.dayNightSchedule = savedSchedule.copy(enabled = false)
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

    fun applyFontById(context: Context, id: String) {
        val remote = com.metrolist.shared.suro.SuroLiveConfig.remoteFonts.value.firstOrNull { it.id == id }
        if (remote == null) {
            prefs(context).edit().remove("remote_font_id").apply()
            SuroCustomizationState.activeRemoteFontId = null
            SuroCustomizationState.activeRemoteFontFamily = null
            applyFont(context, com.metrolist.shared.ui.theme.SuroPassFontId.byId(id))
            return
        }
        prefs(context).edit().putString("remote_font_id", remote.id).apply()
        SuroCustomizationState.activeRemoteFontId = remote.id
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val dir = java.io.File(context.filesDir, "suro_fonts").apply { mkdirs() }
                val file = java.io.File(dir, "${remote.id}.ttf")
                if (!file.exists() || file.length() < 1024L) {
                    java.net.URL(remote.url).openStream().use { inp -> file.outputStream().use { out -> inp.copyTo(out) } }
                }
                val tf = android.graphics.Typeface.createFromFile(file)
                SuroCustomizationState.activeRemoteFontFamily = androidx.compose.ui.text.font.FontFamily(tf)
            }
        }
    }

    fun applyIntroById(context: Context, id: String) {
        val remote = com.metrolist.shared.suro.SuroLiveConfig.remoteIntros.value.firstOrNull { it.id == id }
        if (remote == null) {
            prefs(context).edit().remove("remote_intro_id").remove("remote_intro_url").apply()
            SuroCustomizationState.activeRemoteIntroId = null
            applyIntro(context, com.metrolist.shared.ui.theme.SuroPassIntroId.byId(id))
            return
        }
        prefs(context).edit().putString("remote_intro_id", remote.id).putString("remote_intro_url", remote.htmlUrl).apply()
        SuroCustomizationState.activeRemoteIntroId = remote.id
    }

    fun activeRemoteIntroUrl(context: Context): String? {
        val id = prefs(context).getString("remote_intro_id", null) ?: return null
        return com.metrolist.shared.suro.SuroLiveConfig.remoteIntros.value.firstOrNull { it.id == id }?.htmlUrl
            ?: prefs(context).getString("remote_intro_url", null)
    }

    fun applyIcon(
        context: Context,
        icon: SuroPassIconId,
    ) {
        if (SuroCustomizationState.activeIcon == icon) return
        prefs(context).edit().putString(KEY_ICON_ID, icon.id).apply()
        SuroCustomizationState.activeIcon = icon
        prefs(context).edit().putString(KEY_PENDING_ICON_ALIAS, icon.manifestAlias).putBoolean(KEY_HAS_PENDING_ICON_SWITCH, true).apply()
    }

    fun applyPendingIconAliasIfNeeded(context: Context) {
        val p = prefs(context)
        if (!p.getBoolean(KEY_HAS_PENDING_ICON_SWITCH, false)) return
        val alias = p.getString(KEY_PENDING_ICON_ALIAS, null)
        p.edit().putBoolean(KEY_HAS_PENDING_ICON_SWITCH, false).remove(KEY_PENDING_ICON_ALIAS).apply()
        runCatching { IconUtils.setPassIconAlias(context.applicationContext, alias) }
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

    fun applyHapticStyle(
        context: Context,
        style: SuroHapticStyle,
    ) {
        prefs(context).edit().putString(KEY_HAPTIC_STYLE, style.id).apply()
        SuroCustomizationState.activeHapticStyle = style
    }

    fun updateDayNightSchedule(
        context: Context,
        schedule: SuroDayNightSchedule,
        hasPassAccess: Boolean,
    ) {
        prefs(context)
            .edit()
            .putBoolean(KEY_DAY_NIGHT_ENABLED, schedule.enabled)
            .putString(KEY_DAY_PRESET_ID, schedule.dayPresetId)
            .putString(KEY_NIGHT_PRESET_ID, schedule.nightPresetId)
            .putInt(KEY_DAY_START_HOUR, schedule.dayStartHour.coerceIn(0, 23))
            .putInt(KEY_NIGHT_START_HOUR, schedule.nightStartHour.coerceIn(0, 23))
            .remove(KEY_LAST_AUTO_SHIFT_BUCKET)
            .apply()
        SuroCustomizationState.dayNightSchedule = schedule
        if (schedule.enabled && hasPassAccess) {
            evaluateDayNightShiftIfNeeded(context, hasPassAccess = true, force = true)
        }
    }

    /**
     * Smoothly shifts Theme, Font, Intro, Stage, and Badge when the Day/Night boundary crosses.
     * Deliberately skips launcher icon alias changes so Android never kills the running activity.
     */
    fun evaluateDayNightShiftIfNeeded(
        context: Context,
        hasPassAccess: Boolean,
        hour24: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        force: Boolean = false,
    ) {
        if (!hasPassAccess) return
        val schedule = SuroCustomizationState.dayNightSchedule
        if (!schedule.enabled) return
        val isNight = schedule.isNightHour(hour24)
        val bucketKey = if (isNight) "NIGHT_${schedule.nightPresetId}" else "DAY_${schedule.dayPresetId}"
        val p = prefs(context)
        if (!force && p.getString(KEY_LAST_AUTO_SHIFT_BUCKET, null) == bucketKey) return

        val presetId = schedule.activePresetIdForHour(hour24)
        val themeId = SuroVibePresets.all.firstOrNull { it.presetId == presetId }?.themeId ?: presetId
        val theme = SuroPaidThemes.byId(themeId)
        applyTheme(context, theme)
        p.edit().putString(KEY_LAST_AUTO_SHIFT_BUCKET, bucketKey).apply()
        if (force && android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            val label = if (isNight) "Night" else "Day"
            android.widget.Toast.makeText(
                context,
                "Auto Day / Night: $label (${theme.displayName})",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun saveCustomVibeSlot(
        context: Context,
        slotIndex: Int,
        customName: String,
    ) {
        val index = slotIndex.coerceIn(0, 2)
        val safeName = customName.trim().ifBlank { "My Vibe ${index + 1}" }.take(24)
        val slot =
            SuroCustomVibeSlot(
                slotIndex = index,
                name = safeName,
                themeId = SuroCustomizationState.activeTheme.id,
                fontId = SuroCustomizationState.activeFont.id,
                introId = SuroCustomizationState.activeIntro.id,
                iconId = SuroCustomizationState.activeIcon.id,
                badgeId = SuroCustomizationState.activeBadge.id,
                stageName = SuroPlayerModeStore.mode.value.name,
                audioModeName = Suro4DAudioState.currentMode.name,
                isSaved = true,
            )
        prefs(context)
            .edit()
            .putBoolean("custom_slot_${index}_saved", true)
            .putString("custom_slot_${index}_name", slot.name)
            .putString("custom_slot_${index}_theme", slot.themeId)
            .putString("custom_slot_${index}_font", slot.fontId)
            .putString("custom_slot_${index}_intro", slot.introId)
            .putString("custom_slot_${index}_icon", slot.iconId)
            .putString("custom_slot_${index}_badge", slot.badgeId)
            .putString("custom_slot_${index}_stage", slot.stageName)
            .putString("custom_slot_${index}_audio", slot.audioModeName)
            .apply()
        val updated = SuroCustomizationState.customVibeSlots.toMutableList()
        if (index in updated.indices) {
            updated[index] = slot
            SuroCustomizationState.customVibeSlots = updated
        }
    }

    fun applyCustomVibeSlot(
        context: Context,
        slotIndex: Int,
        updateLauncherIcon: Boolean = false,
    ): SuroCustomVibeSlot? {
        val slot = SuroCustomizationState.customVibeSlots.getOrNull(slotIndex)?.takeIf { it.isSaved } ?: return null
        applyTheme(context, SuroPaidThemes.byId(slot.themeId))
        applyFont(context, SuroPassFontId.byId(slot.fontId))
        applyIntro(context, SuroPassIntroId.byId(slot.introId))
        if (updateLauncherIcon) {
            applyIcon(context, SuroPassIconId.byId(slot.iconId))
        }
        applyProfileFlex(context, SuroProfileBadgeId.byId(slot.badgeId), brassRing = true)
        val stage = SuroPlayerMode.entries.firstOrNull { it.name == slot.stageName } ?: SuroPlayerMode.MODERN
        SuroPlayerModeStore.setMode(stage)
        val audio = Suro4DMode.entries.firstOrNull { it.name == slot.audioModeName } ?: Suro4DMode.OFF
        Suro4DAudioState.setMode(audio)
        return slot
    }

    fun applyVibePreset(
        context: Context,
        preset: SuroVibePreset,
        updateLauncherIcon: Boolean = false,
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
        if (updateLauncherIcon) {
            applyIcon(context, icon)
        }
        applyProfileFlex(context, badge, brassRing = true)
        SuroPlayerModeStore.setMode(stage)
    }

    fun resetToDefault(context: Context) {
        val hadCustomIcon = SuroCustomizationState.activeIcon != SuroPassIconId.DEFAULT
        prefs(context).edit().clear().apply()
        SuroCustomizationState.resetToDefault()
        SuroPlayerModeStore.setMode(SuroPlayerMode.MODERN)
        if (hadCustomIcon) prefs(context).edit().remove(KEY_PENDING_ICON_ALIAS).putBoolean(KEY_HAS_PENDING_ICON_SWITCH, true).apply()
    }

    private fun loadCustomVibeSlots(p: android.content.SharedPreferences): List<SuroCustomVibeSlot> {
        val defaults = SuroCustomizationState.defaultEmptyCustomSlots()
        return defaults.map { fallback ->
            val i = fallback.slotIndex
            val saved = p.getBoolean("custom_slot_${i}_saved", false)
            if (!saved) {
                fallback
            } else {
                SuroCustomVibeSlot(
                    slotIndex = i,
                    name = p.getString("custom_slot_${i}_name", fallback.name) ?: fallback.name,
                    themeId = p.getString("custom_slot_${i}_theme", SuroPaidThemes.ObsidianOlive.id) ?: SuroPaidThemes.ObsidianOlive.id,
                    fontId = p.getString("custom_slot_${i}_font", SuroPassFontId.MANROPE_DEFAULT.id) ?: SuroPassFontId.MANROPE_DEFAULT.id,
                    introId = p.getString("custom_slot_${i}_intro", SuroPassIntroId.OBSIDIAN_ORBIT.id) ?: SuroPassIntroId.OBSIDIAN_ORBIT.id,
                    iconId = p.getString("custom_slot_${i}_icon", SuroPassIconId.DEFAULT.id) ?: SuroPassIconId.DEFAULT.id,
                    badgeId = p.getString("custom_slot_${i}_badge", SuroProfileBadgeId.NONE.id) ?: SuroProfileBadgeId.NONE.id,
                    stageName = p.getString("custom_slot_${i}_stage", SuroPlayerMode.MODERN.name) ?: SuroPlayerMode.MODERN.name,
                    audioModeName = p.getString("custom_slot_${i}_audio", Suro4DMode.OFF.name) ?: Suro4DMode.OFF.name,
                    isSaved = true,
                )
            }
        }
    }
}
