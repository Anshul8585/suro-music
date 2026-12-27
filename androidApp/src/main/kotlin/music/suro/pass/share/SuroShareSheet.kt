package music.suro.pass.share

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroShareCardStyle
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

/**
 * Tab 20 (v3 1080x1920 Edition): Suro Share Sheet.
 * Official Default #7 (SuroShareCardStyle.OBSIDIAN_GLASS) remains strictly untouched.
 * Captures high-res 9:16 Vinyl Story (Sleeve) or Polaroid Story via Compose GraphicsLayer
 * for MediaStore gallery save or Instagram Stories / System Share Sheet.
 */
@Composable
fun SuroShareSheet(
    store: SuroPassStore,
    trackTitle: String,
    artistName: String,
    dateStamp: String = "DEC 2026",
    playbackProgress: Float = 0.44f,
    onSaveBitmap: (ImageBitmap) -> Unit,
    onShareBitmap: (ImageBitmap) -> Unit,
    officialObsidianGlassCard: @Composable () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var activeStyle by remember {
        mutableStateOf(
            if (uiState.preferredShareCard == SuroShareCardStyle.OBSIDIAN_GLASS) SuroShareCardStyle.VINYL_SLEEVE
            else uiState.preferredShareCard
        )
    }

    val graphicsLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()

    fun captureAndDispatch(action: (ImageBitmap) -> Unit) {
        if (!uiState.hasPassEntitlement && activeStyle != SuroShareCardStyle.OBSIDIAN_GLASS) {
            store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("Pass Story Cards", "share_card"))
            return
        }
        scope.launch {
            val bitmap = graphicsLayer.toImageBitmap()
            action(bitmap)
        }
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
        // Style Switcher: Vinyl Story | Polaroid Story (9:16)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShareStyleTab(
                label = "Vinyl Story",
                selected = activeStyle == SuroShareCardStyle.VINYL_SLEEVE,
                onClick = { activeStyle = SuroShareCardStyle.VINYL_SLEEVE },
                modifier = Modifier.weight(1f)
            )
            ShareStyleTab(
                label = "Polaroid Story",
                selected = activeStyle == SuroShareCardStyle.POLAROID_PRINT,
                onClick = { activeStyle = SuroShareCardStyle.POLAROID_PRINT },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 9:16 Capture Target wrapped in GraphicsLayer for crisp PNG export
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(9f / 16f)
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(22.dp))
                .drawWithContent {
                    graphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(graphicsLayer)
                }
        ) {
            AnimatedContent(
                targetState = activeStyle,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
                label = "share_story_style"
            ) { style ->
                when (style) {
                    SuroShareCardStyle.VINYL_SLEEVE -> VinylStoryCard(
                        trackTitle = trackTitle,
                        artistName = artistName,
                        progress = playbackProgress
                    )
                    SuroShareCardStyle.POLAROID_PRINT -> PolaroidStoryCard(
                        trackTitle = trackTitle,
                        artistName = artistName,
                        dateStamp = dateStamp
                    )
                    SuroShareCardStyle.OBSIDIAN_GLASS -> officialObsidianGlassCard()
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Save 9:16 & Share Story ✦
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .suroPressScale()
                    .clip(RoundedCornerShape(15.dp))
                    .background(SuroLuxuryColors.ObsidianOlive)
                    .suroBrassHairlineBorder(RoundedCornerShape(15.dp), width = 0.85.dp)
                    .clickable { captureAndDispatch(onSaveBitmap) }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Save 9:16",
                    color = SuroLuxuryColors.Champagne,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            SuroBrassPrimaryButton(
                text = "Share Story ✦",
                onClick = { captureAndDispatch(onShareBitmap) },
                modifier = Modifier.weight(0.58f)
            )
        }
    }
}

