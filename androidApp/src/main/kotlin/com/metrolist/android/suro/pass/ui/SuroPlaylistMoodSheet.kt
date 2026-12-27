package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroPlaylistMood
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.player.SuroPlayerMode as SharedPlayerMode
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassUiState
import music.suro.pass.core.SuroPlayerMode as V3PlayerMode
import music.suro.pass.core.SuroPlaylistMoodPin
import music.suro.pass.core.SuroSpatialMode as V3SpatialMode
import music.suro.pass.sheets.SuroPlaylistMoodSheet as SuroPlaylistMoodV3

@Composable
fun SuroPlaylistMoodSheet(
    playlistId: String,
    playlistTitle: String,
    hasPassAccess: Boolean,
    initialMood: SuroPlaylistMood?,
    onRequestUnlock: (SuroGatedFeature) -> Unit,
    onMoodUpdated: (SuroPlaylistMood?) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    fun toV3Stage(s: SharedPlayerMode) = when (s) { SharedPlayerMode.MODERN -> V3PlayerMode.MODERN; SharedPlayerMode.VINTAGE -> V3PlayerMode.VINYL; SharedPlayerMode.CASSETTE -> V3PlayerMode.CASSETTE }
    fun toSharedStage(s: V3PlayerMode) = when (s) { V3PlayerMode.MODERN -> SharedPlayerMode.MODERN; V3PlayerMode.VINYL -> SharedPlayerMode.VINTAGE; V3PlayerMode.CASSETTE -> SharedPlayerMode.CASSETTE }
    fun toV3Spatial(a: Suro4DMode) = when { a.name.contains("16D", true) || a.name.contains("ORBIT", true) -> V3SpatialMode.ORBITAL_16D; a.name.contains("CONCERT", true) -> V3SpatialMode.LIVE_CONCERT; a.name.contains("STUDIO", true) -> V3SpatialMode.STUDIO_FOCUS; else -> V3SpatialMode.OFF_OR_4D }
    fun toSharedSpatial(s: V3SpatialMode) = when (s) { V3SpatialMode.OFF_OR_4D -> Suro4DMode.entries.first(); V3SpatialMode.ORBITAL_16D -> Suro4DMode.entries.firstOrNull { it.name.contains("16D", true) || it.name.contains("ORBIT", true) } ?: Suro4DMode.entries.last(); V3SpatialMode.LIVE_CONCERT -> Suro4DMode.entries.firstOrNull { it.name.contains("CONCERT", true) } ?: Suro4DMode.entries.last(); V3SpatialMode.STUDIO_FOCUS -> Suro4DMode.entries.firstOrNull { it.name.contains("STUDIO", true) } ?: Suro4DMode.entries.last() }
    val initialPins = remember(playlistId, initialMood) { if (initialMood != null) mapOf(playlistId to SuroPlaylistMoodPin(playlistId, toV3Stage(initialMood.stage), toV3Spatial(initialMood.audio))) else emptyMap() }
    val store = remember(scope, hasPassAccess, initialPins) { SuroPassStore(scope = scope, initialState = SuroPassUiState(isPassActive = hasPassAccess, playlistPins = initialPins)) }
    val ui by store.state.collectAsState()
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(ui.playlistPins[playlistId]) {
        if (!initialized) { initialized = true; return@LaunchedEffect }
        val pin = ui.playlistPins[playlistId]
        onMoodUpdated(pin?.let { SuroPlaylistMood(toSharedStage(it.stageMode), toSharedSpatial(it.spatialMode)) })
    }
    LaunchedEffect(store) {
        store.events.collect { ev -> if (ev is SuroOverlayEvent.OpenContextualUnlock || ev is SuroOverlayEvent.OpenUpgradeSheet) onRequestUnlock(SuroGatedFeature.entries.first()) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.navigationBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroPlaylistMoodV3(playlistId = playlistId, playlistName = playlistTitle, store = store, onDismiss = onDismiss)
            }
        }
    }
}
