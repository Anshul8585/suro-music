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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 09 (100% Prototype-Identical): Suro Support Sheet.
 * Includes:
 * - Fair-Billing Guarantee Card
 * - Account + UTR context strip
 * - Quick issue chips ("UTR Pending", "3-Device Sync", "Pass Key")
 * - Send to Suro Team ✦ + DM @suro.labs + Ticket Sent confirmation state
 */
@Composable
fun SuroSupportSheet(
    accountEmail: String,
    pendingUtrCode: String?,
    prefilledIssue: String? = null,
    onSendTicket: (issueTag: String?, message: String) -> Unit,
    onOpenInstagramDm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quickChips = listOf("UTR Pending", "3-Device Sync", "Pass Key")
    var selectedChip by remember { mutableStateOf(prefilledIssue) }
    var messageBody by remember {
        mutableStateOf(
            when (prefilledIssue) {
                "UTR Pending" -> "Hi Suro team, my UTR is pending verification. Please check."
                "3-Device Sync" -> "Hi Suro team, I need help syncing my Pass across devices."
                "Pass Key" -> "Hi Suro team, my Pass Key isn't activating."
                else -> ""
            }
        )
    }
    var ticketSent by remember { mutableStateOf(false) }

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
            .padding(horizontal = 20.dp, vertical = 18.dp)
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

        // Fair-Billing Guarantee Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.10f))
                .suroBrassHairlineBorder(RoundedCornerShape(16.dp), width = 0.75.dp)
                .padding(12.dp)
        ) {
            Text(
                text = "FAIR-BILLING GUARANTEE ✦",
                color = SuroLuxuryColors.BotanicalSage,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Your Pass timer starts ONLY after payment verification AND when you next open Suro—never losing a minute in queue.",
                color = SuroLuxuryColors.BoneWhite.copy(alpha = 0.9f),
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (ticketSent) {
            // Ticket Sent Confirmation State
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SuroLuxuryColors.BotanicalSage.copy(alpha = 0.18f))
                        .suroBrassHairlineBorder(CircleShape, width = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = SuroLuxuryColors.BotanicalSage, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Message Sent to Suro Team",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = buildAnnotatedString {
                        append("We received your request for ")
                        withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                            append(accountEmail)
                        }
                        append(". Typical reply window is 2–4 hours.")
                    },
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                SuroBrassPrimaryButton(
                    text = "Send Another Message",
                    onClick = {
                        ticketSent = false
                        messageBody = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "SURO SUPPORT ✦",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Need Help?",
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(4.dp))

            val contextText = if (!pendingUtrCode.isNullOrBlank()) {
                "Account: $accountEmail • UTR $pendingUtrCode"
            } else {
                "Account: $accountEmail"
            }
            Text(
                text = contextText,
                color = SuroLuxuryColors.MutedBone,
                fontSize = SuroLuxuryTypography.MinLegibleFloor
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Issue Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { chip ->
                    val active = selectedChip == chip
                    Box(
                        modifier = Modifier
                            .suroPressScale()
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f)
                                else SuroLuxuryColors.ObsidianOlive
                            )
                            .suroBrassHairlineBorder(RoundedCornerShape(50), if (active) 1.dp else 0.7.dp)
                            .clickable {
                                selectedChip = chip
                                if (messageBody.isBlank()) {
                                    messageBody = "[$chip] "
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = chip,
                            color = if (active) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Message Textarea
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuroLuxuryColors.Void)
                    .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.75.dp)
                    .padding(12.dp)
            ) {
                if (messageBody.isEmpty()) {
                    Text(
                        text = "Describe your issue (app version & device info attach automatically)...",
                        color = SuroLuxuryColors.MutedBone.copy(alpha = 0.55f),
                        fontSize = 12.5.sp
                    )
                }
                BasicTextField(
                    value = messageBody,
                    onValueChange = { messageBody = it },
                    textStyle = TextStyle(color = SuroLuxuryColors.BoneWhite, fontSize = 13.sp, lineHeight = 18.sp),
                    cursorBrush = SolidColor(SuroLuxuryColors.WarmBrass),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            SuroBrassPrimaryButton(
                text = "Send to Suro Team ✦",
                enabled = messageBody.isNotBlank(),
                onClick = {
                    onSendTicket(selectedChip, messageBody.trim())
                    ticketSent = true
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DM ${SuroPassPricing.SUPPORT_HANDLE}",
                    color = SuroLuxuryColors.BotanicalSage,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .suroPressScale()
                        .clickable(onClick = onOpenInstagramDm)
                        .padding(vertical = 6.dp)
                )
                Text(
                    text = "Close",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .suroPressScale()
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 6.dp)
                )
            }
        }
    }
}