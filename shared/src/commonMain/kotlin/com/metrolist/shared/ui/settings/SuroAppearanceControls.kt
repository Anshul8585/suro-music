@file:OptIn(ExperimentalLayoutApi::class)
package com.metrolist.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.suro.SuroPassGate
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroThemePalette

@Composable
internal fun rememberHasSuroPassAccess(): Boolean {
    val hasAccess by SuroPassGate.hasPassAccess.collectAsState()
    return hasAccess
}

internal fun suroAllThemes() =
    listOf(
        SuroPaidThemes.ObsidianOlive,
        SuroPaidThemes.RaatResham,
        SuroPaidThemes.AMOLEDTitanium,
        SuroPaidThemes.KyotoEspresso,
        SuroPaidThemes.MidnightSapphire,
        SuroPaidThemes.HardwareSlate,
        SuroPaidThemes.CrimsonVelvet,
    )

@Composable
internal fun SuroThemesSwatchControl(onThemeSelected: (SuroThemePalette) -> Unit) {
    val hasPass = rememberHasSuroPassAccess()
    val activeTheme = SuroCustomizationState.activeTheme; val remoteThemes by com.metrolist.shared.suro.SuroLiveConfig.remoteThemes.collectAsState()
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Suro themes", style = MaterialTheme.typography.titleMedium)
            Text(activeTheme.displayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        }
        Text("Handcrafted Suro palettes — tap to apply live", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (suroAllThemes() + remoteThemes).distinctBy { it.id }.forEach { theme ->
                val isSelected = activeTheme.id == theme.id
                val locked = theme.isPassOnly && !hasPass
                Surface(
                    modifier = Modifier.size(48.dp).semantics { contentDescription = theme.displayName; selected = isSelected }.border(if (isSelected) 3.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    shape = CircleShape,
                    color = theme.surface,
                    onClick = { if (locked) SuroPassGate.requestUnlock(SuroGatedFeature.PAID_THEMES) else onThemeSelected(theme) },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(if (isSelected) 6.dp else 4.dp)) {
                            drawArc(theme.accentPrimary, 180f, 180f, useCenter = true)
                            drawArc(theme.surfaceRaised, 90f, 90f, useCenter = true)
                            drawArc(theme.bg, 0f, 90f, useCenter = true)
                        }
                        if (locked) Surface(shape = CircleShape, color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f), modifier = Modifier.size(20.dp)) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("✦", style = MaterialTheme.typography.labelSmall, color = theme.accentLight) } }
                    }
                }
            }
        }
    }
}
@Composable
internal fun SuroVibePresetsControl(onApplyPreset: (themeId: String, fontId: String, introId: String) -> Unit) {
    val hasPass = rememberHasSuroPassAccess()
    val activeTheme = SuroCustomizationState.activeTheme
    val presets = listOf(
        Triple("Midnight Raat", SuroPaidThemes.RaatResham, Pair(com.metrolist.shared.ui.theme.SuroPassFontId.PLAYFAIR_EDITORIAL.id, com.metrolist.shared.ui.theme.SuroPassIntroId.RAAT_RESHAM.id)),
        Triple("Studio Hardware", SuroPaidThemes.HardwareSlate, Pair(com.metrolist.shared.ui.theme.SuroPassFontId.SPACE_GROTESK_STUDIO.id, com.metrolist.shared.ui.theme.SuroPassIntroId.STUDIO_HARDWARE.id)),
        Triple("Kyoto Calm", SuroPaidThemes.KyotoEspresso, Pair(com.metrolist.shared.ui.theme.SuroPassFontId.FRAUNCES_MANROPE.id, com.metrolist.shared.ui.theme.SuroPassIntroId.MONOLITH_CERAMIC.id)),
    )
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (hasPass) "1-tap vibe presets" else "1-tap vibe presets ✦", style = MaterialTheme.typography.titleMedium)
        Text("Switch matching theme, font, and launch intro in one tap", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (label, theme, pair) ->
                val active = activeTheme.id == theme.id
                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f), modifier = Modifier.border(if (active) 1.5.dp else 1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, androidx.compose.foundation.shape.RoundedCornerShape(50)), onClick = { if (!hasPass) SuroPassGate.requestUnlock(SuroGatedFeature.PAID_THEMES) else onApplyPreset(theme.id, pair.first, pair.second) }) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(10.dp)) { drawCircle(theme.accentPrimary) }
                        Text(if (hasPass) label else "$label ✦", style = MaterialTheme.typography.labelMedium, color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
