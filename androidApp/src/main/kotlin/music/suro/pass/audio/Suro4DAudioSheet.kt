package music.suro.pass.audio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroSpatialMode
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 19 (100% Prototype-Identical): Suro Spatial Audio Engine Sheet.
 * Official Default #6 (SuroSpatialMode.OFF_OR_4D) stays untouched.
 * Streams real-time Orbit Speed & Room Depth to Android ExoPlayer AudioProcessor / iOS AVAudioEnvironmentNode.
 */
@Composable
fun Suro4DAudioSheet(
    store: SuroPassStore,
    onDspParamsChanged: (mode: SuroSpatialMode, orbitSpeed: Float, roomDepth: Float) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var previewMode by remember {
        mutableStateOf(
            if (uiState.spatialMode == SuroSpatialMode.OFF_OR_4D) SuroSpatialMode.ORBITAL_16D
            else uiState.spatialMode
        )
    }
    var orbitSpeed by remember { mutableFloatStateOf(uiState.spatialOrbitSpeed) }
    var roomDepth by remember { mutableFloatStateOf(uiState.spatialRoomDepth) }

    val presets = listOf(
        Triple(SuroSpatialMode.ORBITAL_16D, "16D Orbital", "360° orbit"),
        Triple(SuroSpatialMode.LIVE_CONCERT, "Live Concert", "Warm hall"),
        Triple(SuroSpatialMode.STUDIO_FOCUS, "Studio Focus", "Close vocals")
    )

    val speedMultiplierText = "${((0.5f + orbitSpeed * 1.5f) * 10).toInt() / 10f}x"
    val roomDepthPercent = "${(roomDepth * 100).toInt()}%"
    val activeTitle = presets.firstOrNull { it.first == previewMode }?.second ?: "16D Orbital"

    val transition = rememberInfiniteTransition(label = "spatial_orbit")
    val orbitDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = (6_400 / (0.5f + orbitSpeed * 1.5f)).toInt().coerceIn(1_800, 9_000), easing = LinearEasing)
        ),
        label = "orbit_deg"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(SuroLuxuryColors.ElevatedSurface, SuroLuxuryColors.Void)
                )
            )
            .suroInnerVignette(0.32f)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SURO SPATIAL ENGINE",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "HEADPHONES READY",
                    color = SuroLuxuryColors.BotanicalSage,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "16D & Live Spatial Audio",
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 60fps 360° Orbital Soundstage Visualizer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(SuroLuxuryColors.Void)
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.85.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = size.minDimension * (0.34f + roomDepth * 0.14f)
                for (ring in 1..3) {
                    drawCircle(
                        color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f / ring * 1.6f),
                        radius = maxR * (ring / 3f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                // Listener head node
                drawCircle(color = SuroLuxuryColors.BotanicalSage.copy(alpha = 0.25f), radius = 14.dp.toPx())
                drawCircle(color = SuroLuxuryColors.BotanicalSage, radius = 5.dp.toPx())

                // Orbiting spatial sound source
                val rad = orbitDeg * PI / 180.0
                val orbPos = Offset(
                    center.x + (maxR * cos(rad)).toFloat(),
                    center.y + (maxR * 0.72f * sin(rad)).toFloat()
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SuroLuxuryColors.RimGold, Color.Transparent),
                        center = orbPos,
                        radius = 18.dp.toPx()
                    ),
                    radius = 18.dp.toPx(),
                    center = orbPos
                )
                drawCircle(color = SuroLuxuryColors.WarmBrass, radius = 5.dp.toPx(), center = orbPos)
            }

            Text(
                text = "${activeTitle.uppercase()} • 360° SOUNDSTAGE",
                color = SuroLuxuryColors.MutedBone,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3 Pass Spatial Presets (Default OFF / 4D untouched)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (mode, title, sub) ->
                val active = mode == previewMode
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .suroPressScale()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.20f)
                            else SuroLuxuryColors.ObsidianOlive
                        )
                        .suroBrassHairlineBorder(RoundedCornerShape(14.dp), if (active) 1.1.dp else 0.7.dp)
                        .clickable {
                            previewMode = mode
                            onDspParamsChanged(mode, orbitSpeed, roomDepth)
                        }
                        .padding(10.dp)
                ) {
                    Text(
                        text = title,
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

        // Orbit Speed Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Orbit Speed", color = SuroLuxuryColors.BoneWhite, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text(speedMultiplierText, color = SuroLuxuryColors.Champagne, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = orbitSpeed,
            onValueChange = {
                orbitSpeed = it
                onDspParamsChanged(previewMode, orbitSpeed, roomDepth)
            },
            colors = SliderDefaults.colors(
                thumbColor = SuroLuxuryColors.Champagne,
                activeTrackColor = SuroLuxuryColors.WarmBrass,
                inactiveTrackColor = SuroLuxuryColors.ObsidianOlive
            )
        )

        // Room Depth Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Room Depth", color = SuroLuxuryColors.BoneWhite, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text(roomDepthPercent, color = SuroLuxuryColors.Champagne, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = roomDepth,
            onValueChange = {
                roomDepth = it
                onDspParamsChanged(previewMode, orbitSpeed, roomDepth)
            },
            colors = SliderDefaults.colors(
                thumbColor = SuroLuxuryColors.Champagne,
                activeTrackColor = SuroLuxuryColors.BotanicalSage,
                inactiveTrackColor = SuroLuxuryColors.ObsidianOlive
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        SuroBrassPrimaryButton(
            text = "Activate $activeTitle ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.setSpatialAudio(previewMode, orbitSpeed, roomDepth, showPillToast = true)
                    onDismiss()
                } else {
                    store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock(activeTitle, "spatial"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}