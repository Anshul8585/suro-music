package com.metrolist.android.suro.pass

import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SuroPendingActivation(
    val pendingDays: Int = 0,
    val planLabel: String = "Suro Pass",
    val approvedAtMs: Long = 0L,
    val activatedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val celebrationSeen: Boolean = true,
) {
    val needsCelebration: Boolean
        get() = pendingDays > 0 && !celebrationSeen
}

data class SuroSupportTicket(
    val id: String = "",
    val uid: String = "",
    val email: String = "",
    val message: String = "",
    val utr: String = "",
    val status: String = "open",
    val createdAtMs: Long = 0L,
)

data class SuroBroadcastMessage(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val target: String = "all",
    val sentAtMs: Long = 0L,
)

data class SuroOwnerAlertSummary(
    val pendingOrdersCount: Int = 0,
    val openMessagesCount: Int = 0,
) {
    val hasAlerts: Boolean get() = pendingOrdersCount > 0 || openMessagesCount > 0
}

object SuroExactExpiryClock {
    private const val DAY_MS = 86_400_000L
    @Volatile private var anchoredElapsedMs: Long = 0L
    @Volatile private var anchoredServerMs: Long = 0L

    fun anchorServerTime(serverTimeMs: Long) {
        if (serverTimeMs > 0L) {
            anchoredServerMs = serverTimeMs
            anchoredElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    fun nowMs(): Long =
        if (anchoredServerMs > 0L) {
            anchoredServerMs + (SystemClock.elapsedRealtime() - anchoredElapsedMs).coerceAtLeast(0L)
        } else {
            System.currentTimeMillis()
        }

    fun computeExpiryMs(startMs: Long, days: Int): Long =
        startMs + days.coerceAtLeast(1).toLong() * DAY_MS

    fun isExpired(expiryMs: Long): Boolean =
        expiryMs > 0L && nowMs() >= expiryMs

    fun formatExactDateTime(ms: Long): String {
        if (ms <= 0L) return "Not activated yet"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(ms))
    }
}
