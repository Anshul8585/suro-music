/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.resolveAppLanguageTag
import com.metrolist.shared.state.GlobalYouTube

@Composable
fun currentAppLocaleList(): LocaleList = resolveAppLocaleList(Settings.shared.appLanguage, systemLocaleList())

@Composable
internal expect fun systemLocaleList(): LocaleList

internal fun resolveAppLocaleList(
    configuredLanguage: String,
    systemLocales: LocaleList,
): LocaleList {
    if (configuredLanguage.isBlank() || configuredLanguage.equals(GlobalYouTube.SYSTEM, ignoreCase = true)) {
        return systemLocales
    }
    val primaryTag = resolveAppLanguageTag(configuredLanguage, systemLocales.map { it.toLanguageTag() })
    if (primaryTag.isBlank()) return systemLocales
    val primary = Locale(primaryTag)
    val fallbacks = systemLocales.localeList.filterNot { it.toLanguageTag().equals(primaryTag, ignoreCase = true) }
    return LocaleList(listOf(primary) + fallbacks)
}

@Composable
expect fun localeAwareSystemFontFamily(languageTag: String): FontFamily

@Composable
fun MetrolistTypography(localeList: LocaleList = currentAppLocaleList()): Typography {
    val displayFont = suroDisplayFontFamily()
    val uiFont = suroUiFontFamily()

    return Typography(
        fontFamily = uiFont,
        displayLarge =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                localeList = localeList,
                fontSize = 57.sp,
                lineHeight = 64.sp,
                letterSpacing = (-0.5).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 45.sp,
                localeList = localeList,
                lineHeight = 52.sp,
                letterSpacing = (-0.35).sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                localeList = localeList,
                lineHeight = 44.sp,
                letterSpacing = (-0.25).sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                localeList = localeList,
                lineHeight = 38.sp,
                letterSpacing = (-0.3).sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                localeList = localeList,
                lineHeight = 32.sp,
                letterSpacing = (-0.25).sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                localeList = localeList,
                lineHeight = 28.sp,
                letterSpacing = (-0.2).sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.SemiBold,
                localeList = localeList,
                fontSize = 21.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.15).sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                localeList = localeList,
                lineHeight = 22.sp,
                letterSpacing = (-0.1).sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                localeList = localeList,
                lineHeight = 20.sp,
                letterSpacing = 0.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                localeList = localeList,
                lineHeight = 22.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                localeList = localeList,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                localeList = localeList,
                lineHeight = 16.sp,
                letterSpacing = 0.15.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                localeList = localeList,
                lineHeight = 18.sp,
                letterSpacing = 0.2.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                localeList = localeList,
                lineHeight = 16.sp,
                letterSpacing = 0.35.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                localeList = localeList,
                lineHeight = 14.sp,
                letterSpacing = 0.5.sp,
            ),
    )
}
