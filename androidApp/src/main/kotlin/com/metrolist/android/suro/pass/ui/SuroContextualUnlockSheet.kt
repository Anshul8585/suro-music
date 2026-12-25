package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuroContextualUnlockSheet(
    featureTitle: String,
    featureBenefit: String,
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
        SuroPassSheetSurface {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SuroPassBadge(text = "SURO PASS ✦")
                Text(
                    text = "₹${snapshot.config.monthlyPriceInr} / ${snapshot.config.monthlyDays}d",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SuroColors.Brass,
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.SurfaceRaised.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = featureTitle,
                        fontFamily = suroDisplayFontFamily(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SuroColors.TextPrimary,
                    )
                    Text(
                        text = featureBenefit,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuroColors.TextSecondary,
                    )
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
                text = "Maybe Later",
                onClick = { smoothExitThen(onDismiss) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
