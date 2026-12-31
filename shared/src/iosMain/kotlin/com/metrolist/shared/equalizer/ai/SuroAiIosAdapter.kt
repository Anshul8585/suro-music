/*
 * Suro Music — iOS Ultra AI 16D Platform Adapters (iosMain — Apple CoreML + AVFAudio + NSURLSession)
 *
 * Implements every commonMain contract natively on iOS:
 *  - IosModelStorage         : Library/Application Support/suro_ai (NSURLIsExcludedFromBackupKey = true for App Store)
 *  - IosResumableDownloader  : NSURLSession HTTP Range resumable download with progress & cancellation
 *  - IosAudioDecoder         : AVAudioFile + AVAudioConverter -> 44.1 kHz Stereo Float32 PCM
 *  - IosStemFileIO           : NSFileHandle O(1) seekable ".surostem" streaming I/O
 *  - IosOnnxSessionFactory   : Swift bridge (SuroIosOnnxBridge); ready-made in ios-bridge/ on the `onnxruntime-c` pod
 */

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.metrolist.shared.equalizer.ai

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioConverter
import platform.AVFAudio.AVAudioConverterInputStatus_EndOfStream
import platform.AVFAudio.AVAudioConverterInputStatus_HaveData
import platform.AVFAudio.AVAudioConverterOutputStatus_EndOfStream
import platform.AVFAudio.AVAudioConverterOutputStatus_Error
import platform.AVFAudio.AVAudioFile
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMFormatFloat32
import platform.AVFAudio.AVAudioPCMBuffer
import platform.CoreCrypto.CC_SHA256_CTX
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.CC_SHA256_Final
import platform.CoreCrypto.CC_SHA256_Init
import platform.CoreCrypto.CC_SHA256_Update
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileSystemFreeSize
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSNumber
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSURL
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDataDelegateProtocol
import platform.Foundation.NSURLSessionDataTask
import platform.Foundation.NSURLSessionResponseAllow
import platform.Foundation.NSURLSessionResponseDisposition
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.closeFile
import platform.Foundation.readDataOfLength
import platform.Foundation.seekToEndOfFile
import platform.Foundation.seekToFileOffset
import platform.Foundation.setValue
import platform.Foundation.synchronizeFile
import platform.Foundation.truncateFileAtOffset
import platform.Foundation.writeData
import platform.Foundation.fileHandleForReadingAtPath
import platform.Foundation.fileHandleForUpdatingAtPath
import platform.Foundation.timeIntervalSince1970
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min

/** Detects total iPhone/iPad physical RAM in MB for SuroAiModelCatalog.recommendTier(). */
fun iosTotalRamMb(): Int =
    (NSProcessInfo.processInfo.physicalMemory / (1024UL * 1024UL)).toInt().coerceAtLeast(2048)

/**
 * Swift-implementable ONNX bridge. ios-bridge/SuroOnnxBridge.swift implements it on the `onnxruntime-c` pod
 * (the objc pod cannot turn memory-pattern planning off, which nearly doubles peak RAM).
 * Register your Swift implementation once at iOS app startup (see ios-bridge/).
 */
interface SuroIosOnnxBridge {
    @Throws(Exception::class)
    fun openNativeSession(
        modelPath: String,
        preferCoreMl: Boolean,
        threads: Int,
        /** true -> graph optimisation level "none" (HT-Demucs needs >3.7 GB to optimise on load). */
        disableGraphOptimization: Boolean,
        /** Session options the Swift side should apply: memory pattern OFF always, CPU arena as given. */
        useCpuArena: Boolean,
    ): SuroIosNativeSession
}

interface SuroIosNativeSession {
    val inputName: String
    val outputName: String
    /** Float32 tensor bytes in, Float32 tensor bytes out (one memcpy each way). */
    @Throws(Exception::class)
    fun runFloatTensor(inputData: NSData, inputShape: List<Long>): NSData
    fun closeSession()
}

