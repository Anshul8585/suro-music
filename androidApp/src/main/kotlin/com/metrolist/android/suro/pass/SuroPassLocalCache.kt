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

    fun loadSnapshot(): SuroPassSnapshot? {
        val raw = cachePrefs.getString(KEY_SNAPSHOT_JSON, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { json.decodeFromString<SuroPassSnapshot>(raw) }
            .getOrNull()
            ?.copy(isFromCache = true)
    }

    fun saveSnapshot(snapshot: SuroPassSnapshot) {
        val encoded = runCatching { json.encodeToString(snapshot.copy(isFromCache = false)) }.getOrNull() ?: return
        cachePrefs.edit().putString(KEY_SNAPSHOT_JSON, encoded).apply()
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
        const val KEY_TRIAL_PREFIX = "trial_claimed_"
    }
}
