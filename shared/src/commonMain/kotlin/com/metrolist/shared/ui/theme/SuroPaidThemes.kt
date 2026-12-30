package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/**
 * Semantic 14-slot theme palette for Suro Music v14.2.0.
 * Free Default (Obsidian Olive) + 6 Suro Pass themes from suro-pass-template.zip.
 */
data class SuroThemePalette(
    val id: String,
    val displayName: String,
    val tagline: String,
    val isPassOnly: Boolean,
    val bg: Color,
    val bgSecondary: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHighest: Color,
    val surfaceGlass: Color,
    val accentPrimary: Color,
    val accentLight: Color,
    val accentSecondary: Color,
    val accentSuccess: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onAccentPrimary: Color,
    val divider: Color,
    val copper: Color = accentPrimary,
    val mutedSage: Color = accentSecondary,
) {
    fun toDarkColorScheme(): ColorScheme =
        darkColorScheme(
            primary = accentSecondary,
            onPrimary = bg,
            primaryContainer = surfaceRaised,
            onPrimaryContainer = textPrimary,
            inversePrimary = surfaceHighest,
            secondary = accentSuccess,
            onSecondary = bg,
            secondaryContainer = surfaceRaised,
            onSecondaryContainer = accentLight,
            tertiary = accentPrimary,
            onTertiary = onAccentPrimary,
            tertiaryContainer = surfaceHighest,
            onTertiaryContainer = accentLight,
            background = bg,
            onBackground = textPrimary,
            surface = bg,
            onSurface = textPrimary,
            surfaceVariant = surface,
            onSurfaceVariant = textSecondary,
            surfaceTint = accentSecondary,
            inverseSurface = textPrimary,
            inverseOnSurface = bg,
            error = Color(0xFFE57373),
            onError = Color(0xFF1A0808),
            errorContainer = Color(0xFF4A1C1C),
            onErrorContainer = Color(0xFFFFDAD6),
            outline = mutedSage,
            outlineVariant = divider,
            scrim = Color(0xCC060908),
            surfaceBright = surfaceHighest,
            surfaceDim = bg,
            surfaceContainerLowest = bg,
            surfaceContainerLow = bgSecondary,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceRaised,
            surfaceContainerHighest = surfaceHighest,
        )
}

object SuroPaidThemes {
    val ObsidianOlive =
        SuroThemePalette(
            id = "theme_obsidian_olive",
            displayName = "Obsidian Olive",
            tagline = "Signature Suro Warm Brass & Botanical Sage",
            isPassOnly = false,
            bg = Color(0xFF0B100E),
            bgSecondary = Color(0xFF111713),
            surface = Color(0xFF19231E),
            surfaceRaised = Color(0xFF20372F),
            surfaceHighest = Color(0xFF284239),
            surfaceGlass = Color(0xE6151E19),
            accentPrimary = Color(0xFFD49A5B),
            accentLight = Color(0xFFEFE1BC),
            accentSecondary = Color(0xFFB0D5C6),
            accentSuccess = Color(0xFFA4C79E),
            textPrimary = Color(0xFFF2E9DA),
            textSecondary = Color(0xFFB6B6A8),
            onAccentPrimary = Color(0xFF0B100E),
            divider = Color(0xFF394A40),
            copper = Color(0xFFB97535),
            mutedSage = Color(0xFF6F9B89),
        )

    val RaatResham =
        SuroThemePalette(
            id = "theme_raat_resham",
            displayName = "Royal Amber",
            tagline = "Molten brass velvet",
            isPassOnly = true,
            bg = Color(0xFF0D0A07),
            bgSecondary = Color(0xFF150C14),
            surface = Color(0xFF18120C),
            surfaceRaised = Color(0xFF291A27),
            surfaceHighest = Color(0xFF382435),
            surfaceGlass = Color(0xE61B111A),
            accentPrimary = Color(0xFFD49A5B),
            accentLight = Color(0xFFF7E3D4),
            accentSecondary = Color(0xFFC9AFC4),
            accentSuccess = Color(0xFFA9C4A0),
            textPrimary = Color(0xFFF7E9C8),
            textSecondary = Color(0xFFC3B0BC),
            onAccentPrimary = Color(0xFF22100C),
            divider = Color(0xFF4A3246),
        )

