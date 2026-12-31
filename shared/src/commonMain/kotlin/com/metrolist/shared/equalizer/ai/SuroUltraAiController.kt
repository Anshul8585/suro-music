/*
 * Suro Music — 16D AI Ultra Playback & UI Controller (pure KMP commonMain: Android + iOS)
 * Needs Kotlin 2.1.20+ (kotlin.concurrent.atomics).
 *
 * Bridges:
 *  - 5 main buttons: Normal, 4D Studio, 16D Theatre, 16D Live, 16D AI Ultra
 *  - 4 sub-presets under 16D AI Ultra, 3-pack first-tap download sheet, "Ready!" banner
 *  - SuroAiModelManager (opt-in downloads, LRU cache) and SuroAiStemEngine (offline separation)
 *
 * Audio-thread contract for processFrame(): no allocation, no file I/O, no coroutine launch, no blocking.
 *  - A finished stream is handed over as a fully built "voice" (stream + its own spatializer + delay line)
 *    through one AtomicReference; a generation counter retires voices of an older track.
 *  - spatializer.start() is guarded by a try-lock. While a mode change holds it, the audio thread repeats
 *    its last sample instead of waiting.
 *  - The AI path is delayed by the Theatre splitter latency, so the 1.2 s crossfade lines up sample for sample.
 */

@file:OptIn(ExperimentalAtomicApi::class)

package com.metrolist.shared.equalizer.ai

import com.metrolist.shared.equalizer.Suro16DSpatializer
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.equalizer.SuroTheatreProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.max
import kotlin.math.min

/** The 5 main mode buttons. */
enum class SuroAudioModeSelection(
    val label: String,
    val isOptionalAi: Boolean = false,
) {
    NORMAL("Normal"),
    STUDIO_4D("4D Studio"),
    THEATRE_16D("16D Theatre"),
    LIVE_16D("16D Live"),
    ULTRA_AI_16D("16D AI Ultra", isOptionalAi = false),
}

/** Sub-presets shown under 16D AI Ultra. */
enum class SuroAiUltraPreset(
    val label: String,
    val profile: SuroTheatreProfile,
) {
    DEFAULT("Default", SuroTheatreProfile.HYPER_AI_ULTRA),
    BALANCED("Balanced", SuroTheatreProfile.BALANCED_16D),
    EXTREME_360("Extreme 360°", SuroTheatreProfile.EXTREME_360),
    DREAMY_HALL("Dreamy Hall", SuroTheatreProfile.DREAMY_HALL),
}

/** One of the 3 rows of the first-tap download sheet. */
data class SuroAiPackOption(
    val tier: SuroAiPackTier,
    val title: String,
    /** Size of the pack on this phone, and what is still left to download. */
    val packBytes: Long,
    val remainingBytes: Long,
    val recommended: Boolean,
    val installed: Boolean,
    /** Set when this phone lacks the RAM for part of the pack. */
    val note: String?,
)

/** Transient banner; [id] changes on every new showing. */
data class SuroUltraBanner(
    val id: Int,
    val message: String,
)

/** High-level playback state exposed to Android Jetpack Compose & iOS SwiftUI. */
sealed interface SuroUltraAiState {
    data object Idle : SuroUltraAiState

    data class NeedsPackDownload(
        val recommendedTier: SuroAiPackTier,
        val remainingBytes: Long,
        val deviceRamMb: Int,
        val options: List<SuroAiPackOption>,
    ) : SuroUltraAiState

    data class DownloadingPack(
        val tier: SuroAiPackTier,
        val progress: Float,
        val detail: String,
    ) : SuroUltraAiState

    data class SplittingWithFallback(
        val songKey: String,
        val stage: SuroAiSplitStage,
        val progress: Float,
        val detail: String,
    ) : SuroUltraAiState

    data class ActiveUltraAi(
        val songKey: String,
        val stemCount: Int,
        val deReverbed: Boolean,
        val fromCache: Boolean,
        val isBlendingIn: Boolean,
    ) : SuroUltraAiState

