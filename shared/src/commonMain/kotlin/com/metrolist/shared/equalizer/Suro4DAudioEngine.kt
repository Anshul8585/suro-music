/*
 * Suro Music — 4D / 16D Ultra Audio DSP Engine (Pure KMP)
 * Zero Protected Core dependencies; plugs into ParametricEqualizer before soft-limiter.
 */

package com.metrolist.shared.equalizer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

/**
 * Master kill-switch for the Suro 4D / 16D Ultra Audio engine.
 * Flip to false to revert to pure bit-perfect bypass with zero overhead.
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
    ),
    STUDIO(
        id = "studio",
        badge = "4D",
        title = "4D Studio Warmth",
        subtitle = "Intimate acoustic room, balanced vocal center & silk air",
        stageTag = "Wide • Balanced",
        sideGain = 1.38,
        subGain = 1.12,
        reflectionMix = 0.14,
        airGain = 0.12,
        crossfeed = 0.08,
    ),
    THEATRE(
        id = "theatre",
        badge = "16D",
        title = "16D Ultra Theatre",
        subtitle = "Expansive surround soundstage with lush early reflections",
        stageTag = "Ultra Wide • Deep",
        sideGain = 1.66,
        subGain = 1.18,
        reflectionMix = 0.22,
        airGain = 0.18,
        crossfeed = 0.11,
    ),
    LIVE(
        id = "live",
        badge = "LIVE",
        title = "16D Live Arena",
        subtitle = "Concert-hall depth, tight mono sub-bass punch & sparkling highs",
        stageTag = "Concert • Punchy",
        sideGain = 1.82,
        subGain = 1.24,
        reflectionMix = 0.27,
        airGain = 0.22,
        crossfeed = 0.14,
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

    val currentMode: Suro4DMode
        get() = if (SURO_4D_FEATURE_ENABLED) _mode.value else Suro4DMode.OFF

    val isActive: Boolean
        get() = SURO_4D_FEATURE_ENABLED && _mode.value != Suro4DMode.OFF

    fun setMode(mode: Suro4DMode) {
        if (!SURO_4D_FEATURE_ENABLED) {
            _mode.value = Suro4DMode.OFF
            return
        }
        _mode.value = mode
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
 * Pure KMP 64-bit psychoacoustic spatializer (no dizzying L/R spin).
 * - 120 Hz mono sub-bass crossover preserves tight bass punch without phase smear
 * - Mid-Side widening expands stereo width smoothly
 * - 4-tap decorrelated prime-delay Haas early reflections with low-pass warmth
 * - High-shelf air enhancer (~8 kHz)
 * - 35 ms click-free wet/dry ramp on mode changes
 */
class Suro4DAudioEngine {
    private var sampleRate: Int = 48000
    private var delayBufferL: DoubleArray = DoubleArray(1)
    private var delayBufferR: DoubleArray = DoubleArray(1)
    private var delayMask: Int = 0
    private var writeIndex: Int = 0

    // Delay tap offsets in samples (prime ms: 7, 13, 19, 29)
    private var tap1L = 1
    private var tap2L = 1
    private var tap1R = 1
    private var tap2R = 1

    // 120 Hz low-pass crossover state (sub-bass separation)
    private var subAlpha = 0.015
    private var subLpL = 0.0
    private var subLpR = 0.0

    // Reflection damping low-pass (~5.5 kHz)
    private var dampAlpha = 0.52
    private var dampL = 0.0
    private var dampR = 0.0

    // High-shelf air filter (~7.5 kHz)
    private var airAlpha = 0.62
    private var airLpL = 0.0
    private var airLpR = 0.0

    // Click-free 35 ms crossfade wet gain
    private var currentWet = 0.0
    private var smoothedSideGain = 1.0
    private var smoothedSubGain = 1.0
    private var smoothedRefMix = 0.0
    private var smoothedAirGain = 0.0
    private var smoothedCrossfeed = 0.0
    private var rampCoeff = 0.001

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceIn(8000, 384000)
        if (sr == sampleRate && delayBufferL.size > 1) return
        sampleRate = sr

        // Power-of-two ring buffer >= 45 ms
        val minSamples = (sr * 0.045).toInt().coerceAtLeast(64)
        var size = 64
        while (size < minSamples) size = size shl 1
        delayBufferL = DoubleArray(size)
        delayBufferR = DoubleArray(size)
        delayMask = size - 1
        writeIndex = 0

