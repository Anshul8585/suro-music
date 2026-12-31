/*
 * Suro Music — 4D / 16D / Ultra AI 16D Spatial Engine (v19 Hyper-Real, pure KMP, zero-allocation)
 *
 *  4D Studio    : untouched. Warm speakers in front: crossfeed, 8–18 ms reflections,
 *                 0.3 s room, ±15° sway.
 *  16D Theatre  : instant 0-second real-time multi-layer 3D KEMAR HRTF engine (4 presets,
 *                 ROYAL_16D default). Independent CW/CCW/overhead orbits, near–far depth,
 *                 solid sub-bass anchor, symmetric stereo FDN hall.
 *  16D Live     : untouched. Wide stage that sways slowly, stadium echoes, 48 ms pre-delay,
 *                 2.75 s hall that also arrives from behind.
 *  Ultra AI 16D : hyper-realistic multi-stem 3D engine (processAiStems) driven by offline
 *                 on-device AI stems (4-stem SCNet or 6-stem HTDemucs + optional De-Reverb).
 *                 Features Dynamic Scene Intelligence (verse intimacy vs. chorus/drop bloom),
 *                 Micro-Doppler acoustic propagation delay, near-ear proximity warmth,
 *                 stereo vocal harmony preservation, zero-FFT-ringing time-domain sub-splits,
 *                 and up to 10 active 3D KEMAR HRTF emitters.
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
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Presets for 16D Theatre and Ultra AI 16D modes. Default is ROYAL_16D. */
enum class SuroTheatreProfile(
    val vocalPeriod: Double,
    val midPeriod: Double,
    val highPeriod: Double,
    val drumPeriod: Double,
    val breathPeriod: Double,
    val nearDist: Double,
    val farDist: Double,
    val extraPan: Double,
    val highElevBase: Double,
    val highElevSwing: Double,
    val rt60: Double,
    val preDelayMs: Double,
    val hallScale: Double,
    val hallDampHz: Double,
    val hallHpHz: Double,
    val hallDrive: Double,
    val hallMix: Double,
    val echoMix: Double,
    val bassDb: Double,
    val mudCutDb: Double,
    val airDb: Double,
    val presenceDb: Double,
    val voiceGain: Double,
    val master: Double,
    val dopplerMs: Double,
) {
    /** Signature ROYAL JAAT style: vivid multi-orbit CW/CCW + near-far depth + lush crisp hall. */
    ROYAL_16D(
        vocalPeriod = 14.5,
        midPeriod = 19.7,
        highPeriod = 11.3,
        drumPeriod = 16.8,
        breathPeriod = 17.3,
        nearDist = 0.80,
        farDist = 1.85,
        extraPan = 0.52,
        highElevBase = 36.0,
        highElevSwing = 20.0,
        rt60 = 2.35,
        preDelayMs = 42.0,
        hallScale = 1.25,
        hallDampHz = 7200.0,
        hallHpHz = 240.0,
        hallDrive = 1.38,
        hallMix = 0.42,
        echoMix = 0.34,
        bassDb = 2.2,
        mudCutDb = -1.6,
        airDb = 2.0,
        presenceDb = 1.8,
        voiceGain = 1.08,
        master = 0.66,
        dopplerMs = 2.2,
    ),

    /** Hyper-Real Ultra AI flagship preset: dramatic 360° separation, deep near-far motion & crystal HD clarity. */
    HYPER_AI_ULTRA(
        vocalPeriod = 13.8,
        midPeriod = 18.9,
        highPeriod = 10.7,
        drumPeriod = 15.9,
        breathPeriod = 16.4,
        nearDist = 0.75,
        farDist = 2.05,
        extraPan = 0.62,
        highElevBase = 38.0,
        highElevSwing = 22.0,
        rt60 = 2.50,
        preDelayMs = 45.0,
        hallScale = 1.30,
        hallDampHz = 7500.0,
        hallHpHz = 230.0,
        hallDrive = 1.44,
        hallMix = 0.46,
        echoMix = 0.36,
        bassDb = 2.4,
        mudCutDb = -1.7,
        airDb = 2.2,
        presenceDb = 1.9,
        voiceGain = 1.10,
        master = 0.68,
        dopplerMs = 2.8,
    ),

    /** Smooth, fatigue-free 16D for long listening and fast hip-hop / pop tracks. */
    BALANCED_16D(
        vocalPeriod = 17.5,
        midPeriod = 23.0,
        highPeriod = 14.0,
        drumPeriod = 20.0,
        breathPeriod = 21.0,
        nearDist = 0.88,
        farDist = 1.50,
        extraPan = 0.36,
        highElevBase = 28.0,
        highElevSwing = 14.0,
        rt60 = 1.45,
        preDelayMs = 30.0,
        hallScale = 1.05,
        hallDampHz = 7600.0,
        hallHpHz = 260.0,
        hallDrive = 1.20,
        hallMix = 0.28,
        echoMix = 0.26,
        bassDb = 1.5,
        mudCutDb = -1.0,
        airDb = 1.4,
        presenceDb = 1.4,
        voiceGain = 1.05,
        master = 0.68,
        dopplerMs = 1.4,
    ),

    /** Bold 360° wrap, dramatic ear-close to deep-hall distance swings, high overhead arcs. */
    EXTREME_360(
        vocalPeriod = 10.8,
        midPeriod = 14.9,
        highPeriod = 8.7,
        drumPeriod = 12.6,
        breathPeriod = 13.1,
        nearDist = 0.74,
        farDist = 2.20,
        extraPan = 0.70,
        highElevBase = 40.0,
        highElevSwing = 22.0,
        rt60 = 2.55,
        preDelayMs = 48.0,
        hallScale = 1.32,
        hallDampHz = 7000.0,
        hallHpHz = 240.0,
        hallDrive = 1.48,
        hallMix = 0.48,
        echoMix = 0.38,
        bassDb = 2.5,
        mudCutDb = -1.8,
        airDb = 2.3,
        presenceDb = 1.9,
        voiceGain = 1.10,
        master = 0.64,
        dopplerMs = 3.2,
    ),

    /** Huge lush cathedral / slowed-reverb spatial vibe with hypnotic slow floating orbits. */
    DREAMY_HALL(
        vocalPeriod = 19.0,
        midPeriod = 25.5,
        highPeriod = 15.5,
        drumPeriod = 22.0,
        breathPeriod = 23.5,
        nearDist = 0.84,
        farDist = 2.08,
        extraPan = 0.46,
        highElevBase = 34.0,
        highElevSwing = 18.0,
        rt60 = 3.45,
        preDelayMs = 56.0,
        hallScale = 1.45,
        hallDampHz = 5800.0,
        hallHpHz = 220.0,
        hallDrive = 1.55,
        hallMix = 0.60,
        echoMix = 0.40,
        bassDb = 2.6,
        mudCutDb = -2.0,
        airDb = 1.6,
        presenceDb = 1.6,
        voiceGain = 1.06,
        master = 0.62,
        dopplerMs = 2.0,
    ),
}

/** Kept for existing references; Suro4DAudioEngine owns its own instance. */
internal val SuroSpatial16D by lazy { Suro16DSpatializer() }

class Suro16DSpatializer {
    var isActive = false
        private set
    var outLeft = 0.0
        private set
    var outRight = 0.0
        private set

