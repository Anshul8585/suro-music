/*
 * Suro Music — 4D / 16D Ultra Audio DSP Engine (Pure KMP, v15)
 * Mode table, shared state and the real-time wrapper. All sound design lives in Suro16DSpatializer.
 * Live-tunable via Layer 1 SuroRemoteConfig; zero Protected Core dependencies.
 */

package com.metrolist.shared.equalizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.config.SuroRemoteConfig
import com.metrolist.shared.equalizer.ai.SuroUltraAiRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.min

/**
 * Compile-time fallback kill-switch (also controllable live via SuroRemoteConfig).
 */
const val SURO_4D_FEATURE_ENABLED: Boolean = true

/**
 * sideGain/subGain: instrument and bass level. reflectionMix: hall amount. airGain: high shelf in dB.
 * crossfeed: speaker-style bleed (4D only). orbitScale: movement span in degrees.
 */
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
        title = "Original",
        subtitle = "Clean, untouched sound just as released",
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
        title = "4D Studio",
        subtitle = "Warm, rich front-stage clarity • no spinning",
        stageTag = "4D • Studio",
        sideGain = 1.0,
        subGain = 1.0,
        reflectionMix = 0.10,
        airGain = -1.0,
        crossfeed = 0.14,
        orbitScale = 15.0,
    ),
    THEATRE(
        id = "theatre",
        badge = "16D",
        title = "16D 360° Orbit",
        subtitle = "Full 360° sound moving around your head",
        stageTag = "360° • Binaural",
        sideGain = 1.12,
        subGain = 1.12,
        reflectionMix = 0.25,
        airGain = 2.0,
        crossfeed = 0.0,
        orbitScale = 360.0,
    ),
    LIVE(
        id = "live",
        badge = "LIVE",
        title = "Live Concert",
        subtitle = "Big stadium depth with punchy live bass",
        stageTag = "Arena • Live",
        sideGain = 1.18,
        subGain = 1.15,
        reflectionMix = 0.38,
        airGain = 2.0,
        crossfeed = 0.0,
        orbitScale = 22.0,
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
        get() = isFeatureAllowed && (_mode.value != Suro4DMode.OFF || SuroUltraAiRegistry.isUltraAiSelected)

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
 * Real-time wrapper: click-free mode changes and protection against bad samples.
 * Create one engine per player / AudioProcessor; an instance must never run on two threads at once.
 */
class Suro4DAudioEngine {
    private val spatial = Suro16DSpatializer()
    private var renderMode = Suro4DMode.OFF
    private var sampleRate = 0
    private var wet = 0.0
    private var warmup = 0
    private val ultraOutStereo = DoubleArray(2)

    fun configure(sampleRateHz: Int) {
        val rate = sampleRateHz.coerceIn(8000, 384000)
        if (rate == sampleRate) return
        sampleRate = rate
        reset()
    }

    /** Call on seek / track change / flush: the next block starts from a completely clean state. */
    fun reset() {
        renderMode = Suro4DMode.OFF
        wet = 0.0
        warmup = 0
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
        if (channelCount < 2 || frameCount <= 0 || sampleRateHz <= 0) return
        // currentMode is OFF when the feature is disabled, so a remote kill also fades out cleanly
        val ultraCtrl = if (SuroUltraAiRegistry.isUltraAiSelected) SuroUltraAiRegistry.controller else null
        if (ultraCtrl != null) {
            configure(sampleRateHz)
            for (i in 0 until min(frameCount, frames.size / channelCount)) {
                val base = i * channelCount
                ultraCtrl.processFrame(clean(frames[base]), clean(frames[base + 1]), ultraOutStereo)
                frames[base] = clean(ultraOutStereo[0]).coerceIn(-1.0, 1.0)
                frames[base + 1] = clean(ultraOutStereo[1]).coerceIn(-1.0, 1.0)
            }
            return
        }
        val requested = Suro4DAudioState.currentMode
        if (requested == Suro4DMode.OFF && renderMode == Suro4DMode.OFF) return // bit-perfect
        configure(sampleRateHz)

        val tuning = SuroRemoteConfig.current.audio16D
        spatial.tune(
            sideGain = tuning.sideGainMultiplier,
            subGain = tuning.subGainMultiplier,
            reflection = tuning.reflectionMultiplier,
            air = tuning.airMultiplier,
            orbitEnabled = tuning.orbitEnabled,
            orbitSpeedHz = tuning.orbitSpeedHz,
            orbitDepth = tuning.orbitDepth,
        )

        val step = 1.0 / (FADE_SECONDS * sampleRate)
        for (i in 0 until min(frameCount, frames.size / channelCount)) {
            val base = i * channelCount
            val inL = clean(frames[base])
            val inR = clean(frames[base + 1])

            // a new mode starts only after the old one has faded out
            if (renderMode != requested && wet <= 0.0) {
                renderMode = requested
                if (renderMode.isEnabled) {
                    spatial.start(sampleRate, renderMode)
                    warmup = spatial.latencySamples
                }
            }
            if (!renderMode.isEnabled) {
                frames[base] = inL
                frames[base + 1] = inR
                continue
            }

            spatial.process(inL, inR)
            if (renderMode != requested) {
                wet = max(0.0, wet - step)
            } else if (warmup > 0) {
                warmup--
            } else {
                wet = min(1.0, wet + step)
            }
            val outL = if (spatial.outLeft.isFinite()) spatial.outLeft else inL
            val outR = if (spatial.outRight.isFinite()) spatial.outRight else inR
            frames[base] = (inL + (outL - inL) * wet).coerceIn(-1.0, 1.0)
            frames[base + 1] = (inR + (outR - inR) * wet).coerceIn(-1.0, 1.0)
        }
    }

    /** NaN or infinity from any earlier stage must never enter the filters. */
    private fun clean(x: Double) = if (x.isFinite()) x.coerceIn(-4.0, 4.0) else 0.0

    private companion object {
        const val FADE_SECONDS = 0.030
    }
}
