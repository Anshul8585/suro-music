/*
 * Suro Music — Android Layer 1 Remote Config Fetcher
 * Offline-first with SharedPreferences cache and 2.5s silent background refresh.
 */

package com.metrolist.android.config

import android.content.Context
import androidx.core.content.edit
import com.metrolist.shared.config.SuroRemoteConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

object SuroRemoteConfigFetcher {
    private const val PREFS_NAME = "suro_remote_config_v1"
    private const val KEY_CACHED_JSON = "cached_json"
    private const val KEY_LAST_FETCH_MS = "last_fetch_ms"
    private const val MIN_REFRESH_INTERVAL_MS = 15L * 60L * 1000L // 15 min throttle
    private const val TIMEOUT_MS = 2500

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Synchronously restores the last valid config from local SharedPreferences (0ms offline).
     */
    fun loadCached(context: Context) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cached = prefs.getString(KEY_CACHED_JSON, null)
            if (!cached.isNullOrBlank()) {
                SuroRemoteConfig.applyJson(cached)
            }
        }
    }

    /**
     * Quietly fetches the latest suro_config.json on Dispatchers.IO without blocking startup.
     */
    fun refreshAsync(
        context: Context,
        force: Boolean = false,
    ) {
        val appCtx = context.applicationContext
        scope.launch {
            runCatching {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val lastFetch = prefs.getLong(KEY_LAST_FETCH_MS, 0L)
                if (!force && (now - lastFetch) < MIN_REFRESH_INTERVAL_MS) return@launch

                val conn =
                    (URL(SuroRemoteConfig.DEFAULT_CONFIG_URL).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = TIMEOUT_MS
                        readTimeout = TIMEOUT_MS
                        useCaches = false
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                try {
                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        if (SuroRemoteConfig.applyJson(body)) {
                            prefs.edit {
                                putString(KEY_CACHED_JSON, body)
                                putLong(KEY_LAST_FETCH_MS, now)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }
    }
}
