/*
 * Suro Music — 4D / 16D spatial stage (v15, pure KMP, no allocations while processing)
 *
 *  4D Studio   : no split, no spin. Warm speakers in front: crossfeed, 8–18 ms reflections,
 *                0.3 s room, ±15° sway.
 *  16D Theatre : the mix is split into voice / percussion / low and high instruments on each side.
 *                Voice stays in a ±35° front arc; instruments orbit 360° (high ones the other way).
 *  16D Live    : no spin. Wide stage that sways slowly, stadium echoes, 48 ms pre-delay,
 *                2.35 s hall that also arrives from behind.
 *
 * HRTFs are the measured KEMAR set in SuroHrtfData.
 */

package com.metrolist.shared.equalizer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Kept for existing references; Suro4DAudioEngine owns its own instance. */
internal val SuroSpatial16D by lazy { Suro16DSpatializer() }

class Suro16DSpatializer {
    var isActive = false
        private set
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    /** Tempo found in the song; movement is timed to it. */
    var bpm = 0.0
        private set

    /** 1.0 = limiter idle. Handy for debugging "compressed" reports. */
    val limiterGain: Double get() = limiter.gain

    val latencySamples: Int
        get() = limiter.size - 1 + if (mode == Suro4DMode.STUDIO) 0 else splitter.size

    private var sr = 0
    private var mode = Suro4DMode.STUDIO

    // live tuning (remote config)
    private var sideMult = 1.0
    private var subMult = 1.0
    private var refMult = 1.0
    private var airMult = 1.0
    private var speed = 1.0
    private var depth = 1.0
    private var moving = true

    private val splitter = Splitter()
    private val vocal = Source()
    private val drums = Source()
    private val lowL = Source()
    private val lowR = Source()
    private val highL = Source()
    private val highR = Source()
    private val rearL = Source()
    private val rearR = Source()
    private val stage = arrayOf(vocal, drums, lowL, lowR, highL, highR)
    private val allSources = arrayOf(vocal, drums, lowL, lowR, highL, highR, rearL, rearR)

    private val hall = Hall()
    private val echoes = Echoes()
    private val limiter = Limiter()
    private val eqL = Array(3) { Biquad() }
    private val eqR = Array(3) { Biquad() }
    private val presence = Biquad()

    private var table = FloatArray(0)
    private var tableKind = 0
    private var delayScale = 1.0

    // 4D crossfeed and sway
    private var crossL = Line(8)
    private var crossR = Line(8)
    private var swayLineL = Line(8)
    private var swayLineR = Line(8)
    private var crossDelay = 1
    private var crossCoeff = 0.1
    private var crossLpL = 0.0
    private var crossLpR = 0.0
    private var sway = 0.0
    private var swayTarget = 0.0

    private var theta = 0.0
    private var control = 0
    private var age = 0
    private var master = 0.7
    private var entry = 0.0 // 10 ms input ramp after a start, so the reverb never echoes a hard edge

    // envelopes
    private var fast = 0.0
    private var slow = 0.0
    private var punch = 0.0
    private var energyFast = 0.0
    private var energySlow = 0.0
    private var vocalEnv = 0.0
    private var bloom = 0.0
    private var duck = 1.0

    private var kickAttack = 0.0
    private var kickRelease = 0.0
    private var slowAttack = 0.0
    private var slowRelease = 0.0
    private var punchUp = 0.0
    private var punchDown = 0.0
    private var energyShort = 0.0
    private var energyLong = 0.0
    private var vocalAttack = 0.0
    private var vocalRelease = 0.0
    private var shadeCoeff = 0.3

    fun tune(
        sideGain: Double,
        subGain: Double,
        reflection: Double,
        air: Double,
        orbitEnabled: Boolean,
        orbitSpeedHz: Double,
        orbitDepth: Double,
    ) {
        sideMult = sideGain.coerceIn(0.5, 1.5)
        subMult = subGain.coerceIn(0.6, 1.4)
        refMult = reflection.coerceIn(0.0, 1.6)
        airMult = air.coerceIn(0.0, 1.6)
        moving = orbitEnabled
        speed = (orbitSpeedHz / 0.145).coerceIn(0.6, 1.6)
        depth = (orbitDepth / 0.85).coerceIn(0.5, 1.0)
    }

    /** Clean start in [newMode]. Only a sample-rate change allocates memory. */
    fun start(sampleRate: Int, newMode: Suro4DMode) {
        if (sampleRate <= 0 || !newMode.isEnabled) {
            isActive = false
            return
        }
        if (sampleRate != sr) configure(sampleRate)
        mode = newMode
        setupMode()
        clear()
        isActive = true
    }

    private fun coeff(seconds: Double) = 1.0 - exp(-1.0 / (seconds * sr))

    private fun configure(rate: Int) {
        sr = rate
        val stride = if (rate > 128_000) 4 else if (rate > 64_000) 2 else 1
        loadTable(rate)
        splitter.configure(rate)
        allSources.forEach { it.allocate(stride, (0.002 * rate).toInt() + 8) }
        hall.configure(rate)
        echoes.configure(rate)
        limiter.configure(rate)

        crossDelay = (0.00028 * rate).toInt().coerceAtLeast(1)
        crossL = Line(crossDelay + 4)
        crossR = Line(crossDelay + 4)
        swayLineL = Line((0.001 * rate).toInt() + 8)
        swayLineR = Line((0.001 * rate).toInt() + 8)
        crossCoeff = 1.0 - exp(-2.0 * PI * 750.0 / rate)
        shadeCoeff = 1.0 - exp(-2.0 * PI * 3500.0 / rate)

        kickAttack = coeff(0.0018)
        kickRelease = coeff(0.080)
        slowAttack = coeff(0.035)
        slowRelease = coeff(0.200)
        punchUp = coeff(0.003)
        punchDown = coeff(0.130)
        energyShort = coeff(0.4)
        energyLong = coeff(6.0)
        vocalAttack = coeff(0.008)
        vocalRelease = coeff(0.220)
    }

