/*
 * Suro Music — Android Layer 1 Remote Config Fetcher
 * Offline-first with SharedPreferences cache, ETag conditional GET, and silent background refresh.
 */

package com.metrolist.android.config

import android.content.Context
import androidx.core.content.edit
import com.metrolist.shared.config.SuroRemoteConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

object SuroRemoteConfigFetcher {
    private const val PREFS_NAME = "suro_remote_config_v1"
    private const val KEY_CACHED_JSON = "cached_json"
    private const val KEY_CACHED_ETAG = "cached_etag"
    private const val KEY_LAST_FETCH_MS = "last_fetch_ms"
    private const val MIN_REFRESH_INTERVAL_MS = 15L * 60L * 1000L // 15 min throttle
    private const val TIMEOUT_MS = 5000
    private const val MAX_BODY_BYTES = 256 * 1024 // 256 KB cap against captive-portal HTML

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = AtomicBoolean(false)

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
        if (!inFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                runCatching {
                    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val now = System.currentTimeMillis()
                    val lastFetch = prefs.getLong(KEY_LAST_FETCH_MS, 0L)
                    val elapsed = now - lastFetch
                    if (!force && elapsed in 0L until MIN_REFRESH_INTERVAL_MS) return@runCatching

                    val savedEtag = prefs.getString(KEY_CACHED_ETAG, null)
                    val conn =
                        (URL(SuroRemoteConfig.DEFAULT_CONFIG_URL).openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = TIMEOUT_MS
                            readTimeout = TIMEOUT_MS
                            useCaches = false
                            setRequestProperty("Accept", "application/json")
                            setRequestProperty("Cache-Control", "no-cache")
                            if (!savedEtag.isNullOrBlank()) {
                                setRequestProperty("If-None-Match", savedEtag)
                            }
                        }
                    try {
                        when (conn.responseCode) {
                            HttpURLConnection.HTTP_NOT_MODIFIED -> {
                                prefs.edit { putLong(KEY_LAST_FETCH_MS, now) }
                            }
                            HttpURLConnection.HTTP_OK -> {
                                val body = readBoundedUtf8(conn) ?: return@runCatching
                                val etag = conn.getHeaderField("ETag")?.takeIf { it.isNotBlank() }
                                if (SuroRemoteConfig.applyJson(body)) {
                                    prefs.edit {
                                        putString(KEY_CACHED_JSON, body)
                                        putLong(KEY_LAST_FETCH_MS, now)
                                        if (etag != null) putString(KEY_CACHED_ETAG, etag)
                                    }
                                }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
            } finally {
                inFlight.set(false)
            }
        }
    }

    private fun readBoundedUtf8(conn: HttpURLConnection): String? {
        conn.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_BODY_BYTES) return null
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
