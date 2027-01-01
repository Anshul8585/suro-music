/*
 * Suro Music — Android Ultra AI 16D Platform Adapters (androidMain — Universal CPUs)
 *
 * Implements all commonMain contracts using zero extra third-party bloat beyond ONNX Runtime:
 *  - AndroidOnnxSessionFactory : ai.onnxruntime (Universal arm64-v8a / armeabi-v7a / x86 / x86_64)
 *  - AndroidAudioDecoder       : MediaExtractor + MediaCodec -> 44.1 kHz Stereo Float32 PCM
 *  - AndroidModelStorage       : Context.filesDir/suro_ai + streaming SHA-256 + StatFs guard
 *  - AndroidResumableDownloader: HttpURLConnection with HTTP Range pause/resume & cancellation
 *  - AndroidStemFileIO         : RandomAccessFile O(1) seekable ".surostem" streaming I/O
 *
 * Direct-APK build settings (app module; AI models are downloaded in-app, never bundled):
 *   android { defaultConfig { ndk { abiFilters += "arm64-v8a" } } }
 *   dependencies { implementation("com.microsoft.onnxruntime:onnxruntime-android:<version>") }
 *   R8/ProGuard: -keep class ai.onnxruntime.** { *; }      (JNI looks these classes up by name)
 */

package com.metrolist.shared.equalizer.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.security.MessageDigest
import java.util.Collections
import kotlin.math.min

/** Helper to detect total device RAM in MB for SuroAiModelCatalog.recommendTier(). */
fun androidTotalRamMb(context: Context): Int {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4096
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return (info.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
}

/** Android ONNX Runtime session factory (Universal CPUs, XNNPACK + optional NNAPI). */
class AndroidOnnxSessionFactory : SuroOnnxSessionFactory {
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    override fun openSession(modelPath: String, hint: SuroAiRuntimeHint): SuroOnnxSession {
        val opts = OrtSession.SessionOptions().apply {
            // HT-Demucs needs >3.7 GB to optimise its graph at load time, so it runs unoptimised
            setOptimizationLevel(
                if (hint.disableGraphOptimization) {
                    OrtSession.SessionOptions.OptLevel.NO_OPT
                } else {
                    OrtSession.SessionOptions.OptLevel.ALL_OPT
                },
            )
            // Memory-pattern planning nearly doubled peak RAM from the second chunk on
            setMemoryPatternOptimization(false)
            setCPUArenaAllocator(hint.useCpuArena)
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
            setIntraOpNumThreads(min(hint.recommendedThreads, cores))
            setInterOpNumThreads(1)
            if (hint.preferAndroidNnapi) {
                runCatching { addNnapi() }
            }
        }
        val session = env.createSession(modelPath, opts)
        val inName = session.inputNames.first()
        val outName = session.outputNames.first()
        return object : SuroOnnxSession {
            override val inputName: String = inName
            override val outputName: String = outName

            override fun run(input: SuroFloatTensor): SuroFloatTensor {
                val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(input.data), input.shape)
                return try {
                    session.run(Collections.singletonMap(inName, tensor)).use { results ->
                        val outTensor = results.get(0) as OnnxTensor
                        val fb = outTensor.floatBuffer
                        val outArr = FloatArray(fb.remaining())
                        fb.get(outArr)
                        SuroFloatTensor(outTensor.info.shape, outArr)
                    }
                } finally {
                    tensor.close()
                }
            }

            override fun close() {
                runCatching { session.close() }
                runCatching { opts.close() }
            }
        }
    }
}

/** Android local storage for offline AI models & LRU stem cache. */
class AndroidModelStorage(context: Context) : SuroPlatformModelStorage {
    private val rootDir = File(context.filesDir, "suro_ai").apply { mkdirs() }
    private val modelsDir = File(rootDir, "models").apply { mkdirs() }
    private val stemsDir = File(context.cacheDir, "suro_ai_stems").apply { mkdirs() }

    override fun modelFilePath(fileName: String): String = File(modelsDir, fileName).absolutePath
    override fun partialModelFilePath(fileName: String): String = File(modelsDir, "$fileName.part").absolutePath
    override fun stemCacheRootPath(): String = stemsDir.absolutePath
    override fun exists(path: String): Boolean = File(path).exists()
    override fun fileSize(path: String): Long = File(path).takeIf { it.exists() }?.length() ?: 0L
    override fun delete(path: String): Boolean = File(path).let { !it.exists() || it.delete() }
    override fun deleteRecursively(path: String): Boolean = File(path).let { !it.exists() || it.deleteRecursively() }

