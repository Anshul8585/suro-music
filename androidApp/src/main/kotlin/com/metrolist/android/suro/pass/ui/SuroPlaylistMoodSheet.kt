package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroPassHaptics
import com.metrolist.android.suro.pass.SuroPlaylistMood
import com.metrolist.android.suro.pass.SuroPlaylistMoodStore
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.player.SuroPlayerMode
import com.metrolist.shared.ui.player.SuroPlayerModeStore
import com.metrolist.shared.ui.theme.SuroColors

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
    val context = LocalContext.current
    val view = LocalView.current
    var selectedStage by remember { mutableStateOf(initialMood?.stage ?: SuroPlayerModeStore.mode.value) }
    var selectedAudio by remember { mutableStateOf(initialMood?.audio ?: Suro4DAudioState.currentMode) }

    SuroPassSheetContainer(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SuroPassSheetHeader(
                title = "Playlist Mood Memory",
                subtitle = "Auto-apply Stage & Spatial Audio whenever you open \"${playlistTitle.ifBlank { "this playlist" }}\"",
                badgeText = if (hasPassAccess) "PASS ✦" else "PREVIEW",
                onClose = onDismiss,
            )

            Text(
                text = "PLAYER STAGE",
                color = SuroColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SuroPlayerMode.entries.forEach { mode ->
                    val selected = selectedStage == mode
                    Surface(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    SuroPassHaptics.performControlTick(view)
                                    selectedStage = mode
                                },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) SuroColors.SurfaceHighest else SuroColors.Surface,
                        border = BorderStroke(1.dp, if (selected) SuroColors.Brass else SuroColors.Divider),
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Text(
                text = "SPATIAL AUDIO MODE",
                color = SuroColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Suro4DMode.entries.forEach { mode ->
                    val selected = selectedAudio == mode
                    Surface(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    SuroPassHaptics.performControlTick(view)
                                    selectedAudio = mode
                                },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) SuroColors.SurfaceHighest else SuroColors.Surface,
                        border = BorderStroke(1.dp, if (selected) SuroColors.Brass else SuroColors.Divider),
                    ) {
                        Text(
                            text = mode.badge,
                            color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            SuroPassSectionDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (initialMood != null) {
                    SuroPassSecondaryButton(
                        text = "Clear Pin",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            SuroPassHaptics.performControlTick(view)
                            SuroPlaylistMoodStore.clearMood(context, playlistId)
                            onMoodUpdated(null)
                            onDismiss()
                        },
                    )
                }
                SuroPassPrimaryButton(
                    text = if (hasPassAccess) "Pin Mood ✦" else "Unlock Mood Memory ✦",
                    modifier = Modifier.weight(1.4f),
                    onClick = {
                        SuroPassHaptics.performPrimaryPulse(view)
                        if (!hasPassAccess) {
                            onDismiss()
                            onRequestUnlock(SuroGatedFeature.PLAYLIST_MOOD_MEMORY)
                            return@SuroPassPrimaryButton
                        }
                        val pinned = SuroPlaylistMood(stage = selectedStage, audio = selectedAudio)
                        SuroPlaylistMoodStore.pinMood(context, playlistId, pinned)
                        SuroPlayerModeStore.setMode(pinned.stage)
                        Suro4DAudioState.setMode(pinned.audio)
                        onMoodUpdated(pinned)
                        onDismiss()
                    },
                )
            }
        }
    }
}
