package com.metrolist.shared.equalizer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Shared instance used by Suro4DAudioEngine (one audio thread at a time). */
internal val SuroSpatial16D = Suro16DSpatializer()

/**
 * Headphone "16D": the stereo mix is split into layers that move separately in 3D.
 *
 *  - bass        : centred, with beat punch
 *  - vocal/centre: one orbit every few bars, rising, coming close to the ear, passing above
 *  - side L / R  : travel with the voice, at other heights
 *  - percussion  : its own faster path
 *
 * Every moving layer is rendered with measured dummy-head responses (see SuroHrtfData),
 * then early reflections, a hall reverb and a look-ahead limiter. No allocations while processing.
 */
class Suro16DSpatializer {
    var isActive = false
        private set
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    /** Tempo found in the song, used to move in time with it. */
    var bpm = 0.0
        private set

    private var sr = 0
    private var arena = false
    private var calm = false
    private var depth = 1.0
    private var speed = 1.0
    private var orbiting = true

    private var splitter = Splitter(44100)
    private val voice = Source()
    private val wideL = Source()
    private val wideR = Source()
    private val drums = Source()
    private val moving = arrayOf(voice, wideL, wideR, drums)
    private var reflections = emptyArray<Reflection>()

    private var table = FloatArray(0)
    private var tableTaps = 0
    private var taps = 0
    private var delayScale = 1.0
    private var stretch = 1

    private var theta = 0.0 // unwrapped orbit angle of the voice, radians
    private var control = 0

    // choreography values, eased between scenes
    private var elAmp = 0.0
    private var elBase = 0.0
    private var near = 0.0
    private var wideBase = 15.0

    private var fast = 0.0
    private var slow = 0.0
    private var punch = 1.0
    private var hit = 0.0

    private var fdn = emptyArray<DoubleArray>()
    private val fdnPos = IntArray(8)
    private val fdnGain = DoubleArray(8)
    private val fdnLp = DoubleArray(8)
    private val fdnOut = DoubleArray(8)
    private var preDelay = DoubleArray(1)
    private var prePos = 0

    private var lookL = DoubleArray(1)
    private var lookR = DoubleArray(1)
    private var need = DoubleArray(1)
    private var lookPos = 0
    private var limit = 1.0

    private var airL = 0.0
    private var airR = 0.0
    private var airCoeff = 0.6
    private var fade = 0.0

    fun prepare(
        sampleRate: Int,
        active: Boolean,
        arena: Boolean,
        calm: Boolean,
        orbitEnabled: Boolean,
        orbitSpeedHz: Double,
        orbitDepth: Double,
    ) {
        if (!active || sampleRate <= 0) {
            isActive = false
            return
        }
        val restart = !isActive || sampleRate != sr || arena != this.arena
        val newRate = sampleRate != sr
        sr = sampleRate
        this.arena = arena
        orbiting = orbitEnabled
        this.calm = calm
        depth = (orbitDepth / 0.85).coerceIn(0.7, 1.0)
        speed = (orbitSpeedHz / 0.145).coerceIn(0.6, 1.6)
        if (newRate) loadTables()
        if (restart) reset()
        isActive = true
    }

