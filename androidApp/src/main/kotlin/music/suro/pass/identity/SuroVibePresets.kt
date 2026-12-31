package music.suro.pass.identity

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassFontId
import music.suro.pass.core.SuroPassIntroId
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassThemeId
import music.suro.pass.core.SuroPlayerMode
import music.suro.pass.core.SuroSpatialMode
import music.suro.pass.core.SuroVibePreset
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

@Immutable
data class SuroVibePresetCardSpec(
    val preset: SuroVibePreset,
    val themeLabel: String,
    val fontLabel: String,
    val stageLabel: String,
    val introLabel: String,
    val spatialLabel: String,
    val bgStart: Color,
    val bgEnd: Color,
    val accent: Color
)

/**
 * Tab 14 (100% Prototype-Identical): 6 Curated 1-Tap Vibe Presets.
 * Applies Theme + Font + Player Stage + Launch Intro + Spatial Audio atomically in one transaction
 * while keeping Lyrics strictly locked to official Manrope.
 */
object SuroVibePresetCatalog {
    val all: List<SuroVibePresetCardSpec> = listOf(
        SuroVibePresetCardSpec(
            preset = SuroVibePreset(
                id = "late_night_vinyl",
                title = "Late Night Vinyl",
                themeId = SuroPassThemeId.ROYAL_AMBER,
                fontId = SuroPassFontId.FRAUNCES,
                stageMode = SuroPlayerMode.VINYL,
                introId = SuroPassIntroId.TAAR,
                spatialMode = SuroSpatialMode.ORBITAL_16D
            ),
            themeLabel = "Royal Amber",
            fontLabel = "Fraunces",
            stageLabel = "Vintage Vinyl",
            introLabel = "Taar",
            spatialLabel = "16D Orbital",
            bgStart = Color(0xFF2A1D11),
            bgEnd = Color(0xFF0E0B08),
            accent = Color(0xFFD49A5B)
        ),
        SuroVibePresetCardSpec(
            preset = SuroVibePreset(
                id = "monsoon_chai",
                title = "Monsoon Chai",
                themeId = SuroPassThemeId.MIDNIGHT_VELVET,
                fontId = SuroPassFontId.CORMORANT,
                stageMode = SuroPlayerMode.CASSETTE,
                introId = SuroPassIntroId.NAKSHATRA,
                spatialMode = SuroSpatialMode.STUDIO_FOCUS
            ),
            themeLabel = "Midnight Velvet",
            fontLabel = "Cormorant Garamond",
            stageLabel = "Retro Cassette",
            introLabel = "Nakshatra",
            spatialLabel = "Studio Intimate",
            bgStart = Color(0xFF131E3A),
            bgEnd = Color(0xFF070A14),
            accent = Color(0xFF8FA4FF)
        ),
        SuroVibePresetCardSpec(
            preset = SuroVibePreset(
                id = "botanical_lounge",
                title = "Botanical Lounge",
                themeId = SuroPassThemeId.JADE_SANCTUARY,
                fontId = SuroPassFontId.PLAYFAIR,
                stageMode = SuroPlayerMode.VINYL,
                introId = SuroPassIntroId.NAAD,
                spatialMode = SuroSpatialMode.LIVE_CONCERT
            ),
            themeLabel = "Jade Sanctuary",
            fontLabel = "Playfair Display",
            stageLabel = "Vintage Vinyl",
            introLabel = "Naad",
            spatialLabel = "Live Concert",
            bgStart = Color(0xFF102A20),
            bgEnd = Color(0xFF060E0B),
            accent = Color(0xFF58C99E)
        ),
        SuroVibePresetCardSpec(
            preset = SuroVibePreset(
                id = "royal_mehfil",
                title = "Royal Mehfil",
                themeId = SuroPassThemeId.CRIMSON_VINYL,
                fontId = SuroPassFontId.CORMORANT,
                stageMode = SuroPlayerMode.VINYL,
                introId = SuroPassIntroId.RESHAM,
                spatialMode = SuroSpatialMode.LIVE_CONCERT
            ),
            themeLabel = "Crimson Vinyl",
            fontLabel = "Cormorant Garamond",
            stageLabel = "Vintage Vinyl",
            introLabel = "Resham",
            spatialLabel = "Live Concert",
            bgStart = Color(0xFF331119),
            bgEnd = Color(0xFF110608),
            accent = Color(0xFFE06B7D)
        ),
        SuroVibePresetCardSpec(
            preset = SuroVibePreset(
                id = "quiet_morning",
                title = "Quiet Morning",
                themeId = SuroPassThemeId.CHAMPAGNE_NOIR,
                fontId = SuroPassFontId.PLAYFAIR,
                stageMode = SuroPlayerMode.MODERN,
                introId = SuroPassIntroId.SYAHI,
                spatialMode = SuroSpatialMode.STUDIO_FOCUS
            ),
            themeLabel = "Champagne Noir",
            fontLabel = "Playfair Display",
            stageLabel = "Modern",
            introLabel = "Syahi",
            spatialLabel = "Studio Intimate",
            bgStart = Color(0xFF26221B),
            bgEnd = Color(0xFF0E0D0B),
            accent = Color(0xFFE5CFA0)
        ),
        SuroVibePresetCardSpec(
            preset = SuroVibePreset(
                id = "alpine_focus",
                title = "Alpine Focus",
                themeId = SuroPassThemeId.ARCTIC_SLATE,
                fontId = SuroPassFontId.SPACE_GROTESK,
                stageMode = SuroPlayerMode.CASSETTE,
                introId = SuroPassIntroId.PAARA,
                spatialMode = SuroSpatialMode.OFF_OR_4D
            ),
            themeLabel = "Arctic Slate",
            fontLabel = "Space Grotesk",
            stageLabel = "Retro Cassette",
            introLabel = "Paara",
            spatialLabel = "Off / Pure",
            bgStart = Color(0xFF152533),
            bgEnd = Color(0xFF080C10),
            accent = Color(0xFF8ECAE6)
        )
    )
}

