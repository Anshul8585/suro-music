/*
 * Suro Music — 4D / 16D Ultra Audio DSP Engine (Pure KMP, v14.1.9)
 * Real Binaural ITD + Head-Shadow + 120 Hz Mono Sub Lock + 4-Tap Haas Hall + Smooth 360° Orbit.
 * Live-tunable via Layer 1 SuroRemoteConfig; zero Protected Core dependencies.
 */

package com.metrolist.shared.equalizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.config.SuroRemoteConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Compile-time fallback kill-switch (also controllable live via SuroRemoteConfig).
 */
const val SURO_4D_FEATURE_ENABLED: Boolean = true

enum class Suro4DMode(
    val id: String,
    val badge: String,
    val title: String,
    val subtitle: String,
    val stageTag: String,
    val sideGain: Double,
    val subGain: Double,
    val reflectionMix: Double,
    val airGain: Double,
    val crossfeed: Double,
    val orbitScale: Double,
) {
    OFF(
        id = "off",
        badge = "OFF",
        title = "Pure Studio Direct",
        subtitle = "Bit-perfect original signal with zero spatial processing",
        stageTag = "Original",
        sideGain = 1.0,
        subGain = 1.0,
        reflectionMix = 0.0,
        airGain = 0.0,
        crossfeed = 0.0,
        orbitScale = 0.0,
    ),
    STUDIO(
        id = "studio",
        badge = "4D",
        title = "4D Studio Warmth",
        subtitle = "Calm 360° orbit for vocals on a warm studio stage",
        stageTag = "4D • Orbit",
        sideGain = 1.15,
        subGain = 1.08,
        reflectionMix = 0.0,
        airGain = 0.10,
        crossfeed = 0.0,
        orbitScale = 0.0, // Rotation is done by Suro16DSpatializer
    ),
    THEATRE(
        id = "theatre",
        badge = "16D",
        title = "16D Ultra Theatre",
        subtitle = "Binaural 360° orbit with ITD head-shadow & lush hall depth",
        stageTag = "360° • Binaural",
        sideGain = 1.15,
        subGain = 1.08,
        reflectionMix = 0.0,
        airGain = 0.10,
        crossfeed = 0.0,
        orbitScale = 0.0, // Rotation is done by Suro16DSpatializer
    ),
    LIVE(
        id = "live",
        badge = "LIVE",
        title = "16D Live Arena",
        subtitle = "Deep concert-hall surround, punchy mono bass & gentle sway",
        stageTag = "Arena • Deep",
        sideGain = 1.25,
        subGain = 1.12,
        reflectionMix = 0.0,
        airGain = 0.10,
        crossfeed = 0.0,
        orbitScale = 0.0, // Rotation is done by Suro16DSpatializer
    ),
    ;

    val isEnabled: Boolean get() = this != OFF

    companion object {
        fun fromId(id: String?): Suro4DMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}

object Suro4DAudioState {
    private val _mode = MutableStateFlow(Suro4DMode.OFF)
    val mode: StateFlow<Suro4DMode> = _mode.asStateFlow()

    /**
     * Compose Snapshot state observed by EqualizerProfiles.configuration so Android/iOS
     * snapshotFlow listeners immediately exit hardware offload and activate DSP live.
     */
    var snapshotMode by mutableStateOf(Suro4DMode.OFF)
        private set

    private val isFeatureAllowed: Boolean
        get() = SURO_4D_FEATURE_ENABLED && SuroRemoteConfig.is16DAllowed

    val currentMode: Suro4DMode
        get() = if (isFeatureAllowed) _mode.value else Suro4DMode.OFF

    val isActive: Boolean
        get() = isFeatureAllowed && _mode.value != Suro4DMode.OFF

    fun setMode(mode: Suro4DMode) {
        val effective = if (isFeatureAllowed) mode else Suro4DMode.OFF
        _mode.value = effective
        snapshotMode = effective
    }

    fun cycleMode(): Suro4DMode {
        val next =
            when (currentMode) {
                Suro4DMode.OFF -> Suro4DMode.THEATRE
                Suro4DMode.THEATRE -> Suro4DMode.STUDIO
                Suro4DMode.STUDIO -> Suro4DMode.LIVE
                Suro4DMode.LIVE -> Suro4DMode.OFF
            }
        setMode(next)
        return next
    }
}

/**
 * Pure KMP 64-bit Binaural 4D/16D Psychoacoustic Spatializer:
 * 1. 120 Hz Mono Sub-Bass Crossover: keeps low-end punch tight & centered.
 * 2. Mid-Side Stereo Widener: expands soundstage width cleanly on >120 Hz.
 * 3. True Binaural 360° Orbit (16D & Live):
 *    - Interaural Time Difference (ITD, up to 0.45 ms fractional delay on far ear)
 *    - Interaural Level Difference (ILD) smooth equal-power pan
 *    - Head-Shadow Low-Pass Filter (~3.2 kHz on far/shadowed ear)
 * 4. 4-Tap Decorrelated Prime-Delay Haas Reflections (9.3, 17.3, 27.1, 41.3 ms) + 0.24 feedback.
 * 5. Silky 7.2 kHz Air Shelf + soft analog tanh guard + 35 ms click-free parameter ramp.
 */
class Suro4DAudioEngine {
    private var sampleRate: Int = 48000
    private val spatial16D = Suro16DSpatializer(); private var lastMode = Suro4DMode.OFF; private var prevOutL = 0.0; private var prevOutR = 0.0; private var popOffsetL = 0.0; private var popOffsetR = 0.0; private var pendingPopCapture = false
    private var delayBufferL: DoubleArray = DoubleArray(1)
    private var delayBufferR: DoubleArray = DoubleArray(1)
    private var itdBufferL: DoubleArray = DoubleArray(1)
    private var itdBufferR: DoubleArray = DoubleArray(1)
    private var delayMask: Int = 0
    private var itdMask: Int = 0
    private var writeIndex: Int = 0
    private var itdWriteIndex: Int = 0

    // Haas hall delay tap offsets in samples (prime ms: 9.3, 17.3, 27.1, 41.3)
    private var tap1L = 1
    private var tap2L = 1
    private var tap1R = 1
    private var tap2R = 1

    // Max ITD micro-delay in samples (~0.45 ms human head width)
    private var maxItdSamples = 20.0

    // 120 Hz low-pass crossover state (sub-bass separation)
    private var subAlpha = 0.015
    private var subLpL = 0.0
    private var subLpR = 0.0

    // Head-shadow low-pass (~3.2 kHz) for far-ear binaural realism
    private var shadowAlpha = 0.34
    private var shadowLpL = 0.0
    private var shadowLpR = 0.0

    // Reflection damping low-pass (~4.8 kHz for warm analog hall decay)
    private var dampAlpha = 0.48
    private var dampL = 0.0
    private var dampR = 0.0

    // High-shelf air filter (~7.2 kHz)
    private var airAlpha = 0.60
    private var airLpL = 0.0
    private var airLpR = 0.0

    // 360° binaural orbit phase (radians)
    private var orbitPhase = 0.0

    // Click-free 35 ms parameter smoothing
    private var currentWet = 0.0
    private var smoothedSideGain = 1.0
    private var smoothedSubGain = 1.0
    private var smoothedRefMix = 0.0
    private var smoothedAirGain = 0.0
    private var smoothedCrossfeed = 0.0
    private var smoothedOrbitDepth = 0.0
    private var rampCoeff = 0.001

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceIn(8000, 384000)
        if (sr == sampleRate && delayBufferL.size > 1) return
        sampleRate = sr

        // Power-of-two ring buffer >= 90 ms for lush Haas hall reflections
        val minSamples = (sr * 0.090).toInt().coerceAtLeast(256)
        var size = 256
        while (size < minSamples) size = size shl 1
        delayBufferL = DoubleArray(size)
        delayBufferR = DoubleArray(size)
        delayMask = size - 1
        writeIndex = 0

        // Power-of-two micro-delay buffer >= 3 ms for fractional binaural ITD
        val minItd = (sr * 0.003).toInt().coerceAtLeast(64)
        var itdSize = 64
        while (itdSize < minItd) itdSize = itdSize shl 1
        itdBufferL = DoubleArray(itdSize)
        itdBufferR = DoubleArray(itdSize)
        itdMask = itdSize - 1
        itdWriteIndex = 0

        // True human pinna/head-width ITD (~0.72 ms)
        maxItdSamples = (sr * 0.00072).coerceIn(4.0, (itdSize - 4).toDouble())

        // Prime-spaced Haas hall taps (13.1, 29.3, 43.1, 61.3 ms) for unmistakable 3D space
        tap1L = ((sr * 0.0131).toInt()).coerceIn(1, size - 2)
        tap2L = ((sr * 0.0431).toInt()).coerceIn(1, size - 2)
        tap1R = ((sr * 0.0293).toInt()).coerceIn(1, size - 2)
        tap2R = ((sr * 0.0613).toInt()).coerceIn(1, size - 2)

        subAlpha = 1.0 - exp(-2.0 * PI * 120.0 / sr)
        shadowAlpha = 1.0 - exp(-2.0 * PI * 2200.0 / sr)
        dampAlpha = 1.0 - exp(-2.0 * PI * 4200.0 / sr)
        airAlpha = 1.0 - exp(-2.0 * PI * 7200.0 / sr)
        rampCoeff = 1.0 - exp(-1.0 / max(1.0, sr * 0.035))

        reset()
    }

    fun reset() {
        delayBufferL.fill(0.0)
        delayBufferR.fill(0.0)
        itdBufferL.fill(0.0)
        itdBufferR.fill(0.0)
        writeIndex = 0
        itdWriteIndex = 0
        subLpL = 0.0
        subLpR = 0.0
        shadowLpL = 0.0
        shadowLpR = 0.0
        dampL = 0.0
        dampR = 0.0
        airLpL = 0.0
        airLpR = 0.0
        orbitPhase = 0.0
    }

    /**
     * Processes interleaved stereo (or multi-channel, affecting L/R primary pair) 64-bit frames in-place.
     */
    fun processInterleaved(
        frames: DoubleArray,
        frameCount: Int,
        channelCount: Int,
        sampleRateHz: Int,
    ) {
        if (!SURO_4D_FEATURE_ENABLED || !SuroRemoteConfig.is16DAllowed || channelCount < 2 || frameCount <= 0) return
        val mode = Suro4DAudioState.currentMode
        if (!mode.isEnabled && currentWet < 0.0005) {
            currentWet = 0.0
            return
        }

        configure(sampleRateHz)

        // Read live Layer 1 remote tuning (volatile, allocation-free)
        val tuning = SuroRemoteConfig.current.audio16D
        val sideMult = tuning.sideGainMultiplier.coerceIn(0.5, 1.8)
        val subMult = tuning.subGainMultiplier.coerceIn(0.6, 1.5)
        val refMult = tuning.reflectionMultiplier.coerceIn(0.0, 1.8)
        val airMult = tuning.airMultiplier.coerceIn(0.0, 1.8)
        val orbitHz = if (tuning.orbitEnabled) tuning.orbitSpeedHz.coerceIn(0.04, 0.38) else 0.0
        val orbitDepthBase = if (tuning.orbitEnabled) tuning.orbitDepth.coerceIn(0.0, 0.95) else 0.0

        val targetWet = if (mode.isEnabled) 1.0 else 0.0
        val targetSide = (mode.sideGain * sideMult).coerceIn(1.0, 3.0)
        val targetSub = (mode.subGain * subMult).coerceIn(0.8, 1.6)
        val targetRef = (mode.reflectionMix * refMult).coerceIn(0.0, 0.78)
        val targetAir = (mode.airGain * airMult).coerceIn(0.0, 0.55)
        val targetCross = mode.crossfeed
        val targetOrbit = (mode.orbitScale * orbitDepthBase).coerceIn(0.0, 0.95)

        val phaseStep = 2.0 * PI * orbitHz / sampleRate
        if (mode != lastMode) { lastMode = mode; pendingPopCapture = true }
        spatial16D.prepare(
            sampleRate = sampleRate.toInt(),
            active = mode.isEnabled || currentWet > 0.0005,
            arena = mode == Suro4DMode.LIVE,
            calm = mode != Suro4DMode.THEATRE && mode != Suro4DMode.LIVE,
            orbitEnabled = tuning.orbitEnabled,
            orbitSpeedHz = tuning.orbitSpeedHz,
            orbitDepth = tuning.orbitDepth,
        )
        val bufL = delayBufferL
        val bufR = delayBufferR
        val iBufL = itdBufferL
        val iBufR = itdBufferR
        val mask = delayMask
        val iMask = itdMask
        var wIdx = writeIndex
        var iwIdx = itdWriteIndex
        var phase = orbitPhase

        for (i in 0 until frameCount) {
            val base = i * channelCount
            val inL = frames[base]
            val inR = frames[base + 1]

            // Smooth 35 ms parameter interpolation (click-free)
            currentWet += (targetWet - currentWet) * rampCoeff
            smoothedSideGain += (targetSide - smoothedSideGain) * rampCoeff
            smoothedSubGain += (targetSub - smoothedSubGain) * rampCoeff
            smoothedRefMix += (targetRef - smoothedRefMix) * rampCoeff
            smoothedAirGain += (targetAir - smoothedAirGain) * rampCoeff
            smoothedCrossfeed += (targetCross - smoothedCrossfeed) * rampCoeff
            smoothedOrbitDepth += (targetOrbit - smoothedOrbitDepth) * rampCoeff

            // 1. 120 Hz Sub-bass crossover (tight mono low-end locked to center)
            subLpL += (inL - subLpL) * subAlpha
            subLpR += (inR - subLpR) * subAlpha
            val monoSub = 0.5 * (subLpL + subLpR) * smoothedSubGain

            val hiL = inL - subLpL
            val hiR = inR - subLpR

            // 2. Mid-Side spatial widening on highs (>120 Hz)
            val mid = 0.5 * (hiL + hiR)
            val side = 0.5 * (hiL - hiR) * smoothedSideGain
            val wideL = mid + side
            val wideR = mid - side

            // 3. True Binaural ITD + Head-Shadow + Smooth 360° Orbit (active in 16D & Live)
            iBufL[iwIdx] = wideL
            iBufR[iwIdx] = wideR

            val orbitL: Double
            val orbitR: Double
            if (smoothedOrbitDepth > 0.001) {
                phase += phaseStep
                if (phase >= 2.0 * PI) phase -= 2.0 * PI

                // pan in [-1..+1]: -1 = left ear, +1 = right ear; back in [0..1] = behind head
                val pan = sin(phase) * smoothedOrbitDepth
                val backFactor = ((1.0 - cos(phase)) * 0.5) * smoothedOrbitDepth

                // Fractional ITD delay on the farther ear (0..0.45 ms)
                val delayL = if (pan > 0.0) pan * maxItdSamples else 0.0
                val delayR = if (pan < 0.0) -pan * maxItdSamples else 0.0

                val dLInt = delayL.toInt()
                val dLFrac = delayL - dLInt
                val sL0 = iBufL[(iwIdx - dLInt) and iMask]
                val sL1 = iBufL[(iwIdx - dLInt - 1) and iMask]
                val itdL = sL0 + (sL1 - sL0) * dLFrac

                val dRInt = delayR.toInt()
                val dRFrac = delayR - dRInt
                val sR0 = iBufR[(iwIdx - dRInt) and iMask]
                val sR1 = iBufR[(iwIdx - dRInt - 1) and iMask]
                val itdR = sR0 + (sR1 - sR0) * dRFrac

                // Head-shadow low-pass on the far ear & when behind the head
                shadowLpL += (itdL - shadowLpL) * shadowAlpha
                shadowLpR += (itdR - shadowLpR) * shadowAlpha

                val shadowAmtL = min(0.82, max(0.0, pan) * 0.68 + backFactor * 0.42)
                val shadowAmtR = min(0.82, max(0.0, -pan) * 0.68 + backFactor * 0.42)

                val shadedL = itdL * (1.0 - shadowAmtL) + shadowLpL * shadowAmtL
                val shadedR = itdR * (1.0 - shadowAmtR) + shadowLpR * shadowAmtR

                // True equal-power binaural pan (±78% sweep) + subtle rear-distance cue
                val panAngle = (pan * 0.78 + 1.0) * (PI * 0.25)
                val rearAtten = 1.0 - backFactor * 0.16
                val gainL = cos(panAngle) * 1.41421356 * rearAtten
                val gainR = sin(panAngle) * 1.41421356 * rearAtten
                orbitL = shadedL * gainL
                orbitR = shadedR * gainR
            } else {
                orbitL = wideL
                orbitR = wideR
            }

            // 4. 4-tap prime-delay Haas early reflections + warm cross-hall feedback
            val refRawL =
                0.52 * bufL[(wIdx - tap1L) and mask] +
                    0.34 * bufR[(wIdx - tap2L) and mask] +
                    0.28 * bufR[(wIdx - tap1R) and mask] * smoothedCrossfeed
            val refRawR =
                0.52 * bufR[(wIdx - tap1R) and mask] +
                    0.34 * bufL[(wIdx - tap2R) and mask] +
                    0.28 * bufL[(wIdx - tap1L) and mask] * smoothedCrossfeed

            dampL += (refRawL - dampL) * dampAlpha
            dampR += (refRawR - dampR) * dampAlpha

            bufL[wIdx] = orbitL + dampR * 0.34
            bufR[wIdx] = orbitR + dampL * 0.34

            // 5. Silky high-shelf air enhancer (~7.2 kHz)
            airLpL += (orbitL - airLpL) * airAlpha
            airLpR += (orbitR - airLpR) * airAlpha
            val airL = (orbitL - airLpL) * smoothedAirGain
            val airR = (orbitR - airLpR) * smoothedAirGain

            // Unity-perceived loudness with soft analog saturation guard
            val chainL = (monoSub + orbitL + dampL * smoothedRefMix + airL) * 0.92
            val chainR = (monoSub + orbitR + dampR * smoothedRefMix + airR) * 0.92

            // 16D modes: the binaural stage does the movement
            if (spatial16D.isActive) spatial16D.process(chainL, chainR)
            val stageL = if (spatial16D.isActive) spatial16D.outLeft else chainL
            val stageR = if (spatial16D.isActive) spatial16D.outRight else chainR

            // Smooth knee that stays under 0.90, so the old tanh() jump below can no longer crackle
            val wetRawL =
                when {
                    stageL > 0.80 -> 0.80 + 0.099 * tanh((stageL - 0.80) / 0.099)
                    stageL < -0.80 -> -0.80 + 0.099 * tanh((stageL + 0.80) / 0.099)
                    else -> stageL
                }
            val wetRawR =
                when {
                    stageR > 0.80 -> 0.80 + 0.099 * tanh((stageR - 0.80) / 0.099)
                    stageR < -0.80 -> -0.80 + 0.099 * tanh((stageR + 0.80) / 0.099)
                    else -> stageR
                }

            val wetL = if (wetRawL > 0.90 || wetRawL < -0.90) tanh(wetRawL) else wetRawL
            val wetR = if (wetRawR > 0.90 || wetRawR < -0.90) tanh(wetRawR) else wetRawR

            val dry = 1.0 - currentWet
            val rawL = inL * dry + wetL * currentWet; val rawR = inR * dry + wetR * currentWet
            if (pendingPopCapture) { popOffsetL = prevOutL - rawL; popOffsetR = prevOutR - rawR; pendingPopCapture = false }
            val outL = min(1.0, max(-1.0, rawL + popOffsetL)); val outR = min(1.0, max(-1.0, rawR + popOffsetR))
            popOffsetL *= 0.994; popOffsetR *= 0.994; prevOutL = outL; prevOutR = outR
            frames[base] = outL; frames[base + 1] = outR

            wIdx = (wIdx + 1) and mask
            iwIdx = (iwIdx + 1) and iMask
        }

        writeIndex = wIdx
        itdWriteIndex = iwIdx
        orbitPhase = phase
    }
}