    private fun loadTables() {
        splitter = Splitter(sr)
        table = SuroHrtfData.impulses(sr)
        tableTaps = SuroHrtfData.taps(sr)
        stretch = if (sr > 64000) 2 else 1
        taps = tableTaps * stretch
        delayScale = sr / 44100.0
        moving.forEach { it.allocate(taps, (0.004 * sr).toInt()) }

        // Six walls: azimuth, elevation, delay ms, gain, which layers feed it
        val walls =
            listOf(
                doubleArrayOf(-65.0, 0.0, 9.1, 0.20, 0.0),
                doubleArrayOf(75.0, 0.0, 12.7, 0.18, 1.0),
                doubleArrayOf(25.0, 0.0, 17.3, 0.13, 2.0),
                doubleArrayOf(155.0, 10.0, 23.9, 0.15, 2.0),
                doubleArrayOf(-30.0, 60.0, 14.9, 0.11, 0.0),
                doubleArrayOf(15.0, -30.0, 6.7, 0.11, 1.0),
            )
        reflections =
            walls
                .map { w ->
                    Reflection(taps, w[4].toInt(), w[3]).also {
                        interpolate(w[0], w[1], it.left, it.right)
                        it.delay = DoubleArray((w[2] * 0.001 * sr).toInt())
                    }
                }.toTypedArray()

        val millis = doubleArrayOf(29.7, 37.1, 41.1, 43.7, 47.9, 53.3, 59.3, 67.1)
        val scale = if (arena) 1.35 else 1.0
        fdn = Array(8) { DoubleArray((millis[it] * scale * 0.001 * sr).toInt().coerceAtLeast(2)) }
        preDelay = DoubleArray((0.030 * sr).toInt().coerceAtLeast(2))
        val look = (0.002 * sr).toInt().coerceAtLeast(2)
        lookL = DoubleArray(look)
        lookR = DoubleArray(look)
        need = DoubleArray(look)
    }

    private fun reset() {
        val millis = doubleArrayOf(29.7, 37.1, 41.1, 43.7, 47.9, 53.3, 59.3, 67.1)
        val scale = if (arena) 1.35 else 1.0
        val rt60 = if (arena) 2.1 else 1.1
        for (i in 0 until 8) {
            val n = (millis[i] * scale * 0.001 * sr).toInt().coerceAtLeast(2)
            if (fdn[i].size != n) fdn[i] = DoubleArray(n) else fdn[i].fill(0.0)
            fdnPos[i] = 0
            fdnLp[i] = 0.0
            fdnGain[i] = 10.0.pow(-3.0 * n / (rt60 * sr))
        }
        preDelay.fill(0.0)
        prePos = 0
        splitter.reset()
        moving.forEach { it.clear() }
        reflections.forEach { it.clear() }
        lookL.fill(0.0)
        lookR.fill(0.0)
        need.fill(1.0)
        lookPos = 0
        limit = 1.0
        airL = 0.0
        airR = 0.0
        airCoeff = 1.0 - exp(-2.0 * PI * 7000.0 / sr)
        bpm = 0.0
        theta = 0.0
        elAmp = 0.0
        elBase = 0.0
        near = 0.0
        wideBase = 15.0
        fast = 0.0
        slow = 0.0
        punch = 1.0
        hit = 0.0
        control = 0
        // stay on the dry signal until the splitter has filled, then cross-fade
        fade = -(splitter.size.toDouble() / sr) / 0.050
    }