@Composable
fun SuroVibePresetsSheet(
    store: SuroPassStore,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var selectedSpec by remember { mutableStateOf(SuroVibePresetCatalog.all.first()) }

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
        Text(
            text = "1-TAP VIBE PRESET • 6 COMBOS",
            color = SuroLuxuryColors.WarmBrass,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = selectedSpec.preset.title,
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Active Bundled Pass Modules Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(selectedSpec.bgStart, selectedSpec.bgEnd)))
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.95.dp)
                .padding(16.dp)
        ) {
            Text(
                text = "BUNDLED PASS MODULES",
                color = selectedSpec.accent,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            ModuleChipRow("Theme", selectedSpec.themeLabel, selectedSpec.accent)
            ModuleChipRow("Font", selectedSpec.fontLabel, selectedSpec.accent)
            ModuleChipRow("Stage", selectedSpec.stageLabel, selectedSpec.accent)
            ModuleChipRow("Intro", selectedSpec.introLabel, selectedSpec.accent)
            ModuleChipRow("Spatial", selectedSpec.spatialLabel, selectedSpec.accent)
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6 Curated Combo Selector Cards
        SuroVibePresetCatalog.all.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { item ->
                    val active = item.preset.id == selectedSpec.preset.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(item.bgStart, item.bgEnd)))
                            .suroBrassHairlineBorder(RoundedCornerShape(16.dp), if (active) 1.3.dp else 0.7.dp)
                            .clickable { selectedSpec = item }
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(item.accent)
                            )
                            Text(
                                text = item.preset.title,
                                color = SuroLuxuryColors.BoneWhite,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${item.stageLabel} • ${item.spatialLabel}",
                            color = SuroLuxuryColors.MutedBone,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SuroBrassPrimaryButton(
            text = "Apply ${selectedSpec.preset.title} ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.applyVibePreset(selectedSpec.preset)
                    onDismiss()
                } else {
                    store.dispatchOverlay(
                        SuroOverlayEvent.OpenContextualUnlock("${selectedSpec.preset.title} Preset", "vibe_preset")
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ModuleChipRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.sp
        )
        Text(
            text = value,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}