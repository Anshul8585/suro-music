/*
 * Suro Music — Heartfelt Story Card + Rich WhatsApp Link Share Sheet
 * Pure Compose Multiplatform; captures card via rememberGraphicsLayer().toImageBitmap().
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.suro.SuroPassGate
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroPressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SuroStoryCardStyle(val label: String) {
    OBSIDIAN("Obsidian Glass"),
    VINYL("Vinyl Disc"),
    POLAROID("Polaroid"),
}

@Composable
internal fun SuroShareSheetContent(
    songTitle: String,
    artistName: String,
    artworkUrl: String?,
    onShareRichLink: () -> Unit,
    onCopyLink: (onCopied: () -> Unit) -> Unit,
    onShareStoryImage: (suspend (ImageBitmap) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val haptics = rememberMetrolistHaptics()
    val scope = rememberCoroutineScope()
    var style by remember { mutableStateOf(SuroStoryCardStyle.OBSIDIAN) }
    val hasPassAccess by SuroPassGate.hasPassAccess.collectAsState()
    var copied by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    val graphicsLayer = rememberGraphicsLayer()

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(SuroColors.SurfaceGlass, SuroColors.Background),
                    ),
                ).padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Share from Suro",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = SuroColors.TextPrimary,
            modifier = Modifier.align(Alignment.Start),
        )

        // Capturable Story Card Preview
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(0.76f)
                    .aspectRatio(0.82f)
                    .drawWithContent {
                        graphicsLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(graphicsLayer)
                    },
        ) {
            AnimatedContent(
                targetState = style,
                transitionSpec = {
                    fadeIn(tween(SuroMotion.ComponentMs, easing = SuroMotion.EaseOutExpo)) togetherWith
                        fadeOut(tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo))
                },
                label = "suroStoryCardStyle",
            ) { currentStyle ->
                SuroStoryCardPreview(
                    style = currentStyle,
                    songTitle = songTitle,
                    artistName = artistName,
                    artworkUrl = artworkUrl,
                )
            }
        }

        // Style Selector Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            SuroStoryCardStyle.entries.forEach { option ->
                val selected = style == option
                val interactionSource = remember { MutableInteractionSource() }
                val bg by animateColorAsState(
                    if (selected) SuroColors.SurfaceHighest else SuroColors.Surface,
                    tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
                    label = "pillBg",
                )
                val border by animateColorAsState(
                    if (selected) SuroColors.Brass.copy(alpha = 0.8f) else SuroColors.Divider.copy(alpha = 0.5f),
                    tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
                    label = "pillBorder",
                )

                Surface(
                    modifier =
                        Modifier
                            .suroPressScale(interactionSource, 0.95f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(interactionSource = interactionSource, indication = null) {
                                haptics.perform(HapticEvent.PRESS)
                                val gatedFeature =
                                    when (option) {
                                        SuroStoryCardStyle.OBSIDIAN -> null
                                        SuroStoryCardStyle.VINYL -> SuroGatedFeature.SHARE_VINYL
                                        SuroStoryCardStyle.POLAROID -> SuroGatedFeature.SHARE_POLAROID
                                    }
                                if (gatedFeature == null || SuroPassGate.requireAccess(gatedFeature)) {
                                    style = option
                                }
                            },
                    shape = RoundedCornerShape(20.dp),
                    color = bg,
                    border = BorderStroke(1.dp, border),
                ) {
                    val locked = option != SuroStoryCardStyle.OBSIDIAN && !hasPassAccess
                    Text(
                        text = if (locked) "${option.label} ✦" else option.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // Action Buttons
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onShareStoryImage != null) {
                Button(
                    onClick = {
                        if (isExporting) return@Button
                        haptics.perform(HapticEvent.PRESS)
                        isExporting = true
                        scope.launch {
                            try {
                                val bitmap = graphicsLayer.toImageBitmap()
                                onShareStoryImage(bitmap)
                                onDismiss()
                            } finally {
                                isExporting = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = SuroColors.Brass,
                            contentColor = SuroColors.Background,
                        ),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isExporting) "Preparing Story Card..." else "Share Story Card",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.perform(HapticEvent.PRESS)
                        onShareRichLink()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SuroColors.Divider),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SuroColors.TextPrimary),
                ) {
                    Text("Rich Link", fontWeight = FontWeight.Medium)
                }

                OutlinedButton(
                    onClick = {
                        haptics.perform(HapticEvent.PRESS)
                        onCopyLink { copied = true }
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (copied) SuroColors.Sage else SuroColors.Divider),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = if (copied) SuroColors.Sage else SuroColors.TextPrimary,
                        ),
                ) {
                    Text(if (copied) "Copied ✓" else "Copy Link", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SuroStoryCardPreview(
    style: SuroStoryCardStyle,
    songTitle: String,
    artistName: String,
    artworkUrl: String?,
) {
    val cardBg =
        when (style) {
            SuroStoryCardStyle.OBSIDIAN ->
                Brush.linearGradient(
                    listOf(Color(0xFF1A2821), Color(0xFF0B100E), Color(0xFF1D1710)),
                )
            SuroStoryCardStyle.VINYL ->
                Brush.radialGradient(
                    listOf(Color(0xFF282018), Color(0xFF0E1411), Color(0xFF070A09)),
                )
            SuroStoryCardStyle.POLAROID ->
                Brush.verticalGradient(
                    listOf(Color(0xFFF3ECE0), Color(0xFFE7DEC9)),
                )
        }
    val titleColor = if (style == SuroStoryCardStyle.POLAROID) Color(0xFF151C18) else SuroColors.TextPrimary
    val artistColor = if (style == SuroStoryCardStyle.POLAROID) Color(0xFF4F5D55) else SuroColors.TextSecondary
    val brandColor = if (style == SuroStoryCardStyle.POLAROID) Color(0xFF8B5A2B) else SuroColors.GoldLight

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(
                    1.dp,
                    if (style == SuroStoryCardStyle.POLAROID) Color(0x33000000) else SuroColors.GoldLight.copy(alpha = 0.28f),
                    RoundedCornerShape(22.dp),
                ).padding(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Artwork Frame
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (style) {
                    SuroStoryCardStyle.VINYL -> {
                        Box(
                            modifier =
                                Modifier
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0A0D0C))
                                    .border(2.dp, SuroColors.Brass.copy(alpha = 0.55f), CircleShape)
                                    .padding(18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                url = artworkUrl,
                                contentDescription = songTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0B100E))
                                        .border(1.5.dp, SuroColors.GoldLight, CircleShape),
                            )
                        }
                    }

                    else -> {
                        AsyncImage(
                            url = artworkUrl,
                            contentDescription = songTitle,
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(if (style == SuroStoryCardStyle.POLAROID) 10.dp else 16.dp))
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(if (style == SuroStoryCardStyle.POLAROID) 10.dp else 16.dp),
                                    ),
                        )
                    }
                }
            }

            // Song Metadata + Suro Brand Footer
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = songTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artistName,
                    style = MaterialTheme.typography.bodySmall,
                    color = artistColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SURO MUSIC",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        color = brandColor,
                    )
                    Text(
                        text = "NOW PLAYING",
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        color = artistColor.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}