    /** Tempo found in the song; movement is timed to it in Live mode. */
    var bpm = 0.0
        private set

    /** Dynamic Scene Intelligence telemetry (0.0 = intimate verse, 1.0 = peak drop/chorus). */
    var sceneEnergy = 0.0
        private set

    /** Active preset for 16D Theatre & Ultra AI 16D (safely applied on the audio thread). */
    var theatreProfile: SuroTheatreProfile = SuroTheatreProfile.ROYAL_16D
        private set

    /** True when Ultra AI multi-stem rendering is active. */
    var isUltraAiActive = false
        private set

    /** 1.0 = limiter idle. Handy for debugging "compressed" reports. */
    val limiterGain: Double get() = limiter.gain

    val latencySamples: Int
        get() =
            limiter.size - 1 +
                if (mode == Suro4DMode.STUDIO || isUltraAiActive) 0 else splitter.size

    private var sr = 0
    private var mode = Suro4DMode.STUDIO
    private var appliedTheatreProfile: SuroTheatreProfile = SuroTheatreProfile.ROYAL_16D

    // live tuning (remote config)
    private var sideMult = 1.0
    private var subMult = 1.0
    private var refMult = 1.0
    private var airMult = 1.0
    private var speed = 1.0
    private var depth = 1.0
    private var moving = true
    private var dynamicSceneEnabled = true

    private val splitter = Splitter()
    private val vocal = Source()
    private val drums = Source()
    private val lowL = Source()
    private val lowR = Source()
    private val highL = Source()
    private val highR = Source()
    private val rearL = Source()
    private val rearR = Source()
    // Dedicated 6-stem AI emitters (0% CPU when not in 6-stem Ultra AI mode)
    private val guitar = Source()
    private val piano = Source()

    private val stage = arrayOf(vocal, drums, lowL, lowR, highL, highR)
    private val allSources = arrayOf(vocal, drums, lowL, lowR, highL, highR, rearL, rearR, guitar, piano)

    private val hall = Hall()
    private val echoes = Echoes()
    private val limiter = Limiter()
    private val eqL = Array(3) { Biquad() }
    private val eqR = Array(3) { Biquad() }
    private val presence = Biquad()

    private var table = FloatArray(0)
    private var tableKind = 0
    private var delayScale = 1.0

    // 4D crossfeed and sway (untouched)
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

    // Live / Studio phase
    private var theta = 0.0

    // Independent polyrhythmic 16D Theatre & Ultra AI phases (CW + CCW + breathing depth)
    private var thVocal = 0.0
    private var thMid = PI
    private var thHigh = 0.7 * PI
    private var thDrum = 1.4 * PI
    private var thBreath = 0.0
    private var thGuitar = 0.35 * PI
    private var thPiano = 1.15 * PI

    /** Seconds per bar of the current song for 16D AI Ultra; 0 = free-running orbits. */
    private var songBar = 0.0

    // Distance-compensated wet reverb weights per layer
    private var wetVocal = 0.35
    private var wetDrums = 0.25
    private var wetLowL = 0.45
    private var wetLowR = 0.45
    private var wetHighL = 0.50
    private var wetHighR = 0.50
    private var wetGuitar = 0.42
    private var wetPiano = 0.46

    // Zero-latency time-domain crossover states for Ultra AI stems
    private var aiBassSubL = 0.0
    private var aiBassSubR = 0.0
    private var aiDrumKickL = 0.0
    private var aiDrumKickR = 0.0
    private var aiDrumHiL = 0.0
    private var aiDrumHiR = 0.0
    private var aiOtherLowL = 0.0
    private var aiOtherLowR = 0.0
    private var aiBassCoeff = 0.015
    private var aiKickCoeff = 0.018
    private var aiDrumHiCoeff = 0.42
    private var aiOtherCoeff = 0.22

    // Near-ear vocal proximity warmth filter state
    private var proxLp = 0.0
    private var proxCoeff = 0.034
    private var proxBoost = 0.0
    private var proxTarget = 0.0

    // Click-free Theatre <-> Ultra AI crossfade state (1.2s glide)
    private var aiCrossfade = 0.0
    private var aiFadeStep = 0.000018
    private var aiHas6Stems = false

    private var control = 0
    private var age = 0
    private var master = 0.7
    private var aiMakeup = 1.0
    private val aiWarmL = Biquad()
    private val aiWarmR = Biquad()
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

    /**
     * Switch 16D Theatre / Ultra AI preset live from any thread.
     * Actual EQ/Hall update happens on the audio thread inside choreograph() — zero click/race.
     */
    fun setTheatreProfile(profile: SuroTheatreProfile) {
        theatreProfile = profile
    }

    /** Enable or disable Song-Aware Dynamic Scene Intelligence (verse intimacy vs. drop bloom). */
    fun setDynamicSceneEnabled(enabled: Boolean) {
        dynamicSceneEnabled = enabled
    }

    /**
     * Cleanly starts Ultra AI 16D session (keeps Theatre preset or defaults to HYPER_AI_ULTRA).
     * Call [processAiStems] per sample once AI stems are ready, or [process] while fallback runs.
     */
    fun startUltraAi(sampleRate: Int, profile: SuroTheatreProfile = SuroTheatreProfile.HYPER_AI_ULTRA) {
        if (sampleRate <= 0) {
            isActive = false
            return
        }
        if (sampleRate != sr) configure(sampleRate)
        mode = Suro4DMode.THEATRE
        theatreProfile = profile
        appliedTheatreProfile = profile
        isUltraAiActive = true
        setupMode()
        clear()
        isActive = true
    }

    /**
     * Trigger a click-free 1.2s glide into or out of Ultra AI stems mid-playback
     * (used when background AI splitting finishes while 16D Theatre fallback is playing).
     */
    fun setUltraAiBlendActive(active: Boolean) {
        isUltraAiActive = active
    }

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
        isUltraAiActive = false
        appliedTheatreProfile = theatreProfile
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
        // 7 ms buffer safely holds KEMAR ITD + Micro-Doppler propagation delay + interpolation margin
        allSources.forEach { it.allocate(stride, (0.0075 * rate).toInt() + 16) }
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

        // Zero-latency time-domain crossovers for Ultra AI multi-stem spatialization
        aiBassCoeff = 1.0 - exp(-2.0 * PI * 115.0 / rate)
        aiKickCoeff = 1.0 - exp(-2.0 * PI * 135.0 / rate)
        aiDrumHiCoeff = 1.0 - exp(-2.0 * PI * min(4200.0, rate * 0.42) / rate)
        aiOtherCoeff = 1.0 - exp(-2.0 * PI * min(1900.0, rate * 0.40) / rate)
        proxCoeff = 1.0 - exp(-2.0 * PI * 260.0 / rate)
        aiFadeStep = 1.0 / (1.20 * rate).coerceAtLeast(1.0)