        tap1L = ((sr * 0.0073).toInt()).coerceIn(1, size - 2)
        tap2L = ((sr * 0.0191).toInt()).coerceIn(1, size - 2)
        tap1R = ((sr * 0.0131).toInt()).coerceIn(1, size - 2)
        tap2R = ((sr * 0.0293).toInt()).coerceIn(1, size - 2)

        subAlpha = 1.0 - exp(-2.0 * PI * 120.0 / sr)
        dampAlpha = 1.0 - exp(-2.0 * PI * 5400.0 / sr)
        airAlpha = 1.0 - exp(-2.0 * PI * 7500.0 / sr)
        rampCoeff = 1.0 - exp(-1.0 / max(1.0, sr * 0.035))

        reset()
    }

    fun reset() {
        delayBufferL.fill(0.0)
        delayBufferR.fill(0.0)
        writeIndex = 0
        subLpL = 0.0
        subLpR = 0.0
        dampL = 0.0
        dampR = 0.0
        airLpL = 0.0
        airLpR = 0.0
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
        if (!SURO_4D_FEATURE_ENABLED || channelCount < 2 || frameCount <= 0) return
        val mode = Suro4DAudioState.currentMode
        if (!mode.isEnabled && currentWet < 0.0005) {
            currentWet = 0.0
            return
        }

        configure(sampleRateHz)

        val targetWet = if (mode.isEnabled) 1.0 else 0.0
        val targetSide = mode.sideGain
        val targetSub = mode.subGain
        val targetRef = mode.reflectionMix
        val targetAir = mode.airGain
        val targetCross = mode.crossfeed

        val bufL = delayBufferL
        val bufR = delayBufferR
        val mask = delayMask
        var wIdx = writeIndex

        for (i in 0 until frameCount) {
            val base = i * channelCount
            val inL = frames[base]
            val inR = frames[base + 1]

            // Smooth 35ms parameter interpolation (click-free)
            currentWet += (targetWet - currentWet) * rampCoeff
            smoothedSideGain += (targetSide - smoothedSideGain) * rampCoeff
            smoothedSubGain += (targetSub - smoothedSubGain) * rampCoeff
            smoothedRefMix += (targetRef - smoothedRefMix) * rampCoeff
            smoothedAirGain += (targetAir - smoothedAirGain) * rampCoeff
            smoothedCrossfeed += (targetCross - smoothedCrossfeed) * rampCoeff

            // 1. 120 Hz Sub-bass crossover (tight mono low-end)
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

            // 3. 4-tap prime-delay Haas early reflections with warm damping
            bufL[wIdx] = wideL
            bufR[wIdx] = wideR

            val refRawL =
                0.56 * bufL[(wIdx - tap1L) and mask] +
                    0.34 * bufR[(wIdx - tap2L) and mask] +
                    0.22 * bufR[(wIdx - tap1R) and mask] * smoothedCrossfeed
            val refRawR =
                0.56 * bufR[(wIdx - tap1R) and mask] +
                    0.34 * bufL[(wIdx - tap2R) and mask] +
                    0.22 * bufL[(wIdx - tap1L) and mask] * smoothedCrossfeed

            dampL += (refRawL - dampL) * dampAlpha
            dampR += (refRawR - dampR) * dampAlpha

            // 4. Silky high-shelf air enhancer (~7.5 kHz)
            airLpL += (wideL - airLpL) * airAlpha
            airLpR += (wideR - airLpR) * airAlpha
            val airL = (wideL - airLpL) * smoothedAirGain
            val airR = (wideR - airLpR) * smoothedAirGain

            // Combine wet signal with headroom compensation (-1.2 dB) + soft saturation
            val wetRawL = (monoSub + wideL + dampL * smoothedRefMix + airL) * 0.88
            val wetRawR = (monoSub + wideR + dampR * smoothedRefMix + airR) * 0.88

            val wetL = if (wetRawL > 0.92 || wetRawL < -0.92) tanh(wetRawL) else wetRawL
            val wetR = if (wetRawR > 0.92 || wetRawR < -0.92) tanh(wetRawR) else wetRawR

            val dry = 1.0 - currentWet
            frames[base] = min(1.0, max(-1.0, inL * dry + wetL * currentWet))
            frames[base + 1] = min(1.0, max(-1.0, inR * dry + wetR * currentWet))

            wIdx = (wIdx + 1) and mask
        }

        writeIndex = wIdx
    }
}