    /** Shortens the measured responses to TAPS with a soft tail: same direction cues, less CPU. */
    private fun loadTable(rate: Int) {
        delayScale = rate / 44100.0
        val full = SuroHrtfData.taps(rate)
        if (full == tableKind) return
        tableKind = full
        val data = SuroHrtfData.impulses(rate)
        val count = data.size / full
        val short = FloatArray(count * TAPS)
        for (r in 0 until count) {
            for (n in 0 until TAPS) {
                val fade = if (n < TAPS - FADE) 1.0 else 0.5 + 0.5 * cos(PI * (n - (TAPS - FADE) + 1) / (FADE + 1))
                short[r * TAPS + n] = (data[r * full + n] * fade).toFloat()
            }
        }
        table = short
    }

    private fun setupMode() {
        val fs = sr.toDouble()
        val level = mode.airGain * airMult
        when (mode) {
            Suro4DMode.THEATRE -> {
                eqL.indices.forEach { i ->
                    for (eq in arrayOf(eqL[i], eqR[i])) {
                        if (i == 0) eq.peak(fs, 60.0, 0.9, 2.5)
                        if (i == 1) eq.highShelf(fs, 9500.0, level)
                        if (i == 2) eq.peak(fs, 350.0, 0.9, -1.0)
                    }
                }
                presence.peak(fs, 3000.0, 0.8, 2.0)
                hall.setup(rt60 = 1.35, preDelayMs = 34.0, scale = 1.0, dampHz = 6500.0, highPassHz = 220.0)
                echoes.use(THEATRE_ECHOES, 5000.0)
                master = MASTER_THEATRE
            }
            Suro4DMode.LIVE -> {
                eqL.indices.forEach { i ->
                    for (eq in arrayOf(eqL[i], eqR[i])) {
                        if (i == 0) eq.peak(fs, 72.0, 1.1, 3.5)
                        if (i == 1) eq.highShelf(fs, 8000.0, level)
                        if (i == 2) eq.peak(fs, 450.0, 0.9, -2.0)
                    }
                }
                presence.peak(fs, 2500.0, 0.8, 1.5)
                hall.setup(rt60 = 2.75, preDelayMs = 48.0, scale = 1.45, dampHz = 5200.0, highPassHz = 180.0)
                echoes.use(LIVE_ECHOES, 3200.0)
                master = MASTER_LIVE
            }
            else -> {
                eqL.indices.forEach { i ->
                    for (eq in arrayOf(eqL[i], eqR[i])) {
                        if (i == 0) eq.peak(fs, 180.0, 0.8, 2.0)
                        if (i == 1) eq.highShelf(fs, 9000.0, level)
                        if (i == 2) eq.peak(fs, 30.0, 0.7, 0.0)
                    }
                }
                presence.peak(fs, 2800.0, 0.8, 1.2)
                hall.setup(rt60 = 0.30, preDelayMs = 4.0, scale = 0.38, dampHz = 5500.0, highPassHz = 200.0)
                echoes.use(STUDIO_ECHOES, 6000.0)
                master = MASTER_STUDIO
            }
        }
    }

    /** Wipes every memory in the chain, so a bad or stale value can never stay stuck. */
    fun clear() {
        splitter.reset()
        allSources.forEach { it.clear() }
        hall.clear()
        echoes.clear()
        limiter.clear()
        eqL.forEach { it.clear() }
        eqR.forEach { it.clear() }
        presence.clear()
        crossL.clear()
        crossR.clear()
        swayLineL.clear()
        swayLineR.clear()
        crossLpL = 0.0
        crossLpR = 0.0
        sway = 0.0
        swayTarget = 0.0
        theta = 0.0
        control = 0
        age = 0
        bpm = 0.0
        fast = 0.0
        slow = 0.0
        punch = 0.0
        energyFast = 0.0
        energySlow = 0.0
        vocalEnv = 0.0
        bloom = 0.0
        duck = 1.0
        entry = 0.0
    }

    private var mixL = 0.0
    private var mixR = 0.0

    fun process(left: Double, right: Double) {
        if (!isActive) {
            outLeft = left
            outRight = right
            return
        }
        if (entry < 1.0) entry = min(1.0, entry + 100.0 / sr)
        if (mode == Suro4DMode.STUDIO) {
            studio(left * entry, right * entry)
        } else {
            immersive(left * entry, right * entry)
        }

        var l = mixL
        var r = mixR
        for (i in 0 until 3) {
            l = eqL[i].process(l)
            r = eqR[i].process(r)
        }
        limiter.process(l * master, r * master)
        outLeft = limiter.outL
        outRight = limiter.outR

        // Self-healing: one NaN inside a reverb or filter would otherwise mute audio for ever.
        if (!outLeft.isFinite() || !outRight.isFinite()) {
            clear()
            outLeft = left
            outRight = right
        }
    }

    // ---------------------------------------------------------------- 4D: warm studio speakers

    private fun studio(left: Double, right: Double) {
        val mid = presence.process(0.5 * (left + right))
        val side = 0.5 * (left - right) * mode.sideGain * sideMult
        val l = mid + side
        val r = mid - side

        crossL.write(l)
        crossR.write(r)
        crossLpL += (crossR.tap(crossDelay) - crossLpL) * crossCoeff
        crossLpR += (crossL.tap(crossDelay) - crossLpR) * crossCoeff
        val feed = mode.crossfeed
        swayLineL.write(l + feed * crossLpL)
        swayLineR.write(r + feed * crossLpR)

        if (control == 0 && moving) {
            theta = (theta + 2.0 * PI * CONTROL / sr * speed / 16.0) % (2.0 * PI)
            swayTarget = sin(theta) * depth * (mode.orbitScale / 15.0).coerceIn(0.0, 1.0)
        }
        control = (control + 1) and (CONTROL - 1)
        sway += (swayTarget - sway) * 0.001

        // about ±15°: a hint of level and arrival time, never a spin
        val itd = 0.00013 * sr
        val sl = swayLineL.read(1.0 + max(0.0, sway) * itd) * (1.0 - 0.09 * sway)
        val sr2 = swayLineR.read(1.0 + max(0.0, -sway) * itd) * (1.0 + 0.09 * sway)

        echoes.process(l, r)
        hall.process(mid)
        val room = mode.reflectionMix * refMult
        mixL = sl + echoes.outL * refMult + hall.outL * room
        mixR = sr2 + echoes.outR * refMult + hall.outR * room
    }

