package com.metrolist.shared.equalizer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Shared instance used by Suro4DAudioEngine (one audio thread at a time). */
internal val SuroSpatial16D = Suro16DSpatializer()

/**
 * Headphone binaural "16D". Pure Kotlin, no allocations while processing.
 *
 * Bass below 130 Hz stays centred with a beat punch. Everything above orbits the head:
 * spherical-head time delay (ITD), head-shadow filtering, extra level panning,
 * front/back and up/down tone cues, plus early reflections and a small room.
 */
class Suro16DSpatializer {
    var isActive = false
        private set
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    private var sr = 0
    private var arena = false
    private var depth = 1.0
    private var step = 0.0
    private var phase = 0.0
    private var elevPhase = 0.0
    private var countdown = 0
    private var fade = 0.0
    private var fadeStep = 0.0

    // Linkwitz-Riley 4th-order crossover (two Butterworth stages per band)
    private val lowL = Array(2) { Biquad() }
    private val lowR = Array(2) { Biquad() }
    private val highL = Array(2) { Biquad() }
    private val highR = Array(2) { Biquad() }

    // 0 = vocals/centre, 1 and 2 = stereo detail on both sides of it
    private val sources = Array(3) { Source() }
    private val offsets = doubleArrayOf(0.0, -70.0 * PI / 180.0, 70.0 * PI / 180.0)

    private var headK = 0.0
    private var headA1 = 0.0
    private var airA = 0.0
    private var dampA = 0.0

    private var fast = 0.0
    private var slow = 0.0
    private var punch = 1.0
    private var fastAtk = 0.0
    private var fastRel = 0.0
    private var slowAtk = 0.0
    private var slowRel = 0.0
    private var punchA = 0.0

    private val erL = Ring()
    private val erR = Ring()
    private var er1 = 0
    private var er2 = 0

    private var fdn = Array(4) { DoubleArray(1) }
    private val fdnPos = IntArray(4)
    private val fdnGain = DoubleArray(4)
    private val fdnLp = DoubleArray(4)
    private var wet = 0.14

    private var limit = 1.0
    private var limitRel = 0.0

    fun prepare(
        sampleRate: Int,
        active: Boolean,
        arena: Boolean,
        orbitEnabled: Boolean,
        orbitSpeedHz: Double,
        orbitDepth: Double,
    ) {
        if (!active || sampleRate <= 0) {
            isActive = false
            return
        }
        val restart = !isActive || sampleRate != sr || arena != this.arena
        sr = sampleRate
        this.arena = arena
        // Floor keeps the effect obvious even if an old remote config still sends 0.42
        depth = (orbitDepth / 0.85).coerceIn(0.7, 1.0)
        step = if (orbitEnabled) 2.0 * PI * orbitSpeedHz.coerceIn(0.08, 0.25) / sampleRate else 0.0
        if (!orbitEnabled) phase = 0.0
        if (restart) configure()
        isActive = true
    }

    private fun configure() {
        val rate = sr.toDouble()
        for (i in 0..1) {
            lowL[i].lowPass(130.0, rate)
            lowR[i].lowPass(130.0, rate)
            highL[i].highPass(130.0, rate)
            highR[i].highPass(130.0, rate)
        }
        headK = 2.0 * rate * HEAD_RADIUS / (2.0 * SPEED_OF_SOUND)
        headA1 = (1.0 - headK) / (1.0 + headK)
        airA = onePole(4500.0)
        dampA = onePole(5200.0)
        fastAtk = timeCoeff(0.002)
        fastRel = timeCoeff(0.080)
        slowAtk = timeCoeff(0.040)
        slowRel = timeCoeff(0.220)
        punchA = timeCoeff(0.004)
        limitRel = timeCoeff(0.120)
        fadeStep = 1.0 / (0.040 * rate)

        sources.forEach { it.reset(rate) }
        erL.reset((0.030 * rate).toInt())
        erR.reset((0.030 * rate).toInt())
        er1 = (0.0119 * rate).toInt()
        er2 = (0.0193 * rate).toInt()

        val millis = if (arena) doubleArrayOf(43.1, 53.3, 61.7, 71.9) else doubleArrayOf(29.7, 37.1, 41.1, 43.7)
        val rt60 = if (arena) 1.7 else 0.95
        for (i in 0..3) {
            val n = (millis[i] * 0.001 * rate).toInt().coerceAtLeast(2)
            fdn[i] = DoubleArray(n)
            fdnPos[i] = 0
            fdnLp[i] = 0.0
            fdnGain[i] = 10.0.pow(-3.0 * n / (rt60 * rate))
        }
        wet = if (arena) 0.17 else 0.11

        fast = 0.0
        slow = 0.0
        punch = 1.0
        limit = 1.0
        fade = 0.0
        phase = 0.0
        elevPhase = 0.0
        updateTargets(snap = true)
        countdown = CONTROL
    }