    val AMOLEDTitanium =
        SuroThemePalette(
            id = "theme_amoled_titanium",
            displayName = "Champagne Noir",
            tagline = "Ivory couture gold",
            isPassOnly = true,
            bg = Color(0xFF0E0D0B),
            bgSecondary = Color(0xFF08090B),
            surface = Color(0xFF1B1915),
            surfaceRaised = Color(0xFF1A1C21),
            surfaceHighest = Color(0xFF252830),
            surfaceGlass = Color(0xE6101114),
            accentPrimary = Color(0xFFE5CFA0),
            accentLight = Color(0xFFF4F7FB),
            accentSecondary = Color(0xFFA9B8C9),
            accentSuccess = Color(0xFFA8C5B0),
            textPrimary = Color(0xFFFAF4E6),
            textSecondary = Color(0xFFACB3BF),
            onAccentPrimary = Color(0xFF0B0D11),
            divider = Color(0xFF333742),
        )

    val KyotoEspresso =
        SuroThemePalette(
            id = "theme_kyoto_espresso",
            displayName = "Jade Sanctuary",
            tagline = "Botanical emerald",
            isPassOnly = true,
            bg = Color(0xFF060D0A),
            bgSecondary = Color(0xFF18100C),
            surface = Color(0xFF0E1D17),
            surfaceRaised = Color(0xFF2D1F17),
            surfaceHighest = Color(0xFF3D2A20),
            surfaceGlass = Color(0xE61F1510),
            accentPrimary = Color(0xFF58C99E),
            accentLight = Color(0xFFF8E5CF),
            accentSecondary = Color(0xFFD0B8A0),
            accentSuccess = Color(0xFFADC58F),
            textPrimary = Color(0xFFE6F7F0),
            textSecondary = Color(0xFFC6B2A0),
            onAccentPrimary = Color(0xFF1F0E04),
            divider = Color(0xFF503A2D),
        )

    val MidnightSapphire =
        SuroThemePalette(
            id = "theme_midnight_sapphire",
            displayName = "Midnight Velvet",
            tagline = "Nocturnal sapphire",
            isPassOnly = true,
            bg = Color(0xFF070912),
            bgSecondary = Color(0xFF0A121F),
            surface = Color(0xFF101526),
            surfaceRaised = Color(0xFF17263D),
            surfaceHighest = Color(0xFF213554),
            surfaceGlass = Color(0xE60F1929),
            accentPrimary = Color(0xFF8FA4FF),
            accentLight = Color(0xFFE5F0FF),
            accentSecondary = Color(0xFFA6D3C8),
            accentSuccess = Color(0xFF9ECFB4),
            textPrimary = Color(0xFFEAEEFF),
            textSecondary = Color(0xFFABBAD0),
            onAccentPrimary = Color(0xFF06142B),
            divider = Color(0xFF314869),
        )

    val HardwareSlate =
        SuroThemePalette(
            id = "theme_hardware_slate",
            displayName = "Arctic Slate",
            tagline = "Crisp Nordic ice",
            isPassOnly = true,
            bg = Color(0xFF080C10),
            bgSecondary = Color(0xFF16171A),
            surface = Color(0xFF111A22),
            surfaceRaised = Color(0xFF26292E),
            surfaceHighest = Color(0xFF32363D),
            surfaceGlass = Color(0xE61B1D20),
            accentPrimary = Color(0xFF8ECAE6),
            accentLight = Color(0xFFFFE0D2),
            accentSecondary = Color(0xFFBCC3C9),
            accentSuccess = Color(0xFFA3C4A8),
            textPrimary = Color(0xFFEDF6FA),
            textSecondary = Color(0xFFB4B6BA),
            onAccentPrimary = Color(0xFF1C0A03),
            divider = Color(0xFF444952),
        )