    fun process(left: Double, right: Double) {
        splitter.push(left, right)

        // Beat follower on the bass layer
        var bass = splitter.bass
        val mag = abs(bass)
        fast += (mag - fast) * if (mag > fast) 0.012 else 0.00026
        slow += (mag - slow) * if (mag > slow) 0.0006 else 0.0001
        val kick = ((fast - slow) / (slow + 0.02)).coerceIn(0.0, 1.0)
        punch += (1.0 + 0.40 * kick - punch) * 0.006
        hit += (kick - hit) * if (kick > hit) 0.004 else 0.00015
        bass *= punch * 1.06

        if (control == 0) choreograph()
        control = (control + 1) and (CONTROL - 1)

        var l = 0.0
        var r = 0.0
        voice.render(splitter.voice)
        l += voice.outL
        r += voice.outR
        wideL.render(splitter.sideL * 0.80)
        l += wideL.outL
        r += wideL.outR
        wideR.render(splitter.sideR * 0.80)
        l += wideR.outL
        r += wideR.outR
        drums.render(splitter.drums)
        l += drums.outL
        r += drums.outR

        // Early reflections give the "outside my head" feeling
        val fromLeft = splitter.voice * 0.6 + splitter.sideL + splitter.drums * 0.6
        val fromRight = splitter.voice * 0.6 + splitter.sideR + splitter.drums * 0.6
        val wallGain = if (arena) 1.0 else 0.75
        var wl = 0.0
        var wr = 0.0
        for (wall in reflections) {
            wall.process(if (wall.feed == 0) fromLeft else if (wall.feed == 1) fromRight else (fromLeft + fromRight) * 0.5)
            wl += wall.outL
            wr += wall.outR
        }

        // Hall tail
        val send = preDelay[prePos]
        preDelay[prePos] = (splitter.voice + 0.7 * (splitter.sideL + splitter.sideR) + 0.5 * splitter.drums) * 0.35
        prePos = if (prePos + 1 >= preDelay.size) 0 else prePos + 1
        var total = 0.0
        for (i in 0 until 8) {
            val v = fdn[i][fdnPos[i]]
            fdnOut[i] = v
            total += v
        }
        var tailL = 0.0
        var tailR = 0.0
        for (i in 0 until 8) {
            val mixed = fdnOut[i] - 0.25 * total // Householder feedback
            fdnLp[i] += (mixed - fdnLp[i]) * 0.55
            fdn[i][fdnPos[i]] = send + fdnLp[i] * fdnGain[i]
            fdnPos[i] = if (fdnPos[i] + 1 >= fdn[i].size) 0 else fdnPos[i] + 1
            tailL += if (i and 1 == 0) fdnOut[i] else if (i and 2 == 0) fdnOut[i] * 0.3 else -fdnOut[i] * 0.3
            tailR += if (i and 1 == 1) fdnOut[i] else if (i and 2 == 0) -fdnOut[i] * 0.3 else fdnOut[i] * 0.3
        }
        val room = if (arena) 0.16 else 0.085

        var outL = (bass + (l + wl * wallGain + tailL * room)) * MAKEUP
        var outR = (bass + (r + wr * wallGain + tailR * room)) * MAKEUP

        // A touch of "air" to give back the treble the 3D filters take away
        airL += (outL - airL) * airCoeff
        airR += (outR - airR) * airCoeff
        outL += (outL - airL) * 0.28
        outR += (outR - airR) * 0.28

        // Look-ahead limiter: turns down just before a peak arrives, so nothing crackles
        val peak = max(abs(outL), abs(outR))
        need[lookPos] = if (peak > CEILING) CEILING / peak else 1.0
        val delayedL = lookL[lookPos]
        val delayedR = lookR[lookPos]
        lookL[lookPos] = outL
        lookR[lookPos] = outR
        lookPos = if (lookPos + 1 >= need.size) 0 else lookPos + 1
        var lowest = 1.0
        for (g in need) if (g < lowest) lowest = g
        limit += (lowest - limit) * if (lowest < limit) 0.06 else 0.00025
        outL = (delayedL * limit).coerceIn(-CEILING, CEILING)
        outR = (delayedR * limit).coerceIn(-CEILING, CEILING)

        if (fade < 1.0) {
            fade += 1.0 / (0.050 * sr)
            val f = fade.coerceIn(0.0, 1.0)
            outL = left + (outL - left) * f
            outR = right + (outR - right) * f
        }
        outLeft = outL
        outRight = outR
    }

    /** Runs every CONTROL samples: advance the orbit and aim every layer. */
    private fun choreograph() {
        bpm = splitter.bpm
        val tempo = if (bpm > 0) bpm else 100.0
        val dt = CONTROL.toDouble() / sr
        // whole bars, chosen so one turn takes about 8 s (10 s in 4D) on slow and fast songs alike
        val turn = if (calm) 10.0 else 8.0
        val beats = ((turn * tempo / 60.0 / 4.0).roundToInt() * 4).coerceIn(8, 24)
        if (orbiting) theta += 2.0 * PI * tempo / 60.0 / beats * speed * dt

        // One scene per full orbit: circle, rise and fall, close to the ear, halo above (4D: first two)
        val scene = if (orbiting) (floor(theta / (2.0 * PI)).toInt() % (if (calm) 2 else 4)) else 0
        val ease = 1.0 - exp(-dt / 1.2)
        elAmp += (SCENE_EL_AMP[scene] - elAmp) * ease
        elBase += (SCENE_EL_BASE[scene] - elBase) * ease
        near += (SCENE_NEAR[scene] - near) * ease
        wideBase += (SCENE_WIDE[scene] - wideBase) * ease

        val voiceAz = theta * DEG
        val side = sin(theta)
        aim(voice, voiceAz, depth * (elBase + elAmp * sin(2.0 * theta)), 1.0 - 0.6 * near * side * side - 0.06 * hit)

        // The stereo sides travel with the voice, so the whole song turns together
        val wave = 25.0 * depth * sin(theta)
        val wideDistance = (if (arena) 1.25 else 1.05) - 0.14 * hit
        aim(wideL, voiceAz - 60.0, wideBase + wave, wideDistance)
        aim(wideR, voiceAz + 60.0, wideBase - wave, wideDistance)

        // Percussion dances across the top, twice as fast
        aim(drums, -voiceAz * 2.0 + 180.0, 30.0 + 30.0 * depth * sin(theta * 3.0), 0.95 - 0.15 * hit)
    }

