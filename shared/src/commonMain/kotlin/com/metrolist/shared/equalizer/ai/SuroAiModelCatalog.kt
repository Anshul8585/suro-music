/*
 * Suro Music — Ultra AI 16D Model Catalog (pure KMP commonMain: Android + iOS)
 *
 * Verified open-source ONNX stem separation & vocal de-reverb models (MIT License).
 * Models are NEVER bundled in the app binary — users opt in to download them directly
 * to on-device storage for 100% offline, ₹0-cost hyper-realistic 16D processing.
 */

package com.metrolist.shared.equalizer.ai

/** Unique identifier for each optional offline AI model. */
enum class SuroAiModelId {
    /** Fast, high-SDR 4-stem music separator (drums, bass, other, vocals). */
    SCNET_4STEM,

    /** 6-stem studio separator adding dedicated guitar & piano stems (direct waveform I/O). */
    HTDEMUCS_6STEM,

    /** High-quality vocal de-reverb AI: strips studio reverb so vocals localize hyper-realistically in 3D. */
    VOCAL_DEREVERB_HQ,
    /** Same verified file, run at 256 time frames (~1.45 GB instead of ~2.5 GB) on 6 GB phones. */
    VOCAL_DEREVERB_LITE,

    /** Optional ultra-clean vocal refiner for noisy or vintage tracks. */
    UVR_VOCAL_REFINER,
}

enum class SuroAiModelRole {
    STEM_SEPARATOR_4,
    STEM_SEPARATOR_6,
    VOCAL_DEREVERB,
    VOCAL_REFINER,
}

/** Describes the ONNX graph input/output representation expected by SuroAiStemEngine. */
enum class SuroAiTensorKind {
    /** Direct stereo waveform tensor: input [1, 2, chunkSamples] -> output [1, stems, 2, chunkSamples]. */
    WAVEFORM_STEREO,

    /** External STFT complex 4-channel tensor: [1, 4, freqBins, timeFrames] (L_re, L_im, R_re, R_im). */
    COMPLEX_STFT_4CH,
}

/** Exact STFT & overlap-add parameters for models whose FFT lives outside the ONNX graph. */
data class SuroAiStftSpec(
    val sampleRate: Int = 44100,
    val nFft: Int = 4096,
    val hopLength: Int = 1024,
    val dimF: Int = 2049,
    val dimT: Int = 338,
    val overlapRatio: Double = 0.25,
    val compensateGain: Double = 1.0,
    // SCNet was trained with torch.stft(window=None, normalized=True, center=True, pad_mode="reflect")
    // followed by mean/std normalisation. MDX-Net models keep all four of these off (periodic Hann).
    val rectangularWindow: Boolean = false,
    val normalized: Boolean = false,
    val reflectPad: Boolean = false,
    val meanStdNormalize: Boolean = false,
)


/** Hardware execution hints for Android (XNNPACK / NNAPI) and iOS (CoreML / CPU). */
data class SuroAiRuntimeHint(
    val preferIosCoreMl: Boolean,
    val preferAndroidNnapi: Boolean,
    val recommendedThreads: Int,
    val peakRamEstimateMb: Int,
    /** HT-Demucs: ONNX Runtime graph optimisation needs >3.7 GB at session load, so it must be off. */
    val disableGraphOptimization: Boolean = false,
    /** ORT CPU arena. Memory-pattern planning is always off (it nearly doubled peak RAM from chunk 2 on). */
    val useCpuArena: Boolean = true,
)

/** Complete metadata for a single downloadable ONNX model. */
/** Overwrite [bytes] at [offset] (same length, so no protobuf sizes change). */
class SuroBytePatch(val offset: Long, val bytes: ByteArray)

data class SuroAiModelSpec(
    val id: SuroAiModelId,
    val displayName: String,
    val subtitle: String,
    val role: SuroAiModelRole,
    val fileName: String,
    val primaryUrl: String,
    val fallbackUrl: String? = null,
    val expectedBytes: Long,
    /** Lowercase hex SHA-256 when pinned to an immutable release; null skips strict hash check. */
    val sha256: String? = null,
    val minValidBytes: Long,
    val license: String,
    val attribution: String,
    val tensorKind: SuroAiTensorKind,
    /** Exact chunk length in samples for WAVEFORM_STEREO models (e.g., 343980 for HTDemucs 6s @ 44.1 kHz). */
    val waveformChunkSamples: Int = 0,
    val stftSpec: SuroAiStftSpec? = null,
    /** Ordered stem names matching the ONNX output stem dimension. */
    val outputStems: List<String>,
    val minDeviceRamMb: Int,
    val runtimeHint: SuroAiRuntimeHint,
    /** Pinned hash of the fallback mirror (each mirror is verified before it is accepted). */
    val fallbackSha256: String? = sha256,
    /** Fixed edits applied only after the download passed its SHA-256; the result is checked again. */
    val patches: List<SuroBytePatch> = emptyList(),
    val patchedSha256: String? = null,
) {
    val approxSizeMb: Double
        get() = expectedBytes.toDouble() / (1024.0 * 1024.0)
}