/** Wraps the Swift ONNX bridge into the shared commonMain [SuroOnnxSessionFactory]. */
class IosOnnxSessionFactory(
    private val bridge: SuroIosOnnxBridge,
) : SuroOnnxSessionFactory {
    override fun openSession(modelPath: String, hint: SuroAiRuntimeHint): SuroOnnxSession {
        val native =
            bridge.openNativeSession(
                modelPath,
                hint.preferIosCoreMl,
                hint.recommendedThreads,
                hint.disableGraphOptimization,
                hint.useCpuArena,
            )
        return object : SuroOnnxSession {
            override val inputName: String = native.inputName
            override val outputName: String = native.outputName
            override fun run(input: SuroFloatTensor): SuroFloatTensor =
                autoreleasepool {
                    val bytes =
                        input.data.usePinned {
                            NSData.create(bytes = it.addressOf(0), length = (input.data.size * 4).toULong())
                        }
                    val result = native.runFloatTensor(bytes, input.shape.toList())
                    val values = FloatArray((result.length / 4u).toInt())
                    if (values.isNotEmpty()) values.usePinned { memcpy(it.addressOf(0), result.bytes, result.length) }
                    SuroFloatTensor(longArrayOf(values.size.toLong()), values)
                }
            override fun close() = native.closeSession()
        }
    }
}

/**
 * iOS storage adapter:
 *  - Models live in Library/Application Support/suro_ai/models with `NSURLIsExcludedFromBackupKey = true`
 *    (required by Apple App Store guidelines for large re-downloadable AI assets).
 *  - Stems cache lives in Library/Caches/suro_ai_stems.
 */
class IosModelStorage : SuroPlatformModelStorage {
    private val fm = NSFileManager.defaultManager
    private val modelsDir: String
    private val stemsDir: String

    init {
        val appSupport =
            fm.URLForDirectory(NSApplicationSupportDirectory, NSUserDomainMask, null, true, null)?.path
                ?: error("Could not resolve iOS Application Support directory")
        val caches =
            fm.URLForDirectory(NSCachesDirectory, NSUserDomainMask, null, true, null)?.path
                ?: error("Could not resolve iOS Caches directory")
        modelsDir = "$appSupport/suro_ai/models"
        stemsDir = "$caches/suro_ai_stems"
        fm.createDirectoryAtPath(modelsDir, true, null, null)
        fm.createDirectoryAtPath(stemsDir, true, null, null)
        NSURL.fileURLWithPath("$appSupport/suro_ai")
            .setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
    }

    override fun modelFilePath(fileName: String): String = "$modelsDir/$fileName"
    override fun partialModelFilePath(fileName: String): String = "$modelsDir/$fileName.part"
    override fun stemCacheRootPath(): String = stemsDir
    override fun exists(path: String): Boolean = fm.fileExistsAtPath(path)

    override fun fileSize(path: String): Long {
        val attrs = fm.attributesOfItemAtPath(path, null) ?: return 0L
        return (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: 0L
    }

    override fun delete(path: String): Boolean =
        !fm.fileExistsAtPath(path) || fm.removeItemAtPath(path, null)

    override fun deleteRecursively(path: String): Boolean = delete(path)

    override fun atomicMove(sourcePath: String, destinationPath: String): Boolean {
        if (fm.fileExistsAtPath(destinationPath)) {
            fm.removeItemAtPath(destinationPath, null)
        }
        return fm.moveItemAtPath(sourcePath, destinationPath, null)
    }

    override suspend fun computeSha256Hex(path: String): String =
        withContext(Dispatchers.Default) {
            val handle = NSFileHandle.fileHandleForReadingAtPath(path) ?: error("Cannot open $path")
            try {
                memScoped {
                    val ctx = allocArray<CC_SHA256_CTX>(1)
                    CC_SHA256_Init(ctx)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        // Each block is an autoreleased NSData; drain it or a 140 MB model piles up in RAM
                        val len =
                            autoreleasepool {
                                val data = handle.readDataOfLength(65536UL)
                                val count = data.length.toInt()
                                if (count > 0) CC_SHA256_Update(ctx, data.bytes, count.toUInt())
                                count
                            }
                        if (len <= 0) break
                    }
                    val digest = UByteArray(CC_SHA256_DIGEST_LENGTH)
                    digest.usePinned { pinned ->
                        CC_SHA256_Final(pinned.addressOf(0), ctx)
                    }
                    digest.joinToString("") { b ->
                        val hex = b.toInt().toString(16)
                        if (hex.length == 1) "0$hex" else hex
                    }
                }
            } finally {
                handle.closeFile()
            }
        }

