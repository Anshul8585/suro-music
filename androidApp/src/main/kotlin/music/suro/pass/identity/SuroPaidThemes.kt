package music.suro.pass.identity

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassMotion
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroPassThemeId
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

@Immutable
data class SuroThemePalette(
    val id: SuroPassThemeId,
    val name: String,
    val subtitle: String,
    val voidColor: Color,
    val surfaceColor: Color,
    val accentColor: Color,
    val textColor: Color
)

/**
 * Tab 13 (100% Prototype-Identical): SuroPaidThemes.
 * Official Default #1 (OBSIDIAN_OLIVE) stays strictly untouched; 6 Pass themes morph live
 * via animateColorAsState with zero app restart.
 */
object SuroPaidThemes {
    val ObsidianOlive = SuroThemePalette(
        id = SuroPassThemeId.OBSIDIAN_OLIVE,
        name = "Obsidian Olive",
        subtitle = "Official Suro Default",
        voidColor = Color(0xFF040706),
        surfaceColor = Color(0xFF0B100E),
        accentColor = Color(0xFFB0D5C6),
        textColor = Color(0xFFF3EAD9)
    )

    val passThemes: List<SuroThemePalette> = listOf(
        SuroThemePalette(SuroPassThemeId.ROYAL_AMBER, "Royal Amber", "Molten brass velvet", Color(0xFF0D0A07), Color(0xFF18120C), Color(0xFFD49A5B), Color(0xFFF7E9C8)),
        SuroThemePalette(SuroPassThemeId.MIDNIGHT_VELVET, "Midnight Velvet", "Nocturnal sapphire", Color(0xFF070912), Color(0xFF101526), Color(0xFF8FA4FF), Color(0xFFEAEEFF)),
        SuroThemePalette(SuroPassThemeId.JADE_SANCTUARY, "Jade Sanctuary", "Botanical emerald", Color(0xFF060D0A), Color(0xFF0E1D17), Color(0xFF58C99E), Color(0xFFE6F7F0)),
        SuroThemePalette(SuroPassThemeId.CRIMSON_VINYL, "Crimson Vinyl", "Royal opera wine", Color(0xFF110608), Color(0xFF210D12), Color(0xFFE06B7D), Color(0xFFFCE9EC)),
        SuroThemePalette(SuroPassThemeId.CHAMPAGNE_NOIR, "Champagne Noir", "Ivory couture gold", Color(0xFF0E0D0B), Color(0xFF1B1915), Color(0xFFE5CFA0), Color(0xFFFAF4E6)),
        SuroThemePalette(SuroPassThemeId.ARCTIC_SLATE, "Arctic Slate", "Crisp Nordic ice", Color(0xFF080C10), Color(0xFF111A22), Color(0xFF8ECAE6), Color(0xFFEDF6FA))
    )

    fun paletteFor(id: SuroPassThemeId): SuroThemePalette =
        if (id == SuroPassThemeId.OBSIDIAN_OLIVE) ObsidianOlive
        else passThemes.firstOrNull { it.id == id } ?: ObsidianOlive
}

val LocalSuroColors = staticCompositionLocalOf { SuroPaidThemes.ObsidianOlive }

/**
 * Root theme provider that morphs smoothly between ObsidianOlive and any of the 6 Pass themes.
 */
@Composable
fun SuroPassThemeProvider(
    themeId: SuroPassThemeId,
    content: @Composable () -> Unit
) {
    val target = remember(themeId) { SuroPaidThemes.paletteFor(themeId) }
    val animSpec = tween<Color>(durationMillis = 420, easing = SuroPassMotion.LuxuryEase)

    val voidC by animateColorAsState(target.voidColor, animSpec, label = "suro_void")
    val surfC by animateColorAsState(target.surfaceColor, animSpec, label = "suro_surf")
    val accC by animateColorAsState(target.accentColor, animSpec, label = "suro_acc")
    val txtC by animateColorAsState(target.textColor, animSpec, label = "suro_txt")

    val morphed = SuroThemePalette(
        id = target.id,
        name = target.name,
        subtitle = target.subtitle,
        voidColor = voidC,
        surfaceColor = surfC,
        accentColor = accC,
        textColor = txtC
    )

    CompositionLocalProvider(LocalSuroColors provides morphed) {
        content()
    }
}

/**
 * Tab 13 Picker Sheet: Live Theme Preview + 6 Pass Theme Cards + Apply Theme ✦
 */
@Composable
fun SuroThemePickerSheet(
    store: SuroPassStore,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var previewThemeId by remember {
        mutableStateOf(
            if (uiState.selectedThemeId == SuroPassThemeId.OBSIDIAN_OLIVE) SuroPassThemeId.ROYAL_AMBER
            else uiState.selectedThemeId
        )
    }
    val previewPalette = remember(previewThemeId) { SuroPaidThemes.paletteFor(previewThemeId) }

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
            text = "SURO PASS THEMES • 6 EDITIONS",
            color = SuroLuxuryColors.WarmBrass,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Synced to 6 Collector Worlds (Obsidian Olive Untouched)",
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Live Theme Preview Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(previewPalette.surfaceColor, previewPalette.voidColor)
                    )
                )
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.9.dp)
                .padding(16.dp)
        ) {
            Text(
                text = "CURATED FOR YOUR MOOD",
                color = previewPalette.accentColor,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${previewPalette.name} Sessions",
                color = previewPalette.textColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = previewPalette.subtitle,
                color = previewPalette.textColor.copy(alpha = 0.72f),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(previewPalette.voidColor, previewPalette.surfaceColor, previewPalette.accentColor, previewPalette.textColor)
                    .forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .suroBrassHairlineBorder(CircleShape, width = 0.7.dp)
                        )
                    }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6 Pass Theme Grid
        SuroPaidThemes.passThemes.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { theme ->
                    val selected = theme.id == previewThemeId
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(16.dp))
                            .background(theme.surfaceColor)
                            .suroBrassHairlineBorder(RoundedCornerShape(16.dp), if (selected) 1.25.dp else 0.7.dp)
                            .clickable { previewThemeId = theme.id }
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(theme.accentColor)
                            )
                            Text(
                                text = theme.name,
                                color = theme.textColor,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = theme.subtitle,
                            color = theme.textColor.copy(alpha = 0.68f),
                            fontSize = SuroLuxuryTypography.MinLegibleFloor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SuroBrassPrimaryButton(
            text = "Apply ${previewPalette.name} ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.setTheme(previewPalette.id)
                    onDismiss()
                } else {
                    store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("${previewPalette.name} Theme", "theme"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}