/**
 * User-selectable offline AI packs shown in the Ultra AI 16D download sheet.
 * Every tier runs 100% offline on both Android and iOS.
 */
enum class SuroAiPackTier(
    val title: String,
    val badge: String,
    val description: String,
    val requiredModels: List<SuroAiModelId>,
    val minRamAndroidMb: Int,
    val minRamIosMb: Int,
) {
    FAST_4STEM(
        title = "Fast 4-Stem AI",
        badge = "Light",
        description = "Splits Vocals, Drums, Bass & Music cleanly on any phone (~52 MB).",
        requiredModels = listOf(SuroAiModelId.SCNET_4STEM),
        minRamAndroidMb = 3072,
        minRamIosMb = 2048,
    ),
    HYPER_4STEM_DEREVERB(
        title = "Hyper-Real + Dry Vocal AI",
        badge = "Goosebumps Mode",
        description = "4-Stem AI + Vocal De-Reverb AI strips studio echo so the singer sounds physically beside you (~119 MB).",
        requiredModels = listOf(SuroAiModelId.SCNET_4STEM, SuroAiModelId.VOCAL_DEREVERB_HQ),
        minRamAndroidMb = 5200,
        minRamIosMb = 5200,
    ),
    STUDIO_6STEM_PRO(
        title = "Studio 6-Stem Pro + Dry Vocal",
        badge = "Flagship",
        description = "Dedicated AI orbits for Vocals, Drums, Bass, Guitar, Piano & Other + Dry Vocal AI (~203 MB).",
        requiredModels = listOf(SuroAiModelId.HTDEMUCS_6STEM, SuroAiModelId.VOCAL_DEREVERB_HQ),
        minRamAndroidMb = 10500,
        minRamIosMb = 7000,
    ),
}

object SuroAiModelCatalog {
    const val DEFAULT_STEM_CACHE_LIMIT_BYTES: Long = 250L * 1024L * 1024L // 250 MB auto-clean cap

    val scnet4Stem =
        SuroAiModelSpec(
            id = SuroAiModelId.SCNET_4STEM,
            displayName = "SCNet 4-Stem Core",
            subtitle = "High-clarity Vocals, Drums, Bass & Other (Opset 17)",
            role = SuroAiModelRole.STEM_SEPARATOR_4,
            fileName = "scnet_4s_opset17.onnx",
            primaryUrl = "https://github.com/demixr/scnet-executorch/releases/download/v0.1.2/scnet_cpu.onnx",
            fallbackUrl = "https://huggingface.co/rostrumstudios/scnet/resolve/main/scnet.onnx",
            expectedBytes = 52_271_228L,
            sha256 = "f2c050b7264d2b2401497beb712c26a50e6162dfb951041060f23f84929d600e",
            fallbackSha256 = "926c27fe5cf1b16913e1232ca00c94a7c318ef70dad815d48a164e0f86c8957b",
            minValidBytes = 38_000_000L,
            license = "MIT",
            attribution = "SCNet (Tong et al., ICASSP 2024; starrytong/SCNet) — ONNX export by demixr / Rostrum",
            tensorKind = SuroAiTensorKind.COMPLEX_STFT_4CH,
            stftSpec =
                SuroAiStftSpec(
                    sampleRate = 44100,
                    nFft = 4096,
                    hopLength = 1024,
                    dimF = 2049,
                    dimT = 338,
                    overlapRatio = 0.25,
                    compensateGain = 1.0,
                    rectangularWindow = true,
                    normalized = true,
                    reflectPad = true,
                    meanStdNormalize = true,
                ),
            outputStems = listOf("drums", "bass", "other", "vocals"),
            minDeviceRamMb = 3072,
            runtimeHint =
                SuroAiRuntimeHint(
                    preferIosCoreMl = true,
                    preferAndroidNnapi = false, // XNNPACK CPU is more consistent across Android SoCs for dual-path FFTs
                    recommendedThreads = 4,
                    peakRamEstimateMb = 1000,
                ),
        )