    private fun aim(source: Source, azimuth: Double, elevation: Double, distance: Double) {
        var az = azimuth % 360.0
        if (az < 0) az += 360.0
        val el = elevation.coerceIn(-30.0, 90.0)
        val d = distance.coerceIn(0.35, 1.6)
        // re-mix the filters only after the layer has moved by a little
        if (abs(az - source.aimedAz) > 0.4 || abs(el - source.aimedEl) > 0.4) {
            val itd = interpolate(az, el, source.filterL, source.filterR)
            source.targetDelayL = itd.first
            source.targetDelayR = itd.second
            source.aimedAz = az
            source.aimedEl = el
        }

        val azR = az / DEG
        val lateral = sin(azR) * cos(el / DEG)
        val close = max(0.0, 1.0 - d) / 0.65
        val level = 1.0 / d.pow(0.55)
        // measured responses alone are subtle for some listeners, so add some level panning
        val pan = (if (calm) 0.46 else 0.54) * depth * lateral
        source.gainL = level * (1.0 - pan) * (1.0 - 0.30 * close * lateral)
        source.gainR = level * (1.0 + pan) * (1.0 + 0.30 * close * lateral)
        // Extra front/back contrast: behind is darker, in front is a little brighter
        val front = cos(azR)
        source.tone = if (front < 0) 0.45 * front * depth else 0.15 * front * depth
    }

    private var itdL = 0.0
    private var itdR = 0.0
    private val itdResult = Delays()

    private class Delays {
        var first = 0.0
        var second = 0.0
    }

    /** Bilinear interpolation of the four nearest measured directions. */
    private fun interpolate(azimuth: Double, elevation: Double, outL: DoubleArray, outR: DoubleArray): Delays {
        var az = azimuth % 360.0
        if (az < 0) az += 360.0
        val mirrored = az > 180.0
        if (mirrored) az = 360.0 - az
        val a = (az / SuroHrtfData.AZ_STEP).coerceIn(0.0, SuroHrtfData.AZ_COUNT - 1.0)
        val e = ((elevation - SuroHrtfData.EL_MIN) / SuroHrtfData.EL_STEP).coerceIn(0.0, SuroHrtfData.EL_COUNT - 1.0)
        val a0 = min(a.toInt(), SuroHrtfData.AZ_COUNT - 2)
        val e0 = min(e.toInt(), SuroHrtfData.EL_COUNT - 2)
        val fa = a - a0
        val fe = e - e0

        outL.fill(0.0)
        outR.fill(0.0)
        itdL = 0.0
        itdR = 0.0
        val toLeft = if (mirrored) outR else outL
        val toRight = if (mirrored) outL else outR
        for (de in 0..1) {
            for (da in 0..1) {
                val weight = (if (de == 0) 1.0 - fe else fe) * (if (da == 0) 1.0 - fa else fa)
                if (weight <= 0.0) continue
                val direction = (e0 + de) * SuroHrtfData.AZ_COUNT + a0 + da
                val baseL = direction * 2 * tableTaps
                val baseR = baseL + tableTaps
                val gain = weight / stretch
                for (n in 0 until taps) {
                    val src = if (stretch == 1) n else n shr 1
                    toLeft[n] += gain * table[baseL + src]
                    toRight[n] += gain * table[baseR + src]
                }
                val nearLeft = SuroHrtfData.delays44[direction * 2] * delayScale
                val nearRight = SuroHrtfData.delays44[direction * 2 + 1] * delayScale
                itdL += weight * if (mirrored) nearRight else nearLeft
                itdR += weight * if (mirrored) nearLeft else nearRight
            }
        }
        itdResult.first = itdL * depth
        itdResult.second = itdR * depth
        return itdResult
    }

