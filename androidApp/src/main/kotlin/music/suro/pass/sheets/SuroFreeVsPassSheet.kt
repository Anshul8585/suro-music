package music.suro.pass.sheets

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroFiligreeCorners
import music.suro.pass.core.SuroHandDrawnDivider
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroTrialState
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroConicBezelSpin
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 02 (100% Prototype-Identical): Free vs Suro Pass Sheet.
 * Matches the two-card editorial layout:
 * - Header lockup (✦ crest + "Suro Music" + live price pill ₹39 / 30D) + Hand-drawn divider
 * - Card 1: "100% Free Forever" + "NO ADS" sage pill + 4 sage ✓ perks
 * - Card 2: "Suro Pass ✦" inside rotating conic brass bezel + 4 filigree corners + vinyl watermark + 5 gold ✦ perks
 * - Action dock: Start 3-Day Free Trial / Get Suro Pass — ₹39 / Continue Free
 */
@Composable
fun SuroFreeVsPassSheet(
    store: SuroPassStore,
    onStartFreeTrial: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    val isTrialEligible = uiState.trialState == SuroTrialState.ELIGIBLE

    val freePerks = listOf(
        "Unlimited ad-free music streaming",
        "Live synced Hindi & English lyrics",
        "Modern Stage, 4D Audio & Obsidian Glass share",
        "Offline downloads, playlists & Suro Blend"
    )

    val passPerks = listOf(
        "16D Ultra Theatre & Live Arena spatial audio",
        "Vintage Spinning Vinyl & Retro Cassette stages",
        "6 Luxury Themes, 6 Cinematic Intros & 5 Fonts",
        "6 Custom App Icons, Brass Ring & Supporter Badges",
        "Vinyl & Polaroid Story Cards · Sync up to ${SuroPassPricing.MAX_SYNC_DEVICES} devices"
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
        // Drag handle
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(42.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(SuroLuxuryColors.MutedBone.copy(alpha = 0.38f))
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Header: mini crest + "Suro Music" + live price pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f))
                        .suroBrassHairlineBorder(CircleShape, width = 0.8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✦", color = SuroLuxuryColors.RimGold, fontSize = 12.sp)
                }
                Text(
                    text = "Suro Music",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f))
                    .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.75.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)} / 30D",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Free forever to listen. Suro Pass for craft & studio gear.",
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Hand-drawn SVG Divider
        SuroHandDrawnDivider()

        Spacer(modifier = Modifier.height(14.dp))

        // CARD 1: 100% Free Forever (NO ADS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SuroLuxuryColors.ObsidianOlive.copy(alpha = 0.92f))
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.7.dp)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "100% Free Forever",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "NO ADS",
                        color = SuroLuxuryColors.BotanicalSage,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            freePerks.forEach { perk ->
                Row(
                    modifier = Modifier.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "✓",
                        color = SuroLuxuryColors.BotanicalSage,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = perk,
                        color = SuroLuxuryColors.BoneWhite.copy(alpha = 0.88f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // CARD 2: Suro Pass ✦ (Conic Bezel + Filigree Corners + Vinyl Watermark)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1A1510),
                            SuroLuxuryColors.ElevatedSurface,
                            SuroLuxuryColors.ObsidianOlive
                        )
                    )
                )
                .suroConicBezelSpin(cornerRadius = 22.dp, strokeWidth = 1.3.dp)
                .suroBrassHairlineBorder(RoundedCornerShape(22.dp), width = 0.85.dp)
        ) {
            // Subtle corner vinyl groove watermark
            Canvas(
                modifier = Modifier
                    .size(96.dp)
                    .align(Alignment.BottomEnd)
            ) {
                val r = size.minDimension * 0.72f
                val c = androidx.compose.ui.geometry.Offset(size.width * 0.85f, size.height * 0.85f)
                for (i in 1..4) {
                    drawCircle(
                        color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.08f),
                        radius = r * (0.4f + i * 0.15f),
                        center = c,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            SuroFiligreeCorners(inset = 7.dp, armLength = 14.dp, alpha = 0.55f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Suro Pass ✦",
                        color = SuroLuxuryColors.Champagne,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}/30d · ${SuroPassPricing.formatPrice(SuroPassPricing.QUARTERLY_INR)}/90d",
                        color = SuroLuxuryColors.WarmBrass,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                passPerks.forEach { perk ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "✦",
                            color = SuroLuxuryColors.WarmBrass,
                            fontSize = 11.sp
                        )
                        Text(
                            text = perk,
                            color = SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Dock
        if (isTrialEligible) {
            SuroBrassPrimaryButton(
                text = "Start ${SuroPassPricing.FREE_TRIAL_DAYS}-Day Free Trial",
                onClick = onStartFreeTrial,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .suroPressScale()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.85.dp)
                    .clickable { store.dispatchOverlay(SuroOverlayEvent.OpenUpgradeSheet()) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Get Suro Pass — ${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            SuroBrassPrimaryButton(
                text = "Get Suro Pass — ${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}",
                onClick = { store.dispatchOverlay(SuroOverlayEvent.OpenUpgradeSheet()) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Continue Free",
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .suroPressScale()
                .clickable(onClick = onDismiss)
                .padding(vertical = 8.dp)
        )
    }
}