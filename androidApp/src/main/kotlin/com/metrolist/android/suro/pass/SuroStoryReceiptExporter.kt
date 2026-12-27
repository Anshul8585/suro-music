package com.metrolist.android.suro.pass
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
object SuroStoryReceiptExporter {
    fun composeStoryBitmap(receipt: Bitmap): Bitmap {
        val safeSrc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && receipt.config == Bitmap.Config.HARDWARE) receipt.copy(Bitmap.Config.ARGB_8888, false) else receipt
        val w = 1080; val h = 1920
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.parseColor("#161A16"), Color.parseColor("#0A0B0A"), Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(w * 0.5f, h * 0.48f, 640f, Color.parseColor("#33D4AF37"), Color.TRANSPARENT, Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.parseColor("#44C9A96E") }
        canvas.drawRoundRect(RectF(36f, 36f, w - 36f, h - 36f), 42f, 42f, framePaint)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER; color = Color.parseColor("#B8A57E"); textSize = 26f; letterSpacing = 0.14f }
        canvas.drawText("SURO MUSIC  •  WEEKLY RECEIPT", w / 2f, 118f, txtPaint)
        val maxW = 880f; val maxH = 1440f
        val scale = minOf(maxW / safeSrc.width.coerceAtLeast(1), maxH / safeSrc.height.coerceAtLeast(1))
        val dw = safeSrc.width * scale; val dh = safeSrc.height * scale
        val left = (w - dw) / 2f; val top = (h - dh) / 2f
        canvas.drawBitmap(safeSrc, null, RectF(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawText("@SURO.LABS  •  APP.SURO.MUSIC", w / 2f, h - 86f, txtPaint)
        return out
    }
}
