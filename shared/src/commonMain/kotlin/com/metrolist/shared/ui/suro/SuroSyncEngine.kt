package com.metrolist.shared.ui.suro

import com.metrolist.shared.settings.defaultMultiplatformSettings
import com.russhwolf.settings.Settings

/**
 * Phase 3 Per-Song User Sync Offset Store (O_user).
 *
 * Safeguards:
 * - Zero Room DB or schema touches; isolated lightweight KMP Preferences key.
 * - Keyed by stable song identity (never title alone).
 * - Stored in milliseconds, default 0ms, clamped to [-10_000ms, +10_000ms].
 * - Retains max 200 songs with strict LRU eviction.
 * - Corrupted/invalid entries safely reset; storage errors never disrupt playback or lyrics.
 * - Strictly separate from O_track (built-in LRC offset).
 */
object SuroSyncOffsetStore {
    private const val PREF_KEY = "suro_living_canvas_user_offsets_v1"
    private const val MAX_ENTRIES = 200
    private const val MIN_OFFSET_MS = -10_000L
    private const val MAX_OFFSET_MS = 10_000L

    private val lruCache = LinkedHashMap<String, Long>()
    private var initialized = false
    private val settings: Settings? by lazy {
        runCatching { defaultMultiplatformSettings() }.getOrNull()
    }

    fun getUserOffsetMs(songKey: String): Long {
        if (songKey.isBlank()) return 0L
        ensureLoaded()
        val value = lruCache.remove(songKey) ?: return 0L
        lruCache[songKey] = value
        return value.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
    }

    fun setUserOffsetMs(songKey: String, offsetMs: Long): Long {
        if (songKey.isBlank()) return 0L
        ensureLoaded()
        val clamped = offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
        lruCache.remove(songKey)
        if (clamped != 0L) {
            lruCache[songKey] = clamped
            while (lruCache.size > MAX_ENTRIES) {
                val oldest = lruCache.keys.firstOrNull() ?: break
                lruCache.remove(oldest)
            }
        }
        persistSafely()
        return clamped
    }

    fun formatOffsetLabel(offsetMs: Long): String =
        when {
            offsetMs == 0L -> "0ms"
            offsetMs > 0L -> "+${offsetMs}ms"
            else -> "${offsetMs}ms"
        }

    private fun ensureLoaded() {
        if (initialized) return
        initialized = true
        runCatching {
            val raw = settings?.getStringOrNull(PREF_KEY).orEmpty()
            if (raw.isBlank()) return
            for (token in raw.split('\n')) {
                val sep = token.lastIndexOf('=')
                if (sep <= 0 || sep >= token.lastIndex) continue
                val key = token.substring(0, sep)
                val parsed = token.substring(sep + 1).toLongOrNull() ?: continue
                if (key.isNotBlank() && parsed in MIN_OFFSET_MS..MAX_OFFSET_MS && parsed != 0L) {
                    lruCache.remove(key)
                    lruCache[key] = parsed
                }
            }
            while (lruCache.size > MAX_ENTRIES) {
                val oldest = lruCache.keys.firstOrNull() ?: break
                lruCache.remove(oldest)
            }
        }.onFailure {
            lruCache.clear()
        }
    }

    private fun persistSafely() {
        runCatching {
            val serialized =
                buildString {
                    var first = true
                    for ((k, v) in lruCache) {
                        val safeKey = k.replace('\n', ' ').replace('=', '_')
                        if (!first) append('\n')
                        append(safeKey)
                        append('=')
                        append(v)
                        first = false
                    }
                }
            if (serialized.isEmpty()) {
                settings?.remove(PREF_KEY)
            } else {
                settings?.putString(PREF_KEY, serialized)
            }
        }
    }
}

/**
 * Snapshot rendered inside the developer-only Hidden Sync Diagnostics overlay.
 * Reports platform-honest Compose frame-time jank (>28ms frames) rather than
 * inventing unsupported OS-level dropped-frame counters.
 */
data class SuroSyncDiagnosticsSnapshot(
    val playerPositionMs: Long = 0L,
    val trackOffsetMs: Long = 0L,
    val userOffsetMs: Long = 0L,
    val correctedPositionMs: Long = 0L,
    val activeLyricIndex: Int = -1,
    val activeLyricPreview: String = "",
    val nextLyricTimestampMs: Long? = null,
    val activeEventLabel: String = "ambient",
    val sceneArchetypeLabel: String = "",
    val sectionLabel: String = "Intro",
    val qualityTierLabel: String = "High",
    val fps: Int = 60,
    val frameTimeMs: Float = 16.6f,
    val slowFrames: Int = 0,
)

/**
 * Requires 5 taps within a short 1.8s window to toggle Hidden Sync Diagnostics.
 */
class SuroFiveTapGate(
    private val requiredTaps: Int = 5,
    private val windowMs: Long = 1_800L,
) {
    private val tapTimestamps = ArrayDeque<Long>()

    fun registerTap(nowMs: Long): Boolean {
        while (tapTimestamps.isNotEmpty() && nowMs - tapTimestamps.first() > windowMs) {
            tapTimestamps.removeFirst()
        }
        tapTimestamps.addLast(nowMs)
        if (tapTimestamps.size >= requiredTaps) {
            tapTimestamps.clear()
            return true
        }
        return false
    }

    fun reset() {
        tapTimestamps.clear()
    }
}
