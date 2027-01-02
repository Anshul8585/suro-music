package com.metrolist.android.suro.pass

import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight thread-safe cooldown guard to prevent accidental double-submits
 * and client-side Firestore write spam.
 */
object SuroRateLimiter {
    private val lastActionAtMs = ConcurrentHashMap<String, Long>()

    fun requireAllowed(
        actionKey: String,
        cooldownMs: Long = 30_000L,
    ) {
        val now = System.currentTimeMillis()
        val prev = lastActionAtMs[actionKey]
        if (prev != null && now - prev < cooldownMs) {
            val waitSec = (((cooldownMs - (now - prev)) + 999L) / 1000L).coerceAtLeast(1L)
            error("Please wait ${waitSec}s before submitting again.")
        }
        lastActionAtMs[actionKey] = now
    }
}