    private class Source {
        var filterL = DoubleArray(1)
        var filterR = DoubleArray(1)
        var aimedAz = -999.0
        var aimedEl = -999.0
        var targetDelayL = 0.0
        var targetDelayR = 0.0
        var gainL = 1.0
        var gainR = 1.0
        var tone = 0.0
        var outL = 0.0
        var outR = 0.0

        private var delayL = 0.0
        private var delayR = 0.0
        private var smoothL = 1.0
        private var smoothR = 1.0
        private var smoothTone = 0.0
        private var low = 0.0
        private var line = DoubleArray(2)
        private var mask = 1
        private var pos = 0
        private var histL = DoubleArray(2)
        private var histR = DoubleArray(2)
        private var histPos = 0
        private var fresh = true

        fun allocate(taps: Int, maxDelay: Int) {
            filterL = DoubleArray(taps)
            filterR = DoubleArray(taps)
            var size = 2
            while (size < maxDelay + 4) size = size shl 1
            line = DoubleArray(size)
            mask = size - 1
            histL = DoubleArray(taps * 2)
            histR = DoubleArray(taps * 2)
        }

        fun clear() {
            line.fill(0.0)
            histL.fill(0.0)
            histR.fill(0.0)
            low = 0.0
            pos = 0
            histPos = 0
            aimedAz = -999.0
            aimedEl = -999.0
            fresh = true
        }

        fun render(input: Double) {
            if (fresh) {
                delayL = targetDelayL
                delayR = targetDelayR
                smoothL = gainL
                smoothR = gainR
                smoothTone = tone
                fresh = false
            }
            delayL += (targetDelayL - delayL) * 0.01
            delayR += (targetDelayR - delayR) * 0.01
            smoothL += (gainL - smoothL) * 0.003
            smoothR += (gainR - smoothR) * 0.003
            smoothTone += (tone - smoothTone) * 0.003

            low += (input - low) * 0.45
            pos = (pos + 1) and mask
            line[pos] = input + (input - low) * smoothTone

            val taps = filterL.size
            histPos = if (histPos == 0) taps - 1 else histPos - 1
            val xl = read(delayL + 1.0)
            val xr = read(delayR + 1.0)
            histL[histPos] = xl
            histL[histPos + taps] = xl
            histR[histPos] = xr
            histR[histPos + taps] = xr
            outL = dot(filterL, histL, histPos, taps) * smoothL
            outR = dot(filterR, histR, histPos, taps) * smoothR
        }

        /** Catmull-Rom fractional delay: keeps the treble steady while the delay moves. */
        private fun read(delay: Double): Double {
            val whole = delay.toInt()
            val t = delay - whole
            val p0 = line[(pos - whole + 1) and mask]
            val p1 = line[(pos - whole) and mask]
            val p2 = line[(pos - whole - 1) and mask]
            val p3 = line[(pos - whole - 2) and mask]
            return p1 + 0.5 * t * (p2 - p0 + t * (2 * p0 - 5 * p1 + 4 * p2 - p3 + t * (3 * (p1 - p2) + p3 - p0)))
        }
    }

    private class Reflection(taps: Int, val feed: Int, private val gain: Double) {
        val left = DoubleArray(taps)
        val right = DoubleArray(taps)
        var delay = DoubleArray(1)
        var outL = 0.0
        var outR = 0.0
        private var delayPos = 0
        private var low = 0.0
        private val hist = DoubleArray(taps * 2)
        private var histPos = 0

