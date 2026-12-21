/*
 * Suro Music — Layer 1 Android Remote Config Fetcher & Offline Cache
 * Loads cached suro_config.json synchronously (0ms) and refreshes in background (2s timeout).
 */

package com.metrolist.android.config

import android.content.Context
import com.metrolist.shared.config.SuroRemoteConfigState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

object SuroRemoteConfigManager {
    private const val PREFS_NAME = "suro_remote_config_prefs"
    private const val KEY_CACHED_JSON = "cached_config_json"
    private const val KEY_LAST_FETCH_MS = "last_fetch_ms"
    private const val MIN_FETCH_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes
    private const val TIMEOUT_MS = 2500

    private const val REMOTE_CONFIG_URL =
        "https://raw.githubusercontent.com/Anshul8585/suro-music/main/suro_config.json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize(context: Context, forceRefresh: Boolean = false) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // 1. Instant offline load from cache (0ms startup impact)
        prefs.getString(KEY_CACHED_JSON, null)?.let { cached ->
            SuroRemoteConfigState.applyJson(cached)
        }

        // 2. Background refresh with throttle
        val lastFetch = prefs.getLong(KEY_LAST_FETCH_MS, 0L)
        val now = System.currentTimeMillis()
        if (!forceRefresh && (now - lastFetch) < MIN_FETCH_INTERVAL_MS) return

        scope.launch {
            fetchAndCache(appContext)
        }
    }

    private fun fetchAndCache(context: Context) {
        var connection: HttpURLConnection? = null
        try {
            connection =
                (URL(REMOTE_CONFIG_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "SuroMusic-RemoteConfig/1.0")
                }
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                if (SuroRemoteConfigState.applyJson(body)) {
                    context
                        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_CACHED_JSON, body)
                        .putLong(KEY_LAST_FETCH_MS, System.currentTimeMillis())
                        .apply()
                }
            }
        } catch (_: Throwable) {
            // Silently fall back to cached / built-in defaults when offline
        } finally {
            runCatching { connection?.disconnect() }
        }
    }
}
