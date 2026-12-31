/*
 * Suro Music — Cross-Platform Ultra AI 16D Stem Separation Engine (pure KMP commonMain: Android + iOS)
 *
 * Runs verified offline ONNX models sequentially (low peak RAM) with:
 *  - Mixed-Radix FFT/iFFT (supports nFft = 4096, 6144, 7680 natively with <1e-12 round-trip error)
 *  - Hann-windowed Overlap-Add STFT/iSTFT for SCNet 4-Stem, Vocal De-Reverb HQ & UVR Vocal Refiner
 *  - Direct stereo waveform Overlap-Add for HT-Demucs 6-Stem Pro (Vocals, Drums, Bass, Other, Guitar, Piano)
 *  - Sequential chaining: Stem Split -> close session -> Refine -> close -> De-Reverb -> close session
 *  - Disk-to-disk overlap-add: heap use does not grow with song length
 *  - Losslessly compressed, seekable ".surostem" bundle (16-bit), played through a double-buffered prefetch (<2 MB RAM,
 *    no file I/O and no allocation on the audio thread)
 */

package com.metrolist.shared.equalizer.ai

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Decoded stereo float PCM buffer (non-interleaved channels, normalized -1.0..1.0). */
class SuroStereoPcm(
    val sampleRate: Int,
    val left: FloatArray,
    val right: FloatArray,
) {
    val frameCount: Int get() = min(left.size, right.size)
}

/** Platform-agnostic ONNX float tensor container. */
class SuroFloatTensor(
    val shape: LongArray,
    val data: FloatArray,
)

/** Active platform ONNX inference session (Android ORT or iOS ORT/CoreML). */
interface SuroOnnxSession {
    val inputName: String
    val outputName: String
    fun run(input: SuroFloatTensor): SuroFloatTensor
    fun close()
}

/** Platform factory for creating ONNX sessions with hardware hints. */
interface SuroOnnxSessionFactory {
    fun openSession(modelPath: String, hint: SuroAiRuntimeHint): SuroOnnxSession
}

/** Platform audio decoder (Android MediaCodec / iOS AVAudioFile) targeting 44.1 kHz stereo. */
interface SuroAudioDecoder {
    /** Hands the song over block by block. The arrays are reused, so consume them before returning. */
    suspend fun decodeToStereo44100(
        sourcePathOrUri: String,
        onBlock: (left: FloatArray, right: FloatArray, frames: Int) -> Unit,
    )
}

/** Streaming linear resampler that keeps its phase across decoder blocks. */
class SuroStreamingResampler(private val srcRate: Int, private val dstRate: Int = 44100) {
    private val step = srcRate.toDouble() / dstRate.toDouble()
    private val outL = FloatArray(8192)
    private val outR = FloatArray(8192)
    private var consumed = 0L
    private var produced = 0L
    private var prevL = 0f
    private var prevR = 0f

    fun push(left: FloatArray, right: FloatArray, frames: Int, emit: (FloatArray, FloatArray, Int) -> Unit) {
        if (frames <= 0) return
        if (srcRate == dstRate) return emit(left, right, frames)
        var n = 0
        val lastIndex = consumed + frames - 1
        while (true) {
            val pos = produced * step
            if (pos >= lastIndex) break
            val index = floor(pos).toLong()
            val frac = (pos - index).toFloat()
            val local = (index - consumed).toInt() // -1 = last sample of the previous block
            val aL = if (local < 0) prevL else left[local]
            val aR = if (local < 0) prevR else right[local]
            outL[n] = aL + (left[local + 1] - aL) * frac
            outR[n] = aR + (right[local + 1] - aR) * frac
            produced++
            if (++n == outL.size) {
                emit(outL, outR, n)
                n = 0
            }
        }
        if (n > 0) emit(outL, outR, n)
        prevL = left[frames - 1]
        prevR = right[frames - 1]
        consumed += frames
    }

    fun finish(emit: (FloatArray, FloatArray, Int) -> Unit) {
        if (srcRate == dstRate) return
        val wanted = (consumed / step).toLong()
        var n = 0
        while (produced < wanted && n < outL.size) {
            outL[n] = prevL
            outR[n] = prevR
            produced++
            n++
        }
        if (n > 0) emit(outL, outR, n)
    }
}

/** Seekable read handle for a binary file. */
interface SuroStemReadHandle {
    fun readAt(byteOffset: Long, buffer: ByteArray, length: Int): Int
    fun close()
}

/** Sequential writer to a temporary file that replaces the destination only on [commit]. */
interface SuroStemWriteHandle {
    fun write(buffer: ByteArray, length: Int)
    fun commit()
    fun abort()
}

/** Platform binary file I/O for reading/writing seekable ".surostem" bundles. */
interface SuroStemFileIO {
    fun stemBundlePath(cacheKey: String): String
    fun openWrite(destinationPath: String): SuroStemWriteHandle
    fun openRead(path: String): SuroStemReadHandle
    fun exists(path: String): Boolean
    fun delete(path: String)
}

/** Progress stage emitted during offline AI separation while 16D Theatre fallback keeps playing. */
enum class SuroAiSplitStage {
    CHECKING_CACHE,
    DECODING_AUDIO,
    SPLITTING_STEMS,
    DEREVERBING_VOCALS,
    REFINING_VOCALS,
    SAVING_CACHE,
    COMPLETED,
}

data class SuroAiSplitProgress(
    val stage: SuroAiSplitStage,
    val progress: Float, // 0.0 .. 1.0
    val detail: String,
)

/** Metadata header of a seekable ".surostem" multi-stem audio bundle. */
data class SuroStemBundleHeader(
    val version: Int,
    val sampleRate: Int,
    val frameCount: Int,
    val stemCount: Int, // 4 (vocals, drums, bass, other) or 6 (+ guitar, piano)
    val deReverbed: Boolean,
    val modelTierTag: Int,
    /** Tempo of the drum stem; 0 when there is no steady beat. */
    val bpm: Float = 0f,
) {
    val has6Stems: Boolean get() = stemCount >= 6
    val bytesPerFrame: Int get() = stemCount * 2 * 2 // stemCount * stereo(2) * int16(2 bytes)
}

/** Result of a completed or cache-hit AI separation ready for streaming playback. */
data class SuroPreparedStemBundle(
    val cacheKey: String,
    val bundlePath: String,
    val header: SuroStemBundleHeader,
    val fromCache: Boolean,
)

