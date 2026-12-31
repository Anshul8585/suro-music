package music.suro.pass.share

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassMotion
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

@Immutable
data class SuroReceiptTrackRow(
    val rank: String,
    val title: String,
    val durationLabel: String
)

/**
 * Tab 21 (100% Prototype-Identical): Suro Listening Thermal Receipt Sheet.
 * Animated thermal roll-out + Replay Print + 9:16 GraphicsLayer export for Instagram Story sharing.
 */
@Composable
fun SuroReceiptSheet(
    listenerName: String,
    ogTag: String,
    monthLabel: String = "DEC 2026",
    topTracks: List<SuroReceiptTrackRow>,
    totalListeningLabel: String,
    topArtist: String,
    signatureStage: String,
    onShareReceiptBitmap: (ImageBitmap) -> Unit,
    onDismiss: () -> Unit = {}, isLocked: Boolean = false, onLockedClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var printKey by remember { mutableIntStateOf(0) }
    val printProgress = remember { Animatable(0f) }
    val graphicsLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()

    LaunchedEffect(printKey) {
        printProgress.snapTo(0f)
        printProgress.animateTo(1f, animationSpec = tween(920, easing = SuroPassMotion.LuxuryEase))
    }

    val paperBg = Color(0xFFF4EDE0)
    val inkDark = Color(0xFF171A18)
    val inkMuted = Color(0xFF565E59)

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
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Suro Listening Receipt",
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "9:16 Instagram Story thermal card • Real listening history",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor
                )
            }
            Box(
                modifier = Modifier
                    .suroPressScale()
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.75.dp)
                    .clickable { printKey += 1 }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("Replay", color = SuroLuxuryColors.Champagne, fontSize = SuroLuxuryTypography.MinLegibleFloor, maxLines = 1, softWrap = false)
            }
            Box(modifier = Modifier.padding(start = 6.dp).suroPressScale().clip(RoundedCornerShape(50)).background(SuroLuxuryColors.ObsidianOlive).suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.75.dp).clickable { onDismiss() }.padding(horizontal = 10.dp, vertical = 5.dp)) { Text("✕", color = SuroLuxuryColors.BoneWhite, fontSize = SuroLuxuryTypography.MinLegibleFloor, maxLines = 1, softWrap = false) }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Thermal Receipt Paper with Zigzag Tear Edges & Roll-Out Animation
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = -(1f - printProgress.value) * 48f
                    alpha = (0.25f + printProgress.value * 0.75f).coerceIn(0f, 1f)
                }
                .drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                }
        ) {
            ZigzagTearEdge(color = paperBg, flipUp = true)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(paperBg)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "SURO MUSIC",
                    color = inkDark,
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "WEEKLY LISTENING RECEIPT • $monthLabel",
                    color = inkMuted,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "LISTENER: ${listenerName.uppercase()} • ${ogTag.uppercase()}",
                    color = inkDark,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                ReceiptDashedLine(inkMuted)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("QTY  ITEM", color = inkMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("TIME", color = inkMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(6.dp))

                topTracks.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${row.rank}  ${row.title.uppercase()}",
                            color = inkDark,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )
                        Text(
                            text = row.durationLabel,
                            color = inkDark,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false
                        )
                    }
                }

                ReceiptDashedLine(inkMuted)

                ReceiptSummaryLine("TOTAL LISTENING", totalListeningLabel.uppercase(), inkDark, inkMuted)
                ReceiptSummaryLine("TOP ARTIST", topArtist.uppercase(), inkDark, inkMuted)
                ReceiptSummaryLine("SIGNATURE STAGE", signatureStage.uppercase(), inkDark, inkMuted)

                Spacer(modifier = Modifier.height(12.dp))

                // Authentic Thermal Barcode
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                ) {
                    val bars = 46
                    val unitW = size.width / bars
                    for (i in 0 until bars) {
                        if ((i * 7 + 3) % 3 != 0) {
                            drawRect(
                                color = inkDark,
                                topLeft = Offset(i * unitW, 0f),
                                size = Size(unitW * (if (i % 4 == 0) 0.85f else 0.45f), size.height)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "@SURO.LABS • APP.SURO.MUSIC",
                    color = inkMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ZigzagTearEdge(color = paperBg, flipUp = false)
        }

        Spacer(modifier = Modifier.height(14.dp))

        SuroBrassPrimaryButton(
            text = if (isLocked) "Unlock Suro Pass to Share ✦" else "Share 9:16 Story Receipt ✦",
            onClick = {
                scope.launch {
                    if (isLocked) onLockedClick() else runCatching { onShareReceiptBitmap(graphicsLayer.toImageBitmap()) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ReceiptSummaryLine(k: String, v: String, inkDark: Color, inkMuted: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(k, color = inkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false, modifier = Modifier.padding(end = 12.dp))
        Text(v, color = inkDark, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ReceiptDashedLine(color: Color) {
    Text(
        text = "----------------------------------------------------------------", softWrap = false,
        color = color.copy(alpha = 0.55f),
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}

@Composable
private fun ZigzagTearEdge(color: Color, flipUp: Boolean) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val teeth = 28
        val step = size.width / teeth
        val p = Path()
        if (flipUp) {
            p.moveTo(0f, size.height)
            for (i in 0 until teeth) {
                p.lineTo(i * step + step * 0.5f, 0f)
                p.lineTo((i + 1) * step, size.height)
            }
            p.close()
        } else {
            p.moveTo(0f, 0f)
            for (i in 0 until teeth) {
                p.lineTo(i * step + step * 0.5f, size.height)
                p.lineTo((i + 1) * step, 0f)
            }
            p.close()
        }
        drawPath(p, color = color)
    }
}