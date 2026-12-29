package com.metrolist.android.suro.pass

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

internal class SuroPassLocalCache(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val cachePrefs = appContext.getSharedPreferences(SURO_PASS_PREFS_NAME, Context.MODE_PRIVATE)
    private val trialPrefs = appContext.getSharedPreferences(SURO_PASS_TRIAL_PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadSnapshot(nowMs: Long = System.currentTimeMillis()): SuroPassSnapshot? {
        val raw = cachePrefs.getString(KEY_SNAPSHOT_JSON, null)?.takeIf { it.isNotBlank() } ?: return null
        val savedMac = cachePrefs.getString(KEY_SNAPSHOT_MAC, null)?.takeIf { it.isNotBlank() }
        if (savedMac == null || !verifyMacFailClosed(raw, savedMac)) {
            clearSnapshot()
            return null
        }

        val decoded = runCatching { json.decodeFromString<SuroPassSnapshot>(raw) }.getOrNull() ?: return null

        // Offline clock-rollback guard: use high-water mark so rolling device date backwards
        // cannot extend an expired Pass or Trial locally.
        val lastKnownMs = cachePrefs.getLong(KEY_LAST_KNOWN_TIME_MS, 0L)
        val effectiveNowMs = maxOf(nowMs, lastKnownMs, decoded.lastSyncedAtMs)
        if (effectiveNowMs > lastKnownMs) {
            cachePrefs.edit().putLong(KEY_LAST_KNOWN_TIME_MS, effectiveNowMs).apply()
        }

        val offlineGraceExceeded =
            !decoded.isAdmin &&
                decoded.lastSyncedAtMs > 0L &&
                (effectiveNowMs - decoded.lastSyncedAtMs) > MAX_OFFLINE_GRACE_MS

        val expiredByClock =
            !decoded.isAdmin &&
                (decoded.tier == SuroPassTier.ACTIVE_PASS || decoded.tier == SuroPassTier.TRIAL) &&
                (
                    offlineGraceExceeded ||
                        (decoded.expiryTimestampMs > 0L && effectiveNowMs >= decoded.expiryTimestampMs)
                )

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
        val mac = computeMacOrNull(encoded) ?: return
        val highWaterMs = maxOf(nowMs, snapshot.lastSyncedAtMs, cachePrefs.getLong(KEY_LAST_KNOWN_TIME_MS, 0L))
        cachePrefs
            .edit()
            .putString(KEY_SNAPSHOT_JSON, encoded)
            .putString(KEY_SNAPSHOT_MAC, mac)
            .putLong(KEY_LAST_KNOWN_TIME_MS, highWaterMs)
            .apply()
    }

    fun clearSnapshot() {
        cachePrefs.edit().remove(KEY_SNAPSHOT_JSON).remove(KEY_SNAPSHOT_MAC).apply()
    }

    fun isLocalTrialClaimed(deviceHash: String): Boolean =
        trialPrefs.getBoolean("$KEY_TRIAL_PREFIX$deviceHash", false)

    fun markLocalTrialClaimed(deviceHash: String) {
        trialPrefs.edit().putBoolean("$KEY_TRIAL_PREFIX$deviceHash", true).apply()
    }

    private fun getOrCreateHmacKey(): SecretKey? =
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey) ?: generateHmacKey()
        }.getOrElse {
            // Crash-safe Keystore recovery: wipe corrupted alias & regenerate instead of boot-looping.
            runCatching {
                val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                ks.deleteEntry(KEYSTORE_ALIAS)
                generateHmacKey()
            }.getOrNull()
        }

    private fun generateHmacKey(): SecretKey {
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
        val spec =
            KeyGenParameterSpec.Builder(KEYSTORE_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setUserAuthenticationRequired(false)
                .build()
        kg.init(spec)
        return kg.generateKey()
    }

    private fun computeMacOrNull(payload: String): String? =
        runCatching {
            val key = getOrCreateHmacKey() ?: return null
            val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
            Base64.encodeToString(mac.doFinal(payload.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        }.getOrNull()

    private fun verifyMacFailClosed(payload: String, expectedBase64: String): Boolean =
        runCatching {
            val computed = computeMacOrNull(payload) ?: return false
            val expectedBytes = Base64.decode(expectedBase64, Base64.NO_WRAP)
            val actualBytes = Base64.decode(computed, Base64.NO_WRAP)
            expectedBytes.size == 32 && MessageDigest.isEqual(expectedBytes, actualBytes)
        }.getOrDefault(false)

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEYSTORE_ALIAS = "suro_pass_cache_hmac_v1"
        const val KEY_SNAPSHOT_JSON = "snapshot_v1"
        const val KEY_SNAPSHOT_MAC = "snapshot_v1_mac"
        const val KEY_LAST_KNOWN_TIME_MS = "last_known_time_ms"
        const val KEY_TRIAL_PREFIX = "trial_claimed_"
        const val MAX_OFFLINE_GRACE_MS = 7L * 86_400_000L
    }
}
