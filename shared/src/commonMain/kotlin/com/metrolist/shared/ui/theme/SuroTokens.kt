package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.fraunces_bold
import com.metrolist.shared.generated.resources.fraunces_medium
import com.metrolist.shared.generated.resources.fraunces_regular
import com.metrolist.shared.generated.resources.fraunces_semibold
import com.metrolist.shared.generated.resources.manrope_bold
import com.metrolist.shared.generated.resources.manrope_medium
import com.metrolist.shared.generated.resources.manrope_regular
import com.metrolist.shared.generated.resources.manrope_semibold
import com.metrolist.shared.generated.resources.outfit_bold
import com.metrolist.shared.generated.resources.outfit_medium
import com.metrolist.shared.generated.resources.outfit_regular
import com.metrolist.shared.generated.resources.outfit_semibold
import com.metrolist.shared.generated.resources.playfair_display_bold
import com.metrolist.shared.generated.resources.playfair_display_medium
import com.metrolist.shared.generated.resources.playfair_display_regular
import com.metrolist.shared.generated.resources.playfair_display_semibold
import com.metrolist.shared.generated.resources.plus_jakarta_sans_bold
import com.metrolist.shared.generated.resources.plus_jakarta_sans_medium
import com.metrolist.shared.generated.resources.plus_jakarta_sans_regular
import com.metrolist.shared.generated.resources.plus_jakarta_sans_semibold
import com.metrolist.shared.generated.resources.space_grotesk_bold
import com.metrolist.shared.generated.resources.space_grotesk_medium
import com.metrolist.shared.generated.resources.space_grotesk_regular
import com.metrolist.shared.generated.resources.space_grotesk_semibold
import org.jetbrains.compose.resources.Font

/**
 * Suro Music v14.1.9 -> v14.2.0 Design DNA.
 * Dynamically backed by SuroCustomizationState.activeTheme (Free Obsidian Olive by default,
 * plus 6 Suro Pass themes) so every screen, glass pill, lyrics view, and sheet stays 100% synced.
 */
object SuroColors {
    val Background: Color get() = SuroCustomizationState.activeTheme.bg
    val BgSecondary: Color get() = SuroCustomizationState.activeTheme.bgSecondary
    val Surface: Color get() = SuroCustomizationState.activeTheme.surface
    val SurfaceRaised: Color get() = SuroCustomizationState.activeTheme.surfaceRaised
    val SurfaceHighest: Color get() = SuroCustomizationState.activeTheme.surfaceHighest
    val SurfaceGlass: Color get() = SuroCustomizationState.activeTheme.surfaceGlass

    val TextPrimary: Color get() = SuroCustomizationState.activeTheme.textPrimary
    val TextSecondary: Color get() = SuroCustomizationState.activeTheme.textSecondary

    val Accent: Color get() = SuroCustomizationState.activeTheme.accentSecondary
    val Sage: Color get() = SuroCustomizationState.activeTheme.accentSuccess
    val MutedSage: Color get() = SuroCustomizationState.activeTheme.mutedSage

    val Copper: Color get() = SuroCustomizationState.activeTheme.copper
    val Brass: Color get() = SuroCustomizationState.activeTheme.accentPrimary
    val GoldLight: Color get() = SuroCustomizationState.activeTheme.accentLight

    val Divider: Color get() = SuroCustomizationState.activeTheme.divider
    val Error = Color(0xFFE57373)
    val OnError = Color(0xFF1A0808)
}

val SuroDarkColorScheme: ColorScheme
    get() = SuroCustomizationState.activeTheme.toDarkColorScheme()

val SuroLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF2B5949),
        onPrimary = Color(0xFFF8F4EC),
        primaryContainer = Color(0xFFD2E7DD),
        onPrimaryContainer = Color(0xFF0D241C),
        secondary = Color(0xFF476645),
        onSecondary = Color(0xFFF8F4EC),
        secondaryContainer = Color(0xFFD8E8D4),
        onSecondaryContainer = Color(0xFF142713),
        tertiary = Color(0xFF8C5A2B),
        onTertiary = Color(0xFFFFF8EE),
        tertiaryContainer = Color(0xFFF5DFC3),
        onTertiaryContainer = Color(0xFF311B07),
        background = Color(0xFFF4F1EA),
        onBackground = Color(0xFF151D19),
        surface = Color(0xFFF4F1EA),
        onSurface = Color(0xFF151D19),
        surfaceVariant = Color(0xFFE4E6DE),
        onSurfaceVariant = Color(0xFF45524B),
        outline = Color(0xFF6B7C73),
        outlineVariant = Color(0xFFC5CFC8),
        surfaceContainerLowest = Color(0xFFFAF8F3),
        surfaceContainerLow = Color(0xFFF0EDE5),
        surfaceContainer = Color(0xFFE8E6DD),
        surfaceContainerHigh = Color(0xFFDFDFD5),
        surfaceContainerHighest = Color(0xFFD5D7CC),
    )