        fun clear() {
            delay.fill(0.0)
            hist.fill(0.0)
            delayPos = 0
            histPos = 0
            low = 0.0
        }

        fun process(input: Double) {
            val x = delay[delayPos]
            delay[delayPos] = input
            delayPos = if (delayPos + 1 >= delay.size) 0 else delayPos + 1
            low += (x - low) * 0.5 // walls absorb treble
            val taps = left.size
            histPos = if (histPos == 0) taps - 1 else histPos - 1
            hist[histPos] = low * gain
            hist[histPos + taps] = low * gain
            // the first half of the response carries the direction; enough for a wall bounce
            outL = dot(left, hist, histPos, taps / 2)
            outR = dot(right, hist, histPos, taps / 2)
        }
    }

    /**
     * Short-time Fourier split of the stereo mix into bass, centre, two sides and percussion,
     * plus tempo detection. Latency = [size] samples.
     */
    private class Splitter(private val rate: Int) {
        val size = if (rate > 64000) 2048 else 1024
        private val hop = size / 4
        private val half = size / 2
        var bass = 0.0
        var voice = 0.0
        var sideL = 0.0
        var sideR = 0.0
        var drums = 0.0
        var bpm = 0.0

        private val window = DoubleArray(size) { sin(PI * it / size) }
        private val cosT = DoubleArray(half) { cos(-2.0 * PI * it / size) }
        private val sinT = DoubleArray(half) { sin(-2.0 * PI * it / size) }
        private val mask = size - 1
        private val reversed =
            IntArray(size) { index ->
                var x = index
                var y = 0
                var bit = 1
                while (bit < size) {
                    y = (y shl 1) or (x and 1)
                    x = x shr 1
                    bit = bit shl 1
                }
                y
            }
        private val lowWeight =
            DoubleArray(half + 1) {
                val hz = it * rate.toDouble() / size
                // only kick and sub stay centred, so that low voices move too
                if (hz <= 80) 1.0 else if (hz >= 130) 0.0 else 0.5 + 0.5 * cos(PI * (hz - 80) / 50.0)
            }
        private val hitWeight = DoubleArray(half + 1) { ((it * rate.toDouble() / size - 1200.0) / 1300.0).coerceIn(0.0, 1.0) }
        private val inL = DoubleArray(size)
        private val inR = DoubleArray(size)
        private val re = DoubleArray(size)
        private val im = DoubleArray(size)
        private val out = Array(5) { DoubleArray(size) }
        private val specRe = Array(5) { DoubleArray(half + 1) }
        private val specIm = Array(5) { DoubleArray(half + 1) }
        private val pll = DoubleArray(half + 1)
        private val prr = DoubleArray(half + 1)
        private val plr = DoubleArray(half + 1)
        private val average = DoubleArray(half + 1)
        private val last = DoubleArray(half + 1)
        private val centre = DoubleArray(half + 1)
        private var pos = 0
        private var count = 0

        private val frameRate = rate.toDouble() / hop
        private val envelope = DoubleArray((frameRate * 8).toInt())
        private var envPos = 0
        private var envFill = 0
        private var sinceTempo = 0
        private var candidate = 0.0
        private var votes = 0

        fun reset() {
            inL.fill(0.0)
            inR.fill(0.0)
            out.forEach { it.fill(0.0) }
            pll.fill(0.0)
            prr.fill(0.0)
            plr.fill(0.0)
            average.fill(0.0)
            last.fill(0.0)
            centre.fill(0.0)
            envelope.fill(0.0)
            envPos = 0
            envFill = 0
            sinceTempo = 0
            candidate = 0.0
            votes = 0
            bpm = 0.0
            pos = 0
            count = 0
            bass = 0.0
            voice = 0.0
            sideL = 0.0
            sideR = 0.0
            drums = 0.0
        }