@Composable
private fun VinylStoryCard(
    trackTitle: String,
    artistName: String,
    progress: Float
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A140F), SuroLuxuryColors.Void)
                )
            )
            .suroBrassHairlineBorder(RoundedCornerShape(22.dp), width = 1.dp)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "NOW SPINNING",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "33⅓ RPM",
                color = SuroLuxuryColors.Champagne,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontFamily = FontFamily.Monospace
            )
        }

        // Peeking vinyl sleeve hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            // Peeking disc
            Canvas(
                modifier = Modifier
                    .size(134.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = (-6).dp)
            ) {
                val r = size.minDimension / 2f
                drawCircle(Color(0xFF0A0A0C), radius = r)
                for (i in 1..4) {
                    drawCircle(
                        color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f),
                        radius = r * (0.45f + i * 0.12f),
                        style = Stroke(1.dp.toPx())
                    )
                }
                drawCircle(SuroLuxuryColors.WarmBrass, radius = r * 0.28f)
                drawCircle(SuroLuxuryColors.Void, radius = r * 0.07f)
            }

            // Album sleeve jacket
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF2B2118), Color(0xFF111815))
                        )
                    )
                    .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.9.dp)
                    .padding(12.dp)
            ) {
                Text(
                    text = "COLLECTOR EDITION",
                    color = SuroLuxuryColors.Champagne.copy(alpha = 0.8f),
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Text(
                    text = "SURO",
                    color = SuroLuxuryColors.WarmBrass,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }

        Column {
            Text(
                text = trackTitle,
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = artistName,
                color = SuroLuxuryColors.MutedBone,
                fontSize = 12.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(10.dp))
            // Dynamic progress waveform bars
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val bars = 26
                val step = size.width / bars
                for (i in 0 until bars) {
                    val norm = i.toFloat() / bars
                    val h = size.height * (0.28f + ((i * 19) % 7) * 0.10f)
                    val color = if (norm <= progress) SuroLuxuryColors.WarmBrass
                    else SuroLuxuryColors.MutedBone.copy(alpha = 0.28f)
                    drawLine(
                        color = color,
                        start = Offset(i * step + step * 0.5f, (size.height - h) / 2f),
                        end = Offset(i * step + step * 0.5f, (size.height + h) / 2f),
                        strokeWidth = 2.4.dp.toPx()
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("SURO MUSIC", color = SuroLuxuryColors.Champagne, fontSize = SuroLuxuryTypography.MinLegibleFloor, fontWeight = FontWeight.SemiBold)
                Text(SuroPassPricing.SUPPORT_HANDLE, color = SuroLuxuryColors.BotanicalSage, fontSize = SuroLuxuryTypography.MinLegibleFloor)
            }
        }
    }
}

@Composable
private fun PolaroidStoryCard(
    trackTitle: String,
    artistName: String,
    dateStamp: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SuroLuxuryColors.ObsidianOlive, SuroLuxuryColors.Void)
                )
            )
            .suroBrassHairlineBorder(RoundedCornerShape(22.dp), width = 1.dp)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "SURO PASS MOMENT ✦",
            color = SuroLuxuryColors.WarmBrass,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Tilted Archival Polaroid Print + Masking Tape Strip
        Box(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .rotate(-2.5f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFF3EAD9))
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1F2B26), Color(0xFF0A0F0D))
                            )
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = "S",
                        color = SuroLuxuryColors.WarmBrass.copy(alpha = 0.85f),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = trackTitle,
                    color = Color(0xFF141816),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "$artistName • on repeat tonight",
                    color = Color(0xFF4A534E),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            // Translucent archival masking tape strip at top
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-8).dp)
                    .width(56.dp)
                    .height(16.dp)
                    .rotate(4f)
                    .background(SuroLuxuryColors.Champagne.copy(alpha = 0.55f))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(dateStamp, color = SuroLuxuryColors.MutedBone, fontSize = SuroLuxuryTypography.MinLegibleFloor, fontFamily = FontFamily.Monospace)
            Text(SuroPassPricing.SUPPORT_HANDLE, color = SuroLuxuryColors.BotanicalSage, fontSize = SuroLuxuryTypography.MinLegibleFloor)
        }
    }
}

@Composable
private fun ShareStyleTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .suroPressScale()
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.20f)
                else SuroLuxuryColors.ObsidianOlive
            )
            .suroBrassHairlineBorder(RoundedCornerShape(13.dp), if (selected) 1.1.dp else 0.7.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.MutedBone,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}