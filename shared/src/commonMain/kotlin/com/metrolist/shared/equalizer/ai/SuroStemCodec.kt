/*
 * Suro Music — ".surostem" lossless block codec + offline tempo estimator (pure KMP commonMain)
 *
 * Codec: FLAC-style fixed predictors (order 0..3) + Rice coding, mid/side per stereo stem, 4096-frame
 * blocks with an offset table so playback can seek. Bit-exact, and about 2.5-3x smaller than 16-bit PCM,
 * so the 250 MB cache holds that many more songs.
 */

package com.metrolist.shared.equalizer.ai

import kotlin.math.ln
import kotlin.math.max

internal const val SURO_CODEC_BLOCK = 4096
private const val SILENT = 0xFF
private const val ESCAPE = 24
private const val RAW_BITS = 22

/** Encodes/decodes blocks of interleaved int16 LE PCM (vocals L,R, drums L,R, ...). Not thread safe. */
internal class SuroStemCodec(private val stems: Int) {
    private val stride = stems * 4
    val maxBlockBytes = stems * (1 + 2 * (2 + SURO_CODEC_BLOCK * 6))

    private val left = IntArray(SURO_CODEC_BLOCK)
    private val right = IntArray(SURO_CODEC_BLOCK)
    private val mid = IntArray(SURO_CODEC_BLOCK)
    private val side = IntArray(SURO_CODEC_BLOCK)

    private var bytes = ByteArray(0)
    private var pos = 0
    private var acc = 0L
    private var bits = 0

    fun encode(pcm: ByteArray, frames: Int, out: ByteArray): Int {
        bytes = out
        pos = 0
        for (s in 0 until stems) {
            for (i in 0 until frames) {
                val p = i * stride + s * 4
                val l = sample(pcm, p)
                val r = sample(pcm, p + 2)
                left[i] = l
                right[i] = r
                mid[i] = (l + r) shr 1
                side[i] = l - r
            }
            val useMidSide = roughCost(mid, frames) + roughCost(side, frames) < roughCost(left, frames) + roughCost(right, frames)
            bytes[pos++] = if (useMidSide) 1 else 0
            encodeChannel(if (useMidSide) mid else left, frames)
            encodeChannel(if (useMidSide) side else right, frames)
        }
        return pos
    }

    fun decode(src: ByteArray, frames: Int, pcm: ByteArray) {
        bytes = src
        pos = 0
        for (s in 0 until stems) {
            val midSide = bytes[pos++].toInt() == 1
            decodeChannel(left, frames)
            decodeChannel(right, frames)
            for (i in 0 until frames) {
                var l = left[i]
                var r = right[i]
                if (midSide) {
                    val d = r
                    l = (((l shl 1) or (d and 1)) + d) shr 1
                    r = l - d
                }
                val p = i * stride + s * 4
                pcm[p] = l.toByte()
                pcm[p + 1] = (l shr 8).toByte()
                pcm[p + 2] = r.toByte()
                pcm[p + 3] = (r shr 8).toByte()
            }
        }
    }

    private fun sample(pcm: ByteArray, p: Int) = (pcm[p].toInt() and 0xFF) or (pcm[p + 1].toInt() shl 8)

    private fun roughCost(x: IntArray, n: Int): Long {
        var a = 0
        var b = 0
        var sum = 0L
        for (i in 0 until n) {
            val e = x[i] - 2 * a + b
            sum += if (e < 0) -e else e
            b = a
            a = x[i]
        }
        return sum
    }

    private fun residual(order: Int, x: Int, s1: Int, s2: Int, s3: Int) =
        x - when (order) {
            0 -> 0
            1 -> s1
            2 -> 2 * s1 - s2
            else -> 3 * s1 - 3 * s2 + s3
        }

    private fun zigzag(e: Int) = (e shl 1) xor (e shr 31)

    private fun riceBits(x: IntArray, n: Int, order: Int, k: Int): Long {
        var s1 = 0
        var s2 = 0
        var s3 = 0
        var total = 0L
        for (i in 0 until n) {
            val q = zigzag(residual(order, x[i], s1, s2, s3)) ushr k
            total += if (q < ESCAPE) (q + 1 + k).toLong() else (ESCAPE + RAW_BITS).toLong()
            s3 = s2
            s2 = s1
            s1 = x[i]
        }
        return total
    }

