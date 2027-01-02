package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SecurityCenterSnapshot
import com.metrolist.android.suro.pass.SecurityFinding
import com.metrolist.android.suro.pass.SuroSecurityRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SecCardBg = Color(0xFF15161B)
private val SecCardBorder = Color(0xFF262833)
private val SecMuted = Color(0xFF9CA3AF)
private val SecHigh = Color(0xFFEF4444)
private val SecWarn = Color(0xFFF59E0B)
private val SecOk = Color(0xFF22C55E)
private val SecAccent = Color(0xFF60A5FA)

@Composable
fun SuroSecurityCenterTab() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf<SecurityCenterSnapshot?>(null) }

    fun reload() {
        scope.launch {
            loading = true
            error = null
            SuroSecurityRepository.loadSnapshot(context)
                .onSuccess { snapshot = it }
                .onFailure { error = it.message ?: "Failed to load security reports." }
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("SECURITY CENTER", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Owner-only CI & infrastructure telemetry", color = SecMuted, fontSize = 11.sp)
            }
            Text(
                text = if (loading) "Syncing..." else "Refresh",
                color = SecAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SecAccent.copy(alpha = 0.14f))
                        .clickable(enabled = !loading) { reload() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        if (loading && snapshot == null) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SecAccent, strokeWidth = 2.dp)
            }
            return
        }

        error?.let { msg ->
            SecCard(title = "SYNC ERROR", badge = "ERROR", badgeColor = SecHigh) {
                Text(msg, color = SecMuted, fontSize = 12.sp)
            }
            return
        }

        val data = snapshot ?: return

        // 1. MobSF Static Analysis
        val mobsf = data.mobsf
        SecCard(
            title = "MobSF · APK / IPA Static Analysis",
            badge = if (mobsf == null) "NOT SCANNED" else "SCORE ${mobsf.securityScore ?: "--"}/100",
            badgeColor =
                when {
                    mobsf == null -> SecMuted
                    (mobsf.securityScore ?: 0) >= 75 -> SecOk
                    (mobsf.securityScore ?: 0) >= 50 -> SecWarn
                    else -> SecHigh
                },
        ) {
            if (mobsf == null) {
                Text(
                    "No MobSF scan synced yet. Trigger 'Security - MobSF Static Analysis' in GitHub Actions.",
                    color = SecMuted,
                    fontSize = 12.sp,
                )
            } else {
                Text(
                    "${mobsf.fileName} ${if (mobsf.appVersion.isNotBlank()) "· v${mobsf.appVersion}" else ""} · ${formatSecTime(mobsf.scannedAtMs)}",
                    color = SecMuted,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeverityPill("High: ${mobsf.highCount}", SecHigh)
                    SeverityPill("Warn: ${mobsf.warningCount}", SecWarn)
                    SeverityPill("Info: ${mobsf.infoCount}", SecAccent)
                }
                FindingsPreview(mobsf.topFindings)
                if (mobsf.runUrl.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Open JSON / PDF Artifact in GitHub ->",
                        color = SecAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { runCatching { uriHandler.openUri(mobsf.runUrl) } },
                    )
                }
            }
        }

        // 2. OWASP ZAP Passive Baseline
        val zap = data.zap
        SecCard(
            title = "OWASP ZAP · Passive Baseline",
            badge = if (zap == null) "NOT SCANNED" else "PASSIVE",
            badgeColor = if (zap == null) SecMuted else SecAccent,
        ) {
            if (zap == null) {
                Text(
                    "No ZAP baseline scan synced yet. Set SURO_STAGING_URL secret and run 'Security - OWASP ZAP Passive Baseline'.",
                    color = SecMuted,
                    fontSize = 12.sp,
                )
            } else {
                Text(
                    "${zap.targetUrl.ifBlank { "Authorized Staging" }} · ${formatSecTime(zap.scannedAtMs)}",
                    color = SecMuted,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeverityPill("High: ${zap.highCount}", SecHigh)
                    SeverityPill("Med: ${zap.mediumCount}", SecWarn)
                    SeverityPill("Low: ${zap.lowCount}", SecOk)
                }
                FindingsPreview(zap.topFindings)
                if (zap.runUrl.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Open HTML / JSON Report in GitHub ->",
                        color = SecAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { runCatching { uriHandler.openUri(zap.runUrl) } },
                    )
                }
            }
        }

        // 3. SafeLine WAF Status (Honest Reporting)
        val waf = data.safeLine
        SecCard(
            title = "SafeLine WAF · Reverse Proxy Firewall",
            badge = if (waf.deployed) "ACTIVE" else "NOT DEPLOYED",
            badgeColor = if (waf.deployed) SecOk else SecWarn,
        ) {
            Text(waf.statusText, color = if (waf.deployed) Color.White else SecMuted, fontSize = 12.sp)
            if (waf.deployed && waf.endpoint.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Protected endpoint: ${waf.endpoint}${waf.blocked24h?.let { " · Blocked (24h): $it" } ?: ""}",
                    color = SecMuted,
                    fontSize = 11.sp,
                )
            }
        }

        // 4. Scan History
        if (data.history.isNotEmpty()) {
            SecCard(title = "RECENT SCAN HISTORY", badge = "${data.history.size} RUNS", badgeColor = SecMuted) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.history.forEach { item ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = item.runUrl.isNotBlank()) {
                                        runCatching { uriHandler.openUri(item.runUrl) }
                                    },
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${item.scanner} · ${item.summary}", color = Color.White, fontSize = 11.sp)
                            Text(formatSecTime(item.scannedAtMs), color = SecMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecCard(
    title: String,
    badge: String,
    badgeColor: Color,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SecCardBg)
                .border(1.dp, SecCardBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = badge,
                color = badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun SeverityPill(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier =
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(color.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun FindingsPreview(findings: List<SecurityFinding>) {
    if (findings.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        findings.take(4).forEach { f ->
            val col = if (f.severity.equals("high", ignoreCase = true)) SecHigh else SecWarn
            Text(
                text = "• [${f.severity.uppercase()}] ${f.title}",
                color = col.copy(alpha = 0.92f),
                fontSize = 11.sp,
                maxLines = 2,
            )
        }
    }
}

private fun formatSecTime(ms: Long): String {
    if (ms <= 0L) return "Unknown time"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(ms))
}