    // ---------------------------------------------------------------- 16D Theatre and Live

    private fun immersive(left: Double, right: Double) {
        splitter.push(left, right)

        val low = splitter.bass
        val mag = abs(low)
        fast += (mag - fast) * if (mag > fast) kickAttack else kickRelease
        slow += (mag - slow) * if (mag > slow) slowAttack else slowRelease
        val kick = ((fast - slow) / (slow + 0.03)).coerceIn(0.0, 1.0)
        punch += (kick - punch) * if (kick > punch) punchUp else punchDown

        val energy = 0.5 * (left * left + right * right)
        energyFast += (energy - energyFast) * energyShort
        energySlow += (energy - energySlow) * energyLong
        val voiceIn = splitter.vocal
        val v = abs(voiceIn)
        vocalEnv += (v - vocalEnv) * if (v > vocalEnv) vocalAttack else vocalRelease

        if (control == 0) choreograph()
        control = (control + 1) and (CONTROL - 1)
        if (age < 1 shl 30) age++

        val live = mode == Suro4DMode.LIVE
        val voice = presence.process(voiceIn) * if (live) 1.0 else 1.15
        val inst = mode.sideGain * sideMult * (1.0 + 0.10 * bloom)

        vocal.render(voice, shadeCoeff)
        drums.render(splitter.drums, shadeCoeff)
        lowL.render(splitter.lowL * inst, shadeCoeff)
        lowR.render(splitter.lowR * inst, shadeCoeff)
        highL.render(splitter.highL * inst, shadeCoeff)
        highR.render(splitter.highR * inst, shadeCoeff)

        val bass = low * (1.0 + (if (live) 0.22 else 0.14) * punch) * mode.subGain * subMult
        var l = bass
        var r = bass
        for (source in stage) {
            l += source.outL
            r += source.outR
        }

        echoes.process(
            voice * 0.5 + splitter.lowL + splitter.highL * 0.7 + splitter.drums * 0.5,
            voice * 0.5 + splitter.lowR + splitter.highR * 0.7 + splitter.drums * 0.5,
        )
        l += echoes.outL * refMult
        r += echoes.outR * refMult

        val send =
            voice * 0.65 + splitter.drums * 0.45 +
                (splitter.lowL + splitter.lowR + splitter.highL + splitter.highR) * 0.6
        hall.process(send * (1.0 + 0.35 * bloom) * if (live) LIVE_HALL_DRIVE else THEATRE_HALL_DRIVE)
        // the hall steps back while the singer sings and blooms in the gaps
        val room = mode.reflectionMix * refMult * duck
        val hl = hall.outL * room
        val hr = hall.outR * room
        if (live) {
            rearL.render(hl * 0.6, shadeCoeff)
            rearR.render(hr * 0.6, shadeCoeff)
            l += hl * 0.65 + rearL.outL + rearR.outL
            r += hr * 0.65 + rearL.outR + rearR.outR
        } else {
            l += hl
            r += hr
        }
        mixL = l
        mixR = r
    }

    /** Runs every CONTROL samples: moves every layer. All multiples of theta are whole numbers. */
    private fun choreograph() {
        bpm = splitter.bpm
        val tempo = if (bpm > 0) bpm else 110.0
        val dt = CONTROL.toDouble() / sr
        val live = mode == Suro4DMode.LIVE
        // whole bars: about 14 s per orbit (Theatre), 18 s per sway (Live)
        val beats = (((if (live) 18.0 else 10.0) * tempo / 240.0).roundToInt() * 4).coerceAtLeast(4)
        if (moving) theta = (theta + 2.0 * PI * dt * speed / (beats * 60.0 / tempo)) % (2.0 * PI)

        // "drop" detector: the stage opens up when the song suddenly gets bigger
        val ratio = sqrt((energyFast + 1e-6) / (energySlow + 1e-6))
        val target = if (age > 4 * sr) ((ratio - 1.08) * 2.5).coerceIn(0.0, 1.0) else 0.0
        bloom += (target - bloom) * (dt / if (target > bloom) 0.5 else 2.0)

        val singing = (vocalEnv / (sqrt(energyFast) + 1e-4)).coerceIn(0.0, 1.0)
        duck += (1.0 - 0.40 * singing - duck) * (dt / 0.15)

        val one = sin(theta)
        val two = sin(2.0 * theta)
        if (live) {
            val s = mode.orbitScale * one * depth
            aim(vocal, 0.35 * s, 10.0, 1.15)
            aim(drums, -0.45 * s, 0.0, 1.22 - 0.14 * punch)
            aim(lowL, -55.0 + s, 8.0 * two, 1.12 + 0.16 * cos(theta))
            aim(lowR, 55.0 + s, -8.0 * two, 1.12 - 0.16 * cos(theta))
            val wide = 1.4 * mode.orbitScale * depth
            aim(highL, -90.0 + wide * sin(2.0 * theta + 0.6), 28.0 + 16.0 * one + 15.0 * bloom, 1.08)
            aim(highR, 90.0 + wide * sin(2.0 * theta + 2.4), 28.0 - 16.0 * one + 15.0 * bloom, 1.08)
            aim(rearL, -128.0, 12.0, 1.0)
            aim(rearR, 128.0, 12.0, 1.0)
        } else {
            val deg = theta * DEG
            aim(vocal, deg, 6.0 + 10.0 * two, 0.90 - 0.08 * max(0.0, cos(theta)))
            aim(drums, deg + 20.0 * two * depth, 10.0 + 14.0 * max(0.0, cos(theta)), 0.98 - 0.14 * punch)
            aim(lowL, deg - 32.0, 10.0 * one + 8.0 * bloom, 1.00 - 0.08 * punch)
            aim(lowR, deg + 32.0, -10.0 * one + 8.0 * bloom, 1.00 - 0.08 * punch)
            aim(highL, deg - 55.0, 24.0 + 22.0 * two + 14.0 * bloom, 0.96)
            aim(highR, deg + 55.0, 24.0 - 22.0 * two + 14.0 * bloom, 0.96)
        }
        for (source in allSources) source.glide()
    }

