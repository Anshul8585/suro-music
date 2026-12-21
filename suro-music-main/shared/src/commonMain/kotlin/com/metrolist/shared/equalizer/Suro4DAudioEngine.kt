/*
 * Suro Music — 4D / 16D Ultra Binaural Audio DSP Engine (Pure KMP)
 * Real ITD micro-delay, Head-Shadow filter, 360° binaural orbit, mono sub-bass lock,
 * concert hall early reflections, click-free 35ms smoothing & Layer 1 live tuning.
 */

package com.metrolist.shared.equalizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.config.Suro16DModeTuning
import com.metrolist.shared.config.SuroRemoteConfigState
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
 * Compile-time master kill-switch for the Suro 4D / 16D Ultra Audio engine.
 * Also honors Layer 1 Remote Config (`features.audio16dEnabled`).
 */
const val SURO_4D_FEATURE_ENABLED: Boolean = true

enum class Suro4DMode(
    val id: String,
    val badge: String,
    val title: String,
    val subtitle: String,
    val stageTag: String,
) {
    OFF(
        id = "off",
        badge = "OFF",
        title = "Pure Studio Direct",
        subtitle = "Bit-perfect original signal with zero spatial processing",
        stageTag = "Original",
    ),
    STUDIO(
        id = "studio",
        badge = "4D",
        title = "4D Studio Warmth",
        subtitle = "Wide acoustic room, locked vocal center & tight sub-bass",
        stageTag = "Wide • No-Spin",
    ),
    THEATRE(
        id = "theatre",
        badge = "16D",
        title = "16D Ultra Orbit",
        subtitle = "True 360° binaural ITD orbit, head-shadow & deep hall",
        stageTag = "360° • Binaural",
    ),
    LIVE(
        id = "live",
        badge = "LIVE",
        title = "16D Live Arena",
        subtitle = "Concert-hall depth, front-row sway & punchy mono sub-bass",
        stageTag = "Arena • Punchy",
    ),
    ;

    val isEnabled: Boolean get() = this != OFF

    fun currentTuning(): Suro16DModeTuning {
        val cfg = SuroRemoteConfigState.current.audio16d
        return when (this) {
            OFF -> Suro16DModeTuning(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 18000.0)
            STUDIO -> cfg.studio
            THEATRE -> cfg.theatre
            LIVE -> cfg.live
        }
    }

    companion object {
        fun fromId(id: String?): Suro4DMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}

object Suro4DAudioState {
    private val _mode = MutableStateFlow(Suro4DMode.OFF)
    val mode: StateFlow<Suro4DMode> = _mode.asStateFlow()

    /**
     * Compose Snapshot-backed state so ExoPlaybackPlayer's `snapshotFlow` immediately
     * observes 4D/16D toggles and exits Android Hardware Audio Offload without restarting playback.
     */
    var snapshotMode: Suro4DMode by mutableStateOf(Suro4DMode.OFF)
        private set

    val isFeatureEnabled: Boolean
        get() = SURO_4D_FEATURE_ENABLED && SuroRemoteConfigState.current.features.audio16dEnabled

    val currentMode: Suro4DMode
        get() = if (isFeatureEnabled) snapshotMode else Suro4DMode.OFF

    val isActive: Boolean
        get() = isFeatureEnabled && snapshotMode != Suro4DMode.OFF

    fun setMode(mode: Suro4DMode) {
        val resolved = if (isFeatureEnabled) mode else Suro4DMode.OFF
        snapshotMode = resolved
        _mode.value = resolved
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
 * Pure KMP 64-bit Binaural 4D / 16D Spatializer:
 * 1. 120 Hz mono sub-bass crossover (keeps bass punchy & centered even during 360° orbit)
 * 2. Mid-Side spatial widening on mids/highs
 * 3. Smooth 360° binaural orbit with real ITD fractional ear-delay (up to 0.55 ms)
 *    and Head-Shadow low-pass attenuation on the far ear
 * 4. 4-tap decorrelated prime-delay concert hall early reflections with warm damping
 * 5. Silky ~7.5 kHz air enhancer + 35 ms click-free smoothing + soft saturation
 */
class Suro4DAudioEngine {
    private var sampleRate: Int = 48000
    private var delayBufferL: DoubleArray = DoubleArray(1)
    private var delayBufferR: DoubleArray = DoubleArray(1)
    private var delayMask: Int = 0
    private var writeIndex: Int = 0

    // Separate short ring buffer for binaural ITD fractional micro-delay (~4 ms)
    private var itdBufferL: DoubleArray = DoubleArray(1)
    private var itdBufferR: DoubleArray = DoubleArray(1)
    private var itdMask: Int = 0
    private var itdWriteIdx: Int = 0

    // Delay tap offsets in samples (prime ms: 7.3, 13.1, 19.1, 29.3)
    private var tap1L = 1
    private var tap2L = 1
    private var tap1R = 1
    private var tap2R = 1

    // 120 Hz low-pass crossover state (sub-bass separation)
    private var subAlpha = 0.015
    private var subLpL = 0.0
    private var subLpR = 0.0

    // Binaural Head-Shadow dynamic low-pass states
    private var shadowLpL = 0.0
    private var shadowLpR = 0.0

    // Reflection damping low-pass (~5.2 kHz)
    private var dampAlpha = 0.50
    private var dampL = 0.0
    private var dampR = 0.0

    // High-shelf air filter (~7.5 kHz)
    private var airAlpha = 0.62
    private var airLpL = 0.0
    private var airLpR = 0.0

    // Orbit LFO phase in radians
    private var orbitPhase = 0.0

    // Click-free 35 ms smoothed parameters
    private var currentWet = 0.0
    private var smoothedSideGain = 1.0
    private var smoothedSubGain = 1.0
    private var smoothedRefMix = 0.0
    private var smoothedAirGain = 0.0
    private var smoothedCrossfeed = 0.0
    private var smoothedOrbitDepth = 0.0
    private var smoothedItdSamples = 0.0
    private var rampCoeff = 0.001

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceIn(8000, 384000)
        if (sr == sampleRate && delayBufferL.size > 1) return
        sampleRate = sr

        // Power-of-two ring buffer >= 45 ms for concert hall reflections
        val minSamples = (sr * 0.045).toInt().coerceAtLeast(64)
        var size = 64
        while (size < minSamples) size = size shl 1
        delayBufferL = DoubleArray(size)
        delayBufferR = DoubleArray(size)
        delayMask = size - 1
        writeIndex = 0

        // Power-of-two ring buffer >= 4 ms for ITD fractional ear delay
        val minItd = (sr * 0.004).toInt().coerceAtLeast(32)
        var itdSize = 32
        while (itdSize < minItd) itdSize = itdSize shl 1
        itdBufferL = DoubleArray(itdSize)
        itdBufferR = DoubleArray(itdSize)
        itdMask = itdSize - 1
        itdWriteIdx = 0

        tap1L = ((sr * 0.0073).toInt()).coerceIn(1, size - 2)
        tap2L = ((sr * 0.0191).toInt()).coerceIn(1, size - 2)
        tap1R = ((sr * 0.0131).toInt()).coerceIn(1, size - 2)
        tap2R = ((sr * 0.0293).toInt()).coerceIn(1, size - 2)

        subAlpha = 1.0 - exp(-2.0 * PI * 120.0 / sr)
        dampAlpha = 1.0 - exp(-2.0 * PI * 5200.0 / sr)
        airAlpha = 1.0 - exp(-2.0 * PI * 7500.0 / sr)
        rampCoeff = 1.0 - exp(-1.0 / max(1.0, sr * 0.035))

        reset()
    }

    fun reset() {
        delayBufferL.fill(0.0)
        delayBufferR.fill(0.0)
        itdBufferL.fill(0.0)
        itdBufferR.fill(0.0)
        writeIndex = 0
        itdWriteIdx = 0
        subLpL = 0.0
        subLpR = 0.0
        shadowLpL = 0.0
        shadowLpR = 0.0
        dampL = 0.0
        dampR = 0.0
        airLpL = 0.0
        airLpR = 0.0
        orbitPhase = 0.0
        currentWet = 0.0
        smoothedSideGain = 1.0
        smoothedSubGain = 1.0
        smoothedRefMix = 0.0
        smoothedAirGain = 0.0
        smoothedCrossfeed = 0.0
        smoothedOrbitDepth = 0.0
        smoothedItdSamples = 0.0
    }

    private fun readFractional(buffer: DoubleArray, mask: Int, wIdx: Int, delaySamples: Double): Double {
        val clamped = delaySamples.coerceIn(0.0, (mask - 2).toDouble())
        val dInt = clamped.toInt()
        val frac = clamped - dInt
        val idx0 = (wIdx - dInt) and mask
        val idx1 = (wIdx - dInt - 1) and mask
        return buffer[idx0] * (1.0 - frac) + buffer[idx1] * frac
    }

    /**
     * Processes interleaved 64-bit stereo PCM frames in-place.
     * Bit-perfect no-op when mode is OFF and wet ramp has settled to 0.
     */
    fun processInterleaved(
        frames: DoubleArray,
        frameCount: Int,
        channelCount: Int,
        sampleRateHz: Int,
    ) {
        if (channelCount < 2 || frameCount <= 0) return

        val mode = Suro4DAudioState.currentMode
        if (!mode.isEnabled && currentWet < 1e-5) {
            currentWet = 0.0
            return
        }

        configure(sampleRateHz)

        val tuning = mode.currentTuning()
        val targetWet = if (mode.isEnabled) 1.0 else 0.0
        val targetSide = tuning.sideGain.coerceIn(0.8, 2.4)
        val targetSub = tuning.subGain.coerceIn(0.8, 1.6)
        val targetRef = tuning.reflectionMix.coerceIn(0.0, 0.55)
        val targetAir = tuning.airGain.coerceIn(0.0, 0.45)
        val targetCross = tuning.crossfeed.coerceIn(0.0, 0.35)
        val targetOrbitHz = tuning.orbitHz.coerceIn(0.0, 0.4)
        val targetOrbitDepth = tuning.orbitDepth.coerceIn(0.0, 1.0)
        val targetItdSamples = (tuning.itdMs.coerceIn(0.0, 1.2) * 0.001) * sampleRate
        val shadowMinHz = tuning.headShadowMinHz.coerceIn(1400.0, 16000.0)

        val phaseInc = 2.0 * PI * targetOrbitHz / sampleRate
        val twoPi = 2.0 * PI

        val bufL = delayBufferL
        val bufR = delayBufferR
        val mask = delayMask
        var wIdx = writeIndex

        val iBufL = itdBufferL
        val iBufR = itdBufferR
        val iMask = itdMask
        var iwIdx = itdWriteIdx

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
            smoothedOrbitDepth += (targetOrbitDepth - smoothedOrbitDepth) * rampCoeff
            smoothedItdSamples += (targetItdSamples - smoothedItdSamples) * rampCoeff

            // 1. 120 Hz Sub-bass crossover (tight mono low-end locked in center)
            subLpL += (inL - subLpL) * subAlpha
            subLpR += (inR - subLpR) * subAlpha
            val monoSub = 0.5 * (subLpL + subLpR) * smoothedSubGain

            val hiL = inL - subLpL
            val hiR = inR - subLpR

            // 2. Mid-Side spatial widening on mids/highs (>120 Hz)
            val mid = 0.5 * (hiL + hiR)
            val side = 0.5 * (hiL - hiR) * smoothedSideGain
            var stageL = mid + side
            var stageR = mid - side

            // 3. Real Binaural 360° Orbit (ILD + ITD ear-delay + Head-Shadow low-pass)
            if (smoothedOrbitDepth > 1e-4) {
                orbitPhase += phaseInc
                if (orbitPhase >= twoPi) orbitPhase -= twoPi

                val pan = sin(orbitPhase) * smoothedOrbitDepth // -1 (left) .. +1 (right)
                val backFactor = (1.0 - cos(orbitPhase)) * 0.5 * smoothedOrbitDepth // 0 (front) .. 1 (behind head)

                // Equal-power binaural pan gains (never drops to silence; keeps musical fullness)
                val gainL = 1.0 - 0.34 * max(0.0, pan) + 0.14 * max(0.0, -pan)
                val gainR = 1.0 - 0.34 * max(0.0, -pan) + 0.14 * max(0.0, pan)

                iBufL[iwIdx] = stageL * gainL
                iBufR[iwIdx] = stageR * gainR

                // Far ear arrives later by up to ~0.55ms (ITD)
                val delayL = max(0.0, pan) * smoothedItdSamples
                val delayR = max(0.0, -pan) * smoothedItdSamples

                val itdL = readFractional(iBufL, iMask, iwIdx, delayL)
                val itdR = readFractional(iBufR, iMask, iwIdx, delayR)

                // Head-shadow low-pass on the far ear + subtle rear-of-head pinna darkening
                val shadowAmtL = (max(0.0, pan) * 0.78 + backFactor * 0.22).coerceIn(0.0, 1.0)
                val shadowAmtR = (max(0.0, -pan) * 0.78 + backFactor * 0.22).coerceIn(0.0, 1.0)

                val cutoffL = 16000.0 - (16000.0 - shadowMinHz) * shadowAmtL
                val cutoffR = 16000.0 - (16000.0 - shadowMinHz) * shadowAmtR

                val alphaL = (1.0 - exp(-2.0 * PI * cutoffL / sampleRate)).coerceIn(0.05, 1.0)
                val alphaR = (1.0 - exp(-2.0 * PI * cutoffR / sampleRate)).coerceIn(0.05, 1.0)

                shadowLpL += (itdL - shadowLpL) * alphaL
                shadowLpR += (itdR - shadowLpR) * alphaR

                stageL = shadowLpL
                stageR = shadowLpR
                iwIdx = (iwIdx + 1) and iMask
            }

            // 4. 4-tap prime-delay Haas concert hall early reflections with warm damping
            bufL[wIdx] = stageL
            bufR[wIdx] = stageR

            val refRawL =
                0.54 * bufL[(wIdx - tap1L) and mask] +
                    0.34 * bufR[(wIdx - tap2L) and mask] +
                    0.24 * bufR[(wIdx - tap1R) and mask] * (0.4 + smoothedCrossfeed)
            val refRawR =
                0.54 * bufR[(wIdx - tap1R) and mask] +
                    0.34 * bufL[(wIdx - tap2R) and mask] +
                    0.24 * bufL[(wIdx - tap1L) and mask] * (0.4 + smoothedCrossfeed)

            dampL += (refRawL - dampL) * dampAlpha
            dampR += (refRawR - dampR) * dampAlpha

            // 5. Silky high-shelf air enhancer (~7.5 kHz)
            airLpL += (stageL - airLpL) * airAlpha
            airLpR += (stageR - airLpR) * airAlpha
            val airL = (stageL - airLpL) * smoothedAirGain
            val airR = (stageR - airLpR) * smoothedAirGain

            // Combine wet signal with headroom compensation (-1.1 dB) + soft saturation
            val wetRawL = (monoSub + stageL + dampL * smoothedRefMix + airL) * 0.88
            val wetRawR = (monoSub + stageR + dampR * smoothedRefMix + airR) * 0.88

            val wetL = if (wetRawL > 0.92 || wetRawL < -0.92) tanh(wetRawL) else wetRawL
            val wetR = if (wetRawR > 0.92 || wetRawR < -0.92) tanh(wetRawR) else wetRawR

            val dry = 1.0 - currentWet
            frames[base] = min(1.0, max(-1.0, inL * dry + wetL * currentWet))
            frames[base + 1] = min(1.0, max(-1.0, inR * dry + wetR * currentWet))

            wIdx = (wIdx + 1) and mask
        }

        writeIndex = wIdx
        itdWriteIdx = iwIdx
    }
}