    val CrimsonVelvet =
        SuroThemePalette(
            id = "theme_crimson_velvet",
            displayName = "Crimson Vinyl",
            tagline = "Royal opera wine",
            isPassOnly = true,
            bg = Color(0xFF110608),
            bgSecondary = Color(0xFF190A0E),
            surface = Color(0xFF210D12),
            surfaceRaised = Color(0xFF31161C),
            surfaceHighest = Color(0xFF421F27),
            surfaceGlass = Color(0xE6210E12),
            accentPrimary = Color(0xFFE06B7D),
            accentLight = Color(0xFFFAF0DC),
            accentSecondary = Color(0xFFDDB3B4),
            accentSuccess = Color(0xFFADC39C),
            textPrimary = Color(0xFFFCE9EC),
            textSecondary = Color(0xFFCBAEB0),
            onAccentPrimary = Color(0xFF24140A),
            divider = Color(0xFF57303A),
        )

    val paidThemes: List<SuroThemePalette> =
        listOf(
            RaatResham,
            AMOLEDTitanium,
            KyotoEspresso,
            MidnightSapphire,
            HardwareSlate,
            CrimsonVelvet,
        )

    val allThemes: List<SuroThemePalette> = listOf(ObsidianOlive) + paidThemes

    fun byId(id: String?): SuroThemePalette =
        (allThemes + com.metrolist.shared.suro.SuroLiveConfig.remoteThemes.value).firstOrNull { it.id == id } ?: ObsidianOlive
}

enum class SuroPassFontId(
    val id: String,
    val displayName: String,
    val pairingNote: String,
    val isPassOnly: Boolean,
) {
    MANROPE_DEFAULT(
        id = "manrope_default",
        displayName = "Manrope (Default)",
        pairingNote = "Clean Suro signature UI sans",
        isPassOnly = false,
    ),
    FRAUNCES_MANROPE(
        id = "fraunces_manrope",
        displayName = "Fraunces Editorial",
        pairingNote = "Soft audiophile serif paired with Raat & Resham",
        isPassOnly = true,
    ),
    JAKARTA_WARM(
        id = "jakarta_warm",
        displayName = "Cormorant Royal",
        pairingNote = "Warm geometric comfort paired with Kyoto Espresso",
        isPassOnly = true,
    ),
    OUTFIT_PRECISION(
        id = "outfit_precision",
        displayName = "Syne Avant-Garde",
        pairingNote = "Sleek flagship minimal paired with Midnight Sapphire",
        isPassOnly = true,
    ),
    SPACE_GROTESK_STUDIO(
        id = "space_grotesk_studio",
        displayName = "Space Grotesk",
        pairingNote = "Tactile studio hardware paired with Hardware Slate",
        isPassOnly = true,
    ),
    PLAYFAIR_EDITORIAL(
        id = "playfair_editorial",
        displayName = "Playfair Couture",
        pairingNote = "Royal high-contrast serif paired with Crimson Velvet",
        isPassOnly = true,
    ),
    ;

    companion object {
        fun byId(id: String?): SuroPassFontId = entries.firstOrNull { it.id == id } ?: MANROPE_DEFAULT
    }
}