    private fun aim(source: Source, azimuth: Double, elevation: Double, distance: Double) {
        var az = azimuth % 360.0
        if (az < 0) az += 360.0
        val el = elevation.coerceIn(-30.0, 90.0)
        if (abs(az - source.aimedAz) > 1.0 || abs(el - source.aimedEl) > 1.0) {
            interpolate(az, el, source)
            source.aimedAz = az
            source.aimedEl = el
        }
        val lateral = sin(az / DEG) * cos(el / DEG)
        val front = cos(az / DEG)
        val level = 1.0 / distance.coerceIn(0.8, 1.45).pow(0.6)
        val pan = if (mode == Suro4DMode.THEATRE) 0.58 else 0.18
        source.gainL = level * (1.0 - pan * depth * lateral)
        source.gainR = level * (1.0 + pan * depth * lateral)
        // air damping behind the head
        source.shade = if (front < 0) -front * (if (mode == Suro4DMode.THEATRE) 0.62 else 0.45) * depth else 0.0
    }

    /** Bilinear interpolation of the four nearest measured directions. */
    private fun interpolate(azimuth: Double, elevation: Double, source: Source) {
        var az = azimuth
        val mirrored = az > 180.0
        if (mirrored) az = 360.0 - az
        val a = (az / SuroHrtfData.AZ_STEP).coerceIn(0.0, SuroHrtfData.AZ_COUNT - 1.0)
        val e = ((elevation - SuroHrtfData.EL_MIN) / SuroHrtfData.EL_STEP).coerceIn(0.0, SuroHrtfData.EL_COUNT - 1.0)
        val a0 = min(a.toInt(), SuroHrtfData.AZ_COUNT - 2)
        val e0 = min(e.toInt(), SuroHrtfData.EL_COUNT - 2)
        val fa = a - a0
        val fe = e - e0

        val toLeft = if (mirrored) source.targetR else source.targetL
        val toRight = if (mirrored) source.targetL else source.targetR
        toLeft.fill(0.0)
        toRight.fill(0.0)
        var itdNear = 0.0
        var itdFar = 0.0
        for (de in 0..1) {
            for (da in 0..1) {
                val weight = (if (de == 0) 1.0 - fe else fe) * (if (da == 0) 1.0 - fa else fa)
                if (weight <= 0.0) continue
                val direction = (e0 + de) * SuroHrtfData.AZ_COUNT + a0 + da
                val baseL = direction * 2 * TAPS
                val baseR = baseL + TAPS
                for (n in 0 until TAPS) {
                    toLeft[n] += weight * table[baseL + n]
                    toRight[n] += weight * table[baseR + n]
                }
                itdNear += weight * SuroHrtfData.delays44[direction * 2]
                itdFar += weight * SuroHrtfData.delays44[direction * 2 + 1]
            }
        }
        val scale = delayScale * depth
        source.targetDelayL = (if (mirrored) itdFar else itdNear) * scale
        source.targetDelayR = (if (mirrored) itdNear else itdFar) * scale
    }

    // ---------------------------------------------------------------- building blocks

    /** Ring buffer with whole-sample taps and smooth fractional reads. */
    private class Line(minimum: Int) {
        private val buffer: DoubleArray
        private val mask: Int
        private var pos = 0

        init {
            var size = 4
            while (size < minimum + 4) size = size shl 1
            buffer = DoubleArray(size)
            mask = size - 1
        }

        fun clear() = buffer.fill(0.0)

        fun write(x: Double) {
            pos = (pos + 1) and mask
            buffer[pos] = x
        }

        fun tap(delay: Int) = buffer[(pos - delay) and mask]

        /** Catmull-Rom; [delay] must be at least 1. */
        fun read(delay: Double): Double {
            val whole = delay.toInt()
            val t = delay - whole
            val p0 = buffer[(pos - whole + 1) and mask]
            val p1 = buffer[(pos - whole) and mask]
            val p2 = buffer[(pos - whole - 1) and mask]
            val p3 = buffer[(pos - whole - 2) and mask]
            return p1 + 0.5 * t * (p2 - p0 + t * (2 * p0 - 5 * p1 + 4 * p2 - p3 + t * (3 * (p1 - p2) + p3 - p0)))
        }
    }

    /** One layer placed in 3D: air damping, ear delays, then the two HRTF filters. */
    private class Source {
        val targetL = DoubleArray(TAPS)
        val targetR = DoubleArray(TAPS)
        private val coefL = DoubleArray(TAPS)
        private val coefR = DoubleArray(TAPS)
        var targetDelayL = 0.0
        var targetDelayR = 0.0
        var gainL = 1.0
        var gainR = 1.0
        var shade = 0.0
        var aimedAz = -999.0
        var aimedEl = -999.0
        var outL = 0.0
        var outR = 0.0

