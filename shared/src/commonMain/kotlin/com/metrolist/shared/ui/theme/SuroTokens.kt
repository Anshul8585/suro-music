package com.metrolist.shared.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.fraunces_bold
import com.metrolist.shared.generated.resources.fraunces_semibold
import com.metrolist.shared.generated.resources.manrope_bold
import com.metrolist.shared.generated.resources.manrope_medium
import com.metrolist.shared.generated.resources.manrope_regular
import com.metrolist.shared.generated.resources.manrope_semibold
import org.jetbrains.compose.resources.Font

/**
 * Suro Music v14.1.7 Design DNA — Obsidian Olive x Botanical Sage x Warm Brass.
 */
object SuroColors {
    val Background = Color(0xFF0B100E)
    val BgSecondary = Color(0xFF111713)
    val Surface = Color(0xFF19231E)
    val SurfaceRaised = Color(0xFF20372F)
    val SurfaceHighest = Color(0xFF284239)
    val SurfaceGlass = Color(0xE6151E19)

    val TextPrimary = Color(0xFFF2E9DA)
    val TextSecondary = Color(0xFFB6B6A8)

    val Accent = Color(0xFFB0D5C6)
    val Sage = Color(0xFFA4C79E)
    val MutedSage = Color(0xFF6F9B89)

    val Copper = Color(0xFFB97535)
    val Brass = Color(0xFFD49A5B)
    val GoldLight = Color(0xFFEFE1BC)

    val Divider = Color(0xFF394A40)
    val Error = Color(0xFFE57373)
    val OnError = Color(0xFF1A0808)
}

val SuroDarkColorScheme =
    darkColorScheme(
        primary = SuroColors.Accent,
        onPrimary = SuroColors.Background,
        primaryContainer = SuroColors.SurfaceRaised,
        onPrimaryContainer = SuroColors.TextPrimary,
        inversePrimary = Color(0xFF2F5B4C),
        secondary = SuroColors.Sage,
        onSecondary = SuroColors.Background,
        secondaryContainer = Color(0xFF22362E),
        onSecondaryContainer = SuroColors.GoldLight,
        tertiary = SuroColors.Brass,
        onTertiary = SuroColors.Background,
        tertiaryContainer = Color(0xFF3A2817),
        onTertiaryContainer = SuroColors.GoldLight,
        background = SuroColors.Background,
        onBackground = SuroColors.TextPrimary,
        surface = SuroColors.Background,
        onSurface = SuroColors.TextPrimary,
        surfaceVariant = SuroColors.Surface,
        onSurfaceVariant = SuroColors.TextSecondary,
        surfaceTint = SuroColors.Accent,
        inverseSurface = SuroColors.TextPrimary,
        inverseOnSurface = SuroColors.Background,
        error = SuroColors.Error,
        onError = SuroColors.OnError,
        errorContainer = Color(0xFF4A1C1C),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = SuroColors.MutedSage,
        outlineVariant = SuroColors.Divider,
        scrim = Color(0xCC060908),
        surfaceBright = SuroColors.SurfaceHighest,
        surfaceDim = Color(0xFF070B09),
        surfaceContainerLowest = SuroColors.Background,
        surfaceContainerLow = SuroColors.BgSecondary,
        surfaceContainer = SuroColors.Surface,
        surfaceContainerHigh = SuroColors.SurfaceRaised,
        surfaceContainerHighest = SuroColors.SurfaceHighest,
    )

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
fun suroDisplayFontFamily(): FontFamily =
    FontFamily(
        Font(Res.font.fraunces_semibold, weight = FontWeight.Normal),
        Font(Res.font.fraunces_semibold, weight = FontWeight.Medium),
        Font(Res.font.fraunces_semibold, weight = FontWeight.SemiBold),
        Font(Res.font.fraunces_bold, weight = FontWeight.Bold),
    )

@Composable
fun suroUiFontFamily(): FontFamily =
    FontFamily(
        Font(Res.font.manrope_regular, weight = FontWeight.Normal),
        Font(Res.font.manrope_medium, weight = FontWeight.Medium),
        Font(Res.font.manrope_semibold, weight = FontWeight.SemiBold),
        Font(Res.font.manrope_bold, weight = FontWeight.Bold),
    )