    private fun updateTargets(snap: Boolean) {
        for (s in 0 until 3) {
            val src = sources[s]
            val az = phase + offsets[s]
            val lateral = sin(az)
            src.frontTarget = cos(az) * depth
            src.notch.peaking(8000.0 + 2200.0 * sin(elevPhase + offsets[s]), sr.toDouble(), 2.0, -6.0 * depth)
            for (e in 0..1) {
                val side = if (e == 0) -1.0 else 1.0
                val inc = acos(cos(az - side * EAR_ANGLE).coerceIn(-1.0, 1.0))
                val path = if (inc < PI / 2) 1.0 - cos(inc) else 1.0 + inc - PI / 2
                val ear = src.ears[e]
                ear.delayTarget = depth * path * HEAD_RADIUS / SPEED_OF_SOUND * sr
                var alpha = ((1.05 + 0.95 * cos(inc / SHADOW_ANGLE * PI)) * 1.3).coerceIn(0.15, 2.0)
                alpha = 1.0 + depth * (alpha - 1.0)
                ear.b0Target = (1.0 + alpha * headK) / (1.0 + headK)
                ear.b1Target = (1.0 - alpha * headK) / (1.0 + headK)
                ear.gainTarget = sin((1.0 + side * lateral * 0.68 * depth) * PI / 4) * SQRT2
            }
            src.ramp(snap)
        }
    }

    fun process(left: Double, right: Double) {
        val bl = lowL[1].process(lowL[0].process(left))
        val br = lowR[1].process(lowR[0].process(right))
        val hl = highL[1].process(highL[0].process(left))
        val hr = highR[1].process(highR[0].process(right))

        // Beat punch: lift only the attack of kicks, bass never moves
        var bass = (bl + br) * 0.5
        val mag = abs(bass)
        fast += (mag - fast) * if (mag > fast) fastAtk else fastRel
        slow += (mag - slow) * if (mag > slow) slowAtk else slowRel
        val hit = ((fast - slow) / (slow + 0.02)).coerceIn(0.0, 1.0)
        punch += (1.0 + 0.45 * hit - punch) * punchA
        bass *= punch * 1.08

        phase += step
        if (phase > 2.0 * PI) phase -= 2.0 * PI
        elevPhase += step * 0.5
        if (elevPhase > 2.0 * PI) elevPhase -= 2.0 * PI
        if (--countdown <= 0) {
            updateTargets(snap = false)
            countdown = CONTROL
        }

        val mid = (hl + hr) * 0.5
        val sideSignal = (hl - hr) * 0.5 * 0.85
        var l = 0.0
        var r = 0.0
        var rear = 0.0
        for (s in 0 until 3) {
            val src = sources[s]
            var x = src.notch.process(if (s == 0) mid else if (s == 1) sideSignal else -sideSignal)
            src.front += src.frontStep
            val front = src.front
            src.airLp += (x - src.airLp) * airA
            val treble = x - src.airLp
            x += treble * if (front > 0) 0.18 * front else 0.6 * front
            x *= 1.0 + 0.18 * if (front < 0) front else 0.0
            if (s == 0) rear = max(0.0, -front)
            src.line.write(x)
            for (e in 0..1) {
                val ear = src.ears[e]
                ear.delay += ear.delayStep
                ear.b0 += ear.b0Step
                ear.b1 += ear.b1Step
                ear.gain += ear.gainStep
                val input = src.line.readFractional(ear.delay)
                val y = ear.b0 * input + ear.b1 * ear.x1 - headA1 * ear.y1
                ear.x1 = input
                ear.y1 = y
                if (e == 0) l += y * ear.gain else r += y * ear.gain
            }
        }

        erL.write(l)
        erR.write(r)
        val earlyL = erR.read(er1) * 0.11 + erL.read(er2) * 0.07
        val earlyR = erL.read(er1) * 0.11 + erR.read(er2) * 0.07

        val d0 = fdn[0][fdnPos[0]]
        val d1 = fdn[1][fdnPos[1]]
        val d2 = fdn[2][fdnPos[2]]
        val d3 = fdn[3][fdnPos[3]]
        feed(0, 0.5 * (d0 + d1 + d2 + d3), l * 0.5)
        feed(1, 0.5 * (d0 - d1 + d2 - d3), r * 0.5)
        feed(2, 0.5 * (d0 + d1 - d2 - d3), l * 0.5)
        feed(3, 0.5 * (d0 - d1 - d2 + d3), r * 0.5)
        val room = wet * (1.0 + 0.6 * rear)

        var outL = bass + l + earlyL + (d0 + d2) * room
        var outR = bass + r + earlyR + (d1 + d3) * room

        // Peak limiter so loud masters never crackle
        val peak = max(abs(outL), abs(outR)) * 0.92
        val needed = if (peak > CEILING) CEILING / peak else 1.0
        limit = if (needed < limit) needed else limit + (needed - limit) * limitRel
        outL *= 0.92 * limit
        outR *= 0.92 * limit

        if (fade < 1.0) {
            fade = (fade + fadeStep).coerceAtMost(1.0)
            outL = left + (outL - left) * fade
            outR = right + (outR - right) * fade
        }
        outLeft = outL
        outRight = outR
    }

