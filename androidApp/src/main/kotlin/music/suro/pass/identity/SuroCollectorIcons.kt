package music.suro.pass.identity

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassIconId
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

@Immutable
data class SuroCollectorIconSpec(
    val id: SuroPassIconId,
    val title: String,
    val subtitle: String,
    val accentHex: Color,
    val bgDeepHex: Color
)

enum class SuroIconMask(val label: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    ROUNDED("Rounded")
}

/**
 * Tab 11 (100% v3 Indian-Craft Editions):
 * 6 Collector S-Monogram icons built on the exact unified S-path:
 * M70 29 C63 17 31 17 31 35 C31 51 69 49 69 66 C69 84 37 84 29 72
 * Official SuroPassIconId.DEFAULT remains strictly untouched.
 */
object SuroCollectorIconCatalog {
    val editions: List<SuroCollectorIconSpec> = listOf(
        SuroCollectorIconSpec(SuroPassIconId.TAAR, "Taar", "Triple Sitar Strings • Pearl Beads", Color(0xFFE0A15A), Color(0xFF2E1C0B)),
        SuroCollectorIconSpec(SuroPassIconId.NAAD, "Naad", "Dotted Acoustic Resonance Rings", Color(0xFF4FC496), Color(0xFF0B291E)),
        SuroCollectorIconSpec(SuroPassIconId.SYAHI, "Syahi", "Calligraphic Ink Ribbon • Diamond", Color(0xFFE5CFA0), Color(0xFF2A2416)),
        SuroCollectorIconSpec(SuroPassIconId.NAKSHATRA, "Nakshatra", "4-Point Star Constellation", Color(0xFF93A8FF), Color(0xFF10163A)),
        SuroCollectorIconSpec(SuroPassIconId.RESHAM, "Resham", "Folded Crimson Silk Ribbon", Color(0xFFE85F78), Color(0xFF2A060E)),
        SuroCollectorIconSpec(SuroPassIconId.PAARA, "Paara", "Liquid Mercury Chrome • Specular", Color(0xFFA9D8EE), Color(0xFF0C1D28))
    )

    fun specFor(id: SuroPassIconId): SuroCollectorIconSpec =
        editions.firstOrNull { it.id == id } ?: editions.first()
}