enum class SuroPassIntroId(
    val id: String,
    val displayName: String,
    val isPassOnly: Boolean,
    val bgHex: Long,
    val primaryHex: Long,
    val lightHex: Long,
    val deepHex: Long,
    val microHex: Long,
) {
    OBSIDIAN_ORBIT(
        id = "intro_obsidian_orbit",
        displayName = "Obsidian Orbit",
        isPassOnly = false,
        bgHex = 0xFF0B100E,
        primaryHex = 0xFFD49A5B,
        lightHex = 0xFFEFE1BC,
        deepHex = 0xFF20372F,
        microHex = 0xFFB0D5C6,
    ),
    AURUM_NOIR(
        id = "intro_pass_aurum_noir",
        displayName = "Taar",
        isPassOnly = true,
        bgHex = 0xFF0B100E,
        primaryHex = 0xFFD49A5B,
        lightHex = 0xFFEFE1BC,
        deepHex = 0xFF7A4E22,
        microHex = 0xFFB0D5C6,
    ),
    LIQUID_MERCURY(
        id = "intro_pass_liquid_mercury",
        displayName = "Paara",
        isPassOnly = true,
        bgHex = 0xFF050507,
        primaryHex = 0xFFD8DEE9,
        lightHex = 0xFFFFFFFF,
        deepHex = 0xFF3A414D,
        microHex = 0xFF8EC5FF,
    ),
    MONOLITH_CERAMIC(
        id = "intro_pass_monolith_ceramic",
        displayName = "Syahi",
        isPassOnly = true,
        bgHex = 0xFFF1ECE2,
        primaryHex = 0xFFB88248,
        lightHex = 0xFFD49A5B,
        deepHex = 0xFFC9C0B1,
        microHex = 0xFF8A7F6D,
    ),
    RAAT_RESHAM(
        id = "intro_pass_raat_resham",
        displayName = "Resham",
        isPassOnly = true,
        bgHex = 0xFF0E080D,
        primaryHex = 0xFFE09F87,
        lightHex = 0xFFF7E3D4,
        deepHex = 0xFF8C2D46,
        microHex = 0xFFC9AFC4,
    ),
    STUDIO_HARDWARE(
        id = "intro_pass_studio_hardware",
        displayName = "Naad",
        isPassOnly = true,
        bgHex = 0xFF191C1F,
        primaryHex = 0xFFFF6B2B,
        lightHex = 0xFFF1EFEC,
        deepHex = 0xFF3B4147,
        microHex = 0xFFFFB089,
    ),
    ZENITH_PRISM(
        id = "intro_pass_zenith_prism",
        displayName = "Nakshatra",
        isPassOnly = true,
        bgHex = 0xFF0C1116,
        primaryHex = 0xFF7EE8C7,
        lightHex = 0xFFF2FAFF,
        deepHex = 0xFF3C5A66,
        microHex = 0xFFF0C27B,
    ),
    ;

    companion object {
        fun byId(id: String?): SuroPassIntroId = entries.firstOrNull { it.id == id } ?: OBSIDIAN_ORBIT
    }
}

