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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassFontId
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

@Immutable
data class SuroPassFontSpec(
    val id: SuroPassFontId,
    val name: String,
    val subtitle: String,
    val sampleHeadline: String,
    val fallbackFamily: FontFamily
)

@Immutable
data class SuroTypographyPack(
    val displayFontFamily: FontFamily,
    /** Official Default #10 invariant: Lyrics ALWAYS renders in Manrope. */
    val lyricsFontFamily: FontFamily
)

/**
 * Tab 15 (100% Prototype-Identical): 5 Pass Display Fonts.
 * Official Default #2 (Manrope) and Official Default #10 (Lyrics font) remain strictly untouched.
 * Plug your bundled Compose Resource FontFamily (.ttf) into [SuroPassFontProvider].
 */
object SuroPassFontCatalog {
    val passFonts: List<SuroPassFontSpec> = listOf(
        SuroPassFontSpec(SuroPassFontId.FRAUNCES, "Fraunces Editorial", "Soft optical luxury serif", "Evening Listening", FontFamily.Serif),
        SuroPassFontSpec(SuroPassFontId.PLAYFAIR, "Playfair Couture", "High-contrast magazine serif", "Royal Mehfil", FontFamily.Serif),
        SuroPassFontSpec(SuroPassFontId.SPACE_GROTESK, "Space Grotesk", "Precision hi-fi studio geometric", "16D Orbital Stage", FontFamily.SansSerif),
        SuroPassFontSpec(SuroPassFontId.CORMORANT, "Cormorant Royal", "Poetic classical display", "Midnight Ghazals", FontFamily.Serif),
        SuroPassFontSpec(SuroPassFontId.SYNE, "Syne Avant-Garde", "Bold sculptural modern art", "Suro Collector", FontFamily.SansSerif)
    )

    fun specFor(id: SuroPassFontId): SuroPassFontSpec =
        passFonts.firstOrNull { it.id == id } ?: passFonts.first()
}

val LocalSuroTypography = staticCompositionLocalOf {
    SuroTypographyPack(
        displayFontFamily = FontFamily.SansSerif, // Official Manrope default
        lyricsFontFamily = FontFamily.SansSerif   // Permanently locked to Manrope
    )
}

@Composable
fun SuroPassFontProvider(
    selectedFontId: SuroPassFontId,
    manropeFontFamily: FontFamily,
    resolvePassFontFamily: (SuroPassFontId) -> FontFamily = { id ->
        if (id == SuroPassFontId.MANROPE_DEFAULT) manropeFontFamily
        else SuroPassFontCatalog.specFor(id).fallbackFamily
    },
    content: @Composable () -> Unit
) {
    val pack = remember(selectedFontId, manropeFontFamily) {
        SuroTypographyPack(
            displayFontFamily = if (selectedFontId == SuroPassFontId.MANROPE_DEFAULT) {
                manropeFontFamily
            } else {
                resolvePassFontFamily(selectedFontId)
            },
            // Hard-locked to official Manrope regardless of Pass font selection
            lyricsFontFamily = manropeFontFamily
        )
    }
    CompositionLocalProvider(LocalSuroTypography provides pack) {
        content()
    }
}

@Composable
fun SuroPassFontPickerSheet(
    store: SuroPassStore,
    resolvePassFontFamily: (SuroPassFontId) -> FontFamily = { SuroPassFontCatalog.specFor(it).fallbackFamily },
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var previewFontId by remember {
        mutableStateOf(
            if (uiState.selectedFontId == SuroPassFontId.MANROPE_DEFAULT) SuroPassFontId.FRAUNCES
            else uiState.selectedFontId
        )
    }
    val spec = remember(previewFontId) { SuroPassFontCatalog.specFor(previewFontId) }
    val previewFamily = remember(previewFontId) { resolvePassFontFamily(previewFontId) }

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
                text = "5 PASS FONTS (MANROPE EXCLUDED)",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Lyrics Font Untouched ✓",
                    color = SuroLuxuryColors.BotanicalSage,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Specimen Preview Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.9.dp)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aa",
                    color = SuroLuxuryColors.Champagne,
                    fontFamily = previewFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${spec.name.uppercase()} • PASS FONT",
                    color = SuroLuxuryColors.WarmBrass,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = spec.sampleHeadline,
                color = SuroLuxuryColors.BoneWhite,
                fontFamily = previewFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tum Se Hi • Mohit Chauhan • Jab We Met (Unplugged)",
                color = SuroLuxuryColors.MutedBone,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5 Pass Typeface Selector Rows
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SuroPassFontCatalog.passFonts.forEach { fontSpec ->
                val selected = fontSpec.id == previewFontId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .suroPressScale()
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            if (selected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f)
                            else SuroLuxuryColors.ObsidianOlive
                        )
                        .suroBrassHairlineBorder(RoundedCornerShape(15.dp), if (selected) 1.15.dp else 0.7.dp)
                        .clickable { previewFontId = fontSpec.id }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = fontSpec.name,
                            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                            fontFamily = resolvePassFontFamily(fontSpec.id),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = fontSpec.subtitle,
                            color = SuroLuxuryColors.MutedBone,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor
                        )
                    }
                    Text(
                        text = if (selected) "✦" else "Aa",
                        color = if (selected) SuroLuxuryColors.WarmBrass else SuroLuxuryColors.MutedBone,
                        fontFamily = resolvePassFontFamily(fontSpec.id),
                        fontSize = 15.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SuroBrassPrimaryButton(
            text = "Apply ${spec.name} ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.setFont(spec.id)
                    onDismiss()
                } else {
                    store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("${spec.name} Font", "font"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}