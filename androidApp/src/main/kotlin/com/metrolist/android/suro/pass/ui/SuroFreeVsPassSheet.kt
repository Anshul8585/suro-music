package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroPassSnapshot
import com.metrolist.android.suro.pass.SuroPassTier
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.suroDisplayFontFamily

private val FreeForeverItems =
    listOf(
        "Ad-free streaming & unlimited skips",
        "Offline downloads & lyrics",
        "Unlimited Suro Blend & Listen Together",
        "Modern stage, OFF & 4D audio, Obsidian Glass share",
        "Obsidian Olive theme, Manrope font & 2 devices",
    )

private val SuroPassItems =
    listOf(
        "Vintage Vinyl & Analog Cassette player stages",
        "16D Surround & LIVE Concert spatial audio",
        "Vinyl Disc & Polaroid collector story cards",
        "6 Master Themes, 6 Adaptive Icons & 6 Climatic Intros",
        "5 Luxury Fonts, Full Suro Buddy & 3 synced devices",
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuroFreeVsPassSheet(
    snapshot: SuroPassSnapshot,
    onStartTrial: () -> Unit,
    onUpgradeClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun smoothExitThen(action: () -> Unit) {
        scope.launch { runCatching { sheetState.hide() } }.invokeOnCompletion { action() }
    }
    val canOfferTrial = !snapshot.hasPassAccess && !snapshot.trialClaimed && snapshot.tier == SuroPassTier.FREE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SuroColors.Surface,
        scrimColor = Color(0xCC060908),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { SuroPassDragHandle() },
    ) {
        SuroPassSheetSurface(
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Suro Music",
                        fontFamily = suroDisplayFontFamily(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuroColors.TextPrimary,
                    )
                    Text(
                        text = "Free forever to listen. Suro Pass for craft & studio gear.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SuroColors.TextSecondary,
                    )
                }
                SuroPassBadge(text = "₹${snapshot.config.monthlyPriceInr} / 30D")
            }

            // 100% Free Forever Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.Surface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "100% Free Forever",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SuroColors.Accent,
                        )
                        SuroPassBadge(text = "NO ADS", highlighted = false)
                    }
                    FreeForeverItems.forEach { item ->
                        Text(
                            text = "•  $item",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuroColors.TextSecondary,
                        )
                    }
                }
            }

            // Suro Pass Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.SurfaceHighest.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.75f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Suro Pass ✦",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SuroColors.GoldLight,
                        )
                        Text(
                            text = "₹${snapshot.config.monthlyPriceInr}/30d · ₹${snapshot.config.quarterlyPriceInr}/90d",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SuroColors.Brass,
                        )
                    }
                    SuroPassItems.forEach { item ->
                        Text(
                            text = "✦  $item",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuroColors.TextPrimary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            if (canOfferTrial) {
                SuroPrimaryCtaButton(
                    text = "Start ${snapshot.config.trialDays}-Day Free Trial",
                    onClick = { smoothExitThen(onStartTrial) },
                )
                SuroSecondaryPillButton(
                    text = "Get Suro Pass — ₹${snapshot.config.monthlyPriceInr}",
                    onClick = { smoothExitThen(onUpgradeClick) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                SuroPrimaryCtaButton(
                    text = "Get Suro Pass — ₹${snapshot.config.monthlyPriceInr}",
                    onClick = { smoothExitThen(onUpgradeClick) },
                )
            }

            SuroSecondaryPillButton(
                text = "Continue Free",
                onClick = { smoothExitThen(onDismiss) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
