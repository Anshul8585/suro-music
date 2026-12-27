package com.metrolist.android.suro.pass.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroQrGenerator
import com.metrolist.android.suro.pass.SuroReceiptFormatter
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.suro.SuroGatedFeature
import com.metrolist.shared.ui.theme.SuroCustomizationState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import music.suro.pass.share.SuroReceiptSheet as SuroReceiptV3
import music.suro.pass.share.SuroReceiptTrackRow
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
    val database: MusicDatabase = koinInject()
    var tracks by remember { mutableStateOf<List<SuroReceiptTrackRow>>(emptyList()) }
    var totalLabel by remember { mutableStateOf("0m") }
    var topArtist by remember { mutableStateOf("Suro Listener") }
    val monthLabel = remember { SimpleDateFormat("MMM yyyy", Locale.US).format(Date()).uppercase(Locale.US) }
    LaunchedEffect(listenerName) {
        withContext(Dispatchers.IO) {
            val sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
            val weekly = runCatching { database.dao().mostPlayedSongs(sevenDaysAgo, limit = 5).first() }.getOrDefault(emptyList())
            val allTime = if (weekly.size >= 3) weekly else runCatching { database.dao().mostPlayedSongs(0L, limit = 5).first() }.getOrDefault(emptyList()); val source = if (allTime.isNotEmpty()) allTime else runCatching { database.dao().events().first().map { it.song }.distinctBy { it.id }.take(5) }.getOrDefault(emptyList())
            val rawMins = (source.sumOf { it.song.totalPlayTime } / 60_000L).toInt(); val totalMins = if (source.isEmpty()) 0 else rawMins.coerceAtLeast(1)
            totalLabel = if (totalMins >= 60) "${totalMins / 60}h ${totalMins % 60}m" else "${totalMins}m"
            topArtist = source.firstOrNull()?.let { s -> s.song.customArtist?.takeIf { it.isNotBlank() } ?: s.orderedArtists.joinToString(", ") { it.name }.ifBlank { "Suro Artist" } } ?: "Suro Music"
            tracks = source.mapIndexed { idx, s ->
                val t = s.song.customTitle?.takeIf { it.isNotBlank() } ?: s.song.title
                val dur = if (s.song.duration > 0) SuroReceiptFormatter.formatDurationLabel(s.song.duration) else "${(s.song.totalPlayTime / 60_000L).coerceAtLeast(1)}m"
                SuroReceiptTrackRow(rank = "0${idx + 1}", title = t, durationLabel = dur)
            }.ifEmpty { listOf(SuroReceiptTrackRow("01", "Play songs to print receipt", "0:00")) }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.systemBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroReceiptV3(
                    listenerName = listenerName.ifBlank { "SURO LISTENER" },
                    ogTag = if (hasPassAccess) (ogBadgeText ?: "SURO PASS") else "FREE LISTENER",
                    monthLabel = monthLabel,
                    topTracks = tracks,
                    totalListeningLabel = totalLabel,
                    topArtist = topArtist,
                    signatureStage = SuroCustomizationState.activeTheme.displayName,
                    onShareReceiptBitmap = { imgBmp ->
                        if (!hasPassAccess) { onRequestUnlock(SuroGatedFeature.SURO_RECEIPT); return@SuroReceiptV3 }
                        val saved = SuroQrGenerator.saveQrBitmapToGallery(context, com.metrolist.android.suro.pass.SuroStoryReceiptExporter.composeStoryBitmap(imgBmp.asAndroidBitmap()), "suro_receipt_${System.currentTimeMillis()}.png")
                        saved.onSuccess { uri -> context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share Suro Receipt")) }.onFailure { Toast.makeText(context, "Could not export receipt", Toast.LENGTH_SHORT).show() }
                    },
                    onDismiss = onDismiss, isLocked = !hasPassAccess, onLockedClick = { onRequestUnlock(SuroGatedFeature.SURO_RECEIPT) },
                )
            }
        }
    }
}