    override suspend fun listCachedStems(): List<SuroCachedStemEntry> =
        withContext(Dispatchers.Default) {
            val names = fm.contentsOfDirectoryAtPath(stemsDir, null) ?: return@withContext emptyList()
            names
                .mapNotNull { it as? String }
                .filter { it.endsWith(".surostem") }
                .map { name ->
                    val full = "$stemsDir/$name"
                    val attrs = fm.attributesOfItemAtPath(full, null)
                    val size = (attrs?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L
                    val modDate = attrs?.get(NSFileModificationDate) as? NSDate
                    val modMs = ((modDate?.timeIntervalSince1970 ?: 0.0) * 1000.0).toLong()
                    SuroCachedStemEntry(
                        cacheKey = name.removeSuffix(".surostem"),
                        directoryPath = full,
                        sizeBytes = size,
                        lastAccessedEpochMs = modMs,
                    )
                }
        }

    override suspend fun touchCachedStem(cacheKey: String, epochMs: Long) {
        withContext(Dispatchers.Default) {
            val full = "$stemsDir/${sanitizeIosKey(cacheKey)}.surostem"
            if (fm.fileExistsAtPath(full)) {
                fm.setAttributes(
                    mapOf(NSFileModificationDate to NSDate(epochMs.toDouble() / 1000.0 - 978307200.0)),
                    ofItemAtPath = full,
                    error = null,
                )
            }
        }
    }

    override fun availableDiskBytes(): Long {
        val attrs = fm.attributesOfFileSystemForPath(modelsDir, null) ?: return -1L
        return (attrs[NSFileSystemFreeSize] as? NSNumber)?.longLongValue ?: -1L
    }

    override fun patchBytes(path: String, offset: Long, bytes: ByteArray): Boolean {
        val handle = NSFileHandle.fileHandleForUpdatingAtPath(path) ?: return false
        return autoreleasepool {
            handle.seekToFileOffset(offset.toULong())
            val ok =
                bytes.usePinned { pinned ->
                    handle.writeData(NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong()), null)
                }
            handle.closeFile()
            ok
        }
    }