@Composable
fun suroDisplayFontFamily(fontId: SuroPassFontId = SuroCustomizationState.activeFont): FontFamily = SuroCustomizationState.activeRemoteFontFamily?.takeIf { com.metrolist.shared.suro.SuroPassGate.hasPassAccess.value } ?: 
    when (fontId) {
        SuroPassFontId.MANROPE_DEFAULT,
        SuroPassFontId.FRAUNCES_MANROPE,
        ->
            FontFamily(
                Font(Res.font.fraunces_regular, weight = FontWeight.Normal),
                Font(Res.font.fraunces_medium, weight = FontWeight.Medium),
                Font(Res.font.fraunces_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.fraunces_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.JAKARTA_WARM ->
            FontFamily(
                Font(Res.font.plus_jakarta_sans_regular, weight = FontWeight.Normal),
                Font(Res.font.plus_jakarta_sans_medium, weight = FontWeight.Medium),
                Font(Res.font.plus_jakarta_sans_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.plus_jakarta_sans_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.OUTFIT_PRECISION ->
            FontFamily(
                Font(Res.font.outfit_regular, weight = FontWeight.Normal),
                Font(Res.font.outfit_medium, weight = FontWeight.Medium),
                Font(Res.font.outfit_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.outfit_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.SPACE_GROTESK_STUDIO ->
            FontFamily(
                Font(Res.font.space_grotesk_regular, weight = FontWeight.Normal),
                Font(Res.font.space_grotesk_medium, weight = FontWeight.Medium),
                Font(Res.font.space_grotesk_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.space_grotesk_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.PLAYFAIR_EDITORIAL ->
            FontFamily(
                Font(Res.font.playfair_display_regular, weight = FontWeight.Normal),
                Font(Res.font.playfair_display_medium, weight = FontWeight.Medium),
                Font(Res.font.playfair_display_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.playfair_display_bold, weight = FontWeight.Bold),
            )
    }

@Composable
fun suroUiFontFamily(fontId: SuroPassFontId = SuroCustomizationState.activeFont): FontFamily = SuroCustomizationState.activeRemoteFontFamily?.takeIf { com.metrolist.shared.suro.SuroPassGate.hasPassAccess.value } ?: 
    when (fontId) {
        SuroPassFontId.FRAUNCES_MANROPE, SuroPassFontId.PLAYFAIR_EDITORIAL -> suroDisplayFontFamily(fontId)
        SuroPassFontId.MANROPE_DEFAULT,
        ->
            FontFamily(
                Font(Res.font.manrope_regular, weight = FontWeight.Normal),
                Font(Res.font.manrope_medium, weight = FontWeight.Medium),
                Font(Res.font.manrope_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.manrope_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.JAKARTA_WARM ->
            FontFamily(
                Font(Res.font.plus_jakarta_sans_regular, weight = FontWeight.Normal),
                Font(Res.font.plus_jakarta_sans_medium, weight = FontWeight.Medium),
                Font(Res.font.plus_jakarta_sans_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.plus_jakarta_sans_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.OUTFIT_PRECISION ->
            FontFamily(
                Font(Res.font.outfit_regular, weight = FontWeight.Normal),
                Font(Res.font.outfit_medium, weight = FontWeight.Medium),
                Font(Res.font.outfit_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.outfit_bold, weight = FontWeight.Bold),
            )

        SuroPassFontId.SPACE_GROTESK_STUDIO ->
            FontFamily(
                Font(Res.font.space_grotesk_regular, weight = FontWeight.Normal),
                Font(Res.font.space_grotesk_medium, weight = FontWeight.Medium),
                Font(Res.font.space_grotesk_semibold, weight = FontWeight.SemiBold),
                Font(Res.font.space_grotesk_bold, weight = FontWeight.Bold),
            )
    }