        private var delayL = 0.0
        private var delayR = 0.0
        private var smoothL = 1.0
        private var smoothR = 1.0
        private var smoothShade = 0.0
        private var low = 0.0
        private var line = Line(8)
        private var stride = 1
        private var size = TAPS
        private var histL = DoubleArray(TAPS * 2)
        private var histR = DoubleArray(TAPS * 2)
        private var histPos = 0
        private var fresh = true

        fun allocate(stride: Int, maxDelay: Int) {
            this.stride = stride
            size = TAPS * stride
            histL = DoubleArray(size * 2)
            histR = DoubleArray(size * 2)
            histPos = 0
            line = Line(maxDelay)
        }

        fun clear() {
            line.clear()
            histL.fill(0.0)
            histR.fill(0.0)
            histPos = 0
            low = 0.0
            outL = 0.0
            outR = 0.0
            aimedAz = -999.0
            aimedEl = -999.0
            fresh = true
        }

        /** Slides the filters towards the newest direction, so movement never clicks. */
        fun glide() {
            for (n in 0 until TAPS) {
                coefL[n] += (targetL[n] - coefL[n]) * 0.2
                coefR[n] += (targetR[n] - coefR[n]) * 0.2
            }
        }

        fun render(input: Double, shadeCoeff: Double) {
            if (fresh) {
                targetL.copyInto(coefL)
                targetR.copyInto(coefR)
                delayL = targetDelayL
                delayR = targetDelayR
                smoothL = gainL
                smoothR = gainR
                smoothShade = shade
                fresh = false
            }
            delayL += (targetDelayL - delayL) * 0.004
            delayR += (targetDelayR - delayR) * 0.004
            smoothL += (gainL - smoothL) * 0.002
            smoothR += (gainR - smoothR) * 0.002
            smoothShade += (shade - smoothShade) * 0.002

            low += (input - low) * shadeCoeff
            line.write(input + (low - input) * smoothShade)
            histPos = if (histPos == 0) size - 1 else histPos - 1
            val xl = line.read(delayL + 1.0)
            val xr = line.read(delayR + 1.0)
            histL[histPos] = xl
            histL[histPos + size] = xl
            histR[histPos] = xr
            histR[histPos + size] = xr
            outL = fir(coefL, histL, histPos, stride) * smoothL
            outR = fir(coefR, histR, histPos, stride) * smoothR
        }
    }

    private class Biquad {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var z1 = 0.0
        private var z2 = 0.0

        fun clear() {
            z1 = 0.0
            z2 = 0.0
        }

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        private fun set(n0: Double, n1: Double, n2: Double, d0: Double, d1: Double, d2: Double) {
            b0 = n0 / d0
            b1 = n1 / d0
            b2 = n2 / d0
            a1 = d1 / d0
            a2 = d2 / d0
        }

        fun peak(fs: Double, hz: Double, q: Double, db: Double) {
            val a = 10.0.pow(db / 40.0)
            val w = 2.0 * PI * min(hz, fs * 0.45) / fs
            val alpha = sin(w) / (2.0 * q)
            set(1 + alpha * a, -2 * cos(w), 1 - alpha * a, 1 + alpha / a, -2 * cos(w), 1 - alpha / a)
        }

        fun highShelf(fs: Double, hz: Double, db: Double) {
            val a = 10.0.pow(db / 40.0)
            val w = 2.0 * PI * min(hz, fs * 0.45) / fs
            val c = cos(w)
            val k = 2.0 * sqrt(a) * sin(w) / sqrt(2.0)
            set(
                a * ((a + 1) + (a - 1) * c + k),
                -2 * a * ((a - 1) + (a + 1) * c),
                a * ((a + 1) + (a - 1) * c - k),
                (a + 1) - (a - 1) * c + k,
                2 * ((a - 1) - (a + 1) * c),
                (a + 1) - (a - 1) * c - k,
            )
        }

        fun highPass(fs: Double, hz: Double) {
            val w = 2.0 * PI * min(hz, fs * 0.45) / fs
            val c = cos(w)
            val alpha = sin(w) / sqrt(2.0)
            set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
        }
    }

    /** Pre-delay, three diffusers and an 8-line modulated feedback network. */
    private class Hall {
        var outL = 0.0
        var outR = 0.0
        private var rate = 48000
        private var lines = Array(8) { DoubleArray(4) }
        private val masks = IntArray(8)
        private val length = DoubleArray(8)
        private val gain = DoubleArray(8)
        private val damped = DoubleArray(8)
        private val v = DoubleArray(8)
        private var diffusers = Array(3) { DoubleArray(1) }
        private val diffuserPos = IntArray(3)
        private var pre = Line(4)
        private var preSamples = 1
        private val highPass = Biquad()
        private var damp = 0.5
        private var norm = 0.2
        private var clock = 0
        private var lfo = 0.0
        private var lfoStep = 0.0
        private var swing = 0.0

        fun configure(rate: Int) {
            this.rate = rate
            lines =
                Array(8) {
                    var size = 4
                    while (size < (LINE_MS[it] * 1.5 * 0.001 * rate).toInt() + 64) size = size shl 1
                    masks[it] = size - 1
                    DoubleArray(size)
                }
            diffusers = Array(3) { DoubleArray((DIFFUSER_MS[it] * 0.001 * rate).toInt().coerceAtLeast(2)) }
            pre = Line((0.07 * rate).toInt())
            lfoStep = 0.7 / rate
            swing = 0.00022 * rate
        }

        fun setup(rt60: Double, preDelayMs: Double, scale: Double, dampHz: Double, highPassHz: Double) {
            var mean = 0.0
            for (i in 0 until 8) {
                length[i] = max(8.0 + swing, (LINE_MS[i] * scale * 0.001 * rate).toInt().toDouble())
                gain[i] = 10.0.pow(-3.0 * length[i] / (rt60 * rate))
                mean += gain[i] * gain[i] / 8.0
            }
            // preDelayMs = when the tail is first heard, so take off the shortest line's own delay
            preSamples = (preDelayMs * 0.001 * rate - length[0] + swing).toInt().coerceAtLeast(1)
            damp = 1.0 - exp(-2.0 * PI * min(dampHz, rate * 0.45) / rate)
            highPass.highPass(rate.toDouble(), highPassHz)
            norm = sqrt(1.0 - mean) / 2.83
        }

