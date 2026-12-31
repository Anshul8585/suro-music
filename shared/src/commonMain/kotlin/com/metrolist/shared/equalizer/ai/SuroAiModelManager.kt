/*
 * Suro Music — Cross-Platform Ultra AI Model & Cache Manager (pure KMP commonMain: Android + iOS)
 *
 * Handles opt-in offline model downloads (with HTTP Range pause/resume, fallback mirror retry,
 * SHA-256 verification, atomic rename), strict LRU stem cache eviction, and one-tap cleanup.
 *
 * Platform adapters (supplied in Step 3 / Step 5):
 *  - Android: OkHttp / HttpURLConnection + Context.filesDir/suro_ai
 *  - iOS    : NSURLSession + Library/Application Support/suro_ai (excluded from iCloud backup)
 */

package com.metrolist.shared.equalizer.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Download / installation status for a single AI model. */
sealed interface SuroModelDownloadState {
    data object NotInstalled : SuroModelDownloadState
    data object Queued : SuroModelDownloadState
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : SuroModelDownloadState {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data object Verifying : SuroModelDownloadState
    data class Paused(
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : SuroModelDownloadState

    data class Installed(
        val localPath: String,
        val sizeBytes: Long,
    ) : SuroModelDownloadState

    data class Failed(
        val message: String,
        val retryable: Boolean = true,
    ) : SuroModelDownloadState
}

/** Storage telemetry for Settings ("Manage Ultra AI Storage"). */
data class SuroAiStorageSummary(
    val installedModelsCount: Int,
    val modelsTotalBytes: Long,
    val stemCacheSongsCount: Int,
    val stemCacheTotalBytes: Long,
    val stemCacheLimitBytes: Long,
) {
    val grandTotalBytes: Long get() = modelsTotalBytes + stemCacheTotalBytes
}

/** Metadata for a cached song's separated stem folder (used by LRU eviction). */
data class SuroCachedStemEntry(
    val cacheKey: String,
    val directoryPath: String,
    val sizeBytes: Long,
    val lastAccessedEpochMs: Long,
)

/**
 * Platform-specific filesystem contract (implemented once in androidMain and once in iosMain).
 * Keeps commonMain 100% free of JVM/NSFileManager dependencies.
 */
interface SuroPlatformModelStorage {
    /** Absolute path where [fileName] should live once verified. */
    fun modelFilePath(fileName: String): String

    /** Temporary ".part" file path used while downloading/resuming. */
    fun partialModelFilePath(fileName: String): String

    /** Directory where split song stems are cached. */
    fun stemCacheRootPath(): String

    fun exists(path: String): Boolean
    fun fileSize(path: String): Long
    fun delete(path: String): Boolean
    fun deleteRecursively(path: String): Boolean
    fun atomicMove(sourcePath: String, destinationPath: String): Boolean

    /** Computes lowercase hex SHA-256 of the file at [path] in streaming chunks (low RAM). */
    suspend fun computeSha256Hex(path: String): String

    /** Lists all cached stem folders so the manager can enforce the LRU cap. */
    suspend fun listCachedStems(): List<SuroCachedStemEntry>

    /** Marks a cached stem folder as recently played (updates timestamp). */
    suspend fun touchCachedStem(cacheKey: String, epochMs: Long)

    /** Available free disk space in bytes on the storage volume hosting models. */
    fun availableDiskBytes(): Long

    /** Overwrites bytes at [offset] of an existing file. */
    fun patchBytes(path: String, offset: Long, bytes: ByteArray): Boolean

    /** Current wall-clock epoch time in milliseconds. */
    fun nowEpochMs(): Long
}

/**
 * Platform-specific resumable HTTP downloader contract (OkHttp on Android, NSURLSession on iOS).
 * Must support HTTP `Range: bytes=<resumeOffset>-` when [resumeFromBytes] > 0.
 */
interface SuroResumableDownloader {
    suspend fun downloadToFile(
        url: String,
        destinationPath: String,
        resumeFromBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    )
}

class SuroAiModelManager(
    private val storage: SuroPlatformModelStorage,
    private val downloader: SuroResumableDownloader,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    stemCacheLimitBytes: Long = SuroAiModelCatalog.DEFAULT_STEM_CACHE_LIMIT_BYTES,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val jobMutex = Mutex()
    private val activeJobs = mutableMapOf<SuroAiModelId, Job>()
    private val pausedSet = mutableSetOf<SuroAiModelId>()

    private var cacheLimitBytes: Long = stemCacheLimitBytes.coerceAtLeast(50L * 1024L * 1024L)

    private val _modelStates =
        MutableStateFlow<Map<SuroAiModelId, SuroModelDownloadState>>(
            SuroAiModelCatalog.allModels.associate { it.id to SuroModelDownloadState.NotInstalled },
        )
    val modelStates: StateFlow<Map<SuroAiModelId, SuroModelDownloadState>> = _modelStates.asStateFlow()

    private val _storageSummary =
        MutableStateFlow(
            SuroAiStorageSummary(
                installedModelsCount = 0,
                modelsTotalBytes = 0L,
                stemCacheSongsCount = 0,
                stemCacheTotalBytes = 0L,
                stemCacheLimitBytes = cacheLimitBytes,
            ),
        )
    val storageSummary: StateFlow<SuroAiStorageSummary> = _storageSummary.asStateFlow()

    /** Scans local storage on app startup to populate installed models and cache usage. */
    suspend fun refreshInventory() {
        val updated = mutableMapOf<SuroAiModelId, SuroModelDownloadState>()
        for (spec in SuroAiModelCatalog.allModels) {
            val finalPath = storage.modelFilePath(spec.fileName)
            val partPath = storage.partialModelFilePath(spec.fileName)
            val current = _modelStates.value[spec.id]
            updated[spec.id] =
                when {
                    current is SuroModelDownloadState.Downloading || current is SuroModelDownloadState.Verifying -> current
                    storage.exists(finalPath) && storage.fileSize(finalPath) >= spec.minValidBytes ->
                        SuroModelDownloadState.Installed(finalPath, storage.fileSize(finalPath))
                    storage.exists(partPath) && storage.fileSize(partPath) > 0L ->
                        SuroModelDownloadState.Paused(storage.fileSize(partPath), spec.expectedBytes)
                    else -> SuroModelDownloadState.NotInstalled
                }
        }
        _modelStates.value = updated
        refreshStorageSummary()
    }

    /** Returns local verified path if [id] is ready for offline inference, else null. */
    fun installedModelPath(id: SuroAiModelId): String? =
        (_modelStates.value[id] as? SuroModelDownloadState.Installed)?.localPath

    /** Set of all currently installed & verified model IDs. */
    fun installedModelIds(): Set<SuroAiModelId> =
        _modelStates.value
            .filterValues { it is SuroModelDownloadState.Installed }
            .keys

    /** True when every model of [tier] that fits [totalRamMb] is downloaded and verified. */
    fun isTierReady(tier: SuroAiPackTier, totalRamMb: Int = Int.MAX_VALUE): Boolean {
        val installed = installedModelIds()
        return SuroAiModelCatalog.modelsFor(tier, totalRamMb).all { it in installed }
    }

    fun availableDiskBytes(): Long = storage.availableDiskBytes()

    /** Starts or resumes downloading every missing model in [tier]. */
    fun downloadPackTier(tier: SuroAiPackTier, totalRamMb: Int = Int.MAX_VALUE) {
        for (modelId in SuroAiModelCatalog.modelsFor(tier, totalRamMb)) {
            downloadModel(modelId)
        }
    }

    /** Starts or resumes downloading a single model with automatic mirror fallback & SHA-256 check. */
    fun downloadModel(id: SuroAiModelId) {
        val spec = SuroAiModelCatalog.spec(id)
        // Clear an old failure synchronously, so a watcher of modelStates does not see it on retry.
        if (_modelStates.value[id] is SuroModelDownloadState.Failed) setState(id, SuroModelDownloadState.Queued)
        scope.launch {
            jobMutex.withLock {
                val existing = activeJobs[id]
                if (existing != null && existing.isActive) return@withLock
                pausedSet.remove(id)

                val finalPath = storage.modelFilePath(spec.fileName)
                if (storage.exists(finalPath) && storage.fileSize(finalPath) >= spec.minValidBytes) {
                    setState(id, SuroModelDownloadState.Installed(finalPath, storage.fileSize(finalPath)))
                    refreshStorageSummary()
                    return@withLock
                }

                // Require model size + 120 MB safety headroom on disk
                val freeDisk = storage.availableDiskBytes()
                if (freeDisk > 0L && freeDisk < spec.expectedBytes + 120L * 1024L * 1024L) {
                    setState(
                        id,
                        SuroModelDownloadState.Failed(
                            message = "Not enough free storage (need ~${(spec.approxSizeMb + 120).toInt()} MB free).",
                            retryable = true,
                        ),
                    )
                    return@withLock
                }

                setState(id, SuroModelDownloadState.Queued)
                activeJobs[id] = launchDownloadJob(spec)
            }
        }
    }

    /** Pauses an active download while keeping the partial file for instant HTTP Range resume. */
    fun pauseDownload(id: SuroAiModelId) {
        scope.launch {
            jobMutex.withLock {
                pausedSet.add(id)
                activeJobs.remove(id)?.cancel()
                val spec = SuroAiModelCatalog.spec(id)
                val partPath = storage.partialModelFilePath(spec.fileName)
                val partialSize = if (storage.exists(partPath)) storage.fileSize(partPath) else 0L
                if (partialSize > 0L) {
                    setState(id, SuroModelDownloadState.Paused(partialSize, spec.expectedBytes))
                } else {
                    setState(id, SuroModelDownloadState.NotInstalled)
                }
            }
        }
    }

    /** Cancels an active download and deletes its partial temp file. */
    fun cancelDownload(id: SuroAiModelId) {
        scope.launch {
            jobMutex.withLock {
                pausedSet.remove(id)
                activeJobs.remove(id)?.cancel()
                val spec = SuroAiModelCatalog.spec(id)
                storage.delete(storage.partialModelFilePath(spec.fileName))
                setState(id, SuroModelDownloadState.NotInstalled)
            }
        }
    }

    /** Deletes a single installed model and frees its disk space immediately. */
    suspend fun deleteModel(id: SuroAiModelId) {
        jobMutex.withLock {
            pausedSet.remove(id)
            activeJobs.remove(id)?.cancel()
        }
        val spec = SuroAiModelCatalog.spec(id)
        storage.delete(storage.partialModelFilePath(spec.fileName))
        storage.delete(storage.modelFilePath(spec.fileName))
        setState(id, SuroModelDownloadState.NotInstalled)
        refreshStorageSummary()
    }

    /** One-tap cleanup: removes every AI model and clears the entire stem cache. */
    suspend fun deleteAllModelsAndCache() {
        for (spec in SuroAiModelCatalog.allModels) {
            deleteModel(spec.id)
        }
        clearStemCache()
    }

    /** Updates the auto-clean stem cache cap (minimum 50 MB) and enforces it immediately. */
    suspend fun setStemCacheLimitMb(limitMb: Int) {
        cacheLimitBytes = limitMb.coerceIn(50, 2048).toLong() * 1024L * 1024L
        enforceStemCacheLimit()
    }

    /** Marks a song's stem cache entry as recently used and evicts oldest entries if over cap. */
    suspend fun recordStemCacheAccess(cacheKey: String) {
        storage.touchCachedStem(cacheKey, storage.nowEpochMs())
        enforceStemCacheLimit(protectKey = cacheKey)
    }

    /** Enforces strict LRU cap so Ultra AI stem cache never fills up the user's phone. */
    suspend fun enforceStemCacheLimit(protectKey: String? = null) {
        val entries = storage.listCachedStems().sortedBy { it.lastAccessedEpochMs } // oldest first
        var total = entries.sumOf { it.sizeBytes }
        for (entry in entries) {
            if (total <= cacheLimitBytes) break
            // Never evict the song that is about to play, even if it alone is larger than the cap.
            if (entry.cacheKey == protectKey) continue
            if (storage.deleteRecursively(entry.directoryPath)) {
                total -= entry.sizeBytes
            }
        }
        refreshStorageSummary()
    }

    /** Clears all cached separated song stems while keeping downloaded AI models intact. */
    suspend fun clearStemCache() {
        val entries = storage.listCachedStems()
        for (entry in entries) {
            storage.deleteRecursively(entry.directoryPath)
        }
        refreshStorageSummary()
    }

    private fun launchDownloadJob(spec: SuroAiModelSpec): Job =
        scope.launch {
            val partPath = storage.partialModelFilePath(spec.fileName)
            val finalPath = storage.modelFilePath(spec.fileName)
            try {
                val mirrors = buildList {
                    add(spec.primaryUrl to spec.sha256)
                    spec.fallbackUrl?.let { add(it to spec.fallbackSha256) }
                }
                var verified = false
                var lastMessage = "Download failed. Check internet connection."

                // A complete, correct ".part" from an interrupted run needs no second download.
                if (storage.exists(partPath) && storage.fileSize(partPath) >= spec.expectedBytes) {
                    val actual = storage.computeSha256Hex(partPath)
                    verified = mirrors.any { it.second.equals(actual, ignoreCase = true) }
                    if (!verified) storage.delete(partPath)
                }

                for ((index, mirror) in mirrors.withIndex()) {
                    if (verified) break
                    val (url, expectedHash) = mirror
                    // Fresh start on a fallback mirror so byte offsets never mismatch
                    if (index > 0) storage.delete(partPath)
                    val resumeBytes = if (storage.exists(partPath)) storage.fileSize(partPath) else 0L
                    setState(spec.id, SuroModelDownloadState.Downloading(resumeBytes, spec.expectedBytes))
                    try {
                        downloader.downloadToFile(url, partPath, resumeBytes) { done, total ->
                            val targetTotal = if (total > 0L) total else spec.expectedBytes
                            setState(spec.id, SuroModelDownloadState.Downloading(done, targetTotal))
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        lastMessage = t.message ?: lastMessage
                        continue
                    }

                    // Verify integrity before exposing model to ONNX Runtime; a bad file tries the next mirror
                    setState(spec.id, SuroModelDownloadState.Verifying)
                    val size = storage.fileSize(partPath)
                    if (size < spec.minValidBytes) {
                        lastMessage = "Downloaded file was incomplete ($size bytes)."
                    } else if (expectedHash != null &&
                        !storage.computeSha256Hex(partPath).equals(expectedHash, ignoreCase = true)
                    ) {
                        lastMessage = "Checksum verification failed. Please retry."
                    } else {
                        verified = true
                    }
                    if (!verified) storage.delete(partPath)
                }

                if (!verified) {
                    setState(spec.id, SuroModelDownloadState.Failed(lastMessage, retryable = true))
                    return@launch
                }

                if (spec.patches.isNotEmpty()) {
                    val ok =
                        spec.patches.all { storage.patchBytes(partPath, it.offset, it.bytes) } &&
                            storage.computeSha256Hex(partPath).equals(spec.patchedSha256, ignoreCase = true)
                    if (!ok) {
                        storage.delete(partPath)
                        setState(spec.id, SuroModelDownloadState.Failed("Could not prepare the model. Please retry.", retryable = true))
                        return@launch
                    }
                }

                if (!storage.atomicMove(partPath, finalPath)) {
                    setState(spec.id, SuroModelDownloadState.Failed("Could not save model to storage."))
                    return@launch
                }

                setState(spec.id, SuroModelDownloadState.Installed(finalPath, storage.fileSize(finalPath)))
                refreshStorageSummary()
            } catch (_: CancellationException) {
                if (spec.id in pausedSet) {
                    val partialSize = if (storage.exists(partPath)) storage.fileSize(partPath) else 0L
                    setState(spec.id, SuroModelDownloadState.Paused(partialSize, spec.expectedBytes))
                }
            } finally {
                jobMutex.withLock {
                    activeJobs.remove(spec.id)
                }
            }
        }

    private suspend fun refreshStorageSummary() {
        var modelCount = 0
        var modelBytes = 0L
        for (state in _modelStates.value.values) {
            if (state is SuroModelDownloadState.Installed) {
                modelCount++
                modelBytes += state.sizeBytes
            }
        }
        val stems = storage.listCachedStems()
        _storageSummary.value =
            SuroAiStorageSummary(
                installedModelsCount = modelCount,
                modelsTotalBytes = modelBytes,
                stemCacheSongsCount = stems.size,
                stemCacheTotalBytes = stems.sumOf { it.sizeBytes },
                stemCacheLimitBytes = cacheLimitBytes,
            )
    }

    private fun setState(id: SuroAiModelId, state: SuroModelDownloadState) {
        _modelStates.update { current -> current + (id to state) }
    }
}
