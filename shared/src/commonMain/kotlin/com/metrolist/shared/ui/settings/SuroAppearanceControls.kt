@file:OptIn(ExperimentalLayoutApi::class)
package com.metrolist.shared.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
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
    val activeTheme = SuroCustomizationState.activeTheme
    val remoteThemes by com.metrolist.shared.suro.SuroLiveConfig.remoteThemes.collectAsState()
    val hiddenThemes by com.metrolist.shared.suro.SuroLiveConfig.hiddenThemeIds.collectAsState()

    val allThemes = (remoteThemes + suroAllThemes()).distinctBy { it.id }.filter { it.id !in hiddenThemes }
    var searchQuery by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }

    val filteredThemes =
        if (searchQuery.isBlank()) {
            allThemes
        } else {
            val q = searchQuery.trim()
            allThemes.filter { it.displayName.contains(q, ignoreCase = true) }
        }
    val displayedThemes =
        if (searchQuery.isNotBlank() || showAll) {
            filteredThemes
        } else {
            filteredThemes.take(6)
        }

    Column(
        modifier = Modifier.fillMaxWidth().animateContentSize().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Suro themes", style = MaterialTheme.typography.titleMedium)
            Text(activeTheme.displayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        }
        Text("Handcrafted Suro palettes — tap to apply live", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (allThemes.size > 6) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search themes (${allThemes.size})...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        },
                    )
                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "✕",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { searchQuery = "" }.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }

        if (displayedThemes.isEmpty()) {
            Text("No matching themes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                displayedThemes.forEach { theme ->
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

                if (searchQuery.isBlank() && filteredThemes.size > 6) {
                    Surface(
                        modifier = Modifier.size(48.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        onClick = { showAll = !showAll },
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (showAll) "−" else "+${filteredThemes.size - 6}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