        fun push(left: Double, right: Double) {
            inL[pos] = left
            inR[pos] = right
            bass = out[0][pos]
            voice = out[1][pos]
            sideL = out[2][pos]
            sideR = out[3][pos]
            drums = out[4][pos]
            for (layer in out) layer[pos] = 0.0
            pos = (pos + 1) and mask
            if (++count == hop) {
                count = 0
                frame()
            }
        }

        private fun frame() {
            for (i in 0 until size) {
                val j = (pos + i) and mask
                re[i] = inL[j] * window[i]
                im[i] = inR[j] * window[i]
            }
            fft(re, im)
            var onset = 0.0
            for (k in 0..half) {
                val m = (size - k) % size
                val lr = 0.5 * (re[k] + re[m])
                val li = 0.5 * (im[k] - im[m])
                val rr = 0.5 * (im[k] + im[m])
                val ri = 0.5 * (re[m] - re[k])

                // How alike are the two channels here? Alike means "centre" (usually the voice)
                pll[k] = 0.7 * pll[k] + 0.3 * (lr * lr + li * li)
                prr[k] = 0.7 * prr[k] + 0.3 * (rr * rr + ri * ri)
                plr[k] = 0.7 * plr[k] + 0.3 * (lr * rr + li * ri)
                val alike = (2.0 * plr[k] / (pll[k] + prr[k] + 1e-12)).coerceIn(0.0, 1.0)
                centre[k] = 0.5 * centre[k] + 0.5 * alike * alike * alike * alike

                // Sudden energy means a drum hit
                val mag = sqrt(lr * lr + li * li) + sqrt(rr * rr + ri * ri)
                if (k < ONSET_BINS) {
                    val loud = ln(1.0 + 10.0 * mag)
                    onset += max(0.0, loud - last[k])
                    last[k] = loud
                }
                val sudden = ((mag - 1.8 * average[k]) / (mag + 1e-9) * 2.0).coerceIn(0.0, 1.0)
                average[k] = 0.85 * average[k] + 0.15 * mag
                val percussive = sudden * hitWeight[k]

                val low = lowWeight[k]
                val midRe = 0.5 * (lr + rr)
                val midIm = 0.5 * (li + ri)
                val cRe = centre[k] * midRe
                val cIm = centre[k] * midIm
                // the centre is never split, so consonants stay with the singer
                val upper = 1.0 - low
                val tonal = (1.0 - percussive) * upper
                specRe[0][k] = low * midRe
                specIm[0][k] = low * midIm
                specRe[1][k] = upper * cRe
                specIm[1][k] = upper * cIm
                specRe[2][k] = tonal * (lr - cRe)
                specIm[2][k] = tonal * (li - cIm)
                specRe[3][k] = tonal * (rr - cRe)
                specIm[3][k] = tonal * (ri - cIm)
                specRe[4][k] = percussive * upper * (midRe - cRe)
                specIm[4][k] = percussive * upper * (midIm - cIm)
            }
            synthesise(0, 1)
            synthesise(2, 3)
            synthesise(4, -1)
            tempo(onset)
        }

        /** Two real layers share one inverse FFT (one in the real part, one in the imaginary). */
        private fun synthesise(a: Int, b: Int) {
            for (k in 0 until size) {
                val mirrored = k > half
                val i = if (mirrored) size - k else k
                val sign = if (mirrored) -1.0 else 1.0
                var x = specRe[a][i]
                var y = sign * specIm[a][i]
                if (b >= 0) {
                    x -= sign * specIm[b][i]
                    y += specRe[b][i]
                }
                re[k] = x
                im[k] = -y // conjugate so the forward FFT inverts
            }
            fft(re, im)
            val norm = 0.5 / size
            for (i in 0 until size) {
                val j = (pos + i) and mask
                out[a][j] += re[i] * window[i] * norm
                if (b >= 0) out[b][j] -= im[i] * window[i] * norm
            }
        }