    val htdemucs6Stem =
        SuroAiModelSpec(
            id = SuroAiModelId.HTDEMUCS_6STEM,
            displayName = "HT-Demucs 6-Stem Pro (FP16)",
            subtitle = "Adds separate Guitar & Piano 3D orbits (Direct Waveform I/O)",
            role = SuroAiModelRole.STEM_SEPARATOR_6,
            fileName = "htdemucs_6s_fp16weights.onnx",
            primaryUrl = "https://huggingface.co/StemSplitio/htdemucs-6s-onnx/resolve/main/htdemucs_6s_fp16weights.onnx",
            fallbackUrl = "https://github.com/zihe114514/MuoniumPlayer-updates/releases/download/models-v1/htdemucs_6s_fp16weights.onnx",
            expectedBytes = 136_428_532L,
            sha256 = "7ce55792e2231c93fbf92de95f5fd5b3a5e6c89f7db690dfd693e8f1dce56869",
            minValidBytes = 120_000_000L,
            license = "MIT",
            attribution = "Hybrid Transformer Demucs 6s (Meta / facebookresearch/demucs) — ONNX by StemSplit",
            tensorKind = SuroAiTensorKind.WAVEFORM_STEREO,
            waveformChunkSamples = 343_980, // ~7.8 s @ 44.1 kHz
            stftSpec = null,
            outputStems = listOf("drums", "bass", "other", "vocals", "guitar", "piano"),
            minDeviceRamMb = 5200,
            runtimeHint =
                SuroAiRuntimeHint(
                    preferIosCoreMl = true,
                    preferAndroidNnapi = false,
                    recommendedThreads = 4,
                    peakRamEstimateMb = 1100,
                    disableGraphOptimization = true,
                ),
        )

    val vocalDeReverbHq =
        SuroAiModelSpec(
            id = SuroAiModelId.VOCAL_DEREVERB_HQ,
            displayName = "Vocal De-Reverb HQ",
            subtitle = "Removes baked-in room echo for hyper-real close-ear 3D vocals",
            role = SuroAiModelRole.VOCAL_DEREVERB,
            fileName = "Reverb_HQ_By_FoxJoy.onnx",
            primaryUrl = "https://huggingface.co/Derur/UVR-models/resolve/main/Reverb_HQ_By_FoxJoy.onnx",
            fallbackUrl = "https://github.com/TRvlvr/model_repo/releases/download/all_public_uvr_models/Reverb_HQ_By_FoxJoy.onnx",
            expectedBytes = 66_780_123L,
            sha256 = "233bb5c6aaa365e568659a0a81211746fa881f8f47f82d9e864fce1f7692db80",
            minValidBytes = 60_000_000L,
            license = "MIT",
            attribution = "UVR MDX-Net Reverb_HQ_By_FoxJoy (FoxJoy / Ultimate Vocal Remover)",
            tensorKind = SuroAiTensorKind.COMPLEX_STFT_4CH,
            stftSpec =
                SuroAiStftSpec(
                    sampleRate = 44100,
                    nFft = 6144,
                    hopLength = 1024,
                    dimF = 3072,
                    dimT = 512,
                    overlapRatio = 0.25,
                    compensateGain = 1.035,
                ),
            outputStems = listOf("reverb"), // dry vocal = original_vocal - predicted_reverb
            minDeviceRamMb = 7000,
            runtimeHint =
                SuroAiRuntimeHint(
                    preferIosCoreMl = true,
                    preferAndroidNnapi = false,
                    recommendedThreads = 4,
                    peakRamEstimateMb = 2500,
                    useCpuArena = false,
                ),
        )

    val uvrVocalRefiner =
        SuroAiModelSpec(
            id = SuroAiModelId.UVR_VOCAL_REFINER,
            displayName = "UVR Vocal Refiner FT",
            subtitle = "Optional dual-AI vocal lock for vintage or dense mixes",
            role = SuroAiModelRole.VOCAL_REFINER,
            fileName = "UVR-MDX-NET-Voc_FT.onnx",
            primaryUrl = "https://github.com/TRvlvr/model_repo/releases/download/all_public_uvr_models/UVR-MDX-NET-Voc_FT.onnx",
            fallbackUrl = "https://huggingface.co/aaatmy/uvr-mdx-net-onnx/resolve/main/UVR-MDX-NET-Voc_FT.onnx",
            expectedBytes = 66_762_490L,
            sha256 = "534b2070fcc7df514b13ef660dc8cbb328679c2374d04354a5c42bb14ecce111",
            minValidBytes = 58_000_000L,
            license = "MIT",
            attribution = "UVR-MDX-NET-Voc_FT (Anjok07 & aufr33 / Ultimate Vocal Remover)",
            tensorKind = SuroAiTensorKind.COMPLEX_STFT_4CH,
            stftSpec =
                SuroAiStftSpec(
                    sampleRate = 44100,
                    nFft = 7680,
                    hopLength = 1024,
                    dimF = 3072,
                    dimT = 256,
                    overlapRatio = 0.25,
                    compensateGain = 1.021,
                ),
            outputStems = listOf("vocals"),
            minDeviceRamMb = 5200,
            runtimeHint =
                SuroAiRuntimeHint(
                    preferIosCoreMl = true,
                    preferAndroidNnapi = false,
                    recommendedThreads = 4,
                    peakRamEstimateMb = 1300,
                ),
        )

