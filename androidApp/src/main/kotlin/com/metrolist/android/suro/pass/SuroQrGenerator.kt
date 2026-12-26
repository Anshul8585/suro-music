package com.metrolist.android.suro.pass

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

/**
 * 100% local ISO/IEC 18004 QR Code (Byte mode, ECC Level M, Versions 1–10) generator
 * for Suro Pass UPI payment links — zero external APIs or extra dependencies.
 */
object SuroQrGenerator {
    private const val QUIET_ZONE_MODULES = 6
    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountInr: Int,
        note: String = "SuroPass",
    ): String {
        val encodedPa = upiId.trim().replace(" ", "")
        val encodedPn = URLEncoder.encode(payeeName.trim(), Charsets.UTF_8.name()).replace("+", "%20")
        val encodedTn = URLEncoder.encode(note.trim(), Charsets.UTF_8.name()).replace("+", "%20")
        return "upi://pay?pa=$encodedPa&pn=$encodedPn${if (amountInr > 0) "&am=$amountInr.00" else ""}&cu=INR&tn=$encodedTn"
    }

    fun encodeMatrix(content: String): Array<BooleanArray> {
        val h = mapOf(com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M, com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"); val bm = com.google.zxing.qrcode.QRCodeWriter().encode(content, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, h); return Array(bm.height) { r -> BooleanArray(bm.width) { c -> bm[c, r] } }
    }

    fun generateUpiQrBitmap(
        upiId: String,
        payeeName: String,
        amountInr: Int,
        pixelSize: Int = 720,
        darkColor: Int = Color.parseColor("#000000"),
        lightColor: Int = Color.parseColor("#FFFFFF"),
    ): Bitmap {
        val uri = buildUpiPaymentUri(upiId, payeeName, amountInr)
        val matrix = encodeMatrix(uri)
        val moduleCount = matrix.size
        val totalModules = moduleCount + QUIET_ZONE_MODULES * 2
        val scale = (pixelSize / totalModules).coerceAtLeast(4)
        val bitmapSize = totalModules * scale
        val pixels = IntArray(bitmapSize * bitmapSize) { lightColor }

        for (row in 0 until moduleCount) {
            for (col in 0 until moduleCount) {
                if (matrix[row][col]) {
                    val startY = (row + QUIET_ZONE_MODULES) * scale
                    val startX = (col + QUIET_ZONE_MODULES) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * bitmapSize + startX
                        for (dx in 0 until scale) {
                            pixels[rowOffset + dx] = darkColor
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, bitmapSize, bitmapSize, Bitmap.Config.ARGB_8888)
    }

    fun saveQrBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
    ): Result<Uri> =
        runCatching {
            val safeName = if (fileName.endsWith(".png", ignoreCase = true)) fileName else "$fileName.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values =
                    ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Suro")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                val resolver = context.contentResolver
                val uri =
                    resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create MediaStore entry")
                resolver.openOutputStream(uri)?.use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "PNG compression failed" }
                } ?: error("Could not open output stream")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                val picturesDir =
                    File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Suro").apply { mkdirs() }
                val outFile = File(picturesDir, safeName)
                FileOutputStream(outFile).use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "PNG compression failed" }
                }
                Uri.fromFile(outFile)
            }
        }
}
