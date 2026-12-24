package com.metrolist.android.suro.pass.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroPassHaptics
import com.metrolist.android.suro.pass.SuroReceiptData
import com.metrolist.android.suro.pass.SuroReceiptFormatter
import com.metrolist.android.suro.pass.SuroReceiptGenerator
import com.metrolist.android.suro.pass.SuroReceiptTrack
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomizationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
fun SuroReceiptSheet(
    hasPassAccess: Boolean,
    listenerName: String,
    ogBadgeText: String?,
    onRequestUnlock: (SuroGatedFeature) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()

    var receiptBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isSharing by remember { mutableStateOf(false) }

    LaunchedEffect(listenerName, ogBadgeText) {
        val data =
            withContext(Dispatchers.IO) {
                val nowMs = System.currentTimeMillis()
                val sevenDaysAgo = nowMs - 7L * 24L * 60L * 60L * 1000L
                val weeklySongs =
                    runCatching {
                        database.dao().mostPlayedSongs(sevenDaysAgo, limit = 5).first()
                    }.getOrDefault(emptyList())
                val useWeekly = weeklySongs.size >= 3
                val sourceSongs =
                    if (useWeekly) {
                        weeklySongs
                    } else {
                        runCatching {
                            database.dao().mostPlayedSongs(0L, limit = 5).first()
                        }.getOrDefault(emptyList())
                    }
                val tracks =
                    sourceSongs.map { song ->
                        val title = song.song.customTitle?.takeIf { it.isNotBlank() } ?: song.song.title
                        val artist =
                            song.song.customArtist?.takeIf { it.isNotBlank() }
                                ?: song.orderedArtists.joinToString(", ") { it.name }.ifBlank { "Suro Artist" }
                        val mins = ((song.song.totalPlayTime / 60_000L).toInt()).coerceAtLeast(1)
                        val durLabel =
                            if (song.song.duration > 0) {
                                SuroReceiptFormatter.formatDurationLabel(song.song.duration)
                            } else {
                                "${mins}m"
                            }
                        SuroReceiptTrack(
                            title = title,
                            artist = artist,
                            durationLabel = durLabel,
                            minutesPlayed = mins,
                        )
                    }
                val totalMinutes =
                    sourceSongs.sumOf { (it.song.totalPlayTime / 60_000L).toInt() }.coerceAtLeast(tracks.size * 3)
                SuroReceiptData(
                    listenerName = listenerName.ifBlank { "Suro Listener" },
                    periodLabel = if (useWeekly) "Weekly Listening Receipt" else "All-Time Listening Receipt",
                    ogBadgeText = ogBadgeText,
                    activeVibeName = SuroCustomizationState.activeTheme.displayName,
                    totalMinutes = totalMinutes,
                    tracks = tracks,
                )
            }
        receiptBitmap =
            withContext(Dispatchers.Default) {
                SuroReceiptGenerator.renderThermalReceiptBitmap(data)
            }
    }

    SuroPassSheetContainer(onDismiss = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SuroPassSheetHeader(
                title = "Suro Listening Receipt",
                subtitle = "9:16 Instagram Story thermal card • Real listening history",
                badgeText = if (hasPassAccess) "PASS ✦" else "PREVIEW",
                onClose = onDismiss,
            )

            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(9f / 16f),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.SurfaceRaised,
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.55f)),
            ) {
                val bmp = receiptBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Weekly Suro Listening Receipt",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Printing your receipt…",
                            color = SuroColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            if (statusText != null) {
                Text(
                    text = statusText.orEmpty(),
                    color = SuroColors.Sage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }

            SuroPassPrimaryButton(
                text =
                    when {
                        !hasPassAccess -> "Unlock Story Receipt ✦"
                        isSharing -> "Preparing 9:16 PNG…"
                        else -> "Share 9:16 Story Receipt ✦"
                    },
                enabled = receiptBitmap != null && !isSharing,
                onClick = {
                    SuroPassHaptics.performPrimaryPulse(view)
                    if (!hasPassAccess) {
                        onRequestUnlock(SuroGatedFeature.SURO_RECEIPT)
                        return@SuroPassPrimaryButton
                    }
                    val bmp = receiptBitmap ?: return@SuroPassPrimaryButton
                    scope.launch {
                        isSharing = true
                        runCatching {
                            SuroReceiptGenerator.shareReceiptPng(context, bmp)
                        }.onSuccess {
                            statusText = "Ready! Choose Instagram Stories or WhatsApp."
                        }.onFailure {
                            statusText = "Could not open share sheet. Try again."
                        }
                        isSharing = false
                    }
                },
            )
        }
    }
}