enum class SuroPassIconId(
    val id: String,
    val displayName: String,
    val manifestAlias: String?,
    val isPassOnly: Boolean,
) {
    DEFAULT("ic_default", "Obsidian Default", null, false),
    AURUM_NOIR("ic_pass_aurum_noir", "Taar", "MainActivityPassAurumNoir", true),
    LIQUID_MERCURY("ic_pass_liquid_mercury", "Paara", "MainActivityPassLiquidMercury", true),
    MONOLITH_CERAMIC("ic_pass_monolith_ceramic", "Syahi", "MainActivityPassMonolithCeramic", true),
    RAAT_RESHAM("ic_pass_raat_resham", "Resham", "MainActivityPassRaatResham", true),
    STUDIO_HARDWARE("ic_pass_studio_hardware", "Naad", "MainActivityPassStudioHardware", true),
    ZENITH_PRISM("ic_pass_zenith_prism", "Nakshatra", "MainActivityPassZenithPrism", true),
    ;

    val pairedIntroId: String
        get() = when (this) {
            DEFAULT -> SuroPassIntroId.OBSIDIAN_ORBIT.id
            AURUM_NOIR -> SuroPassIntroId.AURUM_NOIR.id
            LIQUID_MERCURY -> SuroPassIntroId.LIQUID_MERCURY.id
            MONOLITH_CERAMIC -> SuroPassIntroId.MONOLITH_CERAMIC.id
            RAAT_RESHAM -> SuroPassIntroId.RAAT_RESHAM.id
            STUDIO_HARDWARE -> SuroPassIntroId.STUDIO_HARDWARE.id
            ZENITH_PRISM -> SuroPassIntroId.ZENITH_PRISM.id
        }

    companion object {
        fun byId(id: String?): SuroPassIconId = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class SuroProfileBadgeId(
    val id: String,
    val label: String,
    val isPassOnly: Boolean,
) {
    NONE("NONE", "None", false),
    PASS("PASS", "SURO PASS ✦", true),
    FOUNDER("FOUNDER", "FOUNDER ✦", true),
    VINYL("VINYL", "VINYL CLUB", true),
    STUDIO("STUDIO", "STUDIO PRO", true),
    ROYAL("ROYAL", "ROYAL AUDIOPHILE", true),
    ;

    companion object {
        fun byId(id: String?): SuroProfileBadgeId = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class SuroVibePreset(
    val presetId: String,
    val name: String,
    val themeId: String,
    val defaultStage: String,
    val fontId: String,
    val iconId: String,
    val introId: String,
    val badgeId: String,
)

object SuroVibePresets {
    val all: List<SuroVibePreset> =
        listOf(
            SuroVibePreset(
                presetId = "preset_raat_resham",
                name = "Late-Night Velvet",
                themeId = SuroPaidThemes.RaatResham.id,
                defaultStage = "VINTAGE",
                fontId = SuroPassFontId.FRAUNCES_MANROPE.id,
                iconId = SuroPassIconId.RAAT_RESHAM.id,
                introId = SuroPassIntroId.RAAT_RESHAM.id,
                badgeId = SuroProfileBadgeId.VINYL.id,
            ),
            SuroVibePreset(
                presetId = "preset_amoled_titanium",
                name = "Pure Pitch Focus",
                themeId = SuroPaidThemes.AMOLEDTitanium.id,
                defaultStage = "MODERN",
                fontId = SuroPassFontId.OUTFIT_PRECISION.id,
                iconId = SuroPassIconId.LIQUID_MERCURY.id,
                introId = SuroPassIntroId.LIQUID_MERCURY.id,
                badgeId = SuroProfileBadgeId.PASS.id,
            ),
            SuroVibePreset(
                presetId = "preset_kyoto_espresso",
                name = "Analog Vinyl Cafe",
                themeId = SuroPaidThemes.KyotoEspresso.id,
                defaultStage = "CASSETTE",
                fontId = SuroPassFontId.JAKARTA_WARM.id,
                iconId = SuroPassIconId.AURUM_NOIR.id,
                introId = SuroPassIntroId.AURUM_NOIR.id,
                badgeId = SuroProfileBadgeId.FOUNDER.id,
            ),
            SuroVibePreset(
                presetId = "preset_midnight_sapphire",
                name = "Spatial Night Drive",
                themeId = SuroPaidThemes.MidnightSapphire.id,
                defaultStage = "MODERN",
                fontId = SuroPassFontId.OUTFIT_PRECISION.id,
                iconId = SuroPassIconId.ZENITH_PRISM.id,
                introId = SuroPassIntroId.ZENITH_PRISM.id,
                badgeId = SuroProfileBadgeId.PASS.id,
            ),
            SuroVibePreset(
                presetId = "preset_hardware_slate",
                name = "Pro Studio Gear",
                themeId = SuroPaidThemes.HardwareSlate.id,
                defaultStage = "CASSETTE",
                fontId = SuroPassFontId.SPACE_GROTESK_STUDIO.id,
                iconId = SuroPassIconId.STUDIO_HARDWARE.id,
                introId = SuroPassIntroId.STUDIO_HARDWARE.id,
                badgeId = SuroProfileBadgeId.STUDIO.id,
            ),
            SuroVibePreset(
                presetId = "preset_crimson_velvet",
                name = "Royal Editorial",
                themeId = SuroPaidThemes.CrimsonVelvet.id,
                defaultStage = "VINTAGE",
                fontId = SuroPassFontId.PLAYFAIR_EDITORIAL.id,
                iconId = SuroPassIconId.MONOLITH_CERAMIC.id,
                introId = SuroPassIntroId.MONOLITH_CERAMIC.id,
                badgeId = SuroProfileBadgeId.ROYAL.id,
            ),
        )
}

enum class SuroHapticStyle(
    val id: String,
    val displayName: String,
    val tagline: String,
    val isPassOnly: Boolean,
) {
    OFF("haptic_off", "Off (Default)", "Standard quiet touch response", false),
    VINYL_CLICK("haptic_vinyl_click", "Vinyl Click", "Crisp mechanical turntable ticks on studio & controls", true),
    SOFT_PULSE("haptic_soft_pulse", "Soft Pulse", "Gentle low-intensity pulse on taps & track transitions", true),
    ;

    companion object {
        fun byId(id: String?): SuroHapticStyle = entries.firstOrNull { it.id == id } ?: OFF
    }
}

data class SuroCustomVibeSlot(
    val slotIndex: Int,
    val name: String,
    val themeId: String = SuroPaidThemes.ObsidianOlive.id,
    val fontId: String = SuroPassFontId.MANROPE_DEFAULT.id,
    val introId: String = SuroPassIntroId.OBSIDIAN_ORBIT.id,
    val iconId: String = SuroPassIconId.DEFAULT.id,
    val badgeId: String = SuroProfileBadgeId.NONE.id,
    val stageName: String = "MODERN",
    val audioModeName: String = "OFF",
    val isSaved: Boolean = false,
)

data class SuroDayNightSchedule(
    val enabled: Boolean = false,
    val dayPresetId: String = "preset_kyoto_espresso",
    val nightPresetId: String = "preset_raat_resham",
    val dayStartHour: Int = 6,
    val nightStartHour: Int = 20,
) {
    fun isNightHour(hour24: Int): Boolean {
        val h = ((hour24 % 24) + 24) % 24
        return if (nightStartHour > dayStartHour) {
            h >= nightStartHour || h < dayStartHour
        } else {
            h in nightStartHour until dayStartHour
        }
    }

    fun activePresetIdForHour(hour24: Int): String =
        if (isNightHour(hour24)) nightPresetId else dayPresetId
}

/**
 * Live Compose-observable customization state shared across KMP and Android UI.
 * Updating any property immediately recomposes SuroColors, Typography, and Profile badges.
 */
object SuroCustomizationState {
    var activeTheme: SuroThemePalette by mutableStateOf(SuroPaidThemes.ObsidianOlive)
    var activeFont: SuroPassFontId by mutableStateOf(SuroPassFontId.MANROPE_DEFAULT)
    var activeIntro: SuroPassIntroId by mutableStateOf(SuroPassIntroId.OBSIDIAN_ORBIT)
    var activeRemoteFontId: String? by mutableStateOf(null)
    var activeRemoteFontFamily: FontFamily? by mutableStateOf(null)
    var activeRemoteIntroId: String? by mutableStateOf(null)
    var activeIcon: SuroPassIconId by mutableStateOf(SuroPassIconId.DEFAULT)
    var activeBadge: SuroProfileBadgeId by mutableStateOf(SuroProfileBadgeId.NONE)
    var brassProfileRingEnabled: Boolean by mutableStateOf(false)
    var activeHapticStyle: SuroHapticStyle by mutableStateOf(SuroHapticStyle.OFF)
    var dayNightSchedule: SuroDayNightSchedule by mutableStateOf(SuroDayNightSchedule())
    var customVibeSlots: List<SuroCustomVibeSlot> by mutableStateOf(defaultEmptyCustomSlots())

    fun defaultEmptyCustomSlots(): List<SuroCustomVibeSlot> =
        listOf(
            SuroCustomVibeSlot(slotIndex = 0, name = "Late Night Drive"),
            SuroCustomVibeSlot(slotIndex = 1, name = "Focus & Chill"),
            SuroCustomVibeSlot(slotIndex = 2, name = "Rainy Chai"),
        )

    fun resetToDefault() {
        activeTheme = SuroPaidThemes.ObsidianOlive
        activeFont = SuroPassFontId.MANROPE_DEFAULT
        activeIntro = SuroPassIntroId.OBSIDIAN_ORBIT
        activeRemoteFontId = null
        activeRemoteFontFamily = null
        activeRemoteIntroId = null
        activeIcon = SuroPassIconId.DEFAULT
        activeBadge = SuroProfileBadgeId.NONE
        brassProfileRingEnabled = false
        activeHapticStyle = SuroHapticStyle.OFF
        dayNightSchedule = SuroDayNightSchedule()
        customVibeSlots = defaultEmptyCustomSlots()
    }
}
