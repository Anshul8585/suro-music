package com.metrolist.android.suro.pass

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SuroReceiptTrack(
    val title: String,
    val artist: String,
    val durationLabel: String,
    val minutesPlayed: Int,
)

data class SuroReceiptData(
    val listenerName: String,
    val periodLabel: String,
    val ogBadgeText: String?,
    val activeVibeName: String,
    val totalMinutes: Int,
    val tracks: List<SuroReceiptTrack>,
    val generatedDateLabel: String =
        SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US).format(Date()).uppercase(Locale.US),
    val receiptNumber: String =
        "SR-${SimpleDateFormat("MMdd", Locale.US).format(Date())}-${(System.currentTimeMillis() % 900 + 100)}",
)

object SuroReceiptFormatter {
    fun formatDurationLabel(durationSec: Int): String {
        val safe = durationSec.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "%d:%02d".format(Locale.US, mins, secs)
    }

    fun formatTotalTime(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    }
}

/**
 * Pure Android Canvas renderer for 9:16 (1080x1920) Weekly Suro Listening Receipts.
 */
object SuroReceiptGenerator {
    fun renderThermalReceiptBitmap(data: SuroReceiptData): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Obsidian Olive deep backdrop gradient
        val bgPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        width.toFloat(),
                        height.toFloat(),
                        intArrayOf(
                            Color.parseColor("#080D0B"),
                            Color.parseColor("#131D18"),
                            Color.parseColor("#0A100D"),
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle Warm Brass radial-style aura behind paper
        val glowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 212, 154, 91)
            }
        canvas.drawCircle(width * 0.5f, height * 0.45f, 480f, glowPaint)

        // 2. Thermal Paper Card with serrated top & bottom edges
        val left = 110f
        val right = width - 110f
        val top = 190f
        val bottom = height - 210f
        val teethCount = 26
        val toothW = (right - left) / teethCount
        val toothH = 18f

        val paperPath =
            Path().apply {
                moveTo(left, top + toothH)
                for (i in 0 until teethCount) {
                    val xMid = left + i * toothW + toothW * 0.5f
                    val xEnd = left + (i + 1) * toothW
                    lineTo(xMid, top)
                    lineTo(xEnd, top + toothH)
                }
                lineTo(right, bottom - toothH)
                for (i in teethCount - 1 downTo 0) {
                    val xMid = left + i * toothW + toothW * 0.5f
                    val xStart = left + i * toothW
                    lineTo(xMid, bottom)
                    lineTo(xStart, bottom - toothH)
                }
                close()
            }

        val shadowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 0, 0, 0)
            }
        canvas.save()
        canvas.translate(0f, 18f)
        canvas.drawPath(paperPath, shadowPaint)
        canvas.restore()

        val paperPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    LinearGradient(
                        left,
                        top,
                        left,
                        bottom,
                        Color.parseColor("#F5EFE2"),
                        Color.parseColor("#EAE1CE"),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawPath(paperPath, paperPaint)

        // Typography Paints
        val inkDark = Color.parseColor("#181A17")
        val inkMuted = Color.parseColor("#5C5A52")
        val brassInk = Color.parseColor("#9A6329")

        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkDark
                textSize = 58f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            }
        val subCenterPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 26f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 25f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
        val valuePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkDark
                textSize = 28f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
        val rightPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkDark
                textSize = 27f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
        val artistPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 23f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
        val dashPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B5AA96")
                strokeWidth = 3f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
            }

        val padL = left + 56f
        val padR = right - 56f
        val centerX = width * 0.5f
        var y = top + 110f

        // Header
        canvas.drawText("SURO MUSIC", centerX, y, titlePaint)
        y += 42f
        canvas.drawText(data.periodLabel.uppercase(Locale.US), centerX, y, subCenterPaint)
        y += 38f
        canvas.drawText("ORDER ${data.receiptNumber}  •  ${data.generatedDateLabel}", centerX, y, subCenterPaint)
        y += 40f

        // Optional OG Pass Stamp Pill
        if (!data.ogBadgeText.isNullOrBlank()) {
            val stampRect = RectF(centerX - 240f, y - 6f, centerX + 240f, y + 46f)
            val stampBorder =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = brassInk
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
            val stampText =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = brassInk
                    textSize = 24f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            canvas.drawRoundRect(stampRect, 24f, 24f, stampBorder)
            canvas.drawText("✦ ${data.ogBadgeText} ✦", centerX, y + 29f, stampText)
            y += 72f
        }

        // Listener line
        canvas.drawLine(padL, y, padR, y, dashPaint)
        y += 44f
        canvas.drawText("LISTENER: ${data.listenerName.uppercase(Locale.US).take(24)}", padL, y, labelPaint)
        y += 34f
        canvas.drawText("VIBE: ${data.activeVibeName.uppercase(Locale.US).take(26)}", padL, y, labelPaint)
        y += 28f
        canvas.drawLine(padL, y, padR, y, dashPaint)
        y += 46f

        // Column headers
        canvas.drawText("QTY  ITEM", padL, y, labelPaint)
        val rightMuted = Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TIME", padR, y, rightMuted)
        y += 38f

        // Top 5 Tracks
        val displayTracks =
            data.tracks.ifEmpty {
                listOf(
                    SuroReceiptTrack("Start playing to print your week", "Suro Music", "0:00", 0),
                )
            }
        displayTracks.take(5).forEachIndexed { idx, track ->
            val rank = String.format(Locale.US, "%02d", idx + 1)
            val cleanTitle = track.title.take(26) + if (track.title.length > 26) "…" else ""
            val cleanArtist = track.artist.take(30) + if (track.artist.length > 30) "…" else ""
            canvas.drawText("$rank   $cleanTitle", padL, y, valuePaint)
            canvas.drawText(track.durationLabel, padR, y, rightPaint)
            y += 32f
            canvas.drawText("     $cleanArtist", padL, y, artistPaint)
            y += 52f
        }

        // Totals section
        canvas.drawLine(padL, y, padR, y, dashPaint)
        y += 50f
        canvas.drawText("ITEM COUNT:", padL, y, valuePaint)
        canvas.drawText("${displayTracks.size} TRACKS", padR, y, rightPaint)
        y += 44f
        canvas.drawText("LISTENING TIME:", padL, y, valuePaint)
        canvas.drawText(SuroReceiptFormatter.formatTotalTime(data.totalMinutes), padR, y, rightPaint)
        y += 40f
        canvas.drawLine(padL, y, padR, y, dashPaint)

        // Procedural Barcode near bottom of receipt
        val barTop = (bottom - 220f).coerceAtLeast(y + 36f)
        val barBottom = barTop + 88f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkDark }
        val seedStr = "${data.receiptNumber}${data.listenerName}${data.totalMinutes}"
        var bx = padL + 40f
        val bxEnd = padR - 40f
        var idx = 0
        while (bx < bxEnd) {
            val code = seedStr[idx % seedStr.length].code
            val barW = ((code + idx * 7) % 4 + 2) * 3f
            if (idx % 2 == 0) {
                canvas.drawRect(bx, barTop, (bx + barW).coerceAtMost(bxEnd), barBottom, barPaint)
            }
            bx += barW + 4f
            idx++
        }

        canvas.drawText("CRAFTED WITH SURO PASS ✦", centerX, barBottom + 48f, subCenterPaint)

        // Bottom ambient watermark outside receipt
        val footerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D49A5B")
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
            }
        canvas.drawText("SURO MUSIC • SURO PASS", centerX, height - 96f, footerPaint)
        return bitmap
    }

    suspend fun shareReceiptPng(
        context: Context,
        bitmap: Bitmap,
    ): Boolean {
        val uri =
            withContext(Dispatchers.IO) {
                val directory = File(context.cacheDir, "images").apply { mkdirs() }
                val file = File(directory, "suro_receipt_${System.currentTimeMillis()}.png")
                file.outputStream().use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "Suro Listening Receipt", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(
            Intent.createChooser(intent, "Share Suro Receipt to Story").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }
}