@Composable
fun SuroCollectorIconSheet(
    store: SuroPassStore,
    onApplyPlatformIcon: (SuroPassIconId) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var previewEdition by remember {
        mutableStateOf(
            if (uiState.selectedIconId == SuroPassIconId.DEFAULT) SuroPassIconId.TAAR
            else uiState.selectedIconId
        )
    }
    var activeMask by remember { mutableStateOf(SuroIconMask.SQUIRCLE) }
    var showHomeGrid by remember { mutableStateOf(false) }

    val spec = remember(previewEdition) { SuroCollectorIconCatalog.specFor(previewEdition) }
    val maskShape: Shape = when (activeMask) {
        SuroIconMask.SQUIRCLE -> RoundedCornerShape(26.dp)
        SuroIconMask.CIRCLE -> CircleShape
        SuroIconMask.ROUNDED -> RoundedCornerShape(16.dp)
    }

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
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SURO PASS ICONS • 6 EDITIONS",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp
            )
            Box(
                modifier = Modifier
                    .suroPressScale()
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.75.dp)
                    .clickable { showHomeGrid = !showHomeGrid }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (showHomeGrid) "Back to Macro" else "Home Preview",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Preview Stage: Macro 3D Atelier OR Home Screen Grid
        if (!showHomeGrid) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(22.dp), width = 0.85.dp)
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SuroIndianCraftIconCanvas(
                    spec = spec,
                    shape = maskShape,
                    modifier = Modifier.size(116.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = spec.title,
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = spec.subtitle,
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 12.sp
                )
            }
        } else {
            // Home Screen Launcher Grid Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(22.dp), width = 0.85.dp)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${spec.title} • Home Screen",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MockLauncherTile("◷", "Clock", maskShape)
                    MockLauncherTile("☁", "Weather", maskShape)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SuroIndianCraftIconCanvas(
                            spec = spec,
                            shape = maskShape,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Suro Music", color = SuroLuxuryColors.BoneWhite, fontSize = SuroLuxuryTypography.MinLegibleFloor)
                    }
                    MockLauncherTile("⚙", "Settings", maskShape)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Adaptive Icon Mask Switcher (Squircle / Circle / Rounded)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SuroIconMask.entries.forEach { mask ->
                val active = mask == activeMask
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .suroPressScale()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.18f)
                            else SuroLuxuryColors.ObsidianOlive
                        )
                        .suroBrassHairlineBorder(RoundedCornerShape(12.dp), if (active) 1.dp else 0.7.dp)
                        .clickable { activeMask = mask }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mask.label,
                        color = if (active) SuroLuxuryColors.Champagne else SuroLuxuryColors.MutedBone,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6 Indian-Craft Collector Icon Selector Grid (Official Default Excluded)
        SuroCollectorIconCatalog.editions.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { edition ->
                    val selected = edition.id == previewEdition
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) edition.accentHex.copy(alpha = 0.14f)
                                else SuroLuxuryColors.ObsidianOlive
                            )
                            .suroBrassHairlineBorder(RoundedCornerShape(16.dp), if (selected) 1.1.dp else 0.7.dp)
                            .clickable { previewEdition = edition.id }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SuroIndianCraftIconCanvas(
                            spec = edition,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = edition.title,
                            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SuroBrassPrimaryButton(
            text = "Set ${spec.title} as App Icon ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.setAppIcon(spec.id)
                    onApplyPlatformIcon(spec.id)
                } else {
                    store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("${spec.title} App Icon", "icon"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Pure Compose Canvas renderer for all 6 Indian-craft S-monogram icons.
 * Uses the exact unified S-path scaled cleanly to any icon size.
 */
@Composable
fun SuroIndianCraftIconCanvas(
    spec: SuroCollectorIconSpec,
    shape: Shape = RoundedCornerShape(22.dp),
    modifier: Modifier = Modifier
) {
    val sPath = remember { Path() }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(spec.bgDeepHex, SuroLuxuryColors.Void)
                )
            )
            .suroBrassHairlineBorder(shape, width = 1.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = size.minDimension / 100f
            buildUnifiedSPath(sPath, scale)

            when (spec.id) {
                SuroPassIconId.TAAR -> {
                    // Triple sitar strings + pearl beads
                    drawPath(sPath, color = spec.accentHex.copy(alpha = 0.45f), style = Stroke(11f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = spec.accentHex, style = Stroke(5.5f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = SuroLuxuryColors.RimGold, style = Stroke(1.8f * scale, cap = StrokeCap.Round))
                    drawCircle(SuroLuxuryColors.RimGold, radius = 3.2f * scale, center = Offset(70f * scale, 29f * scale))
                    drawCircle(SuroLuxuryColors.RimGold, radius = 3.2f * scale, center = Offset(29f * scale, 72f * scale))
                }
                SuroPassIconId.NAAD -> {
                    // Dotted acoustic resonance rings + S core
                    drawCircle(
                        color = spec.accentHex.copy(alpha = 0.32f),
                        radius = 38f * scale,
                        style = Stroke(1.8f * scale, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * scale, 5f * scale)))
                    )
                    drawCircle(
                        color = spec.accentHex.copy(alpha = 0.22f),
                        radius = 28f * scale,
                        style = Stroke(1.4f * scale, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * scale, 4f * scale)))
                    )
                    drawPath(sPath, color = spec.accentHex, style = Stroke(7.5f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                SuroPassIconId.SYAHI -> {
                    // Calligraphic ink ribbon + diamond dot
                    drawPath(sPath, color = spec.accentHex.copy(alpha = 0.28f), style = Stroke(14f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = spec.accentHex, style = Stroke(7f * scale, cap = StrokeCap.Round))
                    drawDiamond(Offset(50f * scale, 16f * scale), 3.6f * scale, SuroLuxuryColors.RimGold)
                }
                SuroPassIconId.NAKSHATRA -> {
                    // 4-point star constellation + luminous S
                    drawPath(sPath, color = spec.accentHex, style = Stroke(6.5f * scale, cap = StrokeCap.Round))
                    listOf(Offset(26f, 24f), Offset(76f, 34f), Offset(24f, 74f), Offset(74f, 76f)).forEach { pt ->
                        drawDiamond(Offset(pt.x * scale, pt.y * scale), 3.4f * scale, Color.White.copy(alpha = 0.9f))
                    }
                }
                SuroPassIconId.RESHAM -> {
                    // Folded crimson silk ribbon
                    drawPath(sPath, color = spec.accentHex.copy(alpha = 0.35f), style = Stroke(14f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = spec.accentHex, style = Stroke(8f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = Color(0xFFFFB3C1), style = Stroke(2f * scale, cap = StrokeCap.Round))
                }
                else -> {
                    // Paara liquid mercury chrome + specular drops
                    drawPath(sPath, color = spec.accentHex.copy(alpha = 0.35f), style = Stroke(13f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = spec.accentHex, style = Stroke(7.5f * scale, cap = StrokeCap.Round))
                    drawPath(sPath, color = Color.White.copy(alpha = 0.85f), style = Stroke(2.2f * scale, cap = StrokeCap.Round))
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.6f * scale, center = Offset(75f * scale, 22f * scale))
                    drawCircle(spec.accentHex, radius = 2.2f * scale, center = Offset(24f * scale, 78f * scale))
                }
            }
        }
    }
}

private fun buildUnifiedSPath(path: Path, s: Float) {
    path.reset()
    path.moveTo(70f * s, 29f * s)
    path.cubicTo(63f * s, 17f * s, 31f * s, 17f * s, 31f * s, 35f * s)
    path.cubicTo(31f * s, 51f * s, 69f * s, 49f * s, 69f * s, 66f * s)
    path.cubicTo(69f * s, 84f * s, 37f * s, 84f * s, 29f * s, 72f * s)
}

private fun DrawScope.drawDiamond(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r * 0.72f, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r * 0.72f, center.y)
        close()
    }
    drawPath(p, color = color)
}

@Composable
private fun MockLauncherTile(glyph: String, label: String, shape: Shape) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(shape)
                .background(SuroLuxuryColors.ElevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, color = SuroLuxuryColors.MutedBone, fontSize = 18.sp)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = SuroLuxuryColors.MutedBone, fontSize = SuroLuxuryTypography.MinLegibleFloor)
    }
}