    override fun nowEpochMs(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
}

/** iOS resumable HTTP downloader using NSURLSessionDataDelegate with HTTP Range resume. */
class IosResumableDownloader : SuroResumableDownloader {
    override suspend fun downloadToFile(
        url: String,
        destinationPath: String,
        resumeFromBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) = suspendCancellableCoroutine<Unit> { cont ->
        val nsUrl = NSURL.URLWithString(url) ?: run {
            cont.resumeWithException(IllegalArgumentException("Invalid model URL: $url"))
            return@suspendCancellableCoroutine
        }
        val req = NSMutableURLRequest.requestWithURL(nsUrl).apply {
            setValue("SuroMusic-UltraAI/1.0", forHTTPHeaderField = "User-Agent")
            if (resumeFromBytes > 0L) {
                setValue("bytes=$resumeFromBytes-", forHTTPHeaderField = "Range")
            }
        }

        val fm = NSFileManager.defaultManager
        var fileHandle: NSFileHandle? = null
        var downloaded = 0L
        var total = -1L

        val delegate =
            object : NSObject(), NSURLSessionDataDelegateProtocol {
                override fun URLSession(
                    session: NSURLSession,
                    dataTask: NSURLSessionDataTask,
                    didReceiveResponse: platform.Foundation.NSURLResponse,
                    completionHandler: (NSURLSessionResponseDisposition) -> Unit,
                ) {
                    val http = didReceiveResponse as? NSHTTPURLResponse
                    val code = http?.statusCode?.toInt() ?: 200
                    val isPartial = (code == 206 && resumeFromBytes > 0L)
                    if (code != 200 && !isPartial) {
                        completionHandler(0L) // NSURLSessionResponseCancel
                        session.invalidateAndCancel()
                        if (cont.isActive) cont.resumeWithException(IllegalStateException("HTTP $code while downloading"))
                        return
                    }
                    if (!isPartial || !fm.fileExistsAtPath(destinationPath)) {
                        fm.createFileAtPath(destinationPath, null, null)
                        downloaded = 0L
                    } else {
                        downloaded = resumeFromBytes
                    }
                    fileHandle = NSFileHandle.fileHandleForUpdatingAtPath(destinationPath)?.apply {
                        if (isPartial) seekToEndOfFile() else truncateFileAtOffset(0UL)
                    }
                    val expected = didReceiveResponse.expectedContentLength
                    total = if (expected > 0L) downloaded + expected else -1L
                    completionHandler(NSURLSessionResponseAllow)
                }

                override fun URLSession(
                    session: NSURLSession,
                    dataTask: NSURLSessionDataTask,
                    didReceiveData: NSData,
                ) {
                    val ok = fileHandle?.writeData(didReceiveData, null) ?: false
                    if (!ok) {
                        fileHandle?.closeFile()
                        fileHandle = null
                        session.invalidateAndCancel()
                        if (cont.isActive) {
                            cont.resumeWithException(IllegalStateException("Could not write AI model (storage full?)"))
                        }
                        return
                    }
                    downloaded += didReceiveData.length.toLong()
                    onProgress(downloaded, total)
                }

                override fun URLSession(
                    session: NSURLSession,
                    task: NSURLSessionTask,
                    didCompleteWithError: NSError?,
                ) {
                    fileHandle?.closeFile()
                    fileHandle = null
                    session.finishTasksAndInvalidate()
                    if (!cont.isActive) return
                    if (didCompleteWithError != null) {
                        cont.resumeWithException(IllegalStateException(didCompleteWithError.localizedDescription))
                    } else {
                        onProgress(downloaded, if (total > 0L) total else downloaded)
                        cont.resume(Unit)
                    }
                }
            }

        val config = NSURLSessionConfiguration.defaultSessionConfiguration()
        val session = NSURLSession.sessionWithConfiguration(config, delegate = delegate, delegateQueue = null)
        val task = session.dataTaskWithRequest(req)
        cont.invokeOnCancellation {
            task.cancel()
            fileHandle?.closeFile()
            session.invalidateAndCancel()
        }
        task.resume()
    }
}

/** O(1) seekable binary I/O for ".surostem" bundles on iOS. */
class IosStemFileIO : SuroStemFileIO {
    private val fm = NSFileManager.defaultManager
    private val stemsDir: String

    init {
        val caches =
            fm.URLForDirectory(NSCachesDirectory, NSUserDomainMask, null, true, null)?.path
                ?: error("Could not resolve iOS Caches directory")
        stemsDir = "$caches/suro_ai_stems"
        fm.createDirectoryAtPath(stemsDir, true, null, null)

        // Work files left behind by a killed process (not counted by the LRU cache)
        val stale = NSDate().timeIntervalSince1970 - 6.0 * 3600.0
        fm.contentsOfDirectoryAtPath(stemsDir, null)
            ?.mapNotNull { it as? String }
            ?.filter { it.contains(".surostem.") }
            ?.forEach { name ->
                val full = "$stemsDir/$name"
                val date = fm.attributesOfItemAtPath(full, null)?.get(NSFileModificationDate) as? NSDate
                if (date != null && date.timeIntervalSince1970 < stale) fm.removeItemAtPath(full, null)
            }
    }

    override fun stemBundlePath(cacheKey: String): String =
        "$stemsDir/${sanitizeIosKey(cacheKey)}.surostem"

    override fun exists(path: String): Boolean = fm.fileExistsAtPath(path)