    private fun encodeChannel(x: IntArray, n: Int) {
        var silent = true
        for (i in 0 until n) if (x[i] != 0) { silent = false; break }
        if (silent) {
            bytes[pos++] = SILENT.toByte()
            return
        }
        var order = 0
        var best = Long.MAX_VALUE
        for (o in 0..3) {
            var s1 = 0
            var s2 = 0
            var s3 = 0
            var sum = 0L
            for (i in 0 until n) {
                sum += zigzag(residual(o, x[i], s1, s2, s3))
                s3 = s2
                s2 = s1
                s1 = x[i]
            }
            if (sum < best) {
                best = sum
                order = o
            }
        }
        val mean = best / n
        var k = 0
        while (k < 20 && (1L shl (k + 1)) <= mean) k++
        if (riceBits(x, n, order, k + 1) < riceBits(x, n, order, k)) k++

        bytes[pos++] = (order or (k shl 2)).toByte()
        acc = 0L
        bits = 0
        var s1 = 0
        var s2 = 0
        var s3 = 0
        for (i in 0 until n) {
            val u = zigzag(residual(order, x[i], s1, s2, s3))
            val q = u ushr k
            if (q < ESCAPE) {
                put((1 shl (q + 1)) - 2, q + 1) // q ones, then a zero
                put(u and ((1 shl k) - 1), k)
            } else {
                put((1 shl ESCAPE) - 1, ESCAPE)
                put(u, RAW_BITS)
            }
            s3 = s2
            s2 = s1
            s1 = x[i]
        }
        if (bits > 0) bytes[pos++] = (acc shl (8 - bits)).toByte()
    }

    private fun put(value: Int, count: Int) {
        acc = (acc shl count) or value.toLong()
        bits += count
        while (bits >= 8) {
            bits -= 8
            bytes[pos++] = (acc ushr bits).toByte()
        }
    }

    private fun take(count: Int): Int {
        while (bits < count) {
            acc = (acc shl 8) or (bytes[pos++].toLong() and 0xFF)
            bits += 8
        }
        bits -= count
        return ((acc ushr bits) and ((1L shl count) - 1)).toInt()
    }

    private fun decodeChannel(x: IntArray, n: Int) {
        val head = bytes[pos++].toInt() and 0xFF
        if (head == SILENT) {
            x.fill(0, 0, n)
            return
        }
        val order = head and 3
        val k = head shr 2
        acc = 0L
        bits = 0
        var s1 = 0
        var s2 = 0
        var s3 = 0
        for (i in 0 until n) {
            var q = 0
            while (q < ESCAPE && take(1) == 1) q++
            val u = if (q == ESCAPE) take(RAW_BITS) else (q shl k) or take(k)
            val e = (u ushr 1) xor -(u and 1)
            val value = e - residual(order, 0, s1, s2, s3) // residual(o, 0, ..) is minus the prediction
            x[i] = value
            s3 = s2
            s2 = s1
            s1 = value
        }
    }
}

/** Tempo of the isolated drum stem (autocorrelation of its onset envelope). 0 = no steady beat found. */
internal class SuroTempoEstimator(private val sampleRate: Int) {
    private val hop = 512
    private var envelope = FloatArray(4096)
    private var count = 0
    private var energy = 0.0
    private var filled = 0
    private var previous = 0.0

    fun add(pcm: ByteArray, frames: Int, stride: Int, channelOffset: Int) {
        for (i in 0 until frames) {
            val p = i * stride + channelOffset
            val l = ((pcm[p].toInt() and 0xFF) or (pcm[p + 1].toInt() shl 8)) / 32768.0
            val r = ((pcm[p + 2].toInt() and 0xFF) or (pcm[p + 3].toInt() shl 8)) / 32768.0
            val m = 0.5 * (l + r)
            energy += m * m
            if (++filled == hop) {
                val level = ln(1.0 + 1000.0 * energy / hop)
                if (count == envelope.size) envelope = envelope.copyOf(count * 2)
                envelope[count++] = max(0.0, level - previous).toFloat()
                previous = level
                energy = 0.0
                filled = 0
            }
        }
    }

    fun bpm(): Float {
        val minLag = (60.0 / 180.0 * sampleRate / hop).toInt()
        val maxLag = (60.0 / 70.0 * sampleRate / hop).toInt() + 1
        if (count < maxLag * 8) return 0f
        var mean = 0.0
        for (i in 0 until count) mean += envelope[i]
        mean /= count
        fun correlation(lag: Int): Double {
            var sum = 0.0
            for (i in lag until count) sum += (envelope[i] - mean) * (envelope[i - lag] - mean)
            return sum / (count - lag)
        }
        val zero = correlation(0)
        if (zero < 1e-4) return 0f // silent or no drums
        val scores = DoubleArray(maxLag + 2)
        var best = minLag
        for (lag in minLag - 1..maxLag + 1) {
            scores[lag] = correlation(lag) + 0.5 * correlation(lag * 2)
            if (lag in minLag..maxLag && scores[lag] > scores[best]) best = lag
        }
        if (scores[best] < 0.1 * zero) return 0f
        val a = scores[best - 1]
        val b = scores[best]
        val c = scores[best + 1]
        val bend = a - 2 * b + c
        val shift = if (bend < 0) (0.5 * (a - c) / bend).coerceIn(-0.5, 0.5) else 0.0
        return (60.0 * sampleRate / (hop * (best + shift))).toFloat()
    }
}