        fun clear() {
            lines.forEach { it.fill(0.0) }
            diffusers.forEach { it.fill(0.0) }
            diffuserPos.fill(0)
            damped.fill(0.0)
            pre.clear()
            highPass.clear()
            clock = 0
            lfo = 0.0
            outL = 0.0
            outR = 0.0
        }

        fun process(input: Double) {
            pre.write(highPass.process(input))
            var x = pre.tap(preSamples)
            for (i in 0 until 3) {
                val buffer = diffusers[i]
                val p = diffuserPos[i]
                val y = buffer[p] - 0.6 * x
                buffer[p] = x + 0.6 * y
                diffuserPos[i] = if (p + 1 >= buffer.size) 0 else p + 1
                x = y
            }

            lfo += lfoStep
            if (lfo >= 1.0) lfo -= 1.0
            val wave = 4.0 * abs(lfo - 0.5) - 1.0
            clock++
            var total = 0.0
            for (i in 0 until 8) {
                // every second line moves a little: a lush tail without metallic ringing
                val d = if (i and 1 == 0) length[i] + swing * (if (i and 2 == 0) wave else -wave) else length[i]
                val whole = d.toInt()
                val a = lines[i][(clock - whole) and masks[i]]
                val b = lines[i][(clock - whole - 1) and masks[i]]
                v[i] = a + (b - a) * (d - whole)
                total += v[i]
            }
            for (i in 0 until 8) {
                damped[i] += (v[i] - 0.25 * total - damped[i]) * damp
                lines[i][clock and masks[i]] = x + damped[i] * gain[i] + 1e-20
            }
            outL = (v[0] - v[1] + v[2] - v[3] + v[4] - v[5] + v[6] - v[7]) * norm
            outR = (v[0] + v[1] - v[2] - v[3] + v[4] + v[5] - v[6] - v[7]) * norm
        }
    }

    /** Sparse wall bounces. Each row: delay ms, source (0 left, 1 right), gain to left, gain to right. */
    private class Echoes {
        var outL = 0.0
        var outR = 0.0
        private var rate = 48000
        private var left = Line(4)
        private var right = Line(4)
        private var set = STUDIO_ECHOES
        private val delay = IntArray(8)
        private val low = DoubleArray(8)
        private var damp = 0.5

        fun configure(rate: Int) {
            this.rate = rate
            left = Line((0.14 * rate).toInt())
            right = Line((0.14 * rate).toInt())
        }

        fun use(rows: Array<DoubleArray>, dampHz: Double) {
            set = rows
            for (i in rows.indices) delay[i] = (rows[i][0] * 0.001 * rate).toInt().coerceAtLeast(1)
            damp = 1.0 - exp(-2.0 * PI * min(dampHz, rate * 0.45) / rate)
        }

        fun clear() {
            left.clear()
            right.clear()
            low.fill(0.0)
            outL = 0.0
            outR = 0.0
        }

        fun process(l: Double, r: Double) {
            left.write(l)
            right.write(r)
            var a = 0.0
            var b = 0.0
            for (i in set.indices) {
                val row = set[i]
                val x = if (row[1] == 0.0) left.tap(delay[i]) else right.tap(delay[i])
                low[i] += (x - low[i]) * damp
                a += low[i] * row[2]
                b += low[i] * row[3]
            }
            outL = a
            outR = b
        }
    }

    /**
     * True look-ahead limiter (4 ms, stereo-linked). The gain is already down when the peak arrives,
     * so there is no hard clipping and no crackle.
     */
    private class Limiter {
        var size = 8
            private set
        var outL = 0.0
        var outR = 0.0
        var gain = 1.0
            private set
        private var delayL = DoubleArray(8)
        private var delayR = DoubleArray(8)
        private var window = DoubleArray(8)
        private var queueValue = DoubleArray(8)
        private var queueTime = IntArray(8)
        private var head = 0
        private var count = 0
        private var time = 0
        private var pos = 0
        private var sum = 8.0
        private var held = 1.0
        private var release = 0.001

        fun configure(rate: Int) {
            size = (0.004 * rate).toInt().coerceAtLeast(8)
            delayL = DoubleArray(size)
            delayR = DoubleArray(size)
            window = DoubleArray(size)
            queueValue = DoubleArray(size)
            queueTime = IntArray(size)
            release = 1.0 - exp(-1.0 / (0.180 * rate))
        }

        fun clear() {
            delayL.fill(0.0)
            delayR.fill(0.0)
            window.fill(1.0)
            sum = size.toDouble()
            head = 0
            count = 0
            time = 0
            pos = 0
            held = 1.0
            gain = 1.0
            outL = 0.0
            outR = 0.0
        }

        fun process(l: Double, r: Double) {
            val peak = max(abs(l), abs(r))
            val need = if (peak > CEILING) CEILING / peak else 1.0
            // lowest gain needed anywhere in the look-ahead window
            if (count > 0 && time - queueTime[head] >= size) {
                head = (head + 1) % size
                count--
            }
            while (count > 0 && queueValue[(head + count - 1) % size] >= need) count--
            val tail = (head + count) % size
            queueValue[tail] = need
            queueTime[tail] = time
            count++
            time++
            val lowest = queueValue[head]
            held = if (lowest < held) lowest else held + (lowest - held) * release

            sum += held - window[pos]
            window[pos] = held
            delayL[pos] = l
            delayR[pos] = r
            pos++
            if (pos == size) {
                pos = 0
                sum = 0.0
                for (g in window) sum += g
            }
            gain = sum / size
            outL = delayL[pos] * gain
            outR = delayR[pos] * gain
        }
    }