        kickAttack = coeff(0.0018)
        kickRelease = coeff(0.080)
        slowAttack = coeff(0.035)
        slowRelease = coeff(0.200)
        punchUp = coeff(0.003)
        punchDown = coeff(0.130)
        energyShort = coeff(0.35)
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
        splitter.theatreClarity = (mode == Suro4DMode.THEATRE)
        when (mode) {
            Suro4DMode.THEATRE -> {
                val p = appliedTheatreProfile
                // 16D AI Ultra has its own balance: less sub bloom, fuller low mids, a little more air.
                // With isUltraAiActive false (16D Theatre) every value is the profile's, unchanged.
                val ai = isUltraAiActive
                val baseAirDb = max(level, p.airDb * airMult.coerceIn(0.6, 1.4))
                val airDb = if (ai) baseAirDb + AI_AIR_LIFT_DB else baseAirDb
                val bassDb = if (ai) p.bassDb - AI_BASS_TRIM_DB else p.bassDb
                val mudDb = if (ai) p.mudCutDb * AI_MUD_CUT_SCALE else p.mudCutDb
                aiMakeup = AI_MAKEUP * (0.68 / p.master)
                aiWarmL.peak(fs, 190.0, 0.9, AI_WARMTH_DB)
                aiWarmR.peak(fs, 190.0, 0.9, AI_WARMTH_DB)
                // Unrolled: a preset change runs this on the audio thread, so no arrayOf() here
                eqL[0].peak(fs, 62.0, 0.85, bassDb)
                eqR[0].peak(fs, 62.0, 0.85, bassDb)
                eqL[1].highShelf(fs, 10500.0, airDb)
                eqR[1].highShelf(fs, 10500.0, airDb)
                eqL[2].peak(fs, 320.0, 1.0, mudDb)
                eqR[2].peak(fs, 320.0, 1.0, mudDb)
                presence.peak(fs, 3200.0, 0.78, p.presenceDb)
                hall.setup(
                    rt60 = p.rt60,
                    preDelayMs = p.preDelayMs,
                    scale = p.hallScale,
                    dampHz = p.hallDampHz,
                    highPassHz = p.hallHpHz,
                )
                echoes.use(THEATRE_ECHOES, 5600.0)
                master = p.master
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
        aiWarmL.clear()
        aiWarmR.clear()
        crossL.clear()
        crossR.clear()
        swayLineL.clear()
        swayLineR.clear()
        crossLpL = 0.0
        crossLpR = 0.0
        sway = 0.0
        swayTarget = 0.0
        theta = 0.0
        // Staggered golden-ratio start angles so 16D feels wide and alive from millisecond 1
        thVocal = 0.0
        thMid = PI
        thHigh = 0.7 * PI
        thDrum = 1.4 * PI
        thBreath = 0.0
        thGuitar = 0.35 * PI
        thPiano = 1.15 * PI
        wetVocal = 0.35
        wetDrums = 0.25
        wetLowL = 0.45
        wetLowR = 0.45
        wetHighL = 0.50
        wetHighR = 0.50
        wetGuitar = 0.42
        wetPiano = 0.46
        aiBassSubL = 0.0
        aiBassSubR = 0.0
        aiDrumKickL = 0.0
        aiDrumKickR = 0.0
        aiDrumHiL = 0.0
        aiDrumHiR = 0.0
        aiOtherLowL = 0.0
        aiOtherLowR = 0.0
        proxLp = 0.0
        proxBoost = 0.0
        proxTarget = 0.0
        aiCrossfade = if (isUltraAiActive) 1.0 else 0.0
        aiHas6Stems = false
        sceneEnergy = 0.0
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

    /** Standard stereo mix entry point (4D Studio, 16D Theatre real-time, and 16D Live). */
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
        finalizeOutput(left, right)
    }

    /**
     * Hyper-Realistic Ultra AI 16D entry point (zero allocations, zero FFT pre-ringing).
     * Feeds pre-separated on-device AI stems directly into the 3D KEMAR HRTF + Micro-Doppler engine:
     *  - 4-Stem AI (SCNet / MDX-Net): pass vocals, drums, bass, other (leave guitar/piano = 0.0, has6Stems = false)
     *  - 6-Stem AI (HTDemucs 6s)    : pass guitar & piano stems with has6Stems = true for 10-emitter 3D space
     *  - If vocal stem was cleaned by De-Reverb AI, dry vocal spatial localization becomes hyper-realistic.
     */
    fun processAiStems(
        vocalL: Double,
        vocalR: Double,
        drumsL: Double,
        drumsR: Double,
        bassL: Double,
        bassR: Double,
        otherL: Double,
        otherR: Double,
        guitarL: Double = 0.0,
        guitarR: Double = 0.0,
        pianoL: Double = 0.0,
        pianoR: Double = 0.0,
        has6Stems: Boolean = false,
    ) {
        val rawSumL = vocalL + drumsL + bassL + otherL + guitarL + pianoL
        val rawSumR = vocalR + drumsR + bassR + otherR + guitarR + pianoR
        if (!isActive) {
            outLeft = rawSumL
            outRight = rawSumR
            return
        }
        if (entry < 1.0) entry = min(1.0, entry + 100.0 / sr)
        val e = entry
        val vL = vocalL * e
        val vR = vocalR * e
        val dL = drumsL * e
        val dR = drumsR * e
        val bL = bassL * e
        val bR = bassR * e
        val oL = otherL * e
        val oR = otherR * e
        val gL = guitarL * e
        val gR = guitarR * e
        val pL = pianoL * e
        val pR = pianoR * e

        aiHas6Stems = has6Stems
        isUltraAiActive = true

        // 1. Time-domain sub-splits (zero latency, exact phase reconstruction)
        aiBassSubL += (bL - aiBassSubL) * aiBassCoeff
        aiBassSubR += (bR - aiBassSubR) * aiBassCoeff
        val bassSub = 0.5 * (aiBassSubL + aiBassSubR)
        val bassUpperL = bL - aiBassSubL
        val bassUpperR = bR - aiBassSubR

        aiDrumKickL += (dL - aiDrumKickL) * aiKickCoeff
        aiDrumKickR += (dR - aiDrumKickR) * aiKickCoeff
        val drumKick = 0.5 * (aiDrumKickL + aiDrumKickR)
        val drumUpperL = dL - aiDrumKickL
        val drumUpperR = dR - aiDrumKickR
        aiDrumHiL += (drumUpperL - aiDrumHiL) * aiDrumHiCoeff
        aiDrumHiR += (drumUpperR - aiDrumHiR) * aiDrumHiCoeff
        val drumBody = 0.5 * (aiDrumHiL + aiDrumHiR)
        val drumSparkleL = drumUpperL - aiDrumHiL
        val drumSparkleR = drumUpperR - aiDrumHiR

        aiOtherLowL += (oL - aiOtherLowL) * aiOtherCoeff
        aiOtherLowR += (oR - aiOtherLowR) * aiOtherCoeff
        val otherHighL = oL - aiOtherLowL
        val otherHighR = oR - aiOtherLowR

        // 2. Preserve stereo vocal harmonies/doubles while orbiting lead singer cleanly
        val vocalLead = 0.5 * (vL + vR)
        val vocalSide = 0.5 * (vL - vR)

        // 3. Dynamic Scene Intelligence envelopes (kick punch, energy bloom, vocal activity)
        val lowSum = bassSub + drumKick
        val mag = abs(lowSum)
        fast += (mag - fast) * if (mag > fast) kickAttack else kickRelease
        slow += (mag - slow) * if (mag > slow) slowAttack else slowRelease
        val kick = ((fast - slow) / (slow + 0.03)).coerceIn(0.0, 1.0)
        punch += (kick - punch) * if (kick > punch) punchUp else punchDown

        val totalL = vL + dL + bL + oL + gL + pL
        val totalR = vR + dR + bR + oR + gR + pR
        val energy = 0.5 * (totalL * totalL + totalR * totalR)
        energyFast += (energy - energyFast) * energyShort
        energySlow += (energy - energySlow) * energyLong
        val vMag = abs(vocalLead)
        vocalEnv += (vMag - vocalEnv) * if (vMag > vocalEnv) vocalAttack else vocalRelease

        if (control == 0) choreograph()
        control = (control + 1) and (CONTROL - 1)
        if (age < 1 shl 30) age++

        // 4. Vocal proximity warmth (subtle low-mid intimacy when singer comes right beside your ear)
        val p = appliedTheatreProfile
        proxBoost += (proxTarget - proxBoost) * 0.0015
        val crispVoice = presence.process(vocalLead) * p.voiceGain
        proxLp += (crispVoice - proxLp) * proxCoeff
        val voice = crispVoice + proxLp * proxBoost

        val inst = sideMult * (1.0 + 0.09 * bloom)
        val midFeedL = (aiOtherLowL + bassUpperL * 0.65) * inst
        val midFeedR = (aiOtherLowR + bassUpperR * 0.65) * inst
        val highFeedL = (otherHighL + drumSparkleL * 0.85 + vocalSide * 0.75) * inst
        val highFeedR = (otherHighR + drumSparkleR * 0.85 - vocalSide * 0.75) * inst

        vocal.render(voice, shadeCoeff)
        drums.render(drumBody, shadeCoeff)
        lowL.render(midFeedL, shadeCoeff)
        lowR.render(midFeedR, shadeCoeff)
        highL.render(highFeedL, shadeCoeff)
        highR.render(highFeedR, shadeCoeff)

        // Rock-solid centered sub-bass + kick thump + warm bass stereo edge
        val subGain = (1.0 + 0.17 * punch) * mode.subGain * subMult
        var l = (bassSub + drumKick) * subGain + bassUpperL * 0.35
        var r = (bassSub + drumKick) * subGain + bassUpperR * 0.35
        for (source in stage) {
            l += source.outL
            r += source.outR
        }

        // Optional 6-stem dedicated Guitar & Piano 3D emitters
        var gOutL = 0.0
        var gOutR = 0.0
        var pOutL = 0.0
        var pOutR = 0.0
        if (has6Stems) {
            guitar.render(0.5 * (gL + gR) * inst, shadeCoeff)
            piano.render(0.5 * (pL + pR) * inst, shadeCoeff)
            gOutL = guitar.outL
            gOutR = guitar.outR
            pOutL = piano.outL
            pOutR = piano.outR
            l += gOutL + pOutL
            r += gOutR + pOutR
        }

        // Complete 360° wall reflections across all active AI stems
        echoes.process(
            vocal.outL * 0.36 +
                (lowL.outL + lowR.outL) * 0.42 +
                (highL.outL + highR.outL) * 0.40 +
                drums.outL * 0.24 +
                (gOutL + pOutL) * 0.38,
            vocal.outR * 0.36 +
                (lowL.outR + lowR.outR) * 0.42 +
                (highL.outR + highR.outR) * 0.40 +
                drums.outR * 0.24 +
                (gOutR + pOutR) * 0.38,
        )
        val echoScale = p.echoMix * refMult
        l += echoes.outL * echoScale
        r += echoes.outR * echoScale

        // Distance-compensated opposite-ear stereo hall
        val rawL =
            vocal.outL * (0.58 * wetVocal) +
                drums.outL * (0.28 * wetDrums) +
                lowL.outL * (0.48 * wetLowL) +
                lowR.outL * (0.48 * wetLowR) +
                highL.outL * (0.52 * wetHighL) +
                highR.outL * (0.52 * wetHighR) +
                gOutL * (0.48 * wetGuitar) +
                pOutL * (0.52 * wetPiano)
        val rawR =
            vocal.outR * (0.58 * wetVocal) +
                drums.outR * (0.28 * wetDrums) +
                lowL.outR * (0.48 * wetLowL) +
                lowR.outR * (0.48 * wetLowR) +
                highL.outR * (0.52 * wetHighL) +
                highR.outR * (0.52 * wetHighR) +
                gOutR * (0.48 * wetGuitar) +
                pOutR * (0.52 * wetPiano)

        val drive = p.hallDrive * (1.0 + 0.26 * bloom)
        val sendL = (0.70 * rawR + 0.30 * rawL) * drive
        val sendR = (0.70 * rawL + 0.30 * rawR) * drive
        hall.processStereo(sendL, sendR)

        val room = p.hallMix * refMult * duck * AI_ROOM
        val hl = hall.outL * room
        val hr = hall.outR * room
        rearL.render(hl * 0.58, shadeCoeff)
        rearR.render(hr * 0.58, shadeCoeff)

        mixL = l + hl * 0.55 + rearL.outL + rearR.outL
        mixR = r + hr * 0.55 + rearL.outR + rearR.outR

        finalizeOutput(rawSumL, rawSumR)
    }

    /**
     * Smoothly blends between instant real-time Theatre output and Ultra AI output over 1.2s
     * so switching mid-song when AI splitting completes is completely seamless.
     */
    fun nextCrossfadeFactor(): Double {
        val target = if (isUltraAiActive) 1.0 else 0.0
        aiCrossfade =
            when {
                aiCrossfade < target -> min(target, aiCrossfade + aiFadeStep)
                aiCrossfade > target -> max(target, aiCrossfade - aiFadeStep)
                else -> aiCrossfade
            }
        return aiCrossfade
    }

    private fun finalizeOutput(fallbackL: Double, fallbackR: Double) {
        var l = mixL
        var r = mixR
        for (i in 0 until 3) {
            l = eqL[i].process(l)
            r = eqR[i].process(r)
        }

        if (isUltraAiActive) {
            l = aiWarmL.process(l)
            r = aiWarmR.process(r)
        }

        if (mode == Suro4DMode.THEATRE) {
            // AI Ultra is brought up to the source's loudness; the look-ahead limiter holds the peaks
            val boost = if (isUltraAiActive) aiMakeup else 1.0
            limiter.process(softSaturate(l * master) * boost, softSaturate(r * master) * boost)
        } else {
            limiter.process(l * master, r * master)
        }
        outLeft = limiter.outL
        outRight = limiter.outR

        // Self-healing: one NaN inside a reverb or filter would otherwise mute audio for ever.
        if (!outLeft.isFinite() || !outRight.isFinite()) {
            clear()
            outLeft = fallbackL
            outRight = fallbackR
        }
    }

    private fun softSaturate(x: Double): Double {
        val ax = abs(x)
        if (ax <= 0.84) return x
        val over = (ax - 0.84) / 0.16
        val shaped = 0.84 + 0.16 * (over / (1.0 + over))
        return if (x < 0.0) -shaped else shaped
    }

    // ---------------------------------------------------------------- 4D: warm studio speakers (untouched)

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

    // ---------------------------------------------------------------- 16D Theatre (real-time) & 16D Live (untouched)

    private fun immersive(left: Double, right: Double) {
        aiHas6Stems = false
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

        if (mode == Suro4DMode.THEATRE) {
            theatre(low, voiceIn)
            return
        }

        // ---- 16D Live (untouched) ----
        val voice = presence.process(voiceIn)
        val inst = mode.sideGain * sideMult * (1.0 + 0.10 * bloom)

        vocal.render(voice, shadeCoeff)
        drums.render(splitter.drums, shadeCoeff)
        lowL.render(splitter.lowL * inst, shadeCoeff)
        lowR.render(splitter.lowR * inst, shadeCoeff)
        highL.render(splitter.highL * inst, shadeCoeff)
        highR.render(splitter.highR * inst, shadeCoeff)

        val bass = low * (1.0 + 0.22 * punch) * mode.subGain * subMult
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
        hall.process(send * (1.0 + 0.35 * bloom) * LIVE_HALL_DRIVE)
        // the hall steps back while the singer sings and blooms in the gaps
        val room = mode.reflectionMix * refMult * duck
        val hl = hall.outL * room
        val hr = hall.outR * room
        rearL.render(hl * 0.6, shadeCoeff)
        rearR.render(hr * 0.6, shadeCoeff)
        mixL = l + hl * 0.65 + rearL.outL + rearR.outL
        mixR = r + hr * 0.65 + rearL.outR + rearR.outR
    }

    /**
     * 16D Theatre Real-Time Multi-Layer HRTF Renderer (instant 0-second playback):
     *  - Sub-bass (< 115 Hz) anchored solid in center (0% spin, 0% reverb mud)
     *  - 6 independent 3D KEMAR HRTF sources moving CW, CCW, overhead & near–far with Micro-Doppler
     *  - Full-layer wall reflections + distance-compensated opposite-ear stereo hall wrapped from behind
     */
    private fun theatre(low: Double, voiceIn: Double) {
        val p = appliedTheatreProfile
        proxBoost += (proxTarget - proxBoost) * 0.0015
        val crispVoice = presence.process(voiceIn) * p.voiceGain
        proxLp += (crispVoice - proxLp) * proxCoeff
        val voice = crispVoice + proxLp * proxBoost
        val inst = sideMult * (1.0 + 0.08 * bloom)

        vocal.render(voice, shadeCoeff)
        drums.render(splitter.drums, shadeCoeff)
        lowL.render(splitter.lowL * inst, shadeCoeff)
        lowR.render(splitter.lowR * inst, shadeCoeff)
        highL.render(splitter.highL * inst, shadeCoeff)
        highR.render(splitter.highR * inst, shadeCoeff)

        // Rock-solid centered sub-bass with punchy kick breathing
        val bass = low * (1.0 + 0.16 * punch) * mode.subGain * subMult
        var l = bass
        var r = bass
        for (source in stage) {
            l += source.outL
            r += source.outR
        }

        // Complete wall reflections covering ALL orbiting layers on both ears
        echoes.process(
            vocal.outL * 0.36 + (lowL.outL + lowR.outL) * 0.42 + (highL.outL + highR.outL) * 0.40 + drums.outL * 0.22,
            vocal.outR * 0.36 + (lowL.outR + lowR.outR) * 0.42 + (highL.outR + highR.outR) * 0.40 + drums.outR * 0.22,
        )
        val echoScale = p.echoMix * refMult
        l += echoes.outL * echoScale
        r += echoes.outR * echoScale

        // Distance-compensated reverb feed: far instruments bloom richly into the hall, close ones stay crisp
        val rawL =
            vocal.outL * (0.56 * wetVocal) +
                drums.outL * (0.28 * wetDrums) +
                lowL.outL * (0.48 * wetLowL) +
                lowR.outL * (0.48 * wetLowR) +
                highL.outL * (0.52 * wetHighL) +
                highR.outL * (0.52 * wetHighR)
        val rawR =
            vocal.outR * (0.56 * wetVocal) +
                drums.outR * (0.28 * wetDrums) +
                lowL.outR * (0.48 * wetLowL) +
                lowR.outR * (0.48 * wetLowR) +
                highL.outR * (0.52 * wetHighL) +
                highR.outR * (0.52 * wetHighR)

        // Opposite-ear spatial contrast: dry sound on Left blooms theatre space across Right & Rear
        val drive = p.hallDrive * (1.0 + 0.24 * bloom)
        val sendL = (0.68 * rawR + 0.32 * rawL) * drive
        val sendR = (0.68 * rawL + 0.32 * rawR) * drive
        hall.processStereo(sendL, sendR)

        val room = p.hallMix * refMult * duck
        val hl = hall.outL * room
        val hr = hall.outR * room
        rearL.render(hl * 0.58, shadeCoeff)
        rearR.render(hr * 0.58, shadeCoeff)

        mixL = l + hl * 0.55 + rearL.outL + rearR.outL
        mixR = r + hr * 0.55 + rearL.outR + rearR.outR
    }

    /** Runs every CONTROL samples: choreographs every layer in 3D space. */
    private fun choreograph() {
        bpm = splitter.bpm
        val tempo = if (bpm > 0) bpm else 110.0
        val dt = CONTROL.toDouble() / sr
        val live = mode == Suro4DMode.LIVE

        // Apply any queued Theatre / Ultra AI preset change safely on the audio thread
        if (!live) {
            val requested = theatreProfile
            if (appliedTheatreProfile != requested) {
                appliedTheatreProfile = requested
                setupMode()
            }
        }

        // Dynamic Scene Intelligence: detects quiet verse vs. chorus/drop transitions
        val ratio = sqrt((energyFast + 1e-6) / (energySlow + 1e-6))
        val target = if (age > 3 * sr) ((ratio - 1.06) * 2.4).coerceIn(0.0, 1.0) else 0.0
        bloom += (target - bloom) * (dt / if (target > bloom) 0.45 else 1.8)
        val rawScene = ((ratio - 0.72) / 0.65).coerceIn(0.0, 1.0)
        sceneEnergy += (rawScene - sceneEnergy) * (dt / 1.2)

        val singing = (vocalEnv / (sqrt(energyFast) + 1e-4)).coerceIn(0.0, 1.0)
        val duckDepth = if (live) 0.40 else 0.15
        duck += (1.0 - duckDepth * singing - duck) * (dt / 0.15)

        if (!live) {
            choreographTheatre(dt)
            return
        }

        // ---- 16D Live choreography (untouched) ----
        val beats = ((18.0 * tempo / 240.0).roundToInt() * 4).coerceAtLeast(4)
        val period = beats * 60.0 / tempo
        if (moving) theta = (theta + 2.0 * PI * dt * speed / period) % (2.0 * PI)

        val one = sin(theta)
        val two = sin(2.0 * theta)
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
        for (source in allSources) source.glide()
    }

    /**
     * Song-Aware Polyrhythmic 16D Theatre & Ultra AI Choreography:
     *  - Vocal         : Clockwise full 360° + organic near–far glide + close proximity warmth
     *  - Mid BG L & R  : Anti-Clockwise wide counter-orbit (170° apart, opposite heights & distances)
     *  - Highs L & R   : Clockwise fast overhead helix (+28° to +68° elevation on drops)
     *  - Drums/Snare   : Anti-Clockwise lower plane arc + kick-reactive closeness
     *  - Guitar (6s)   : Clockwise mid-low diagonal orbit (+22° to -8°)
     *  - Piano (6s)    : Anti-Clockwise elevated halo (+18° to +38°)
     *  - Rear Hall L/R : Enveloping rear-elevated room wrap
     */
    /** 16D AI Ultra: orbit periods lock to whole bars of the song. 0 (no steady beat) = free-running. */
    fun setSongTempo(bpm: Double) {
        songBar = if (bpm >= 40.0) 240.0 / bpm else 0.0
    }

    /**
     * 16D AI Ultra: puts every orbit where it belongs at [songSeconds], so a replay or a seek shows the
     * same movement at the same point of the song. Allocation-free.
     */
    fun alignOrbit(songSeconds: Double) {
        if (!isUltraAiActive || songBar <= 0.0) return
        val p = appliedTheatreProfile
        val t = songSeconds * speed
        fun phase(start: Double, direction: Double, period: Double): Double {
            val turn = (start + direction * 2.0 * PI * t / barLocked(period)) % (2.0 * PI)
            return if (turn < 0.0) turn + 2.0 * PI else turn
        }
        thVocal = phase(0.0, 1.0, p.vocalPeriod)
        thMid = phase(PI, -1.0, p.midPeriod)
        thHigh = phase(0.7 * PI, 1.0, p.highPeriod)
        thDrum = phase(1.4 * PI, -1.0, p.drumPeriod)
        thBreath = phase(0.0, 1.0, p.breathPeriod)
        thGuitar = phase(0.35 * PI, 1.0, p.midPeriod * 0.84)
        thPiano = phase(1.15 * PI, -1.0, p.midPeriod * 1.16)
    }

    private fun barLocked(seconds: Double): Double =
        if (isUltraAiActive && songBar > 0.0) max(1.0, round(seconds / songBar)) * songBar else seconds

    private fun choreographTheatre(dt: Double) {
        val p = appliedTheatreProfile
        val tau = 2.0 * PI

        // Dynamic Scene Intelligence: quiet verses glide smoothly/intimately; drops accelerate & expand
        // Bar-locked AI orbits keep a steady speed (drops still widen the stage through depth and bloom)
        val tempoLocked = isUltraAiActive && songBar > 0.0
        val sceneSpeed = if (dynamicSceneEnabled && !tempoLocked) 0.86 + 0.28 * sceneEnergy + 0.10 * bloom else 1.0
        val sceneDepthScale = if (dynamicSceneEnabled) 0.90 + 0.20 * sceneEnergy + 0.12 * bloom else 1.0
        val dopplerSamples = p.dopplerMs * 0.001 * sr * depth

        if (moving) {
            val step = tau * dt * speed * sceneSpeed
            thVocal = (thVocal + step / barLocked(p.vocalPeriod)) % tau
            thMid = (thMid - step / barLocked(p.midPeriod) + tau) % tau
            thHigh = (thHigh + step / barLocked(p.highPeriod)) % tau
            thDrum = (thDrum - step / barLocked(p.drumPeriod) + tau) % tau
            thBreath = (thBreath + step / barLocked(p.breathPeriod)) % tau
            if (aiHas6Stems) {
                thGuitar = (thGuitar + step / barLocked(p.midPeriod * 0.84)) % tau
                thPiano = (thPiano - step / barLocked(p.midPeriod * 1.16) + tau) % tau
            }
        }

        // Intimate verses pull the singer slightly closer; choruses open the room deeper
        val near = if (dynamicSceneEnabled) (p.nearDist - 0.03 * (1.0 - sceneEnergy)).coerceAtLeast(0.72) else p.nearDist
        val far = if (dynamicSceneEnabled) p.farDist + 0.18 * bloom else p.farDist
        val midDist = 0.5 * (near + far)
        val halfSpan = 0.5 * (far - near) * depth * sceneDepthScale

        // 1. Vocal: smooth clockwise 360° + organic near–far glide + proximity warmth
        val vAz = thVocal * DEG
        val vEl = 8.0 + 6.0 * sin(thVocal * 2.0 + 0.4)
        val vWave = -0.45 * cos(thVocal) + 0.55 * sin(thBreath)
        val vDist = (midDist + halfSpan * 0.90 * vWave).coerceIn(0.72, 2.25)
        wetVocal = aimTheatre(vocal, vAz, vEl, vDist, p.extraPan, dopplerSamples, near, far)
        // Near-ear proximity warmth peaks softly (+1.7 dB at 260 Hz) when singer glides close
        proxTarget = ((0.98 - vDist) / 0.26).coerceIn(0.0, 1.0) * 0.22 * depth

        // 2. Mid BG Music L & R: anti-clockwise opposite pair, breathing in & out alternately
        val mAzL = thMid * DEG
        val mAzR = mAzL + 170.0
        val mElWave = 12.0 * sin(thMid + thBreath * 0.5)
        val mDistWave = sin(thMid - thBreath)
        val mDistL = (midDist + halfSpan * 0.85 * mDistWave).coerceIn(0.74, 2.25)
        val mDistR = (midDist - halfSpan * 0.85 * mDistWave).coerceIn(0.74, 2.25)
        wetLowL = aimTheatre(lowL, mAzL, mElWave, mDistL, p.extraPan * 0.92, dopplerSamples * 0.85, near, far)
        wetLowR = aimTheatre(lowR, mAzR, -mElWave, mDistR, p.extraPan * 0.92, dopplerSamples * 0.85, near, far)

        // 3. Highs / Sparkles / Flute: clockwise overhead helix floating above the head
        val hAzL = thHigh * DEG
        val hAzR = hAzL + 155.0
        val hElBase = p.highElevBase + 10.0 * bloom
        val hElL = hElBase + p.highElevSwing * sin(thHigh + 0.6)
        val hElR = hElBase - p.highElevSwing * sin(thHigh + 0.6)
        val hDistL = (midDist + halfSpan * 0.95 * cos(thHigh + thBreath)).coerceIn(0.74, 2.25)
        val hDistR = (midDist - halfSpan * 0.95 * cos(thHigh + thBreath)).coerceIn(0.74, 2.25)
        wetHighL = aimTheatre(highL, hAzL, hElL, hDistL, p.extraPan * 1.05, dopplerSamples, near, far)
        wetHighR = aimTheatre(highR, hAzR, hElR, hDistR, p.extraPan * 1.05, dopplerSamples, near, far)

        // 4. Drums / Percussion: anti-clockwise lower figure-8 sway, kicks step forward
        val dAz = 68.0 * sin(thDrum) * depth + 22.0 * sin(2.0 * thDrum) * depth
        val dEl = -10.0 + 6.0 * cos(thDrum)
        val dDist = (midDist - 0.12 + halfSpan * 0.45 * sin(thDrum + 0.8) - 0.16 * punch).coerceIn(near, far)
        wetDrums = aimTheatre(drums, dAz, dEl, dDist, p.extraPan * 0.72, dopplerSamples * 0.45, near, far)

        // 5. Optional 6-Stem AI Guitar & Piano dedicated 3D orbits
        if (aiHas6Stems) {
            val gAz = thGuitar * DEG
            val gEl = 6.0 + 14.0 * cos(thGuitar + 0.3)
            val gDist = (midDist + halfSpan * 0.82 * sin(thGuitar - 0.5)).coerceIn(0.76, 2.25)
            wetGuitar = aimTheatre(guitar, gAz, gEl, gDist, p.extraPan * 0.96, dopplerSamples * 0.90, near, far)

            val pAz = thPiano * DEG
            val pEl = 24.0 + 12.0 * sin(thPiano + thBreath * 0.4)
            val pDist = (midDist + halfSpan * 0.88 * cos(thPiano + 0.7)).coerceIn(0.76, 2.25)
            wetPiano = aimTheatre(piano, pAz, pEl, pDist, p.extraPan * 0.94, dopplerSamples * 0.90, near, far)
        }

        // 6. Rear stereo hall emitters wrap gently from behind and above
        val rearSway = 14.0 * sin(thBreath) * depth
        aim(rearL, -132.0 + rearSway, 16.0 + 6.0 * bloom, 1.0)
        aim(rearR, 132.0 + rearSway, 16.0 + 6.0 * bloom, 1.0)

        for (source in allSources) source.glide()
    }

    /**
     * Theatre & Ultra AI 3D placement with Micro-Doppler propagation & zero near-ear peak spike:
     *  - Controlled inverse-distance dry attenuation (max 1.10x close, smooth drop when far)
     *  - Asymmetric binaural pan: gentle +1.2 dB near-ear intimacy, deep far-ear attenuation
     *  - Subtle distance air absorption (max 40% gentle softening — zero muffling)
     *  - Acoustic propagation delay (Micro-Doppler) proportional to normalized distance
     *  - Returns distance-compensated reverb send weight so far sounds bloom genuinely into the hall
     */
    private fun aimTheatre(
        source: Source,
        azimuth: Double,
        elevation: Double,
        distance: Double,
        extraPan: Double,
        dopplerSamples: Double,
        nearRef: Double,
        farRef: Double,
    ): Double {
        var az = azimuth % 360.0
        if (az < 0) az += 360.0
        val el = elevation.coerceIn(-30.0, 90.0)
        if (abs(az - source.aimedAz) > 1.0 || abs(el - source.aimedEl) > 1.0) {
            interpolate(az, el, source)
            source.aimedAz = az
            source.aimedEl = el
        }
        val azRad = az / DEG
        val elRad = el / DEG
        val lateral = sin(azRad) * cos(elRad)
        val front = cos(azRad)
        val dist = distance.coerceIn(0.72, 2.25)

        val level = (1.0 / dist.pow(0.62)).coerceAtMost(1.10)
        val nearFactor = (1.12 / dist).coerceIn(0.65, 1.18)
        val sideMag = (abs(lateral) * extraPan * nearFactor * depth).coerceIn(0.0, 0.85)
        val nearEar = 1.0 + 0.14 * sideMag
        val farEar = (1.0 - 0.80 * sideMag).coerceAtLeast(0.20)
        if (lateral >= 0.0) {
            source.gainL = level * farEar
            source.gainR = level * nearEar
        } else {
            source.gainL = level * nearEar
            source.gainR = level * farEar
        }

        // Micro-Doppler acoustic propagation delay (musically transparent, hyper-realistic depth cue)
        val span = max(0.35, farRef - nearRef)
        val distNorm = ((dist - nearRef) / span).coerceIn(0.0, 1.2)
        source.targetPropDelay = distNorm * dopplerSamples

        val farAir = ((dist - 0.86) / 1.35).coerceIn(0.0, 1.0) * 0.25
        // Behind the head: AI Ultra darkens and softens a source more, so front and back are easier to tell apart
        val rearShade = if (isUltraAiActive) AI_REAR_SHADE else 0.15
        val behind = if (isUltraAiActive && front < 0.0) 1.0 + AI_REAR_LEVEL_DROP * front else 1.0
        source.gainL *= behind
        source.gainR *= behind
        val rearAir = if (front < 0.0) -front * rearShade * depth else 0.0
        source.shade = (farAir + rearAir).coerceIn(0.0, if (isUltraAiActive) AI_MAX_SHADE else 0.40)

        // Distance-compensated wet send: dividing by dry level keeps far-field hall bloom strong
        val farFrac = ((dist - 0.78) / 1.22).coerceIn(0.0, 1.18)
        val rearFrac = if (front < 0.0) -front * 0.22 else 0.0
        val targetWet = 0.18 + 0.70 * farFrac + rearFrac
        return (targetWet / level).coerceIn(0.15, 1.48)
    }

    /** Original placement used by 16D Live (untouched). */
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
        val pan = 0.18
        source.gainL = level * (1.0 - pan * depth * lateral)
        source.gainR = level * (1.0 + pan * depth * lateral)
        source.targetPropDelay = 0.0
        // air damping behind the head
        source.shade = if (front < 0) -front * 0.45 * depth else 0.0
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

    /** One layer placed in 3D: air damping, propagation + ear delays, then the two HRTF filters. */
    private class Source {
        val targetL = DoubleArray(TAPS)
        val targetR = DoubleArray(TAPS)
        private val coefL = DoubleArray(TAPS)
        private val coefR = DoubleArray(TAPS)
        var targetDelayL = 0.0
        var targetDelayR = 0.0
        var targetPropDelay = 0.0
        var gainL = 1.0
        var gainR = 1.0
        var shade = 0.0
        var aimedAz = -999.0
        var aimedEl = -999.0
        var outL = 0.0
        var outR = 0.0

        private var delayL = 0.0
        private var delayR = 0.0
        private var propDelay = 0.0
        private var maxReadDelay = 6.0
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
            maxReadDelay = max(4.0, (maxDelay - 2).toDouble())
        }

        fun clear() {
            line.clear()
            histL.fill(0.0)
            histR.fill(0.0)
            histPos = 0
            low = 0.0
            propDelay = 0.0
            targetPropDelay = 0.0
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
                propDelay = targetPropDelay
                smoothL = gainL
                smoothR = gainR
                smoothShade = shade
                fresh = false
            }
            delayL += (targetDelayL - delayL) * 0.004
            delayR += (targetDelayR - delayR) * 0.004
            propDelay += (targetPropDelay - propDelay) * 0.0012
            smoothL += (gainL - smoothL) * 0.002
            smoothR += (gainR - smoothR) * 0.002
            smoothShade += (shade - smoothShade) * 0.002

            low += (input - low) * shadeCoeff
            line.write(input + (low - input) * smoothShade)
            histPos = if (histPos == 0) size - 1 else histPos - 1
            val readL = (delayL + propDelay + 1.0).coerceIn(1.0, maxReadDelay)
            val readR = (delayR + propDelay + 1.0).coerceIn(1.0, maxReadDelay)
            val xl = line.read(readL)
            val xr = line.read(readR)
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

    /**
     * Pre-delay, independent stereo diffusers, and an 8-line modulated feedback network.
     *  - process()       : original mono-in FDN for 4D Studio & 16D Live (untouched)
     *  - processStereo() : true symmetric 4+4 unitary coupled stereo FDN for 16D Theatre & Ultra AI
     */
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
        private var diffusersR = Array(3) { DoubleArray(1) }
        private val diffuserPosR = IntArray(3)
        private var pre = Line(4)
        private var preR = Line(4)
        private var preMax = 1
        private var preSamples = 1
        private val highPass = Biquad()
        private val highPassR = Biquad()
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
            diffusersR = Array(3) { DoubleArray((DIFFUSER_MS[it] * 0.001 * rate).toInt().coerceAtLeast(2)) }
            preMax = (0.07 * rate).toInt().coerceAtLeast(4)
            pre = Line(preMax)
            preR = Line(preMax)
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
            preSamples = (preDelayMs * 0.001 * rate - length[0] + swing).toInt().coerceIn(1, preMax)
            damp = 1.0 - exp(-2.0 * PI * min(dampHz, rate * 0.45) / rate)
            highPass.highPass(rate.toDouble(), highPassHz)
            highPassR.highPass(rate.toDouble(), highPassHz)
            norm = sqrt(1.0 - mean) / 2.83
        }