    private fun feed(i: Int, mixed: Double, input: Double) {
        fdnLp[i] += (mixed - fdnLp[i]) * dampA
        fdn[i][fdnPos[i]] = input + fdnLp[i] * fdnGain[i]
        fdnPos[i] = if (fdnPos[i] + 1 >= fdn[i].size) 0 else fdnPos[i] + 1
    }

    private fun onePole(hz: Double) = 1.0 - kotlin.math.exp(-2.0 * PI * hz / sr)

    private fun timeCoeff(seconds: Double) = 1.0 - kotlin.math.exp(-1.0 / (seconds * sr))

    private class Ring {
        private var data = DoubleArray(2)
        private var mask = 1
        private var pos = 0

        fun reset(minSize: Int) {
            var size = 2
            while (size < minSize + 4) size = size shl 1
            data = DoubleArray(size)
            mask = size - 1
            pos = 0
        }

        fun write(x: Double) {
            pos = (pos + 1) and mask
            data[pos] = x
        }

        fun read(delay: Int): Double = data[(pos - delay) and mask]

        fun readFractional(delay: Double): Double {
            val whole = floor(delay).toInt()
            val frac = delay - whole
            return read(whole) * (1.0 - frac) + read(whole + 1) * frac
        }
    }

    private class Ear {
        var delay = 0.0
        var delayStep = 0.0
        var delayTarget = 0.0
        var b0 = 1.0
        var b0Step = 0.0
        var b0Target = 1.0
        var b1 = 0.0
        var b1Step = 0.0
        var b1Target = 0.0
        var gain = 1.0
        var gainStep = 0.0
        var gainTarget = 1.0
        var x1 = 0.0
        var y1 = 0.0
    }

    private class Source {
        val line = Ring()
        val notch = Biquad()
        val ears = Array(2) { Ear() }
        var front = 1.0
        var frontStep = 0.0
        var frontTarget = 1.0
        var airLp = 0.0

        fun reset(rate: Double) {
            line.reset((0.003 * rate).toInt())
            notch.clear()
            airLp = 0.0
            ears.forEach {
                it.x1 = 0.0
                it.y1 = 0.0
            }
        }

        fun ramp(snap: Boolean) {
            if (snap) {
                front = frontTarget
                frontStep = 0.0
                ears.forEach {
                    it.delay = it.delayTarget
                    it.b0 = it.b0Target
                    it.b1 = it.b1Target
                    it.gain = it.gainTarget
                    it.delayStep = 0.0
                    it.b0Step = 0.0
                    it.b1Step = 0.0
                    it.gainStep = 0.0
                }
                return
            }
            frontStep = (frontTarget - front) / CONTROL
            ears.forEach {
                it.delayStep = (it.delayTarget - it.delay) / CONTROL
                it.b0Step = (it.b0Target - it.b0) / CONTROL
                it.b1Step = (it.b1Target - it.b1) / CONTROL
                it.gainStep = (it.gainTarget - it.gain) / CONTROL
            }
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

        fun lowPass(hz: Double, rate: Double) {
            val w = 2.0 * PI * hz / rate
            val c = cos(w)
            val alpha = sin(w) / SQRT2
            set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alpha, -2 * c, 1 - alpha)
            clear()
        }

        fun highPass(hz: Double, rate: Double) {
            val w = 2.0 * PI * hz / rate
            val c = cos(w)
            val alpha = sin(w) / SQRT2
            set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
            clear()
        }

        fun peaking(hz: Double, rate: Double, q: Double, db: Double) {
            val w = 2.0 * PI * hz.coerceAtMost(rate * 0.45) / rate
            val c = cos(w)
            val alpha = sin(w) / (2 * q)
            val a = 10.0.pow(db / 40.0)
            set(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
        }

        private fun set(n0: Double, n1: Double, n2: Double, d0: Double, d1: Double, d2: Double) {
            b0 = n0 / d0
            b1 = n1 / d0
            b2 = n2 / d0
            a1 = d1 / d0
            a2 = d2 / d0
        }
    }

    private companion object {
        const val CONTROL = 32
        const val HEAD_RADIUS = 0.0875
        const val SPEED_OF_SOUND = 343.0
        const val SQRT2 = 1.4142135623730951
        const val CEILING = 0.89
        const val EAR_ANGLE = 100.0 * PI / 180.0
        const val SHADOW_ANGLE = 150.0 * PI / 180.0
    }
}
