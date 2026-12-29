package music.suro.pass.sheets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import com.metrolist.android.suro.pass.SuroQrGenerator
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.metrolist.android.R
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 10 (100% Prototype-Identical): About Suro Screen.
 * Features:
 * - Top bar ("←" + "About Suro")
 * - Hero card with glowing S monogram halo, "Suro Music", "v14.1.7 • Handcrafted Indie Audio", manifesto
 * - 2x2 Bento Grid (Community @suro.labs, Official Web suromusic.vercel.app, Release Notes, Fair Privacy)
 * - Support the Indie Dev (UPI TIP ✦) card with ₹29 Chai / ₹49 Coffee / ₹99 Studio pills,
 *   animated laser-beam QR frame, Copy UPI, and Save QR
 */
@Composable
fun AboutScreen(
    appVersion: String = "v14.1.7",
    tipUpiId: String = "surolabs@upi",
    tipPayeeName: String = "Suro Indie Dev",
    appIconRes: Int = R.drawable.ic_launcher_foreground,
    appIconBgRes: Int? = null,
    appIconScale: Float = 1.5f,
    onBack: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenWebsite: () -> Unit,
    onOpenReleaseNotes: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onSaveTipQr: (upiDeepLink: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tipOptions = listOf(29 to "₹29 Chai", 49 to "₹49 Coffee", 99 to "₹99 Studio")
    var selectedTipAmount by remember { mutableIntStateOf(49) }
    var copiedTipUpi by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    val beamTransition = rememberInfiniteTransition(label = "qr_beam")
    val beamY by beamTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(2_200, easing = LinearEasing), RepeatMode.Reverse),
        label = "beam_y"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SuroLuxuryColors.Void)
            .suroInnerVignette(0.35f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .suroPressScale()
                    .clip(CircleShape)
                    .background(SuroLuxuryColors.ElevatedSurface)
                    .suroBrassHairlineBorder(CircleShape, width = 0.8.dp)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text("←", color = SuroLuxuryColors.BoneWhite, fontSize = 16.sp)
            }
            Text(
                text = "About Suro",
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SuroLuxuryColors.ElevatedSurface,
                            SuroLuxuryColors.ObsidianOlive
                        )
                    )
                )
                .suroBrassHairlineBorder(RoundedCornerShape(24.dp), width = 0.9.dp)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(SuroLuxuryColors.Void)
                    .suroBrassHairlineBorder(CircleShape, width = 1.2.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                appIconBgRes?.let { bgRes ->
                    Image(
                        painter = painterResource(id = bgRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Image(
                    painter = painterResource(id = appIconRes),
                    contentDescription = "Suro Music",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().scale(appIconScale)
                )
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Suro Music",
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$appVersion • Handcrafted Indie Audio",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Zero ads, pure sound, crafted independently for listeners who care about every note and detail.",
                color = SuroLuxuryColors.MutedBone,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2x2 Bento Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AboutBentoTile("Community", SuroPassPricing.SUPPORT_HANDLE, onOpenCommunity, Modifier.weight(1f))
            AboutBentoTile("Official Web", "suromusic.vercel.app", onOpenWebsite, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AboutBentoTile("Release Notes", "What's New", onOpenReleaseNotes, Modifier.weight(1f))
            AboutBentoTile("Promise", "Fair Privacy", onOpenPrivacy, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Support the Indie Dev (UPI TIP ✦) Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(SuroLuxuryColors.ElevatedSurface)
                .suroBrassHairlineBorder(RoundedCornerShape(22.dp), width = 0.9.dp)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Support the Indie Dev",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "UPI TIP ✦",
                        color = SuroLuxuryColors.RimGold,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tip pills: ₹29 Chai / ₹49 Coffee / ₹99 Studio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tipOptions.forEach { (amt, label) ->
                    val active = amt == selectedTipAmount
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f)
                                else SuroLuxuryColors.ObsidianOlive
                            )
                            .suroBrassHairlineBorder(RoundedCornerShape(12.dp), if (active) 1.dp else 0.7.dp)
                            .clickable {
                                selectedTipAmount = amt
                                copiedTipUpi = false
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Real scannable UPI QR
                val qrBitmap = remember(tipUpiId, tipPayeeName, selectedTipAmount) {
                    runCatching {
                        SuroQrGenerator.generateUpiQrBitmap(
                            upiId = tipUpiId,
                            payeeName = tipPayeeName,
                            amountInr = selectedTipAmount,
                            pixelSize = 512,
                        ).asImageBitmap()
                    }.getOrNull()
                }
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "UPI Tip QR",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Suro Indie Dev • ${SuroPassPricing.formatPrice(selectedTipAmount)}",
                        color = SuroLuxuryColors.BoneWhite,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tipUpiId,
                        color = SuroLuxuryColors.Champagne,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .suroPressScale()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SuroLuxuryColors.ObsidianOlive)
                                .suroBrassHairlineBorder(RoundedCornerShape(10.dp), width = 0.75.dp)
                                .clickable {
                                    clipboard.setText(AnnotatedString(tipUpiId))
                                    copiedTipUpi = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (copiedTipUpi) "Copied ✓" else "Copy UPI",
                                color = SuroLuxuryColors.Champagne,
                                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier
                                .suroPressScale()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SuroLuxuryColors.WarmBrass)
                                .clickable {
                                    onSaveTipQr(SuroPassPricing.buildTipUpiDeepLink(selectedTipAmount))
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Save QR",
                                color = SuroLuxuryColors.Void,
                                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutBentoTile(
    kicker: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .suroPressScale()
            .clip(RoundedCornerShape(18.dp))
            .background(SuroLuxuryColors.ObsidianOlive)
            .suroBrassHairlineBorder(RoundedCornerShape(18.dp), width = 0.75.dp)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Text(
            text = kicker,
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = SuroLuxuryColors.BoneWhite,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