    /**
     * Short-time Fourier split into bass, voice, percussion and low/high instruments per side,
     * plus tempo detection. Latency = [size] samples.
     */
    private class Splitter {
        var size = 1024
            private set
        private var hop = 256
        private var half = 512
        private var mask = 1023
        private var onsetBins = 256

        var bass = 0.0
        var vocal = 0.0
        var drums = 0.0
        var lowL = 0.0
        var lowR = 0.0
        var highL = 0.0
        var highR = 0.0
        var bpm = 0.0

        private var window = DoubleArray(0)
        private var cosT = DoubleArray(0)
        private var sinT = DoubleArray(0)
        private var reversed = IntArray(0)
        private var lowWeight = DoubleArray(0)
        private var vocalWeight = DoubleArray(0)
        private var highWeight = DoubleArray(0)
        private var hitWeight = DoubleArray(0)
        private var speechWeight = DoubleArray(0)
        private var spread = DoubleArray(0)
        private var inL = DoubleArray(0)
        private var inR = DoubleArray(0)
        private var re = DoubleArray(0)
        private var im = DoubleArray(0)
        private var out = Array(LAYERS) { DoubleArray(0) }
        private var specRe = Array(LAYERS) { DoubleArray(0) }
        private var specIm = Array(LAYERS) { DoubleArray(0) }
        private var pll = DoubleArray(0)
        private var prr = DoubleArray(0)
        private var plr = DoubleArray(0)
        private var average = DoubleArray(0)
        private var last = DoubleArray(0)
        private var centre = DoubleArray(0)
        private var pos = 0
        private var count = 0

        private var frameRate = 187.5
        private var envelope = DoubleArray(0)
        private var centred = DoubleArray(0)
        private var scores = DoubleArray(0)
        private var envPos = 0
        private var envFill = 0
        private var sinceTempo = 0
        private var candidate = 0.0
        private var votes = 0

        private fun ramp(x: Double, from: Double, to: Double) = ((x - from) / (to - from)).coerceIn(0.0, 1.0)

        fun configure(rate: Int) {
            size = if (rate > 128_000) 4096 else if (rate > 64_000) 2048 else 1024
            hop = size / 4
            half = size / 2
            mask = size - 1
            val hz = rate.toDouble() / size
            onsetBins = min((12000.0 / hz).toInt(), half)
            window = DoubleArray(size) { sin(PI * it / size) }
            cosT = DoubleArray(half) { cos(-2.0 * PI * it / size) }
            sinT = DoubleArray(half) { sin(-2.0 * PI * it / size) }
            reversed =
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
            val bins = half + 1
            lowWeight = DoubleArray(bins) { 1.0 - ramp(it * hz, 90.0, 140.0) }
            vocalWeight = DoubleArray(bins) { ramp(it * hz, 120.0, 230.0) * (1.0 - 0.65 * ramp(it * hz, 5000.0, 10000.0)) }
            highWeight = DoubleArray(bins) { ramp(it * hz, 1400.0, 2600.0) }
            hitWeight = DoubleArray(bins) { ramp(it * hz, 150.0, 1200.0) }
            speechWeight = DoubleArray(bins) { ramp(it * hz, 250.0, 400.0) * (1.0 - ramp(it * hz, 5000.0, 7000.0)) }
            spread = DoubleArray(bins) { 0.5 + 0.5 * cos(2.0 * PI * log2(max(it * hz, 100.0) / 200.0)) }
            inL = DoubleArray(size)
            inR = DoubleArray(size)
            re = DoubleArray(size)
            im = DoubleArray(size)
            out = Array(LAYERS) { DoubleArray(size) }
            specRe = Array(LAYERS) { DoubleArray(bins) }
            specIm = Array(LAYERS) { DoubleArray(bins) }
            pll = DoubleArray(bins)
            prr = DoubleArray(bins)
            plr = DoubleArray(bins)
            average = DoubleArray(bins)
            last = DoubleArray(bins)
            centre = DoubleArray(bins)
            frameRate = rate.toDouble() / hop
            envelope = DoubleArray((frameRate * 8).toInt())
            centred = DoubleArray(envelope.size)
            scores = DoubleArray((frameRate * 60 / 70).toInt() + 3)
        }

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
            vocal = 0.0
            drums = 0.0
            lowL = 0.0
            lowR = 0.0
            highL = 0.0
            highR = 0.0
        }

        fun push(left: Double, right: Double) {
            inL[pos] = left
            inR[pos] = right
            bass = out[0][pos]
            vocal = out[1][pos]
            drums = out[2][pos]
            lowL = out[3][pos]
            lowR = out[4][pos]
            highL = out[5][pos]
            highR = out[6][pos]
            for (layer in out) layer[pos] = 0.0
            pos = (pos + 1) and mask
            if (++count == hop) {
                count = 0
                frame()
            }
        }