    data class Error(
        val message: String,
        val fallbackActive: Boolean,
        val canRetry: Boolean = true,
    ) : SuroUltraAiState
}

/** User preferences for 16D AI Ultra (persisted by host app if desired). */
data class SuroUltraAiConfig(
    val preferredTier: SuroAiPackTier = SuroAiPackTier.HYPER_4STEM_DEREVERB,
    val profile: SuroTheatreProfile = SuroTheatreProfile.HYPER_AI_ULTRA,
    val enableVocalDeReverb: Boolean = true,
    val deReverbStrength: Float = 0.82f,
    val enableVocalRefiner: Boolean = false,
    val dynamicSceneEnabled: Boolean = true,
)

private const val GATE_FREE = 0
private const val GATE_AUDIO = 1
private const val GATE_CONTROL = 2
private const val BANNER_MS = 2800L

/**
 * Coordinates mode switching, pack downloads, background stem splitting, the instant 16D Theatre
 * fallback, seek sync and the click-free 1.2 s crossfade.
 */
class SuroUltraAiController(
    private val spatializer: Suro16DSpatializer,
    private val modelManager: SuroAiModelManager,
    private val stemEngine: SuroAiStemEngine,
    private val totalRamMb: Int,
    private val isIos: Boolean,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    /** Everything one AI stream needs, built off the audio thread. */
    private class Voice(
        val stream: SuroStemBundleStream,
        val ai: Suro16DSpatializer,
        val generation: Int,
        val sampleRate: Int,
        alignSamples: Int,
    ) {
        val step = stream.header.sampleRate.toDouble() / sampleRate.toDouble()
        val delayL = DoubleArray(alignSamples)
        val delayR = DoubleArray(alignSamples)
        var delayPos = 0
        var cursor = 0.0
        var blend = 0.0
        var misses = 0
    }

    @Volatile
    private var config =
        SuroUltraAiConfig(
            preferredTier = SuroAiModelCatalog.recommendTier(totalRamMb, isIos),
        )

    /** Profile used by the 16D Theatre button; independent of the AI Ultra sub-preset. */
    private var theatreProfile = SuroTheatreProfile.HYPER_AI_ULTRA

    @Volatile
    private var sampleRate = 44100
    private var currentSongKey: String? = null
    private var currentSongSource: String? = null
    private var splitJob: Job? = null
    private var activatedRate = 0
    private var downloadMonitorJob: Job? = null
    private var bannerJob: Job? = null

    @Volatile
    private var ultraAiRequested: Boolean = false

    @Volatile
    private var selectedMode: SuroAudioModeSelection = SuroAudioModeSelection.NORMAL

    @Volatile
    private var freshInstall = false

    // Control <-> audio
    private val gate = AtomicInt(GATE_FREE)
    private val generation = AtomicInt(0)
    private val mailbox = AtomicReference<Voice?>(null)
    private val latest = AtomicReference<Voice?>(null)
    private val seekRequest = AtomicLong(-1L)
    private val bannerIds = AtomicInt(0)

    @Volatile
    private var playbackClockSamples: Long = 0L

    // Audio thread only
    private var voice: Voice? = null
    private var fallbackLive = true
    private var lastLeft = 0.0
    private var lastRight = 0.0

    private val _state = MutableStateFlow<SuroUltraAiState>(SuroUltraAiState.Idle)
    val state: StateFlow<SuroUltraAiState> = _state.asStateFlow()

    private val _banner = MutableStateFlow<SuroUltraBanner?>(null)
    val banner: StateFlow<SuroUltraBanner?> = _banner.asStateFlow()

    private val _ultraPreset = MutableStateFlow(SuroAiUltraPreset.DEFAULT)
    val ultraPreset: StateFlow<SuroAiUltraPreset> = _ultraPreset.asStateFlow()

    val modelStates: StateFlow<Map<SuroAiModelId, SuroModelDownloadState>> = modelManager.modelStates
    val storageSummary: StateFlow<SuroAiStorageSummary> = modelManager.storageSummary

    /** Output latency in device samples (the AI path is aligned to the Theatre path). */
    val latencySamples: Int get() = spatializer.latencySamples

    /** Initializes inventory on app launch (detects already-downloaded AI models & cache). */
    suspend fun initialize() {
        modelManager.refreshInventory()
        readyTier()?.let { config = config.copy(preferredTier = it) }
    }

    /** The 3 packs for the first-tap sheet, with the "Recommended" flag for this phone. */
    fun packOptions(): List<SuroAiPackOption> {
        val installed = modelManager.installedModelIds()
        val recommended = SuroAiModelCatalog.recommendTier(totalRamMb, isIos)
        return SuroAiPackTier.entries.map { tier ->
            val models = SuroAiModelCatalog.modelsFor(tier, totalRamMb)
            val note =
                when {
                    SuroAiModelId.HTDEMUCS_6STEM in tier.requiredModels && SuroAiModelId.HTDEMUCS_6STEM !in models ->
                        "6-stem needs a 6 GB phone; this one gets 4-stem."
                    SuroAiModelId.VOCAL_DEREVERB_LITE in models ->
                        "Dry Vocal runs in light mode on this phone."
                    SuroAiModelId.VOCAL_DEREVERB_HQ in tier.requiredModels && SuroAiModelId.VOCAL_DEREVERB_HQ !in models ->
                        "Dry Vocal needs a 6 GB phone; it is skipped here."
                    else -> null
                }
            SuroAiPackOption(
                tier = tier,
                title = tier.title,
                packBytes = models.sumOf { SuroAiModelCatalog.spec(it).expectedBytes },
                remainingBytes = SuroAiModelCatalog.remainingDownloadBytes(tier, installed, totalRamMb),
                recommended = tier == recommended,
                installed = modelManager.isTierReady(tier, totalRamMb),
                note = note,
            )
        }
    }

    /** Sub-preset buttons under 16D AI Ultra. Applies live. */
    fun selectUltraPreset(preset: SuroAiUltraPreset) {
        updateConfig(config.copy(profile = preset.profile))
    }

    /** Profile for the 16D Theatre button. */
    fun setTheatreModeProfile(profile: SuroTheatreProfile) {
        theatreProfile = profile
        if (selectedMode == SuroAudioModeSelection.THEATRE_16D) spatializer.setTheatreProfile(profile)
    }

    /** Updates 16D AI Ultra preferences and applies live DSP knobs immediately. */
    fun updateConfig(newConfig: SuroUltraAiConfig) {
        config = newConfig
        _ultraPreset.value =
            SuroAiUltraPreset.entries.firstOrNull { it.profile == newConfig.profile } ?: SuroAiUltraPreset.DEFAULT
        spatializer.setDynamicSceneEnabled(newConfig.dynamicSceneEnabled)
        if (ultraAiRequested) spatializer.setTheatreProfile(newConfig.profile) // fallback matches the AI preset
        latest.load()?.ai?.let {
            it.setTheatreProfile(newConfig.profile)
            it.setDynamicSceneEnabled(newConfig.dynamicSceneEnabled)
        }
    }

    /**
     * Call whenever the active track changes or starts playing.
     * [initialPositionMs] keeps stem playback aligned if resuming mid-song.
     */
    fun onTrackChanged(
        songKey: String,
        sourcePathOrUri: String,
        newSampleRate: Int = sampleRate,
        initialPositionMs: Long = 0L,
    ) {
        sampleRate = newSampleRate.coerceAtLeast(8000)
        currentSongKey = songKey
        currentSongSource = sourcePathOrUri
        seekRequest.store(initialPositionMs.coerceAtLeast(0L))
        retireVoice()
        if (ultraAiRequested) activateUltraAiForCurrentTrack()
    }

    /** Call when the user seeks to [positionMs] in the active song. */
    fun onSeekTo(positionMs: Long) {
        seekRequest.store(positionMs.coerceAtLeast(0L))
    }

    /**
     * Handles the 5-button mode bar. 16D AI Ultra without a pack emits NeedsPackDownload and leaves
     * the current mode playing; otherwise 16D Theatre plays while stems are prepared, then glides over.
     */
    fun selectMode(selection: SuroAudioModeSelection, currentSampleRate: Int = sampleRate) {
        sampleRate = currentSampleRate.coerceAtLeast(8000)
        when (selection) {
            SuroAudioModeSelection.NORMAL -> {
                selectedMode = selection
                disableUltraAi()
                // sampleRate = 0 disables the spatializer regardless of the host's "off" enum name
                withAudioParked { spatializer.start(0, Suro4DMode.STUDIO) }
            }
            SuroAudioModeSelection.STUDIO_4D -> {
                selectedMode = selection
                disableUltraAi()
                withAudioParked { spatializer.start(sampleRate, Suro4DMode.STUDIO) }
            }
            SuroAudioModeSelection.THEATRE_16D -> {
                selectedMode = selection
                disableUltraAi()
                withAudioParked {
                    spatializer.setTheatreProfile(theatreProfile)
                    spatializer.setDynamicSceneEnabled(config.dynamicSceneEnabled)
                    spatializer.start(sampleRate, Suro4DMode.THEATRE)
                }
            }
            SuroAudioModeSelection.LIVE_16D -> {
                selectedMode = selection
                disableUltraAi()
                withAudioParked { spatializer.start(sampleRate, Suro4DMode.LIVE) }
            }
            SuroAudioModeSelection.ULTRA_AI_16D -> {
                val tier = readyTier()
                if (tier == null) {
                    val recommended = SuroAiModelCatalog.recommendTier(totalRamMb, isIos)
                    _state.value =
                        SuroUltraAiState.NeedsPackDownload(
                            recommendedTier = recommended,
                            remainingBytes =
                                SuroAiModelCatalog.remainingDownloadBytes(
                                    recommended, modelManager.installedModelIds(), totalRamMb,
                                ),
                            deviceRamMb = totalRamMb,
                            options = packOptions(),
                        )
                    return
                }
                selectedMode = selection
                // Tapping the button again while it is already playing or splitting changes nothing
                val running =
                    splitJob?.isActive == true || latest.load()?.generation == generation.load()
                if (ultraAiRequested && running && activatedRate == sampleRate) return
                config = config.copy(preferredTier = tier)
                ultraAiRequested = true
                activateUltraAiForCurrentTrack()
            }
        }
    }

    /** Downloads and verifies [tier] in-app, then starts 16D AI Ultra by itself. */
    fun downloadTierAndEnable(tier: SuroAiPackTier) {
        config = config.copy(preferredTier = tier)
        ultraAiRequested = true
        selectedMode = SuroAudioModeSelection.ULTRA_AI_16D
        val required = SuroAiModelCatalog.modelsFor(tier, totalRamMb)
        freshInstall = required.any { it !in modelManager.installedModelIds() }
        modelManager.downloadPackTier(tier, totalRamMb)
        downloadMonitorJob?.cancel()
        downloadMonitorJob =
            scope.launch {
                val totalExpected = required.sumOf { SuroAiModelCatalog.spec(it).expectedBytes }.coerceAtLeast(1L)
                var failure: SuroModelDownloadState.Failed? = null
                modelStates.first { states ->
                    var doneBytes = 0L
                    var label = "Preparing download…"
                    for (id in required) {
                        val spec = SuroAiModelCatalog.spec(id)
                        when (val st = states[id] ?: SuroModelDownloadState.NotInstalled) {
                            is SuroModelDownloadState.Installed -> doneBytes += spec.expectedBytes
                            is SuroModelDownloadState.Downloading -> {
                                doneBytes += st.bytesDownloaded
                                label = "Downloading ${spec.displayName}…"
                            }
                            is SuroModelDownloadState.Paused -> {
                                doneBytes += st.bytesDownloaded
                                label = "Paused ${spec.displayName}"
                            }
                            is SuroModelDownloadState.Verifying -> {
                                doneBytes += (spec.expectedBytes * 0.95).toLong()
                                label = "Verifying ${spec.displayName}…"
                            }
                            is SuroModelDownloadState.Failed -> failure = st
                            else -> Unit
                        }
                    }
                    val done = modelManager.isTierReady(tier, totalRamMb) || failure != null
                    if (!done) {
                        _state.value =
                            SuroUltraAiState.DownloadingPack(
                                tier = tier,
                                progress = (doneBytes.toFloat() / totalExpected.toFloat()).coerceIn(0f, 1f),
                                detail = label,
                            )
                    }
                    done
                }
                val failed = failure
                if (failed != null && !modelManager.isTierReady(tier, totalRamMb)) {
                    freshInstall = false
                    ultraAiRequested = false
                    _state.value =
                        SuroUltraAiState.Error(
                            message = failed.message,
                            fallbackActive = spatializer.isActive,
                            canRetry = failed.retryable,
                        )
                    return@launch
                }
                if (currentSongSource.isNullOrBlank() && freshInstall) {
                    freshInstall = false
                    showBanner()
                }
                activateUltraAiForCurrentTrack()
            }
    }

    /** Settings hook: removes cached stems, keeps models. */
    suspend fun clearStemCache() {
        modelManager.clearStemCache()
    }

    /** Settings hook: deletes all downloaded AI models and the stem cache. */
    suspend fun deleteAllModelsAndCache() {
        disableUltraAi()
        modelManager.deleteAllModelsAndCache()
    }

    suspend fun deleteAllAiData() = deleteAllModelsAndCache()

    /** Releases stream handles when the player service is destroyed. */
    fun release() {
        disableUltraAi()
        bannerJob?.cancel()
        _banner.value = null
    }

    /**
     * Zero-allocation audio-thread frame processor (called once per stereo sample).
     * Steady state runs exactly one engine; both run only while crossfading.
     */
    fun processFrame(left: Double, right: Double, outStereo: DoubleArray) {
        if (!gate.compareAndSet(GATE_FREE, GATE_AUDIO)) {
            playbackClockSamples++
            outStereo[0] = lastLeft
            outStereo[1] = lastRight
            return
        }
        try {
            render(left, right, outStereo)
            lastLeft = outStereo[0]
            lastRight = outStereo[1]
        } finally {
            gate.store(GATE_FREE)
        }
    }

    private fun render(left: Double, right: Double, outStereo: DoubleArray) {
        val rate = sampleRate
        var frame = playbackClockSamples
        val seekMs = seekRequest.load()
        val seeked = seekMs >= 0L && seekRequest.compareAndSet(seekMs, -1L)
        if (seeked) frame = seekMs * rate / 1000L
        playbackClockSamples = frame + 1L

        val gen = generation.load()
        var active = voice
        if (active != null && (active.generation != gen || active.sampleRate != rate)) {
            active.stream.close()
            active = null
            voice = null
        }
        if (mailbox.load() != null) {
            val incoming = mailbox.exchange(null)
            if (incoming != null) {
                if (incoming.generation != gen || incoming.sampleRate != rate) {
                    incoming.stream.close()
                } else {
                    active?.stream?.close()
                    incoming.cursor = frame * incoming.step
                    incoming.ai.alignOrbit(incoming.cursor / incoming.stream.header.sampleRate)
                    // Mid-song arrival glides in over 1.2 s; a cached song starting at 0 goes straight to AI
                    incoming.blend = if (frame > rate / 4) 0.0 else 1.0
                    active = incoming
                    voice = incoming
                }
            }
        }

        if (active == null) {
            runFallback(left, right)
            outStereo[0] = spatializer.outLeft
            outStereo[1] = spatializer.outRight
            return
        }
        if (seeked) {
            active.cursor = frame * active.step
            active.ai.alignOrbit(active.cursor / active.stream.header.sampleRate)
        }

        val stream = active.stream
        if (stream.readFrame(active.cursor)) active.misses = 0 else if (active.misses < rate) active.misses++
        active.cursor += active.step
        // A short miss (seek reload) feeds silence to the AI path; a long one falls back to Theatre
        val useAi = active.misses <= rate / 5
        active.blend =
            if (useAi) min(1.0, active.blend + 1.0 / (1.20 * rate)) else max(0.0, active.blend - 1.0 / (0.05 * rate))
        val blend = active.blend

        if (blend < 1.0) runFallback(left, right) else fallbackLive = false
        if (!useAi && blend <= 0.0) {
            outStereo[0] = spatializer.outLeft
            outStereo[1] = spatializer.outRight
            return
        }

        val ai = active.ai
        ai.processAiStems(
            vocalL = stream.vocalL, vocalR = stream.vocalR,
            drumsL = stream.drumsL, drumsR = stream.drumsR,
            bassL = stream.bassL, bassR = stream.bassR,
            otherL = stream.otherL, otherR = stream.otherR,
            guitarL = stream.guitarL, guitarR = stream.guitarR,
            pianoL = stream.pianoL, pianoR = stream.pianoR,
            has6Stems = stream.header.has6Stems,
        )
        var aiL = ai.outLeft
        var aiR = ai.outRight
        val size = active.delayL.size
        if (size > 0) {
            val p = active.delayPos
            val delayedL = active.delayL[p]
            val delayedR = active.delayR[p]
            active.delayL[p] = aiL
            active.delayR[p] = aiR
            active.delayPos = if (p + 1 == size) 0 else p + 1
            aiL = delayedL
            aiR = delayedR
        }

        if (blend >= 1.0) {
            outStereo[0] = aiL
            outStereo[1] = aiR
        } else {
            val inv = 1.0 - blend
            outStereo[0] = spatializer.outLeft * inv + aiL * blend
            outStereo[1] = spatializer.outRight * inv + aiR * blend
        }
    }

    private fun runFallback(left: Double, right: Double) {
        if (!fallbackLive) {
            spatializer.clear() // drop memories from before the AI took over
            fallbackLive = true
        }
        spatializer.process(left, right)
    }

    private inline fun withAudioParked(block: () -> Unit) {
        // The audio thread holds the gate for one sample at a time
        while (!gate.compareAndSet(GATE_FREE, GATE_CONTROL)) {
        }
        try {
            block()
        } finally {
            gate.store(GATE_FREE)
        }
    }

    private fun readyTier(): SuroAiPackTier? =
        (listOf(config.preferredTier) + SuroAiPackTier.entries.reversed())
            .firstOrNull { modelManager.isTierReady(it, totalRamMb) }

    /** close() only raises a flag, so it is safe even while the audio thread is reading. */
    private fun retireVoice() {
        generation.addAndFetch(1)
        mailbox.exchange(null)?.stream?.close()
        latest.exchange(null)?.stream?.close()
    }

    private fun disableUltraAi() {
        ultraAiRequested = false
        downloadMonitorJob?.cancel()
        splitJob?.cancel()
        retireVoice()
        _state.value = SuroUltraAiState.Idle
    }

    private fun positionMs(): Long {
        val pending = seekRequest.load()
        return if (pending >= 0L) pending else playbackClockSamples * 1000L / sampleRate
    }

    private fun fits(id: SuroAiModelId) = totalRamMb >= SuroAiModelCatalog.spec(id).minDeviceRamMb

    private fun showBanner() {
        bannerJob?.cancel()
        val shown = SuroUltraBanner(bannerIds.addAndFetch(1), "16D AI Ultra Ready!")
        _banner.value = shown
        bannerJob =
            scope.launch {
                delay(BANNER_MS)
                if (_banner.value == shown) _banner.value = null
            }
    }

    private fun activateUltraAiForCurrentTrack() {
        val songKey = currentSongKey
        val source = currentSongSource
        val rate = sampleRate
        activatedRate = rate
        // Instant 16D Theatre fallback so playback never stalls
        withAudioParked {
            spatializer.setTheatreProfile(config.profile)
            spatializer.setDynamicSceneEnabled(config.dynamicSceneEnabled)
            spatializer.start(rate, Suro4DMode.THEATRE)
        }

        if (songKey.isNullOrBlank() || source.isNullOrBlank()) {
            _state.value =
                SuroUltraAiState.SplittingWithFallback(
                    songKey = songKey ?: "",
                    stage = SuroAiSplitStage.CHECKING_CACHE,
                    progress = 0.0f,
                    detail = "Waiting for track source…",
                )
            return
        }

        splitJob?.cancel()
        val gen = generation.load()
        splitJob =
            scope.launch {
                try {
                    val settings = config
                    val bundle =
                        stemEngine.prepareStems(
                            cacheKey = songKey,
                            sourcePathOrUri = source,
                            prefer6Stem =
                                settings.preferredTier == SuroAiPackTier.STUDIO_6STEM_PRO &&
                                    fits(SuroAiModelId.HTDEMUCS_6STEM),
                            enableVocalDeReverb =
                                settings.enableVocalDeReverb && fits(SuroAiModelId.VOCAL_DEREVERB_LITE),
                            lowRamDeReverb = !fits(SuroAiModelId.VOCAL_DEREVERB_HQ),
                            deReverbStrength = settings.deReverbStrength,
                            enableVocalRefiner =
                                settings.enableVocalRefiner && fits(SuroAiModelId.UVR_VOCAL_REFINER),
                        ) { p ->
                            if (p.stage != SuroAiSplitStage.COMPLETED && gen == generation.load()) {
                                _state.value =
                                    SuroUltraAiState.SplittingWithFallback(
                                        songKey = songKey,
                                        stage = p.stage,
                                        progress = p.progress,
                                        detail = p.detail,
                                    )
                            }
                        }
                    if (gen != generation.load()) return@launch

                    val stream = stemEngine.openStream(bundle, (positionMs() * 441L / 10L).toInt())

                    // Build the whole AI chain here, never on the audio thread
                    val live = config
                    val ai = Suro16DSpatializer()
                    ai.setTheatreProfile(live.profile)
                    ai.startUltraAi(rate, live.profile)
                    ai.setDynamicSceneEnabled(live.dynamicSceneEnabled)
                    ai.setSongTempo(bundle.header.bpm.toDouble())
                    val align = (spatializer.latencySamples - ai.latencySamples).coerceAtLeast(0)
                    val next = Voice(stream, ai, gen, rate, align)

                    mailbox.exchange(next)?.stream?.close() // replaced before the audio thread took it
                    latest.store(next)
                    if (gen != generation.load()) {
                        stream.close()
                        return@launch
                    }

                    _state.value =
                        SuroUltraAiState.ActiveUltraAi(
                            songKey = songKey,
                            stemCount = bundle.header.stemCount,
                            deReverbed = bundle.header.deReverbed,
                            fromCache = bundle.fromCache,
                            isBlendingIn = !bundle.fromCache,
                        )
                    if (!bundle.fromCache || freshInstall) {
                        freshInstall = false
                        showBanner()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    if (gen == generation.load()) {
                        _state.value =
                            SuroUltraAiState.Error(
                                message = t.message ?: "Ultra AI separation failed; 16D Theatre active.",
                                fallbackActive = true,
                                canRetry = true,
                            )
                    }
                }
            }
    }
}
