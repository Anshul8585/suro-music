package music.suro.pass.sheets

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroPressScale

/**
 * Tab 07 (100% Prototype-Identical): 60s Live Taste Countdown Capsule + Loss-Aversion Expired Modal.
 * - Circular SVG-style countdown ring (60 -> 0) with amber urgency shift at <= 8s
 * - Progress bar + "Previewing Suro Pass • ₹39/mo • ₹89/qtr"
 * - Companion SuroLiveTasteEndedModal when timer hits 00:00
 */
@Composable
fun SuroLiveTastePill(
    featureLabel: String,
    secondsLeft: Int,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUrgent = secondsLeft in 1..SuroPassPricing.LIVE_TASTE_URGENCY_THRESHOLD_SECONDS
    val accent by animateColorAsState(
        targetValue = if (isUrgent) SuroLuxuryColors.AmberUrgency else SuroLuxuryColors.WarmBrass,
        animationSpec = tween(260),
        label = "live_taste_accent"
    )
    val progress = (secondsLeft.toFloat() / SuroPassPricing.LIVE_TASTE_SECONDS.toFloat()).coerceIn(0f, 1f)
    val formattedClock = "00:${secondsLeft.toString().padStart(2, '0')}"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(SuroLuxuryColors.ElevatedSurface.copy(alpha = 0.96f))
            .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.95.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Circular countdown ring
            Box(
                modifier = Modifier.size(34.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(
                        color = SuroLuxuryColors.MutedBone.copy(alpha = 0.22f),
                        style = stroke
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = stroke
                    )
                }
                Text(
                    text = secondsLeft.toString(),
                    color = accent,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "LIVE TASTE",
                        color = accent,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    )
                    Text(
                        text = formattedClock,
                        color = SuroLuxuryColors.Champagne,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = featureLabel,
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .suroPressScale()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
                    .clickable(onClick = onUnlockClick)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "Unlock ✦",
                    color = SuroLuxuryColors.Void,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Progress strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(SuroLuxuryColors.Void)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Previewing Suro Pass",
                color = SuroLuxuryColors.MutedBone,
                fontSize = SuroLuxuryTypography.MinLegibleFloor
            )
            Text(
                text = "${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}/mo • ${SuroPassPricing.formatPrice(SuroPassPricing.QUARTERLY_INR)}/qtr",
                color = SuroLuxuryColors.Champagne,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Tab 07 Expired Modal: Shown when 60s Live Taste wraps up and safely reverts to official defaults.
 */
@Composable
fun SuroLiveTasteEndedModal(
    featureLabel: String,
    store: SuroPassStore,
    onBackToFreeMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(SuroLuxuryColors.ElevatedSurface)
            .suroBrassHairlineBorder(RoundedCornerShape(26.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f))
                .padding(horizontal = 11.dp, vertical = 4.dp)
        ) {
            Text(
                text = "LIVE TASTE ENDED ✦",
                color = SuroLuxuryColors.RimGold,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Keep the Magic Going",
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = buildAnnotatedString {
                append("Your ${SuroPassPricing.LIVE_TASTE_SECONDS}s preview of ")
                withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                    append(featureLabel)
                }
                append(" just wrapped up. Unlock Suro Pass for ${SuroPassPricing.formatPrice(SuroPassPricing.MONTHLY_INR)}/mo or ${SuroPassPricing.formatPrice(SuroPassPricing.QUARTERLY_INR)}/qtr.")
            },
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        SuroBrassPrimaryButton(
            text = "Unlock Suro Pass ✦",
            onClick = { store.dispatchOverlay(SuroOverlayEvent.OpenUpgradeSheet()) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Back to Free Mode",
            color = SuroLuxuryColors.MutedBone,
            fontSize = 12.5.sp,
            modifier = Modifier
                .suroPressScale()
                .clickable(onClick = onBackToFreeMode)
                .padding(vertical = 6.dp, horizontal = 14.dp)
        )
    }
}