    override fun atomicMove(sourcePath: String, destinationPath: String): Boolean {
        val src = File(sourcePath)
        val dst = File(destinationPath)
        dst.parentFile?.mkdirs()
        if (dst.exists()) dst.delete()
        if (src.renameTo(dst)) return true
        return try {
            src.copyTo(dst, overwrite = true)
            src.delete()
            true
        } catch (_: Throwable) {
            false
        }
    }

    override suspend fun computeSha256Hex(path: String): String =
        withContext(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            FileInputStream(File(path)).use { fis ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = fis.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }

    override suspend fun listCachedStems(): List<SuroCachedStemEntry> =
        withContext(Dispatchers.IO) {
            val files = stemsDir.listFiles() ?: return@withContext emptyList()
            files
                .filter { it.isFile && it.name.endsWith(".surostem") }
                .map { file ->
                    SuroCachedStemEntry(
                        cacheKey = file.name.removeSuffix(".surostem"),
                        directoryPath = file.absolutePath,
                        sizeBytes = file.length(),
                        lastAccessedEpochMs = file.lastModified(),
                    )
                }
        }

    override suspend fun touchCachedStem(cacheKey: String, epochMs: Long) {
        withContext(Dispatchers.IO) {
            val file = File(stemsDir, "${sanitizeKey(cacheKey)}.surostem")
            if (file.exists()) {
                file.setLastModified(epochMs)
            }
        }
    }

    override fun availableDiskBytes(): Long =
        try {
            StatFs(modelsDir.absolutePath).availableBytes
        } catch (_: Throwable) {
            -1L
        }

    override fun patchBytes(path: String, offset: Long, bytes: ByteArray): Boolean =
        runCatching {
            RandomAccessFile(path, "rw").use {
                it.seek(offset)
                it.write(bytes)
            }
        }.isSuccess

    override fun nowEpochMs(): Long = System.currentTimeMillis()
}

/** Resumable HTTP downloader supporting HTTP Range pause/resume & Hugging Face redirects. */
class AndroidResumableDownloader : SuroResumableDownloader {
    override suspend fun downloadToFile(
        url: String,
        destinationPath: String,
        resumeFromBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val destFile = File(destinationPath)
        destFile.parentFile?.mkdirs()

        val conn = openFollowingRedirects(url, resumeFromBytes)
        try {
            val code = conn.responseCode
            val isPartial = (code == HttpURLConnection.HTTP_PARTIAL && resumeFromBytes > 0L)
            if (code != HttpURLConnection.HTTP_OK && !isPartial) {
                error("HTTP $code while downloading AI model")
            }

            val contentLen = conn.contentLengthLong
            val startOffset = if (isPartial) resumeFromBytes else 0L
            val totalBytes = if (contentLen > 0L) startOffset + contentLen else -1L
            var downloaded = startOffset

            conn.inputStream.use { input ->
                FileOutputStream(destFile, isPartial).use { fos ->
                    val buf = ByteArray(64 * 1024)
                    var lastEmit = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        if (n > 0) {
                            fos.write(buf, 0, n)
                            downloaded += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                    }
                    fos.fd.sync()
                }
            }
            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowingRedirects(initialUrl: String, resumeBytes: Long): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(8) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SuroMusic-UltraAI/1.0")
                if (resumeBytes > 0L) {
                    setRequestProperty("Range", "bytes=$resumeBytes-")
                }
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location") ?: error("Redirect missing Location header")
                conn.disconnect()
                currentUrl = URL(URL(currentUrl), next).toString()
            } else {
                return conn
            }
        }
        error("Too many HTTP redirects while downloading model")
    }
}

/** O(1) seekable binary I/O for ".surostem" bundles on Android. */
class AndroidStemFileIO(context: Context) : SuroStemFileIO {
    private val stemsDir = File(context.cacheDir, "suro_ai_stems").apply { mkdirs() }

    override fun stemBundlePath(cacheKey: String): String =
        File(stemsDir, "${sanitizeKey(cacheKey)}.surostem").absolutePath

    override fun exists(path: String): Boolean = File(path).exists()

    init {
        // Work files left behind by a killed process (not counted by the LRU cache)
        val stale = System.currentTimeMillis() - 6L * 60L * 60L * 1000L
        stemsDir.listFiles()
            ?.filter { it.name.contains(".surostem.") && it.lastModified() < stale }
            ?.forEach { it.delete() }
    }

    override fun openWrite(destinationPath: String): SuroStemWriteHandle {
        val dst = File(destinationPath)
        dst.parentFile?.mkdirs()
        val tmp = File("${destinationPath}.tmp")
        if (tmp.exists()) tmp.delete()
        val bos = BufferedOutputStream(FileOutputStream(tmp), 128 * 1024)
        return object : SuroStemWriteHandle {
            override fun write(buffer: ByteArray, length: Int) = bos.write(buffer, 0, length)

            override fun commit() {
                bos.close()
                if (dst.exists()) dst.delete()
                if (!tmp.renameTo(dst)) {
                    tmp.copyTo(dst, overwrite = true)
                    tmp.delete()
                }
            }

            override fun abort() {
                runCatching { bos.close() }
                tmp.delete()
            }
        }
    }