        private fun fft(x: DoubleArray, y: DoubleArray) {
            for (i in 1 until size) {
                val j = reversed[i]
                if (i < j) {
                    var t = x[i]
                    x[i] = x[j]
                    x[j] = t
                    t = y[i]
                    y[i] = y[j]
                    y[j] = t
                }
            }
            var len = 2
            while (len <= size) {
                val step = size / len
                var start = 0
                while (start < size) {
                    for (k in 0 until len / 2) {
                        val a = start + k
                        val b = a + len / 2
                        val wr = cosT[k * step]
                        val wi = sinT[k * step]
                        val tr = x[b] * wr - y[b] * wi
                        val ti = x[b] * wi + y[b] * wr
                        x[b] = x[a] - tr
                        y[b] = y[a] - ti
                        x[a] += tr
                        y[a] += ti
                    }
                    start += len
                }
                len = len shl 1
            }
        }

        /** Autocorrelation of the onset curve over the last 8 seconds. */
        private fun tempo(onset: Double) {
            envelope[envPos] = onset
            envPos = (envPos + 1) % envelope.size
            if (envFill < envelope.size) envFill++
            if (++sinceTempo < frameRate || envFill < frameRate * 4) return
            sinceTempo = 0
            val n = envFill
            val start = (envPos - n + envelope.size) % envelope.size
            var mean = 0.0
            for (i in 0 until n) mean += envelope[(start + i) % envelope.size]
            mean /= n
            val x = DoubleArray(n) { envelope[(start + it) % envelope.size] - mean } // once a second only
            fun match(lag: Int): Double {
                var sum = 0.0
                for (i in lag until n) sum += x[i] * x[i - lag]
                return sum / (n - lag)
            }
            val shortest = (frameRate * 60 / 180).toInt()
            val longest = (frameRate * 60 / 70).toInt() + 1
            val scores = DoubleArray(longest + 2)
            var best = 0
            for (lag in shortest..longest) {
                val beats = 60 * frameRate / lag
                val preference = exp(-0.5 * (ln(beats / 110.0) / 0.45).pow(2))
                scores[lag] = (match(lag) + 0.5 * match(lag * 2)) * preference
                if (scores[lag] > 0 && (best == 0 || scores[lag] > scores[best])) best = lag
            }
            if (best <= shortest || best >= longest) return
            // parabolic peak for a finer estimate
            val a = scores[best - 1]
            val b = scores[best]
            val c = scores[best + 1]
            val shift = if (a - 2 * b + c != 0.0) 0.5 * (a - c) / (a - 2 * b + c) else 0.0
            val found = 60 * frameRate / (best + shift.coerceIn(-0.5, 0.5))
            if (bpm > 0 && abs(found - bpm) < bpm * 0.04) {
                bpm += (found - bpm) * 0.3
                votes = 0
            } else if (abs(found - candidate) < found * 0.04) {
                if (++votes >= 2) {
                    bpm = found.roundToInt().toDouble()
                    votes = 0
                }
            } else {
                candidate = found
                votes = 0
            }
        }
    }

    private companion object {
        /** FIR kernel, unrolled by four. [count] is a multiple of four. */
        fun dot(filter: DoubleArray, history: DoubleArray, offset: Int, count: Int): Double {
            var a = 0.0
            var b = 0.0
            var c = 0.0
            var d = 0.0
            var n = 0
            var h = offset
            while (n < count) {
                a += filter[n] * history[h]
                b += filter[n + 1] * history[h + 1]
                c += filter[n + 2] * history[h + 2]
                d += filter[n + 3] * history[h + 3]
                n += 4
                h += 4
            }
            return a + b + c + d
        }

        const val CONTROL = 64
        const val CEILING = 0.86
        const val ONSET_BINS = 256
        const val MAKEUP = 0.92
        const val DEG = 180.0 / PI
        val SCENE_EL_AMP = doubleArrayOf(0.0, 45.0, 8.0, 20.0)
        val SCENE_EL_BASE = doubleArrayOf(0.0, 15.0, 0.0, 40.0)
        val SCENE_NEAR = doubleArrayOf(0.0, 0.0, 1.0, 0.0)
        val SCENE_WIDE = doubleArrayOf(15.0, 0.0, 30.0, -15.0)
    }
}