/**
 * Double-buffered reader for a ".surostem" file.
 *
 * A background loader fills whichever of the two blocks the audio thread is not using. A block
 * belongs to the loader while its ready flag is false and to the audio thread while it is true,
 * so the two never touch the same bytes. [readFrame] does no I/O, takes no lock, allocates nothing.
 * Only the loader closes the file handle, so it can never be closed under a read.
 */
class SuroStemBundleStream(
    private val handle: SuroStemReadHandle,
    val header: SuroStemBundleHeader,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val blockFrames: Int = 32768,
) {
    private val bytesPerFrame = header.bytesPerFrame
    private val data0 = ByteArray((blockFrames + 1) * bytesPerFrame)
    private val data1 = ByteArray((blockFrames + 1) * bytesPerFrame)
    private var start0 = 0
    private var start1 = 0
    private var stored0 = 0
    private var stored1 = 0

    @Volatile private var ready0 = false
    @Volatile private var ready1 = false
    @Volatile private var wanted = 0
    @Volatile private var closed = false
    private var current = 0 // audio thread only

    // Loader side: block offset table and the last decoded codec block
    private val codec = SuroStemCodec(header.stemCount)
    private val codecBlocks = (header.frameCount + SURO_CODEC_BLOCK - 1) / SURO_CODEC_BLOCK
    private var offsets = IntArray(0)
    private var compressed = ByteArray(0)
    private val decoded = ByteArray(SURO_CODEC_BLOCK * bytesPerFrame)
    private var decodedBlock = -1

    // Sample values for the last position read (audio thread only)
    var vocalL = 0.0; private set
    var vocalR = 0.0; private set
    var drumsL = 0.0; private set
    var drumsR = 0.0; private set
    var bassL = 0.0; private set
    var bassR = 0.0; private set
    var otherL = 0.0; private set
    var otherR = 0.0; private set
    var guitarL = 0.0; private set
    var guitarR = 0.0; private set
    var pianoL = 0.0; private set
    var pianoR = 0.0; private set

    /** Loads the blocks around [startFrame] on the calling thread, then starts the prefetch loader. */
    fun prime(startFrame: Int) {
        val first = startFrame.coerceIn(0, max(0, header.frameCount - 1))
        wanted = first
        readOffsets()
        load(0, first)
        if (first + blockFrames < header.frameCount) load(1, first + blockFrames)
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            var last = -1
            try {
                while (!closed) {
                    var loaded = false
                    for (slot in 0..1) {
                        if (isReady(slot)) continue
                        val target = nextTarget(slot)
                        if (target >= 0 && load(slot, target)) loaded = true
                    }
                    if (!loaded) {
                        val now = wanted
                        delay(if (now == last) 40L else 8L) // back off while playback is paused
                        last = now
                    }
                }
            } finally {
                handle.close()
            }
        }
    }

    /** Audio thread. Interpolated read at a fractional 44.1 kHz frame; false = silence (not loaded / past end). */
    fun readFrame(position: Double): Boolean {
        val index = position.toInt()
        if (closed || position < 0.0 || index >= header.frameCount) return silence()
        wanted = index
        var slot = current
        val slotReady = isReady(slot)
        if (!(slotReady && holds(slot, index))) {
            val other = 1 - slot
            val otherReady = isReady(other)
            if (otherReady && holds(other, index)) {
                if (slotReady) release(slot)
                current = other
                slot = other
            } else {
                // Seek or slow disk: give both blocks back to the loader and stay silent.
                if (slotReady) release(slot)
                if (otherReady) release(other)
                return silence()
            }
        }
        val buffer = if (slot == 0) data0 else data1
        val local = index - (if (slot == 0) start0 else start1)
        val stored = if (slot == 0) stored0 else stored1
        val a = local * bytesPerFrame
        val b = if (local + 1 < stored) a + bytesPerFrame else a
        val frac = position - index
        vocalL = lerp(buffer, a, b, 0, frac)
        vocalR = lerp(buffer, a, b, 2, frac)
        drumsL = lerp(buffer, a, b, 4, frac)
        drumsR = lerp(buffer, a, b, 6, frac)
        bassL = lerp(buffer, a, b, 8, frac)
        bassR = lerp(buffer, a, b, 10, frac)
        otherL = lerp(buffer, a, b, 12, frac)
        otherR = lerp(buffer, a, b, 14, frac)
        if (header.has6Stems) {
            guitarL = lerp(buffer, a, b, 16, frac)
            guitarR = lerp(buffer, a, b, 18, frac)
            pianoL = lerp(buffer, a, b, 20, frac)
            pianoR = lerp(buffer, a, b, 22, frac)
        }
        return true
    }

    /** Safe from any thread, including audio: only raises a flag for the loader. */
    fun close() {
        closed = true
    }

    private fun lerp(buffer: ByteArray, a: Int, b: Int, channel: Int, frac: Double): Double {
        val x = readI16Le(buffer, a + channel)
        return (x + (readI16Le(buffer, b + channel) - x) * frac) * (1.0 / 32768.0)
    }

    private fun isReady(slot: Int) = if (slot == 0) ready0 else ready1

    private fun release(slot: Int) {
        if (slot == 0) ready0 = false else ready1 = false
    }

    private fun holds(slot: Int, frame: Int): Boolean {
        val start = if (slot == 0) start0 else start1
        val stored = if (slot == 0) stored0 else stored1
        return frame >= start && frame < start + min(stored, blockFrames)
    }

    private fun nextTarget(slot: Int): Int {
        val now = wanted
        val other = 1 - slot
        if (isReady(other) && holds(other, now)) {
            val next = (if (other == 0) start0 else start1) + blockFrames
            return if (next < header.frameCount) next else -1
        }
        return now
    }

    private fun load(slot: Int, startFrame: Int): Boolean {
        val buffer = if (slot == 0) data0 else data1
        val frames = min(blockFrames + 1, header.frameCount - startFrame) // +1 = interpolation partner
        var got = 0
        while (got < frames) {
            val at = startFrame + got
            val block = at / SURO_CODEC_BLOCK
            if (!decodeBlock(block)) break
            val skip = at - block * SURO_CODEC_BLOCK
            val length = min(frames - got, min(SURO_CODEC_BLOCK, header.frameCount - block * SURO_CODEC_BLOCK) - skip)
            decoded.copyInto(buffer, got * bytesPerFrame, skip * bytesPerFrame, (skip + length) * bytesPerFrame)
            got += length
        }
        if (got <= 0) return false
        if (slot == 0) {
            start0 = startFrame
            stored0 = got
            ready0 = true
        } else {
            start1 = startFrame
            stored1 = got
            ready1 = true
        }
        return true
    }

    private fun readOffsets() {
        val raw = ByteArray((codecBlocks + 1) * 4)
        val ok =
            try {
                handle.readAt(SURO_STEM_HEADER_BYTES.toLong(), raw, raw.size) == raw.size
            } catch (_: Throwable) {
                false
            }
        if (!ok) return
        offsets = IntArray(codecBlocks + 1) { readI32Le(raw, it * 4) }
        var largest = 0
        for (i in 0 until codecBlocks) largest = max(largest, offsets[i + 1] - offsets[i])
        compressed = ByteArray(largest.coerceIn(0, codec.maxBlockBytes))
    }

    private fun decodeBlock(block: Int): Boolean {
        if (block == decodedBlock) return true
        if (offsets.isEmpty()) return false
        val size = offsets[block + 1] - offsets[block]
        if (size <= 0 || size > compressed.size) return false
        return try {
            val at = SURO_STEM_HEADER_BYTES + (codecBlocks + 1) * 4L + offsets[block]
            if (handle.readAt(at, compressed, size) != size) return false
            decodedBlock = -1
            codec.decode(compressed, min(SURO_CODEC_BLOCK, header.frameCount - block * SURO_CODEC_BLOCK), decoded)
            decodedBlock = block
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun silence(): Boolean {
        vocalL = 0.0; vocalR = 0.0
        drumsL = 0.0; drumsR = 0.0
        bassL = 0.0; bassR = 0.0
        otherL = 0.0; otherR = 0.0
        guitarL = 0.0; guitarR = 0.0
        pianoL = 0.0; pianoR = 0.0
        return false
    }
}

/**
 * Main Cross-Platform Multi-AI Stem Separation Engine (Android + iOS).
 * Every stage reads from disk and writes to disk, one model chunk at a time.
 */
class SuroAiStemEngine(
    private val modelManager: SuroAiModelManager,
    private val onnxFactory: SuroOnnxSessionFactory,
    private val decoder: SuroAudioDecoder,
    private val stemIO: SuroStemFileIO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val streamDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    // One separation at a time: two loaded models would double peak RAM.
    private val prepareMutex = Mutex()
    private var jobCounter = 0

    /**
     * Checks cache first (0s replay). If missing, runs the offline ONNX pipeline:
     *  1) Decode to a 44.1 kHz stereo work file
     *  2) Split into 6 stems (HT-Demucs 6s) or 4 stems (SCNet)
     *  3) Optional UVR Vocal Refiner blend
     *  4) Optional Vocal De-Reverb (runs last so the refiner cannot bring the echo back)
     *  5) Publish the ".surostem" bundle atomically and enforce the LRU cache cap
     */
    suspend fun prepareStems(
        cacheKey: String,
        sourcePathOrUri: String,
        prefer6Stem: Boolean = true,
        enableVocalDeReverb: Boolean = true,
        deReverbStrength: Float = 0.82f,
        enableVocalRefiner: Boolean = false,
        /** 6 GB phones: run de-reverb with the light (256-frame) graph. */
        lowRamDeReverb: Boolean = false,
        onProgress: (SuroAiSplitProgress) -> Unit = {},
    ): SuroPreparedStemBundle =
        withContext(computeDispatcher) {
            onProgress(SuroAiSplitProgress(SuroAiSplitStage.CHECKING_CACHE, 0.02f, "Checking Ultra AI cache…"))

            val demucsPath = if (prefer6Stem) modelManager.installedModelPath(SuroAiModelId.HTDEMUCS_6STEM) else null
            val scnetPath = modelManager.installedModelPath(SuroAiModelId.SCNET_4STEM)
            val spec = if (demucsPath != null) SuroAiModelCatalog.htdemucs6Stem else SuroAiModelCatalog.scnet4Stem
            val separatorPath =
                demucsPath ?: scnetPath ?: error("No Ultra AI stem separator model installed. Download an AI pack first.")
            val hqPath =
                if (lowRamDeReverb) null else modelManager.installedModelPath(SuroAiModelId.VOCAL_DEREVERB_HQ)
            val deReverbSpec = if (hqPath != null) SuroAiModelCatalog.vocalDeReverbHq else SuroAiModelCatalog.vocalDeReverbLite
            val deReverbPath =
                if (enableVocalDeReverb) hqPath ?: modelManager.installedModelPath(SuroAiModelId.VOCAL_DEREVERB_LITE) else null
            val refinerPath =
                if (enableVocalRefiner) modelManager.installedModelPath(SuroAiModelId.UVR_VOCAL_REFINER) else null
            val strength = deReverbStrength.coerceIn(0.0f, 1.0f)

            // The key covers every setting that changes the audio, so a changed setting never hits a stale bundle.
            val dryTag = if (deReverbPath == null) "" else if (hqPath != null) "-d" else "-dl"
            val key = variantKey(cacheKey, spec.outputStems.size, dryTag, refinerPath != null, strength)
            val bundlePath = stemIO.stemBundlePath(key)

            suspend fun cached(): SuroPreparedStemBundle? {
                val header = readBundleHeaderOrNull(bundlePath) ?: return null
                modelManager.recordStemCacheAccess(key)
                onProgress(SuroAiSplitProgress(SuroAiSplitStage.COMPLETED, 1.0f, "Loaded instantly from cache"))
                return SuroPreparedStemBundle(key, bundlePath, header, fromCache = true)
            }

            cached() ?: prepareMutex.withLock {
                cached() ?: run {
                    val header =
                        separate(
                            key, bundlePath, sourcePathOrUri, spec, separatorPath, refinerPath,
                            deReverbPath, deReverbSpec, strength, onProgress,
                        )
                    modelManager.recordStemCacheAccess(key)
                    onProgress(SuroAiSplitProgress(SuroAiSplitStage.COMPLETED, 1.0f, "Ultra AI 16D Ready"))
                    SuroPreparedStemBundle(key, bundlePath, header, fromCache = false)
                }
            }
        }

    /** Opens a low-RAM streaming reader, already buffered at [startFrame]. */
    fun openStream(bundle: SuroPreparedStemBundle, startFrame: Int = 0): SuroStemBundleStream =
        SuroStemBundleStream(stemIO.openRead(bundle.bundlePath), bundle.header, streamDispatcher)
            .also { it.prime(startFrame) }

    /** Reads header if valid ".surostem" bundle exists at [path], else null. */
    fun readBundleHeaderOrNull(path: String): SuroStemBundleHeader? {
        if (!stemIO.exists(path)) return null
        val handle = stemIO.openRead(path)
        return try {
            val buf = ByteArray(SURO_STEM_HEADER_BYTES)
            if (handle.readAt(0L, buf, SURO_STEM_HEADER_BYTES) < SURO_STEM_HEADER_BYTES) return null
            for (i in 0 until 8) if (buf[i] != SURO_STEM_MAGIC[i]) return null
            val version = readI32Le(buf, 8)
            val frameCount = readI32Le(buf, 16)
            val stemCount = readI32Le(buf, 20)
            if (version != SURO_STEM_VERSION || frameCount <= 0 || (stemCount != 4 && stemCount != 6)) return null
            SuroStemBundleHeader(
                version = version,
                sampleRate = readI32Le(buf, 12),
                frameCount = frameCount,
                stemCount = stemCount,
                deReverbed = (readI32Le(buf, 24) and 1) != 0,
                modelTierTag = readI32Le(buf, 28),
                bpm = (readI32Le(buf, 24) ushr 8) / 10f,
            )
        } finally {
            handle.close()
        }
    }

    private fun variantKey(cacheKey: String, stems: Int, dryTag: String, refine: Boolean, strength: Float): String {
        var hash = -0x340d631b7bdddcdbL // FNV-1a 64
        for (c in cacheKey) hash = (hash xor c.code.toLong()) * 0x100000001b3L
        val tag =
            "v3-$stems" + (if (dryTag.isNotEmpty()) "$dryTag${(strength * 100).roundToInt()}" else "") + (if (refine) "-r" else "")
        val name =
            cacheKey.takeLast(40)
                .map { if (it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9') it else '_' }
                .joinToString("")
        return "${tag}_${hash.toULong().toString(16)}_$name"
    }

    // ---------------------------------------------------------------- Disk-to-disk pipeline

    private inline fun writeFile(path: String, block: (SuroStemWriteHandle) -> Unit) {
        val handle = stemIO.openWrite(path)
        var done = false
        try {
            block(handle)
            handle.commit()
            done = true
        } finally {
            if (!done) handle.abort()
        }
    }

    private inline fun <T> readFile(path: String, block: (SuroStemReadHandle) -> T): T {
        val handle = stemIO.openRead(path)
        try {
            return block(handle)
        } finally {
            handle.close()
        }
    }

    private suspend fun separate(
        key: String,
        bundlePath: String,
        source: String,
        spec: SuroAiModelSpec,
        separatorPath: String,
        refinerPath: String?,
        deReverbPath: String?,
        deReverbSpec: SuroAiModelSpec,
        strength: Float,
        onProgress: (SuroAiSplitProgress) -> Unit,
    ): SuroStemBundleHeader {
        val work = "$bundlePath.w${++jobCounter}"
        val mixPath = "$work.mix"
        val temps = mutableListOf(mixPath)
        try {
            // Stage 0: decode straight to disk
            onProgress(SuroAiSplitProgress(SuroAiSplitStage.DECODING_AUDIO, 0.08f, "Decoding lossless audio…"))
            var frames = 0
            writeFile(mixPath) { out ->
                var bytes = ByteArray(8192 * 4)
                decoder.decodeToStereo44100(source) { left, right, n ->
                    if (bytes.size < n * 4) bytes = ByteArray(n * 4)
                    for (i in 0 until n) {
                        writeI16Le(bytes, i * 4, floatToI16(left[i]))
                        writeI16Le(bytes, i * 4 + 2, floatToI16(right[i]))
                    }
                    out.write(bytes, n * 4)
                    frames += n
                }
            }
            require(frames > 0) { "Decoded audio is empty." }

            val order = BUNDLE_ORDER.filter { it in spec.outputStems }
            require(order.size == spec.outputStems.size && order.size >= 4) { "Unexpected stem list for ${spec.id}" }
            val stemCount = order.size
            val stride = stemCount * 4
            val needed = frames.toLong() * stride * 5 / 2 + 64L * 1024L * 1024L
            val free = modelManager.availableDiskBytes()
            if (free in 1 until needed) error("Not enough free storage for Ultra AI (need ~${needed / (1024 * 1024)} MB).")

            val header =
                SuroStemBundleHeader(
                    version = SURO_STEM_VERSION,
                    sampleRate = 44100,
                    frameCount = frames,
                    stemCount = stemCount,
                    deReverbed = deReverbPath != null,
                    modelTierTag = stemCount,
                )
            val post = (if (refinerPath != null) 1 else 0) + (if (deReverbPath != null) 1 else 0)
            var stage = 0
            fun nextOutput(): String = "$work.s${stage++}".also { temps.add(it) }

            fun report(step: SuroAiSplitStage, from: Float, to: Float, label: String): (Float) -> Unit = { f ->
                onProgress(SuroAiSplitProgress(step, from + f * (to - from), "$label (${(f * 100).roundToInt()}%)…"))
            }

            // Stage 1: separation
            val splitEnd = if (post > 0) 0.70f else 0.95f
            var stemsPath = nextOutput()
            writeFile(stemsPath) { out ->
                val index = IntArray(stemCount) { spec.outputStems.indexOf(order[it]) }
                val block = ByteArray(chunkFramesOf(spec) * stride)
                readFile(mixPath) { mix ->
                    var mixBytes = ByteArray(chunkFramesOf(spec) * 4)
                    runModel(
                        spec, separatorPath, frames,
                        read = { start, count, l, r -> readPair(mix, mixBytes, 4, start, count, l, r) },
                        emit = { _, count, l, r ->
                            for (s in 0 until stemCount) {
                                val sl = l[index[s]]
                                val sr = r[index[s]]
                                for (i in 0 until count) {
                                    writeI16Le(block, i * stride + s * 4, floatToI16(sl[i]))
                                    writeI16Le(block, i * stride + s * 4 + 2, floatToI16(sr[i]))
                                }
                            }
                            out.write(block, count * stride)
                        },
                        onProgress = report(SuroAiSplitStage.SPLITTING_STEMS, 0.12f, splitEnd, "Separating $stemCount AI stems"),
                    )
                }
            }

            // Stage 2 (optional): blend the refiner's vocal, taken from the mix, into the vocal stem
            if (refinerPath != null) {
                val last = deReverbPath == null
                val model = SuroAiModelCatalog.uvrVocalRefiner
                stemsPath =
                    rewriteVocals(
                        model, refinerPath, frames, stride, stemsPath, nextOutput(),
                        inputPath = mixPath, inputStride = 4,
                        combine = { vocal, predicted -> 0.65f * vocal + 0.35f * predicted },
                        onProgress = report(SuroAiSplitStage.REFINING_VOCALS, splitEnd, if (last) 0.95f else 0.82f, "Refining vocal lock"),
                    )
            }

            // Stage 3 (optional): the model predicts the reverb; dry vocal = vocal - reverb
            if (deReverbPath != null) {
                val model = deReverbSpec
                stemsPath =
                    rewriteVocals(
                        model, deReverbPath, frames, stride, stemsPath, nextOutput(),
                        inputPath = stemsPath, inputStride = stride,
                        combine = { vocal, reverb -> vocal - reverb * strength },
                        onProgress = report(
                            SuroAiSplitStage.DEREVERBING_VOCALS,
                            if (refinerPath != null) 0.82f else splitEnd, 0.95f, "Polishing dry 3D vocals",
                        ),
                    )
            }
            onProgress(SuroAiSplitProgress(SuroAiSplitStage.SAVING_CACHE, 0.97f, "Finalizing Ultra AI stems…"))
            return packBundle(stemsPath, bundlePath, header)
        } finally {
            temps.forEach { stemIO.delete(it) }
        }
    }

    /** Runs a single-output model over [inputPath] and rewrites only the vocal samples of [stemsPath]. */
    private suspend fun rewriteVocals(
        spec: SuroAiModelSpec,
        modelPath: String,
        frames: Int,
        stride: Int,
        stemsPath: String,
        outputPath: String,
        inputPath: String,
        inputStride: Int,
        combine: (Float, Float) -> Float,
        onProgress: (Float) -> Unit,
    ): String {
        val chunk = chunkFramesOf(spec)
        writeFile(outputPath) { out ->
            val block = ByteArray(chunk * stride)
            val inputBytes = ByteArray(chunk * inputStride)
            readFile(stemsPath) { stems ->
                readFile(inputPath) { input ->
                    runModel(
                        spec, modelPath, frames,
                        read = { start, count, l, r -> readPair(input, inputBytes, inputStride, start, count, l, r) },
                        emit = { start, count, l, r ->
                            readExact(stems, start.toLong() * stride, block, count * stride)
                            for (i in 0 until count) {
                                val p = i * stride
                                val vl = readI16Le(block, p) / 32768.0f
                                val vr = readI16Le(block, p + 2) / 32768.0f
                                writeI16Le(block, p, floatToI16(combine(vl, l[0][i])))
                                writeI16Le(block, p + 2, floatToI16(combine(vr, r[0][i])))
                            }
                            out.write(block, count * stride)
                        },
                        onProgress = onProgress,
                    )
                }
            }
        }
        if (stemsPath != outputPath) stemIO.delete(stemsPath)
        return outputPath
    }

    /** Compresses the finished raw stems into the seekable bundle and measures the drum tempo. */
    private fun packBundle(rawPath: String, bundlePath: String, header: SuroStemBundleHeader): SuroStemBundleHeader {
        val stride = header.bytesPerFrame
        val codec = SuroStemCodec(header.stemCount)
        val blocks = (header.frameCount + SURO_CODEC_BLOCK - 1) / SURO_CODEC_BLOCK
        val pcm = ByteArray(SURO_CODEC_BLOCK * stride)
        val packed = ByteArray(codec.maxBlockBytes)
        val offsets = IntArray(blocks + 1)
        val tempo = SuroTempoEstimator(header.sampleRate)
        return readFile(rawPath) { raw ->
            fun framesOf(block: Int) = min(SURO_CODEC_BLOCK, header.frameCount - block * SURO_CODEC_BLOCK)
            fun encode(block: Int): Int {
                readExact(raw, block.toLong() * SURO_CODEC_BLOCK * stride, pcm, framesOf(block) * stride)
                return codec.encode(pcm, framesOf(block), packed)
            }
            // First pass: block sizes (for the offset table) and tempo; second pass: write
            for (block in 0 until blocks) {
                offsets[block + 1] = offsets[block] + encode(block)
                tempo.add(pcm, framesOf(block), stride, 4) // drums are the second stereo pair
            }
            val final = header.copy(bpm = tempo.bpm())
            writeFile(bundlePath) { out ->
                writeHeader(out, final)
                val table = ByteArray((blocks + 1) * 4)
                for (i in 0..blocks) writeI32Le(table, i * 4, offsets[i])
                out.write(table, table.size)
                for (block in 0 until blocks) out.write(packed, encode(block))
            }
            final
        }
    }

    private fun readExact(handle: SuroStemReadHandle, offset: Long, buffer: ByteArray, length: Int) {
        check(handle.readAt(offset, buffer, length) == length) { "Ultra AI work file is truncated." }
    }

    /** Reads the first stereo pair of an interleaved file with [stride] bytes per frame. */
    private fun readPair(
        handle: SuroStemReadHandle,
        bytes: ByteArray,
        stride: Int,
        start: Int,
        count: Int,
        left: FloatArray,
        right: FloatArray,
    ) {
        readExact(handle, start.toLong() * stride, bytes, count * stride)
        for (i in 0 until count) {
            left[i] = readI16Le(bytes, i * stride) / 32768.0f
            right[i] = readI16Le(bytes, i * stride + 2) / 32768.0f
        }
    }

    private fun writeHeader(out: SuroStemWriteHandle, header: SuroStemBundleHeader) {
        val hdr = ByteArray(SURO_STEM_HEADER_BYTES)
        for (i in 0 until 8) hdr[i] = SURO_STEM_MAGIC[i]
        writeI32Le(hdr, 8, header.version)
        writeI32Le(hdr, 12, header.sampleRate)
        writeI32Le(hdr, 16, header.frameCount)
        writeI32Le(hdr, 20, header.stemCount)
        writeI32Le(hdr, 24, (if (header.deReverbed) 1 else 0) or ((header.bpm * 10f).roundToInt() shl 8))
        writeI32Le(hdr, 28, header.modelTierTag)
        out.write(hdr, SURO_STEM_HEADER_BYTES)
    }

    // ---------------------------------------------------------------- Chunked ONNX runners

    private fun chunkFramesOf(spec: SuroAiModelSpec): Int =
        spec.stftSpec?.let { (it.dimT - 1) * it.hopLength } ?: spec.waveformChunkSamples

    private suspend fun runModel(
        spec: SuroAiModelSpec,
        modelPath: String,
        total: Int,
        read: (start: Int, count: Int, left: FloatArray, right: FloatArray) -> Unit,
        emit: (start: Int, count: Int, left: Array<FloatArray>, right: Array<FloatArray>) -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        currentCoroutineContext().ensureActive()
        val session = onnxFactory.openSession(modelPath, spec.runtimeHint)
        try {
            val kernel =
                when (spec.tensorKind) {
                    SuroAiTensorKind.WAVEFORM_STEREO -> WaveformKernel(spec)
                    SuroAiTensorKind.COMPLEX_STFT_4CH -> StftKernel(spec)
                }
            overlapAdd(kernel, session, total, read, emit, onProgress)
        } finally {
            session.close() // release native model memory before the next model loads
        }
    }

    /** Overlap-add that holds one chunk of audio per stem, whatever the song length. */
    private suspend fun overlapAdd(
        kernel: ChunkKernel,
        session: SuroOnnxSession,
        total: Int,
        read: (Int, Int, FloatArray, FloatArray) -> Unit,
        emit: (Int, Int, Array<FloatArray>, Array<FloatArray>) -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        val chunk = kernel.chunkFrames
        val overlap = kernel.overlapFrames
        val hop = chunk - overlap
        val stems = kernel.outL.size
        val accL = Array(stems) { FloatArray(chunk) }
        val accR = Array(stems) { FloatArray(chunk) }
        val weight = FloatArray(chunk)
        val fade = FloatArray(overlap) { i -> (0.5 - 0.5 * cos(PI * i / overlap)).toFloat() }
        val totalChunks = max(0, total - overlap - 1) / hop + 1
        var chunks = 0
        var start = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val copy = min(chunk, total - start)
            val last = start + chunk >= total
            kernel.inL.fill(0.0f)
            kernel.inR.fill(0.0f)
            read(start, copy, kernel.inL, kernel.inR)
            kernel.run(session)

            for (i in 0 until copy) {
                var w = 1.0f
                if (start > 0 && i < overlap) w = fade[i]
                if (!last && i >= hop) w *= fade[chunk - 1 - i]
                weight[i] += w
                for (s in 0 until stems) {
                    accL[s][i] += kernel.outL[s][i] * w
                    accR[s][i] += kernel.outR[s][i] * w
                }
            }

            // Frames before the next chunk's start receive no further contributions.
            val ready = if (last) copy else hop
            for (i in 0 until ready) {
                val inv = if (weight[i] > 1e-6f) 1.0f / weight[i] else 0.0f
                for (s in 0 until stems) {
                    accL[s][i] *= inv
                    accR[s][i] *= inv
                }
            }
            emit(start, ready, accL, accR)
            onProgress((++chunks).toFloat().div(totalChunks).coerceIn(0f, 1f))
            if (last) return

            for (s in 0 until stems) {
                accL[s].copyInto(accL[s], 0, ready, chunk)
                accL[s].fill(0.0f, chunk - ready, chunk)
                accR[s].copyInto(accR[s], 0, ready, chunk)
                accR[s].fill(0.0f, chunk - ready, chunk)
            }
            weight.copyInto(weight, 0, ready, chunk)
            weight.fill(0.0f, chunk - ready, chunk)
            start += hop
        }
    }

    private abstract class ChunkKernel(val chunkFrames: Int, val overlapFrames: Int, stems: Int) {
        val inL = FloatArray(chunkFrames)
        val inR = FloatArray(chunkFrames)
        val outL = Array(stems) { FloatArray(chunkFrames) }
        val outR = Array(stems) { FloatArray(chunkFrames) }
        abstract fun run(session: SuroOnnxSession)
    }

    /** HT-Demucs: input [1, 2, samples] -> output [1, stems, 2, samples]. */
    private class WaveformKernel(spec: SuroAiModelSpec) :
        ChunkKernel(spec.waveformChunkSamples, spec.waveformChunkSamples / 4, spec.outputStems.size) {
        private val input = FloatArray(2 * chunkFrames)
        private val shape = longArrayOf(1L, 2L, chunkFrames.toLong())

        override fun run(session: SuroOnnxSession) {
            inL.copyInto(input, 0)
            inR.copyInto(input, chunkFrames)
            val y = session.run(SuroFloatTensor(shape, input)).data
            check(y.size == outL.size * 2 * chunkFrames) { "Unexpected model output size ${y.size}" }
            for (s in outL.indices) {
                val base = s * 2 * chunkFrames
                y.copyInto(outL[s], 0, base, base + chunkFrames)
                y.copyInto(outR[s], 0, base + chunkFrames, base + 2 * chunkFrames)
            }
        }
    }

    /**
     * STFT models: input [1, 4, dimF, dimT] (L_re, L_im, R_re, R_im), output [1, stems*4, dimF, dimT]
     * or [1, stems, 4, dimF, dimT] (same memory layout). SCNet and MDX-Net use different conventions.
     */
    private class StftKernel(spec: SuroAiModelSpec) : ChunkKernel(
        chunkFrames = (spec.stftSpec!!.dimT - 1) * spec.stftSpec.hopLength,
        overlapFrames = ((spec.stftSpec.dimT - 1) * spec.stftSpec.hopLength * spec.stftSpec.overlapRatio).toInt(),
        stems = spec.outputStems.size,
    ) {
        private val stft = spec.stftSpec!!
        private val nFft = stft.nFft
        private val hop = stft.hopLength
        private val dimF = stft.dimF
        private val dimT = stft.dimT
        private val pad = nFft / 2
        private val plane = dimF * dimT
        private val engine = MixedRadixFft(nFft)
        private val window =
            DoubleArray(nFft) { i -> if (stft.rectangularWindow) 1.0 else 0.5 * (1.0 - cos(2.0 * PI * i / nFft)) }
        private val scale = if (stft.normalized) 1.0 / sqrt(nFft.toDouble()) else 1.0
        private val gain = stft.compensateGain.toFloat()
        private val frameRe = DoubleArray(nFft)
        private val frameIm = DoubleArray(nFft)
        private val padded = FloatArray(chunkFrames + nFft)
        private val synth = DoubleArray(chunkFrames + nFft)
        private val norm = DoubleArray(chunkFrames + nFft)
        private val input = FloatArray(4 * plane)
        private val shape = longArrayOf(1L, 4L, dimF.toLong(), dimT.toLong())

        override fun run(session: SuroOnnxSession) {
            forward(inL, 0)
            forward(inR, 2 * plane)

            var mean = 0.0
            var std = 1.0
            if (stft.meanStdNormalize) {
                for (v in input) mean += v
                mean /= input.size
                var sum = 0.0
                for (v in input) sum += (v - mean) * (v - mean)
                std = sqrt(sum / (input.size - 1))
                val inv = 1.0 / (1e-5 + std)
                for (i in input.indices) input[i] = ((input[i] - mean) * inv).toFloat()
            }

            val y = session.run(SuroFloatTensor(shape, input)).data
            check(y.size == outL.size * 4 * plane) { "Unexpected model output size ${y.size}" }
            if (stft.meanStdNormalize) for (i in y.indices) y[i] = (y[i] * std + mean).toFloat()

            for (s in outL.indices) {
                inverse(y, s * 4 * plane, outL[s])
                inverse(y, s * 4 * plane + 2 * plane, outR[s])
            }
        }

        private fun forward(channel: FloatArray, base: Int) {
            padded.fill(0.0f)
            channel.copyInto(padded, pad)
            if (stft.reflectPad) {
                for (i in 1..pad) {
                    padded[pad - i] = padded[pad + i]
                    padded[pad + chunkFrames - 1 + i] = padded[pad + chunkFrames - 1 - i]
                }
            }
            for (t in 0 until dimT) {
                val offset = t * hop
                for (n in 0 until nFft) {
                    val index = offset + n
                    frameRe[n] = (if (index < padded.size) padded[index].toDouble() else 0.0) * window[n]
                    frameIm[n] = 0.0
                }
                engine.forward(frameRe, frameIm)
                for (f in 0 until dimF) {
                    val pos = f * dimT + t
                    input[base + pos] = (frameRe[f] * scale).toFloat()
                    input[base + plane + pos] = (frameIm[f] * scale).toFloat()
                }
            }
        }

        private fun inverse(y: FloatArray, reBase: Int, out: FloatArray) {
            synth.fill(0.0)
            norm.fill(0.0)
            val imBase = reBase + plane
            val nyquist = nFft / 2
            val bins = min(dimF, nyquist + 1)
            val unscale = 1.0 / scale
            for (t in 0 until dimT) {
                frameRe.fill(0.0)
                frameIm.fill(0.0)
                for (f in 0 until bins) {
                    val pos = f * dimT + t
                    val r = y[reBase + pos] * unscale
                    val im = y[imBase + pos] * unscale
                    frameRe[f] = r
                    frameIm[f] = im
                    if (f in 1 until nyquist) {
                        frameRe[nFft - f] = r
                        frameIm[nFft - f] = -im
                    }
                }
                engine.inverse(frameRe, frameIm)
                val offset = t * hop
                for (n in 0 until nFft) {
                    val index = offset + n
                    if (index < synth.size) {
                        synth[index] += frameRe[n] * window[n]
                        norm[index] += window[n] * window[n]
                    }
                }
            }
            for (i in 0 until chunkFrames) {
                val index = pad + i
                out[i] = if (norm[index] > 1e-8) (synth[index] / norm[index]).toFloat() * gain else 0.0f
            }
        }
    }

    /**
     * Pure KMP Mixed-Radix FFT (factors 2, 3, 5).
     * Natively supports nFft = 4096 (SCNet), 6144 (De-Reverb HQ), and 7680 (UVR Vocal Refiner).
     */
    private class MixedRadixFft(val n: Int) {
        fun forward(re: DoubleArray, im: DoubleArray) {
            transform(re, im, inverse = false)
        }

        fun inverse(re: DoubleArray, im: DoubleArray) {
            transform(re, im, inverse = true)
            val inv = 1.0 / n.toDouble()
            for (i in 0 until n) {
                re[i] *= inv
                im[i] *= inv
            }
        }

        private fun transform(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
            val len = re.size
            if (len <= 1) return
            if ((len and (len - 1)) == 0) {
                radix2InPlace(re, im, inverse)
                return
            }
            val sign = if (inverse) 1.0 else -1.0
            when {
                len % 3 == 0 -> {
                    val m = len / 3
                    val s0r = DoubleArray(m); val s0i = DoubleArray(m)
                    val s1r = DoubleArray(m); val s1i = DoubleArray(m)
                    val s2r = DoubleArray(m); val s2i = DoubleArray(m)
                    for (k in 0 until m) {
                        val b = k * 3
                        s0r[k] = re[b]; s0i[k] = im[b]
                        s1r[k] = re[b + 1]; s1i[k] = im[b + 1]
                        s2r[k] = re[b + 2]; s2i[k] = im[b + 2]
                    }
                    transform(s0r, s0i, inverse)
                    transform(s1r, s1i, inverse)
                    transform(s2r, s2i, inverse)
                    val c1 = -0.5
                    val s1 = sign * sqrt(3.0) * 0.5
                    for (k in 0 until m) {
                        val a1 = sign * 2.0 * PI * k / len
                        val w1r = cos(a1); val w1i = sin(a1)
                        val a2 = 2.0 * a1
                        val w2r = cos(a2); val w2i = sin(a2)
                        val x0r = s0r[k]; val x0i = s0i[k]
                        val x1r = s1r[k] * w1r - s1i[k] * w1i
                        val x1i = s1r[k] * w1i + s1i[k] * w1r
                        val x2r = s2r[k] * w2r - s2i[k] * w2i
                        val x2i = s2r[k] * w2i + s2i[k] * w2r
                        val t1r = x1r + x2r; val t1i = x1i + x2i
                        val t2r = x1r - x2r; val t2i = x1i - x2i
                        re[k] = x0r + t1r
                        im[k] = x0i + t1i
                        val m1r = x0r + c1 * t1r; val m1i = x0i + c1 * t1i
                        val m2r = -s1 * t2i; val m2i = s1 * t2r
                        re[k + m] = m1r + m2r
                        im[k + m] = m1i + m2i
                        re[k + 2 * m] = m1r - m2r
                        im[k + 2 * m] = m1i - m2i
                    }
                }
                len % 5 == 0 -> {
                    val m = len / 5
                    val sr = Array(5) { DoubleArray(m) }
                    val si = Array(5) { DoubleArray(m) }
                    for (k in 0 until m) {
                        val b = k * 5
                        for (r in 0 until 5) {
                            sr[r][k] = re[b + r]
                            si[r][k] = im[b + r]
                        }
                    }
                    for (r in 0 until 5) transform(sr[r], si[r], inverse)
                    val c1 = cos(2.0 * PI / 5.0); val s1 = sign * sin(2.0 * PI / 5.0)
                    val c2 = cos(4.0 * PI / 5.0); val s2 = sign * sin(4.0 * PI / 5.0)
                    val xr = DoubleArray(5)
                    val xi = DoubleArray(5)
                    for (k in 0 until m) {
                        xr[0] = sr[0][k]; xi[0] = si[0][k]
                        for (r in 1 until 5) {
                            val ang = sign * 2.0 * PI * r * k / len
                            val wr = cos(ang); val wi = sin(ang)
                            xr[r] = sr[r][k] * wr - si[r][k] * wi
                            xi[r] = sr[r][k] * wi + si[r][k] * wr
                        }
                        val t1r = xr[1] + xr[4]; val t1i = xi[1] + xi[4]
                        val t2r = xr[2] + xr[3]; val t2i = xi[2] + xi[3]
                        val t3r = xr[1] - xr[4]; val t3i = xi[1] - xi[4]
                        val t4r = xr[2] - xr[3]; val t4i = xi[2] - xi[3]
                        re[k] = xr[0] + t1r + t2r
                        im[k] = xi[0] + t1i + t2i
                        val r1r = xr[0] + c1 * t1r + c2 * t2r; val r1i = xi[0] + c1 * t1i + c2 * t2i
                        val r2r = xr[0] + c2 * t1r + c1 * t2r; val r2i = xi[0] + c2 * t1i + c1 * t2i
                        val i1r = -(s1 * t3i + s2 * t4i); val i1i = (s1 * t3r + s2 * t4r)
                        val i2r = -(s2 * t3i - s1 * t4i); val i2i = (s2 * t3r - s1 * t4r)
                        re[k + m] = r1r + i1r; im[k + m] = r1i + i1i
                        re[k + 4 * m] = r1r - i1r; im[k + 4 * m] = r1i - i1i
                        re[k + 2 * m] = r2r + i2r; im[k + 2 * m] = r2i + i2i
                        re[k + 3 * m] = r2r - i2r; im[k + 3 * m] = r2i - i2i
                    }
                }
                else -> error("Unsupported FFT size: $len (must factor into 2, 3, 5)")
            }
        }

        private fun radix2InPlace(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
            val len = re.size
            var j = 0
            for (i in 1 until len) {
                var bit = len shr 1
                while ((j and bit) != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    val tr = re[i]; re[i] = re[j]; re[j] = tr
                    val ti = im[i]; im[i] = im[j]; im[j] = ti
                }
            }
            val sign = if (inverse) 1.0 else -1.0
            var size = 2
            while (size <= len) {
                val half = size shr 1
                val ang = sign * 2.0 * PI / size
                val wLenR = cos(ang)
                val wLenI = sin(ang)
                var start = 0
                while (start < len) {
                    var wr = 1.0
                    var wi = 0.0
                    for (k in 0 until half) {
                        val a = start + k
                        val b = a + half
                        val ur = re[a]; val ui = im[a]
                        val vr = re[b] * wr - im[b] * wi
                        val vi = re[b] * wi + im[b] * wr
                        re[a] = ur + vr; im[a] = ui + vi
                        re[b] = ur - vr; im[b] = ui - vi
                        val nwr = wr * wLenR - wi * wLenI
                        wi = wr * wLenI + wi * wLenR
                        wr = nwr
                    }
                    start += size
                }
                size = size shl 1
            }
        }
    }
}

private const val SURO_STEM_VERSION = 3 // v1: wrong SCNet STFT; v2: uncompressed

private const val SURO_STEM_HEADER_BYTES = 32
private val BUNDLE_ORDER = listOf("vocals", "drums", "bass", "other", "guitar", "piano")
private val SURO_STEM_MAGIC = byteArrayOf('S'.code.toByte(), 'U'.code.toByte(), 'R'.code.toByte(), 'O'.code.toByte(), 'S'.code.toByte(), 'T'.code.toByte(), 'M'.code.toByte(), '1'.code.toByte())

private fun floatToI16(x: Float): Int {
    val clamped = x.coerceIn(-1.0f, 1.0f)
    return (clamped * 32767.0f).roundToInt().coerceIn(-32768, 32767)
}

private fun writeI16Le(buf: ByteArray, offset: Int, v: Int) {
    buf[offset] = (v and 0xFF).toByte()
    buf[offset + 1] = ((v ushr 8) and 0xFF).toByte()
}

private fun readI16Le(buf: ByteArray, offset: Int): Int {
    val lo = buf[offset].toInt() and 0xFF
    val hi = buf[offset + 1].toInt() // sign-extended
    return (hi shl 8) or lo
}

private fun writeI32Le(buf: ByteArray, offset: Int, v: Int) {
    buf[offset] = (v and 0xFF).toByte()
    buf[offset + 1] = ((v ushr 8) and 0xFF).toByte()
    buf[offset + 2] = ((v ushr 16) and 0xFF).toByte()
    buf[offset + 3] = ((v ushr 24) and 0xFF).toByte()
}

private fun readI32Le(buf: ByteArray, offset: Int): Int =
    (buf[offset].toInt() and 0xFF) or
        ((buf[offset + 1].toInt() and 0xFF) shl 8) or
        ((buf[offset + 2].toInt() and 0xFF) shl 16) or
        ((buf[offset + 3].toInt() and 0xFF) shl 24)