    override fun delete(path: String) {
        File(path).delete()
    }

    override fun openRead(path: String): SuroStemReadHandle {
        val raf = RandomAccessFile(File(path), "r")
        return object : SuroStemReadHandle {
            override fun readAt(byteOffset: Long, buffer: ByteArray, length: Int): Int {
                raf.seek(byteOffset)
                var total = 0
                while (total < length) {
                    val n = raf.read(buffer, total, length - total)
                    if (n <= 0) break
                    total += n
                }
                return total
            }

            override fun close() {
                runCatching { raf.close() }
            }
        }
    }
}

/**
 * Hardware-accelerated Android audio decoder (MP3, AAC, M4A, Opus, OGG, FLAC, WAV) -> 44.1 kHz Stereo Float32 PCM.
 */
class AndroidAudioDecoder(private val context: Context) : SuroAudioDecoder {
    override suspend fun decodeToStereo44100(
        sourcePathOrUri: String,
        onBlock: (left: FloatArray, right: FloatArray, frames: Int) -> Unit,
    ) {
        withContext(Dispatchers.IO) {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            var tempDownloadFile: File? = null
            try {
                if (sourcePathOrUri.startsWith("http://") || sourcePathOrUri.startsWith("https://")) {
                    val tmp = File.createTempFile("suro_ai_src_", ".audio", context.cacheDir)
                    tempDownloadFile = tmp
                    val conn = (URL(sourcePathOrUri).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                    }
                    try {
                        val code = conn.responseCode
                        if (code !in 200..299) error("HTTP $code while fetching audio for 16D AI")
                        conn.inputStream.use { input ->
                            tmp.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                        }
                    } finally {
                        conn.disconnect()
                    }
                    extractor.setDataSource(tmp.absolutePath)
                } else if (sourcePathOrUri.startsWith("content://") || sourcePathOrUri.startsWith("file://")) {
                    extractor.setDataSource(context, Uri.parse(sourcePathOrUri), null)
                } else {
                    extractor.setDataSource(sourcePathOrUri)
                }

                var audioTrack = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        audioTrack = i
                        format = fmt
                        break
                    }
                }
                require(audioTrack >= 0 && format != null) { "No audio track found in $sourcePathOrUri" }
                extractor.selectTrack(audioTrack)

                val mime = format.getString(MediaFormat.KEY_MIME)!!
                var srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(format, null, null, 0)
                    start()
                }

                var floatPcm = false
                var resampler: SuroStreamingResampler? = null
                var left = FloatArray(8192)
                var right = FloatArray(8192)
                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false

                while (!sawOutputEos) {
                    currentCoroutineContext().ensureActive()
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val pcm = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)
                                val channels = srcChannels.coerceAtLeast(1)
                                val frames = info.size / ((if (floatPcm) 4 else 2) * channels)
                                if (left.size < frames) {
                                    left = FloatArray(frames)
                                    right = FloatArray(frames)
                                }
                                val second = if (channels >= 2) 1 else 0
                                if (floatPcm) {
                                    val samples = pcm.asFloatBuffer()
                                    for (i in 0 until frames) {
                                        left[i] = samples.get(i * channels)
                                        right[i] = samples.get(i * channels + second)
                                    }
                                } else {
                                    val samples = pcm.asShortBuffer()
                                    for (i in 0 until frames) {
                                        left[i] = samples.get(i * channels) * (1.0f / 32768.0f)
                                        right[i] = samples.get(i * channels + second) * (1.0f / 32768.0f)
                                    }
                                }
                                val active = resampler ?: SuroStreamingResampler(srcRate).also { resampler = it }
                                active.push(left, right, frames, onBlock)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFmt = codec.outputFormat
                            if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                val newRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                if (newRate != srcRate) {
                                    srcRate = newRate
                                    resampler = null
                                }
                            }
                            if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                srcChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            // 4 = AudioFormat.ENCODING_PCM_FLOAT
                            floatPcm = newFmt.containsKey("pcm-encoding") && newFmt.getInteger("pcm-encoding") == 4
                        }
                    }
                }

                resampler?.finish(onBlock)
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
                runCatching { tempDownloadFile?.delete() }
            }
        }
    }
}

private fun sanitizeKey(key: String): String =
    key.replace(Regex("[^A-Za-z0-9._-]"), "_").take(96)