        private fun put(layer: Int, k: Int, real: Double, imaginary: Double) {
            specRe[layer][k] = real
            specIm[layer][k] = imaginary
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

                // same in both channels = centre (usually the voice)
                pll[k] = 0.7 * pll[k] + 0.3 * (lr * lr + li * li)
                prr[k] = 0.7 * prr[k] + 0.3 * (rr * rr + ri * ri)
                plr[k] = 0.7 * plr[k] + 0.3 * (lr * rr + li * ri)
                val alike = (2.0 * plr[k] / (pll[k] + prr[k] + 1e-12)).coerceIn(0.0, 1.0)
                val square = alike * alike
                centre[k] += (((square * square - 0.15) / 0.7).coerceIn(0.0, 1.0) - centre[k]) * 0.35
                val c = centre[k]

                // sudden energy = a drum hit
                val mag = sqrt(lr * lr + li * li) + sqrt(rr * rr + ri * ri)
                if (k < onsetBins) {
                    val loud = ln(1.0 + 10.0 * mag)
                    onset += max(0.0, loud - last[k])
                    last[k] = loud
                }
                val sudden = ((mag - 1.8 * average[k]) / (mag + 1e-9) * 2.0).coerceIn(0.0, 1.0)
                average[k] = 0.85 * average[k] + 0.15 * mag
                // consonants of a centred singer stay with the singer
                val p = sudden * hitWeight[k] * (1.0 - 0.7 * c * speechWeight[k])

                val low = lowWeight[k]
                val up = 1.0 - low
                val midRe = 0.5 * (lr + rr)
                val midIm = 0.5 * (li + ri)
                val hitRe = p * up * midRe
                val hitIm = p * up * midIm
                val tonalRe = up * midRe - hitRe
                val tonalIm = up * midIm - hitIm
                val voice = c * vocalWeight[k]
                // centred instruments outside the voice band are shared out between the two sides
                val other = c * (1.0 - vocalWeight[k])
                val toLeft = 2.0 * spread[k] * other - c
                val toRight = 2.0 * (1.0 - spread[k]) * other - c
                val restLre = up * lr - hitRe + toLeft * tonalRe
                val restLim = up * li - hitIm + toLeft * tonalIm
                val restRre = up * rr - hitRe + toRight * tonalRe
                val restRim = up * ri - hitIm + toRight * tonalIm
                val h = highWeight[k]

                put(0, k, low * midRe, low * midIm)
                put(1, k, voice * tonalRe, voice * tonalIm)
                put(2, k, hitRe, hitIm)
                put(3, k, (1 - h) * restLre, (1 - h) * restLim)
                put(4, k, (1 - h) * restRre, (1 - h) * restRim)
                put(5, k, h * restLre, h * restLim)
                put(6, k, h * restRre, h * restRim)
            }
            synthesise(0, 1)
            synthesise(2, -1)
            synthesise(3, 4)
            synthesise(5, 6)
            tempo(onset)
        }

        /** Two real layers share one inverse FFT. */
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
                im[k] = -y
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

        private fun match(lag: Int, n: Int): Double {
            var total = 0.0
            for (i in lag until n) total += centred[i] * centred[i - lag]
            return total / (n - lag)
        }

        /** Autocorrelation of the onset curve over the last 8 seconds, once a second. */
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
            for (i in 0 until n) centred[i] = envelope[(start + i) % envelope.size] - mean
            val shortest = (frameRate * 60 / 180).toInt()
            val longest = (frameRate * 60 / 70).toInt() + 1
            var best = 0
            for (lag in shortest..longest) {
                val beats = 60 * frameRate / lag
                val preference = exp(-0.5 * (ln(beats / 110.0) / 0.45).pow(2))
                scores[lag] = (match(lag, n) + 0.5 * match(lag * 2, n)) * preference
                if (scores[lag] > 0 && (best == 0 || scores[lag] > scores[best])) best = lag
            }
            if (best <= shortest || best >= longest) return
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
        const val TAPS = 64
        const val FADE = 12
        const val LAYERS = 7
        const val CONTROL = 32
        const val CEILING = 0.94
        const val DEG = 180.0 / PI

        // overall level per mode: leaves headroom so loud songs are not squashed
        // the hall input is mono, high-passed and without bass, so it needs extra drive
        const val THEATRE_HALL_DRIVE = 4.2
        const val LIVE_HALL_DRIVE = 3.7

        const val MASTER_STUDIO = 0.72
        const val MASTER_THEATRE = 0.56
        const val MASTER_LIVE = 0.51

        val LINE_MS = doubleArrayOf(29.7, 37.1, 41.1, 43.7, 47.9, 53.3, 59.3, 67.1)
        val DIFFUSER_MS = doubleArrayOf(4.7, 8.3, 12.9)

        val STUDIO_ECHOES =
            arrayOf(
                doubleArrayOf(8.3, 0.0, 0.11, 0.03),
                doubleArrayOf(11.7, 1.0, 0.03, 0.11),
                doubleArrayOf(14.9, 0.0, 0.02, 0.08),
                doubleArrayOf(17.6, 1.0, 0.08, 0.02),
            )
        val THEATRE_ECHOES =
            arrayOf(
                doubleArrayOf(13.1, 0.0, 0.09, 0.02),
                doubleArrayOf(19.7, 1.0, 0.02, 0.09),
                doubleArrayOf(27.3, 0.0, 0.02, 0.07),
                doubleArrayOf(34.9, 1.0, 0.07, 0.02),
                doubleArrayOf(43.0, 0.0, 0.04, 0.03),
            )
        val LIVE_ECHOES =
            arrayOf(
                doubleArrayOf(23.0, 0.0, 0.06, 0.01),
                doubleArrayOf(31.0, 1.0, 0.01, 0.06),
                doubleArrayOf(67.0, 0.0, 0.02, 0.09),
                doubleArrayOf(83.0, 1.0, 0.09, 0.02),
                doubleArrayOf(109.0, 0.0, 0.06, 0.04),
                doubleArrayOf(127.0, 1.0, 0.04, 0.06),
            )

        /** FIR over every [step]-th sample (step > 1 for hi-res audio: same CPU per sample). */
        fun fir(filter: DoubleArray, history: DoubleArray, offset: Int, step: Int): Double {
            var a = 0.0
            var b = 0.0
            var c = 0.0
            var d = 0.0
            var n = 0
            var h = offset
            while (n < TAPS) {
                a += filter[n] * history[h]
                b += filter[n + 1] * history[h + step]
                c += filter[n + 2] * history[h + 2 * step]
                d += filter[n + 3] * history[h + 3 * step]
                n += 4
                h += 4 * step
            }
            return a + b + c + d
        }
    }
}