    /** The HQ file with the graph's declared time axis rewritten from 512 to 256 (input and output). */
    val vocalDeReverbLite =
        vocalDeReverbHq.copy(
            id = SuroAiModelId.VOCAL_DEREVERB_LITE,
            displayName = "Vocal De-Reverb Light",
            fileName = "Reverb_HQ_By_FoxJoy_t256.onnx",
            stftSpec = vocalDeReverbHq.stftSpec!!.copy(dimT = 256),
            patches =
                listOf(
                    SuroBytePatch(66_780_071L, byteArrayOf(0x80.toByte(), 0x02)),
                    SuroBytePatch(66_780_117L, byteArrayOf(0x80.toByte(), 0x02)),
                ),
            patchedSha256 = "b3d4687dd86f70e0c0e061d741ec3962ef6033493a2621f76e0c9c6e565b04f9",
            minDeviceRamMb = 5200,
            runtimeHint = vocalDeReverbHq.runtimeHint.copy(peakRamEstimateMb = 1450),
        )

    val allModels: List<SuroAiModelSpec> =
        listOf(
            scnet4Stem,
            htdemucs6Stem,
            vocalDeReverbHq,
            vocalDeReverbLite,
            uvrVocalRefiner,
        )

    private val byId: Map<SuroAiModelId, SuroAiModelSpec> = allModels.associateBy { it.id }

    fun spec(id: SuroAiModelId): SuroAiModelSpec =
        byId[id] ?: error("Unknown SuroAiModelId: $id")

    /** Returns the safest, highest-quality AI pack tier for the user's phone hardware. */
    fun recommendTier(totalRamMb: Int, isIos: Boolean): SuroAiPackTier {
        val ram = totalRamMb.coerceAtLeast(1024)
        return when {
            isIos && ram >= SuroAiPackTier.STUDIO_6STEM_PRO.minRamIosMb -> SuroAiPackTier.STUDIO_6STEM_PRO
            !isIos && ram >= SuroAiPackTier.STUDIO_6STEM_PRO.minRamAndroidMb -> SuroAiPackTier.STUDIO_6STEM_PRO
            isIos && ram >= SuroAiPackTier.HYPER_4STEM_DEREVERB.minRamIosMb -> SuroAiPackTier.HYPER_4STEM_DEREVERB
            !isIos && ram >= SuroAiPackTier.HYPER_4STEM_DEREVERB.minRamAndroidMb -> SuroAiPackTier.HYPER_4STEM_DEREVERB
            else -> SuroAiPackTier.FAST_4STEM
        }
    }

    /**
     * Models of [tier] that this phone can actually run. Low-RAM phones never download a model they
     * would be killed for loading; a tier that loses its separator falls back to SCNet.
     */
    fun modelsFor(tier: SuroAiPackTier, totalRamMb: Int): List<SuroAiModelId> {
        val wanted = tier.requiredModels.map {
            if (it == SuroAiModelId.VOCAL_DEREVERB_HQ && spec(it).minDeviceRamMb > totalRamMb) {
                SuroAiModelId.VOCAL_DEREVERB_LITE
            } else {
                it
            }
        }
        val fit = wanted.filter {
            it == SuroAiModelId.SCNET_4STEM || spec(it).minDeviceRamMb <= totalRamMb
        }
        val hasSeparator = SuroAiModelId.SCNET_4STEM in fit || SuroAiModelId.HTDEMUCS_6STEM in fit
        return if (hasSeparator) fit else listOf(SuroAiModelId.SCNET_4STEM) + fit
    }

    /** Total download size in bytes for a given pack tier (skipping already-installed models). */
    fun remainingDownloadBytes(
        tier: SuroAiPackTier,
        installed: Set<SuroAiModelId>,
        totalRamMb: Int = Int.MAX_VALUE,
    ): Long =
        modelsFor(tier, totalRamMb)
            .filter { it !in installed }
            .sumOf { spec(it).expectedBytes }
}