        fun clear() {
            lines.forEach { it.fill(0.0) }
            diffusers.forEach { it.fill(0.0) }
            diffuserPos.fill(0)
            diffusersR.forEach { it.fill(0.0) }
            diffuserPosR.fill(0)
            damped.fill(0.0)
            pre.clear()
            preR.clear()
            highPass.clear()
            highPassR.clear()
            clock = 0
            lfo = 0.0
            outL = 0.0
            outR = 0.0
        }

        /** Mono hall input used by 4D Studio and 16D Live (100% untouched). */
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

        /**
         * True symmetric stereo hall for 16D Theatre & Ultra AI:
         *  - Independent 3-stage allpass diffusion per channel
         *  - Left bank {0,3,4,7} (mean 47.1 ms) & Right bank {1,2,5,6} (mean 47.7 ms) with matched LFO shimmer
         *  - Strictly unitary 4+4 Householder + Givens cross-coupling (0.96^2 + 0.28^2 = 1.0)
         */
        fun processStereo(inputL: Double, inputR: Double) {
            pre.write(highPass.process(inputL))
            preR.write(highPassR.process(inputR))
            var xL = pre.tap(preSamples)
            var xR = preR.tap(preSamples)

            for (i in 0 until 3) {
                val bufL = diffusers[i]
                val pL = diffuserPos[i]
                val yL = bufL[pL] - 0.6 * xL
                bufL[pL] = xL + 0.6 * yL
                diffuserPos[i] = if (pL + 1 >= bufL.size) 0 else pL + 1
                xL = yL

                val bufR = diffusersR[i]
                val pR = diffuserPosR[i]
                val yR = bufR[pR] - 0.6 * xR
                bufR[pR] = xR + 0.6 * yR
                diffuserPosR[i] = if (pR + 1 >= bufR.size) 0 else pR + 1
                xR = yR
            }

            lfo += lfoStep
            if (lfo >= 1.0) lfo -= 1.0
            val wave = 4.0 * abs(lfo - 0.5) - 1.0
            clock++
            for (i in 0 until 8) {
                val mod =
                    when (i) {
                        0, 1 -> swing * wave
                        4, 5 -> -swing * wave
                        else -> 0.0
                    }
                val d = length[i] + mod
                val whole = d.toInt()
                val a = lines[i][(clock - whole) and masks[i]]
                val b = lines[i][(clock - whole - 1) and masks[i]]
                v[i] = a + (b - a) * (d - whole)
            }

            // Orthogonal 4x4 Householder per bank
            val sumL = v[0] + v[3] + v[4] + v[7]
            val sumR = v[1] + v[2] + v[5] + v[6]
            val h0 = v[0] - 0.5 * sumL
            val h3 = v[3] - 0.5 * sumL
            val h4 = v[4] - 0.5 * sumL
            val h7 = v[7] - 0.5 * sumL
            val h1 = v[1] - 0.5 * sumR
            val h2 = v[2] - 0.5 * sumR
            val h5 = v[5] - 0.5 * sumR
            val h6 = v[6] - 0.5 * sumR

            // Unitary L/R stereo cross-bloom (preserves initial contrast, merges smoothly in tail)
            val m0 = 0.96 * h0 + 0.28 * h1
            val m1 = 0.96 * h1 - 0.28 * h0
            val m3 = 0.96 * h3 + 0.28 * h2
            val m2 = 0.96 * h2 - 0.28 * h3
            val m4 = 0.96 * h4 + 0.28 * h5
            val m5 = 0.96 * h5 - 0.28 * h4
            val m7 = 0.96 * h7 + 0.28 * h6
            val m6 = 0.96 * h6 - 0.28 * h7

            val c = clock
            damped[0] += (m0 - damped[0]) * damp
            damped[1] += (m1 - damped[1]) * damp
            damped[2] += (m2 - damped[2]) * damp
            damped[3] += (m3 - damped[3]) * damp
            damped[4] += (m4 - damped[4]) * damp
            damped[5] += (m5 - damped[5]) * damp
            damped[6] += (m6 - damped[6]) * damp
            damped[7] += (m7 - damped[7]) * damp

            lines[0][c and masks[0]] = xL + damped[0] * gain[0] + 1e-20
            lines[3][c and masks[3]] = xL + damped[3] * gain[3] + 1e-20
            lines[4][c and masks[4]] = xL + damped[4] * gain[4] + 1e-20
            lines[7][c and masks[7]] = xL + damped[7] * gain[7] + 1e-20

            lines[1][c and masks[1]] = xR + damped[1] * gain[1] + 1e-20
            lines[2][c and masks[2]] = xR + damped[2] * gain[2] + 1e-20
            lines[5][c and masks[5]] = xR + damped[5] * gain[5] + 1e-20
            lines[6][c and masks[6]] = xR + damped[6] * gain[6] + 1e-20

            val lBank = v[0] - v[3] + v[4] - v[7]
            val rBank = v[1] - v[2] + v[5] - v[6]
            val lCross = v[1] + v[2] - v[5] - v[6]
            val rCross = v[0] + v[3] - v[4] - v[7]
            outL = (lBank * 1.30 + lCross * 0.55) * norm
            outR = (rBank * 1.30 + rCross * 0.55) * norm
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
        var theatreClarity = false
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
        private var vocalWeightTheatre = DoubleArray(0)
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
            // Original weight kept untouched for 16D Live
            vocalWeight = DoubleArray(bins) { ramp(it * hz, 120.0, 230.0) * (1.0 - 0.65 * ramp(it * hz, 5000.0, 10000.0)) }
            // Crisp full-clarity vocal band for 16D Theatre (100% open to 7.2 kHz, lets hi-hat sparkles float overhead)
            vocalWeightTheatre =
                DoubleArray(bins) { ramp(it * hz, 145.0, 260.0) * (1.0 - 0.45 * ramp(it * hz, 7200.0, 12500.0)) }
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
            val vWeights = if (theatreClarity) vocalWeightTheatre else vocalWeight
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
                val vw = vWeights[k]
                val voice = c * vw
                // centred instruments outside the voice band are shared out between the two sides
                val other = c * (1.0 - vw)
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

        const val LIVE_HALL_DRIVE = 3.7

        const val MASTER_STUDIO = 0.72
        const val MASTER_LIVE = 0.51

        // 16D AI Ultra only
        const val AI_MAKEUP = 1.51 // +3.6 dB, for the default profile (master 0.68)
        const val AI_BASS_TRIM_DB = 1.6
        const val AI_MUD_CUT_SCALE = 0.25
        const val AI_AIR_LIFT_DB = 1.0
        const val AI_REAR_SHADE = 0.55
        const val AI_MAX_SHADE = 0.60
        const val AI_REAR_LEVEL_DROP = 0.16
        const val AI_WARMTH_DB = 1.8
        const val AI_ROOM = 1.22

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
                doubleArrayOf(14.7, 0.0, 0.08, 0.02),
                doubleArrayOf(21.3, 1.0, 0.02, 0.08),
                doubleArrayOf(31.7, 0.0, 0.02, 0.07),
                doubleArrayOf(39.1, 1.0, 0.07, 0.02),
                doubleArrayOf(51.4, 0.0, 0.04, 0.03),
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
