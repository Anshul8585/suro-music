package music.suro.pass.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPlayerMode
import music.suro.pass.core.SuroPlaylistMoodPin
import music.suro.pass.core.SuroSpatialMode
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 08 (100% Prototype-Identical): Playlist Mood Memory Sheet.
 * Pins a (Stage + Spatial Audio Mode) combo per playlist ID in SuroPassStore.
 */
@Composable
fun SuroPlaylistMoodSheet(
    playlistId: String,
    playlistName: String,
    store: SuroPassStore,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    val existingPin = uiState.playlistPins[playlistId]

    var selectedStage by remember(playlistId) {
        mutableStateOf(existingPin?.stageMode ?: SuroPlayerMode.VINYL)
    }
    var selectedSpatial by remember(playlistId) {
        mutableStateOf(existingPin?.spatialMode ?: SuroSpatialMode.ORBITAL_16D)
    }

    val stageChoices = listOf(
        Triple(SuroPlayerMode.MODERN, "Modern", "Default"),
        Triple(SuroPlayerMode.VINYL, "Vintage Vinyl", "33⅓ RPM"),
        Triple(SuroPlayerMode.CASSETTE, "Retro Cassette", "Analog tape")
    )

    val spatialChoices = listOf(
        Triple(SuroSpatialMode.OFF_OR_4D, "Off / Standard", "Pure stereo"),
        Triple(SuroSpatialMode.ORBITAL_16D, "16D Orbital", "360° moving stage"),
        Triple(SuroSpatialMode.LIVE_CONCERT, "Live Concert", "Warm hall reverb"),
        Triple(SuroSpatialMode.STUDIO_FOCUS, "Studio Intimate", "Close vocal focus")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SuroLuxuryColors.ElevatedSurface,
                        SuroLuxuryColors.ObsidianOlive,
                        SuroLuxuryColors.Void
                    )
                )
            )
            .suroInnerVignette(0.32f)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(42.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(SuroLuxuryColors.MutedBone.copy(alpha = 0.35f))
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "MOOD MEMORY",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
            }
            if (existingPin != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "PINNED ✦",
                        color = SuroLuxuryColors.BotanicalSage,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Playlist Mood Memory",
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = playlistName,
            color = SuroLuxuryColors.Champagne,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Live Mood Crest Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(16.dp), width = 0.8.dp)
                .padding(14.dp)
        ) {
            val stageLabel = stageChoices.first { it.first == selectedStage }.second
            val spatialLabel = spatialChoices.first { it.first == selectedSpatial }.second
            Text(
                text = "◎  $stageLabel • $spatialLabel",
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Auto-loads whenever this playlist plays",
                color = SuroLuxuryColors.MutedBone,
                fontSize = SuroLuxuryTypography.MinLegibleFloor
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "PLAYER STAGE",
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stageChoices.forEach { (mode, name, sub) ->
                val active = mode == selectedStage
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .suroPressScale()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.18f)
                            else SuroLuxuryColors.ObsidianOlive
                        )
                        .suroBrassHairlineBorder(RoundedCornerShape(14.dp), if (active) 1.dp else 0.7.dp)
                        .clickable { selectedStage = mode }
                        .padding(10.dp)
                ) {
                    Text(
                        text = name,
                        color = if (active) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = sub,
                        color = SuroLuxuryColors.MutedBone,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "SPATIAL AUDIO MODE",
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        spatialChoices.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { (mode, name, sub) ->
                    val active = mode == selectedSpatial
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.18f)
                                else SuroLuxuryColors.ObsidianOlive
                            )
                            .suroBrassHairlineBorder(RoundedCornerShape(14.dp), if (active) 1.dp else 0.7.dp)
                            .clickable { selectedSpatial = mode }
                            .padding(11.dp)
                    ) {
                        Text(
                            text = name,
                            color = if (active) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = sub,
                            color = SuroLuxuryColors.MutedBone,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .suroPressScale()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.8.dp)
                    .clickable {
                        store.clearPlaylistMood(playlistId)
                        onDismiss()
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Clear Pin",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            SuroBrassPrimaryButton(
                text = "Pin Mood ✦",
                onClick = {
                    store.pinPlaylistMood(
                        SuroPlaylistMoodPin(
                            playlistId = playlistId,
                            stageMode = selectedStage,
                            spatialMode = selectedSpatial
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.weight(0.58f)
            )
        }
    }
}