    override fun openWrite(destinationPath: String): SuroStemWriteHandle {
        val tmp = "$destinationPath.tmp"
        if (fm.fileExistsAtPath(tmp)) fm.removeItemAtPath(tmp, null)
        fm.createFileAtPath(tmp, null, null)
        val handle = NSFileHandle.fileHandleForUpdatingAtPath(tmp) ?: error("Cannot open $tmp for write")
        return object : SuroStemWriteHandle {
            override fun write(buffer: ByteArray, length: Int) {
                if (length <= 0) return
                autoreleasepool {
                    buffer.usePinned { pinned ->
                        val data = NSData.create(bytes = pinned.addressOf(0), length = length.toULong())
                        // error-returning variant: a full disk must not raise an Objective-C exception
                        check(handle.writeData(data, null)) { "Could not write Ultra AI stems (storage full?)" }
                    }
                }
            }

            override fun commit() {
                handle.synchronizeFile()
                handle.closeFile()
                if (fm.fileExistsAtPath(destinationPath)) fm.removeItemAtPath(destinationPath, null)
                check(fm.moveItemAtPath(tmp, destinationPath, null)) { "Could not save Ultra AI stems" }
            }

            override fun abort() {
                handle.closeFile()
                fm.removeItemAtPath(tmp, null)
            }
        }
    }

    override fun delete(path: String) {
        fm.removeItemAtPath(path, null)
    }

