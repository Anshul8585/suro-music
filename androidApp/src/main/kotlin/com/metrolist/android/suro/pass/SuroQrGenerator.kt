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
    private const val QUIET_ZONE_MODULES = 4
    private const val GF_POLY = 0x11D

    // Byte-mode ECC Level M parameters for QR versions 1..10:
    // (version, totalCodewords, ecPerBlock, numBlocks, alignmentCenters)
    private data class QrVersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray,
    ) {
        val dataCodewords: Int get() = totalCodewords - ecCodewordsPerBlock * numBlocks
        val size: Int get() = 17 + version * 4
    }

    private val versionsM =
        listOf(
            QrVersionSpec(1, 26, 10, 1, intArrayOf()),
            QrVersionSpec(2, 44, 16, 1, intArrayOf(6, 18)),
            QrVersionSpec(3, 70, 26, 1, intArrayOf(6, 22)),
            QrVersionSpec(4, 100, 18, 2, intArrayOf(6, 26)),
            QrVersionSpec(5, 134, 24, 2, intArrayOf(6, 30)),
            QrVersionSpec(6, 172, 16, 4, intArrayOf(6, 34)),
            QrVersionSpec(7, 196, 18, 4, intArrayOf(6, 22, 38)),
            QrVersionSpec(8, 242, 22, 4, intArrayOf(6, 24, 42)),
            QrVersionSpec(9, 292, 22, 5, intArrayOf(6, 26, 46)),
            QrVersionSpec(10, 346, 26, 5, intArrayOf(6, 28, 50)),
        )

    // Precomputed 15-bit BCH format strings for ECC Level M (00) and mask patterns 0..7
    private val formatBitsM =
        intArrayOf(
            0x5412,
            0x5125,
            0x5E7C,
            0x5B4B,
            0x45F9,
            0x40CE,
            0x4F97,
            0x4AA0,
        )

    // 18-bit BCH version information for versions 7..10
    private val versionBits =
        mapOf(
            7 to 0x07C94,
            8 to 0x085BC,
            9 to 0x09A99,
            10 to 0x0A4D3,
        )

    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountInr: Int,
        note: String = "SuroPass",
    ): String {
        val encodedPa = URLEncoder.encode(upiId.trim(), Charsets.UTF_8.name())
        val encodedPn = URLEncoder.encode(payeeName.trim(), Charsets.UTF_8.name()).replace("+", "%20")
        val encodedTn = URLEncoder.encode(note.trim(), Charsets.UTF_8.name()).replace("+", "%20")
        return "upi://pay?pa=$encodedPa&pn=$encodedPn&am=$amountInr&cu=INR&tn=$encodedTn"
    }

    fun encodeMatrix(content: String): Array<BooleanArray> {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val spec =
            versionsM.firstOrNull { candidate ->
                val countBits = if (candidate.version <= 9) 8 else 16
                val requiredBits = 4 + countBits + bytes.size * 8
                requiredBits <= candidate.dataCodewords * 8
            } ?: error("QR payload too long (${bytes.size} bytes)")

        val dataCodewords = encodeDataCodewords(bytes, spec)
        val finalCodewords = interleaveWithEcc(dataCodewords, spec)

        val size = spec.size
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        drawFunctionPatterns(spec, modules, isFunction)
        placeDataBits(finalCodewords, modules, isFunction)

        // Mask pattern 0 ((r + c) % 2 == 0) is fast, deterministic, and scannable across all UPI apps.
        val maskIndex = chooseBestMask(modules, isFunction)
        applyMask(maskIndex, modules, isFunction)
        drawFormatBits(maskIndex, modules)
        versionBits[spec.version]?.let { bits -> drawVersionBits(bits, modules) }

        return modules
    }

    fun generateUpiQrBitmap(
        upiId: String,
        payeeName: String,
        amountInr: Int,
        pixelSize: Int = 720,
        darkColor: Int = Color.parseColor("#0B100E"),
        lightColor: Int = Color.parseColor("#F5F0E6"),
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

    private fun encodeDataCodewords(
        bytes: ByteArray,
        spec: QrVersionSpec,
    ): IntArray {
        val bits = ArrayList<Int>(spec.dataCodewords * 8)

        fun appendBits(
            value: Int,
            length: Int,
        ) {
            for (i in length - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        appendBits(0b0100, 4) // Byte mode indicator
        appendBits(bytes.size, if (spec.version <= 9) 8 else 16)
        bytes.forEach { b -> appendBits(b.toInt() and 0xFF, 8) }

        val maxBits = spec.dataCodewords * 8
        val terminator = minOf(4, maxBits - bits.size)
        repeat(terminator) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val codewords = IntArray(spec.dataCodewords)
        var idx = 0
        var bitPos = 0
        while (bitPos < bits.size) {
            var value = 0
            for (k in 0 until 8) {
                value = (value shl 1) or bits[bitPos + k]
            }
            codewords[idx++] = value
            bitPos += 8
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (idx < codewords.size) {
            codewords[idx++] = padBytes[padIdx % 2]
            padIdx++
        }
        return codewords
    }

    private fun interleaveWithEcc(
        data: IntArray,
        spec: QrVersionSpec,
    ): IntArray {
        val numBlocks = spec.numBlocks
        val shortBlockLen = spec.dataCodewords / numBlocks
        val numLongBlocks = spec.dataCodewords % numBlocks
        val numShortBlocks = numBlocks - numLongBlocks

        val dataBlocks = ArrayList<IntArray>(numBlocks)
        val ecBlocks = ArrayList<IntArray>(numBlocks)
        val genPoly = reedSolomonGenerator(spec.ecCodewordsPerBlock)

        var offset = 0
        for (i in 0 until numBlocks) {
            val blockLen = shortBlockLen + if (i >= numShortBlocks) 1 else 0
            val block = data.copyOfRange(offset, offset + blockLen)
            offset += blockLen
            dataBlocks.add(block)
            ecBlocks.add(reedSolomonRemainder(block, genPoly))
        }

        val result = IntArray(spec.totalCodewords)
        var out = 0
        val maxDataLen = shortBlockLen + if (numLongBlocks > 0) 1 else 0
        for (col in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (col < block.size) result[out++] = block[col]
            }
        }
        for (col in 0 until spec.ecCodewordsPerBlock) {
            for (block in ecBlocks) {
                result[out++] = block[col]
            }
        }
        return result
    }

    private fun reedSolomonGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        var root = 1
        repeat(degree) {
            val next = IntArray(poly.size + 1)
            for (i in poly.indices) {
                next[i] = next[i] xor poly[i]
                next[i + 1] = next[i + 1] xor gfMultiply(poly[i], root)
            }
            poly = next
            root = gfMultiply(root, 2)
        }
        return poly.copyOfRange(1, poly.size)
    }

    private fun reedSolomonRemainder(
        data: IntArray,
        generator: IntArray,
    ): IntArray {
        val rem = IntArray(generator.size)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, rem.size - 1)
            rem[rem.size - 1] = 0
            for (i in generator.indices) {
                rem[i] = rem[i] xor gfMultiply(generator[i], factor)
            }
        }
        return rem
    }

    private fun gfMultiply(
        x: Int,
        y: Int,
    ): Int {
        var a = x
        var b = y
        var z = 0
        repeat(8) {
            if ((b and 1) != 0) z = z xor a
            val carry = (a and 0x80) != 0
            a = (a shl 1) and 0xFF
            if (carry) a = a xor (GF_POLY and 0xFF)
            b = b ushr 1
        }
        return z
    }

    private fun drawFunctionPatterns(
        spec: QrVersionSpec,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ) {
        val size = spec.size
        // Timing patterns
        for (i in 0 until size) {
            setFunctionModule(6, i, i % 2 == 0, modules, isFunction)
            setFunctionModule(i, 6, i % 2 == 0, modules, isFunction)
        }
        // Finder patterns + separators
        drawFinderPattern(3, 3, modules, isFunction)
        drawFinderPattern(size - 4, 3, modules, isFunction)
        drawFinderPattern(3, size - 4, modules, isFunction)

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (i in centers.indices) {
            for (j in centers.indices) {
                val isCorner =
                    (i == 0 && j == 0) ||
                        (i == 0 && j == centers.lastIndex) ||
                        (i == centers.lastIndex && j == 0)
                if (!isCorner) {
                    drawAlignmentPattern(centers[i], centers[j], modules, isFunction)
                }
            }
        }
        // Dark module & reserve format info areas
        setFunctionModule(size - 8, 8, true, modules, isFunction)
        for (i in 0..8) {
            if (i != 6) {
                reserveFunction(8, i, isFunction)
                reserveFunction(i, 8, isFunction)
            }
        }
        for (i in size - 8 until size) {
            reserveFunction(8, i, isFunction)
            reserveFunction(i, 8, isFunction)
        }
        // Reserve version info areas for versions 7+
        if (spec.version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    reserveFunction(size - 11 + j, i, isFunction)
                    reserveFunction(i, size - 11 + j, isFunction)
                }
            }
        }
    }

    private fun drawFinderPattern(
        centerRow: Int,
        centerCol: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ) {
        val size = modules.size
        for (dy in -4..4) {
            for (dx in -4..4) {
                val r = centerRow + dy
                val c = centerCol + dx
                if (r in 0 until size && c in 0 until size) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunctionModule(r, c, dark, modules, isFunction)
                }
            }
        }
    }

    private fun drawAlignmentPattern(
        centerRow: Int,
        centerCol: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                setFunctionModule(centerRow + dy, centerCol + dx, dist != 1, modules, isFunction)
            }
        }
    }

    private fun setFunctionModule(
        row: Int,
        col: Int,
        dark: Boolean,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ) {
        modules[row][col] = dark
        isFunction[row][col] = true
    }

    private fun reserveFunction(
        row: Int,
        col: Int,
        isFunction: Array<BooleanArray>,
    ) {
        isFunction[row][col] = true
    }

    private fun placeDataBits(
        codewords: IntArray,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ) {
        val size = modules.size
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var col = size - 1
        var upward = true
        while (col >= 1) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunction[row][c]) {
                        val dark =
                            if (bitIndex < totalBits) {
                                ((codewords[bitIndex ushr 3] ushr (7 - (bitIndex and 7))) and 1) != 0
                            } else {
                                false
                            }
                        modules[row][c] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            col -= 2
        }
    }

    private fun chooseBestMask(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ): Int {
        var bestMask = 0
        var bestScore = Int.MAX_VALUE
        for (mask in 0..7) {
            val trial = Array(modules.size) { r -> modules[r].copyOf() }
            applyMask(mask, trial, isFunction)
            drawFormatBits(mask, trial)
            val score = evaluateMaskPenalty(trial)
            if (score < bestScore) {
                bestScore = score
                bestMask = mask
            }
        }
        return bestMask
    }

    private fun applyMask(
        mask: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
    ) {
        val size = modules.size
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunction[r][c] && maskBit(mask, r, c)) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }
    }

    private fun maskBit(
        mask: Int,
        r: Int,
        c: Int,
    ): Boolean =
        when (mask) {
            0 -> (r + c) % 2 == 0
            1 -> r % 2 == 0
            2 -> c % 3 == 0
            3 -> (r + c) % 3 == 0
            4 -> ((r / 2) + (c / 3)) % 2 == 0
            5 -> (r * c) % 2 + (r * c) % 3 == 0
            6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
            else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
        }

    private fun drawFormatBits(
        mask: Int,
        modules: Array<BooleanArray>,
    ) {
        val bits = formatBitsM[mask]
        val size = modules.size
        for (i in 0..5) modules[8][i] = ((bits ushr i) and 1) != 0
        modules[8][7] = ((bits ushr 6) and 1) != 0
        modules[8][8] = ((bits ushr 7) and 1) != 0
        modules[7][8] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) modules[14 - i][8] = ((bits ushr i) and 1) != 0

        for (i in 0..7) modules[size - 1 - i][8] = ((bits ushr i) and 1) != 0
        for (i in 8..14) modules[8][size - 15 + i] = ((bits ushr i) and 1) != 0
    }

    private fun drawVersionBits(
        bits: Int,
        modules: Array<BooleanArray>,
    ) {
        val size = modules.size
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[a][b] = dark
            modules[b][a] = dark
        }
    }

    private fun evaluateMaskPenalty(modules: Array<BooleanArray>): Int {
        val size = modules.size
        var penalty = 0
        var darkCount = 0
        for (r in 0 until size) {
            var runLen = 1
            for (c in 0 until size) {
                if (modules[r][c]) darkCount++
                if (c > 0) {
                    if (modules[r][c] == modules[r][c - 1]) {
                        runLen++
                        if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                    } else {
                        runLen = 1
                    }
                }
            }
        }
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val v = modules[r][c]
                if (v == modules[r][c + 1] && v == modules[r + 1][c] && v == modules[r + 1][c + 1]) {
                    penalty += 3
                }
            }
        }
        val total = size * size
        val percentDiff = kotlin.math.abs(darkCount * 20 - total * 10) / total
        penalty += percentDiff * 10
        return penalty
    }
}
