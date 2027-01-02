package com.metrolist.android.suro.pass

import android.content.Context
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class SecurityFinding(
    val title: String,
    val severity: String,
    val section: String,
)

data class MobSfSummary(
    val fileName: String,
    val appVersion: String,
    val securityScore: Int?,
    val highCount: Int,
    val warningCount: Int,
    val infoCount: Int,
    val topFindings: List<SecurityFinding>,
    val runUrl: String,
    val scannedAtMs: Long,
)

data class ZapSummary(
    val targetUrl: String,
    val scanMode: String,
    val highCount: Int,
    val mediumCount: Int,
    val lowCount: Int,
    val infoCount: Int,
    val topFindings: List<SecurityFinding>,
    val runUrl: String,
    val scannedAtMs: Long,
)

data class SafeLineStatus(
    val deployed: Boolean,
    val endpoint: String,
    val statusText: String,
    val blocked24h: Int?,
    val updatedAtMs: Long?,
)

data class SecurityHistoryItem(
    val scanner: String,
    val status: String,
    val summary: String,
    val runUrl: String,
    val scannedAtMs: Long,
)

data class SecurityCenterSnapshot(
    val mobsf: MobSfSummary?,
    val zap: ZapSummary?,
    val safeLine: SafeLineStatus,
    val history: List<SecurityHistoryItem>,
)

object SuroSecurityRepository {
    private const val COLLECTION_SECURITY = "suro_security"

    suspend fun loadSnapshot(context: Context): Result<SecurityCenterSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = SuroAuthManager.currentUserOrNull(context)
                require(isSuroAdminEmail(user?.email)) { "Owner authentication required." }

                val db = FirebaseFirestore.getInstance()
                val col = db.collection(COLLECTION_SECURITY)

                val mobsfDoc = col.document("mobsf").get().await()
                val zapDoc = col.document("zap").get().await()
                val safeLineDoc = col.document("safeline").get().await()

                val mobsfHistory =
                    runCatching {
                        col.document("mobsf").collection("history")
                            .orderBy("scannedAtMs", Query.Direction.DESCENDING)
                            .limit(5)
                            .get()
                            .await()
                            .documents
                    }.getOrDefault(emptyList())

                val zapHistory =
                    runCatching {
                        col.document("zap").collection("history")
                            .orderBy("scannedAtMs", Query.Direction.DESCENDING)
                            .limit(5)
                            .get()
                            .await()
                            .documents
                    }.getOrDefault(emptyList())

                val combinedHistory =
                    (mobsfHistory.mapNotNull(::parseHistoryItem) + zapHistory.mapNotNull(::parseHistoryItem))
                        .sortedByDescending { it.scannedAtMs }
                        .take(8)

                SecurityCenterSnapshot(
                    mobsf = parseMobSf(mobsfDoc),
                    zap = parseZap(zapDoc),
                    safeLine = parseSafeLine(safeLineDoc),
                    history = combinedHistory,
                )
            }
        }

    private fun parseFindings(doc: DocumentSnapshot): List<SecurityFinding> {
        val raw = doc.get("topFindings") as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            SecurityFinding(
                title = map["title"]?.toString().orEmpty(),
                severity = map["severity"]?.toString().orEmpty(),
                section = map["section"]?.toString().orEmpty(),
            )
        }
    }

    private fun parseMobSf(doc: DocumentSnapshot): MobSfSummary? {
        if (!doc.exists()) return null
        return MobSfSummary(
            fileName = doc.getString("fileName").orEmpty(),
            appVersion = doc.getString("appVersion").orEmpty(),
            securityScore = doc.getLong("securityScore")?.toInt(),
            highCount = doc.getLong("highCount")?.toInt() ?: 0,
            warningCount = doc.getLong("warningCount")?.toInt() ?: 0,
            infoCount = doc.getLong("infoCount")?.toInt() ?: 0,
            topFindings = parseFindings(doc),
            runUrl = doc.getString("runUrl").orEmpty(),
            scannedAtMs = doc.getLong("scannedAtMs") ?: 0L,
        )
    }

    private fun parseZap(doc: DocumentSnapshot): ZapSummary? {
        if (!doc.exists()) return null
        return ZapSummary(
            targetUrl = doc.getString("targetUrl").orEmpty(),
            scanMode = doc.getString("scanMode") ?: "passive_baseline",
            highCount = doc.getLong("highCount")?.toInt() ?: 0,
            mediumCount = doc.getLong("mediumCount")?.toInt() ?: 0,
            lowCount = doc.getLong("lowCount")?.toInt() ?: 0,
            infoCount = doc.getLong("infoCount")?.toInt() ?: 0,
            topFindings = parseFindings(doc),
            runUrl = doc.getString("runUrl").orEmpty(),
            scannedAtMs = doc.getLong("scannedAtMs") ?: 0L,
        )
    }

    private fun parseSafeLine(doc: DocumentSnapshot): SafeLineStatus {
        val deployed = doc.exists() && doc.getBoolean("deployed") == true
        return if (deployed) {
            SafeLineStatus(
                deployed = true,
                endpoint = doc.getString("endpoint").orEmpty(),
                statusText = doc.getString("statusText") ?: "Active Reverse Proxy",
                blocked24h = doc.getLong("blocked24h")?.toInt(),
                updatedAtMs = doc.getLong("updatedAtMs"),
            )
        } else {
            SafeLineStatus(
                deployed = false,
                endpoint = "",
                statusText = "Not Deployed — Requires standalone Linux VPS reverse proxy",
                blocked24h = null,
                updatedAtMs = null,
            )
        }
    }

    private fun parseHistoryItem(doc: DocumentSnapshot): SecurityHistoryItem? {
        if (!doc.exists()) return null
        val scanner = doc.getString("scanner") ?: return null
        val high = doc.getLong("highCount")?.toInt() ?: 0
        val secondary =
            if (scanner == "mobsf") {
                "${doc.getLong("warningCount")?.toInt() ?: 0} warn"
            } else {
                "${doc.getLong("mediumCount")?.toInt() ?: 0} med"
            }
        return SecurityHistoryItem(
            scanner = scanner.uppercase(),
            status = doc.getString("status") ?: "completed",
            summary = "$high high · $secondary",
            runUrl = doc.getString("runUrl").orEmpty(),
            scannedAtMs = doc.getLong("scannedAtMs") ?: 0L,
        )
    }
}