    override fun openRead(path: String): SuroStemReadHandle {
        val handle = NSFileHandle.fileHandleForReadingAtPath(path) ?: error("Cannot open $path")
        return object : SuroStemReadHandle {
            // Called from the prefetch loader and the engine, never from the audio thread
            override fun readAt(byteOffset: Long, buffer: ByteArray, length: Int): Int =
                autoreleasepool {
                    handle.seekToFileOffset(byteOffset.toULong())
                    val data = handle.readDataOfLength(length.toULong())
                    val n = min(length, data.length.toInt())
                    if (n > 0) {
                        buffer.usePinned { pinned ->
                            memcpy(pinned.addressOf(0), data.bytes, n.toULong())
                        }
                    }
                    n
                }

            override fun close() = handle.closeFile()
        }
    }
}

/** Native iOS audio decoder (M4A, MP3, AAC, FLAC, WAV, CAF) -> 44.1 kHz Stereo Float32 PCM via AVFAudio. */
class IosAudioDecoder(
    private val downloader: SuroResumableDownloader = IosResumableDownloader(),
) : SuroAudioDecoder {
    override suspend fun decodeToStereo44100(
        sourcePathOrUri: String,
        onBlock: (left: FloatArray, right: FloatArray, frames: Int) -> Unit,
    ) {
        if (!sourcePathOrUri.startsWith("http://") && !sourcePathOrUri.startsWith("https://")) {
            decodeLocal(sourcePathOrUri, onBlock)
            return
        }
        // AVAudioFile reads only local files, so a streaming URL is fetched to a temporary file first
        val fm = NSFileManager.defaultManager
        val temp = NSTemporaryDirectory() + "suro_ai_source_" + NSUUID().UUIDString
        var named = temp
        try {
            downloader.downloadToFile(sourcePathOrUri, temp, 0L) { _, _ -> }
            named = "$temp.${sniffExtension(temp)}"
            check(fm.moveItemAtPath(temp, named, null)) { "Could not prepare the downloaded song" }
            decodeLocal(named, onBlock)
        } finally {
            fm.removeItemAtPath(temp, null)
            if (named != temp) fm.removeItemAtPath(named, null)
        }
    }

    /** AVAudioFile picks its parser from the extension; a streaming URL usually has none. */
    private fun sniffExtension(path: String): String {
        val handle = NSFileHandle.fileHandleForReadingAtPath(path) ?: error("Download failed")
        val head = ByteArray(12)
        autoreleasepool {
            val data = handle.readDataOfLength(12u)
            if (data.length >= 12u) head.usePinned { memcpy(it.addressOf(0), data.bytes, 12u) }
        }
        handle.closeFile()
        fun tag(at: Int, text: String) = text.indices.all { head[at + it] == text[it].code.toByte() }
        val first = head[0].toInt() and 0xFF
        val second = head[1].toInt() and 0xFF
        return when {
            tag(4, "ftyp") -> "m4a"
            tag(0, "ID3") -> "mp3"
            tag(0, "RIFF") -> "wav"
            tag(0, "fLaC") -> "flac"
            tag(0, "caff") -> "caf"
            first == 0xFF && (second and 0xF6) == 0xF0 -> "aac"
            first == 0xFF && (second and 0xE0) == 0xE0 -> "mp3"
            (first == 0x1A && second == 0x45) || tag(0, "OggS") ->
                error("iOS can't decode WebM/Ogg audio. Pass an m4a (AAC) stream URL to 16D AI Ultra.")
            else -> "m4a"
        }
    }

    private suspend fun decodeLocal(
        sourcePathOrUri: String,
        onBlock: (left: FloatArray, right: FloatArray, frames: Int) -> Unit,
    ) {
        withContext(Dispatchers.Default) {
            val url =
                if (sourcePathOrUri.startsWith("file://")) {
                    NSURL.URLWithString(sourcePathOrUri)!!
                } else {
                    NSURL.fileURLWithPath(sourcePathOrUri)
                }
            val audioFile = AVAudioFile(forReading = url, error = null)
            val srcFormat = audioFile.processingFormat
            val dstFormat =
                AVAudioFormat(
                    commonFormat = AVAudioPCMFormatFloat32,
                    sampleRate = 44100.0,
                    channels = 2u,
                    interleaved = false,
                )
            val converter = AVAudioConverter(fromFormat = srcFormat, toFormat = dstFormat)
                ?: error("Could not initialize AVAudioConverter")

            val srcBlockFrames = 8192u
            val dstBlockFrames = 8192u
            val srcBuf = AVAudioPCMBuffer(srcFormat, frameCapacity = srcBlockFrames)
            val dstBuf = AVAudioPCMBuffer(dstFormat, frameCapacity = dstBlockFrames)

            val left = FloatArray(dstBlockFrames.toInt())
            val right = FloatArray(dstBlockFrames.toInt())
            var inputDone = false

            var finished = false
            while (!finished) {
                currentCoroutineContext().ensureActive()
                finished =
                    autoreleasepool {
                        dstBuf.frameLength = 0u
                        val status =
                            converter.convertToBuffer(dstBuf, error = null) { _, outStatusPtr ->
                                if (inputDone) {
                                    outStatusPtr?.let { it.pointed.value = AVAudioConverterInputStatus_EndOfStream }
                                    return@convertToBuffer null
                                }
                                val ok = audioFile.readIntoBuffer(srcBuf, frameCount = srcBlockFrames, error = null)
                                if (!ok || srcBuf.frameLength == 0u) {
                                    inputDone = true
                                    outStatusPtr?.let { it.pointed.value = AVAudioConverterInputStatus_EndOfStream }
                                    null
                                } else {
                                    outStatusPtr?.let { it.pointed.value = AVAudioConverterInputStatus_HaveData }
                                    srcBuf
                                }
                            }
                        // A failed conversion must not be cached as a short song
                        check(status != AVAudioConverterOutputStatus_Error) { "Audio decoding failed" }

                        val n = dstBuf.frameLength.toInt()
                        val chData = dstBuf.floatChannelData
                        if (n > 0 && chData != null) {
                            val ptrL = chData[0]!!
                            val ptrR = chData[1]!!
                            for (i in 0 until n) {
                                left[i] = ptrL[i]
                                right[i] = ptrR[i]
                            }
                            onBlock(left, right, n)
                        }
                        status == AVAudioConverterOutputStatus_EndOfStream
                    }
            }
        }
    }
}

private fun sanitizeIosKey(key: String): String =
    key.replace(Regex("[^A-Za-z0-9._-]"), "_").take(96)
