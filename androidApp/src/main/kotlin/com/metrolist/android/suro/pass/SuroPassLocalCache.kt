package com.metrolist.android.suro.pass

import android.content.Context
import kotlinx.serialization.json.Json

internal class SuroPassLocalCache(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val cachePrefs = appContext.getSharedPreferences(SURO_PASS_PREFS_NAME, Context.MODE_PRIVATE)
    private val trialPrefs = appContext.getSharedPreferences(SURO_PASS_TRIAL_PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadSnapshot(nowMs: Long = System.currentTimeMillis()): SuroPassSnapshot? {
        val raw = cachePrefs.getString(KEY_SNAPSHOT_JSON, null)?.takeIf { it.isNotBlank() } ?: return null
        val decoded = runCatching { json.decodeFromString<SuroPassSnapshot>(raw) }.getOrNull() ?: return null

        // Offline clock-rollback guard: use high-water mark so rolling device date backwards
        // cannot extend an expired Pass or Trial locally.
        val lastKnownMs = cachePrefs.getLong(KEY_LAST_KNOWN_TIME_MS, 0L)
        val effectiveNowMs = maxOf(nowMs, lastKnownMs, decoded.lastSyncedAtMs)
        if (effectiveNowMs > lastKnownMs) {
            cachePrefs.edit().putLong(KEY_LAST_KNOWN_TIME_MS, effectiveNowMs).apply()
        }

        val expiredByClock =
            !decoded.isAdmin &&
                decoded.expiryTimestampMs > 0L &&
                effectiveNowMs >= decoded.expiryTimestampMs &&
                (decoded.tier == SuroPassTier.ACTIVE_PASS || decoded.tier == SuroPassTier.TRIAL)

        return if (expiredByClock) {
            decoded.copy(
                tier = SuroPassTier.EXPIRED,
                daysLeft = 0,
                maxDevices = decoded.config.freeMaxDevices,
                isFromCache = true,
            )
        } else {
            decoded.copy(isFromCache = true)
        }
    }

    fun saveSnapshot(
        snapshot: SuroPassSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val encoded = runCatching { json.encodeToString(snapshot.copy(isFromCache = false)) }.getOrNull() ?: return
        val highWaterMs = maxOf(nowMs, snapshot.lastSyncedAtMs, cachePrefs.getLong(KEY_LAST_KNOWN_TIME_MS, 0L))
        cachePrefs
            .edit()
            .putString(KEY_SNAPSHOT_JSON, encoded)
            .putLong(KEY_LAST_KNOWN_TIME_MS, highWaterMs)
            .apply()
    }

    fun clearSnapshot() {
        cachePrefs.edit().remove(KEY_SNAPSHOT_JSON).apply()
    }

    fun isLocalTrialClaimed(deviceHash: String): Boolean =
        trialPrefs.getBoolean("$KEY_TRIAL_PREFIX$deviceHash", false)

    fun markLocalTrialClaimed(deviceHash: String) {
        trialPrefs.edit().putBoolean("$KEY_TRIAL_PREFIX$deviceHash", true).apply()
    }

    private companion object {
        const val KEY_SNAPSHOT_JSON = "snapshot_v1"
        const val KEY_LAST_KNOWN_TIME_MS = "last_known_time_ms"
        const val KEY_TRIAL_PREFIX = "trial_claimed_"
    }
}
