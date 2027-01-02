package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.metrolist.android.suro.pass.SuroInsightsRepository
import com.metrolist.android.suro.pass.SuroOwnerInsights
import com.metrolist.android.suro.pass.SuroPassV2Repository
import com.metrolist.shared.ui.theme.SuroColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SuroAdminInsightsPanel() {
    val ownerEmail = FirebaseAuth.getInstance().currentUser?.email
    if (!SuroPassV2Repository.isOwnerEmail(ownerEmail)) return

    val scope = rememberCoroutineScope()
    var insights by remember { mutableStateOf<SuroOwnerInsights?>(null) }
    var loading by remember { mutableStateOf(true) }

    fun reload() {
        scope.launch {
            loading = true
            insights = SuroInsightsRepository.fetchOwnerInsights()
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
                Text("OWNER ANALYTICS", color = SuroColors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                val updated = insights?.fetchedAtMs?.let { SimpleDateFormat("hh:mm a", Locale.US).format(Date(it)) } ?: "Loading..."
                Text("Live • Updated $updated", color = SuroColors.TextSecondary, fontSize = 11.sp)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SuroColors.SurfaceRaised,
                border = BorderStroke(1.dp, SuroColors.Divider),
                modifier = Modifier.clickable(enabled = !loading) { reload() },
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SuroColors.GoldLight)
                    } else {
                        Text("Refresh", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        val data = insights
        if (data == null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SuroColors.Surface,
                border = BorderStroke(1.dp, SuroColors.Divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SuroColors.GoldLight, strokeWidth = 2.dp)
                }
            }
            return
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InsightKpiCard(
                title = "TOTAL DOWNLOADS",
                value = formatCount(data.totalDownloads),
                sub = "APK ${formatCount(data.apkDownloads)} • IPA ${formatCount(data.ipaDownloads)}",
                highlight = true,
                modifier = Modifier.weight(1f),
            )
            InsightKpiCard(
                title = "AVG USAGE / USER",
                value = String.format(Locale.US, "%.1f min", data.avgUsageMinutesPerUser),
                sub = "Session avg ${String.format(Locale.US, "%.1f min", data.avgSessionMinutes)}",
                highlight = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InsightKpiCard(
                title = "ACTIVE USERS",
                value = "${data.dau} / ${data.wau} / ${data.mau}",
                sub = "DAU • WAU • MAU (${data.trackedInstalls} devices)",
                modifier = Modifier.weight(1f),
            )
            val conv = if (data.registeredUsers > 0) (data.activePassUsers * 100.0) / data.registeredUsers else 0.0
            InsightKpiCard(
                title = "SURO PASS",
                value = "${data.activePassUsers} active",
                sub = "₹${data.approvedRevenueInr} rev • ${String.format(Locale.US, "%.1f%%", conv)} conv",
                modifier = Modifier.weight(1f),
            )
        }

        Surface(shape = RoundedCornerShape(16.dp), color = SuroColors.Surface, border = BorderStroke(1.dp, SuroColors.Divider), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ENGAGEMENT & PASS HEALTH", color = SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                InsightStatRow("Total App Time Logged", String.format(Locale.US, "%.1f hrs", data.totalUsageHours))
                InsightStatRow("Registered Accounts", "${data.registeredUsers}")
                InsightStatRow("Spatial Audio (4D/16D) Users", "${data.spatialActiveUsers}")
                InsightStatRow("Pending / Approved Orders", "${data.pendingOrders} / ${data.approvedOrders}")
                if (data.telemetryError != null) {
                    Text("Telemetry note: ${data.telemetryError}", color = SuroColors.GoldLight, fontSize = 11.sp)
                }
            }
        }

        Surface(shape = RoundedCornerShape(16.dp), color = SuroColors.Surface, border = BorderStroke(1.dp, SuroColors.Divider), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GITHUB RELEASES BREAKDOWN", color = SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                when {
                    data.githubError != null -> Text(data.githubError, color = SuroColors.GoldLight, fontSize = 12.sp)
                    data.recentReleases.isEmpty() -> Text("No releases found in Anshul8585/suro-releases", color = SuroColors.TextSecondary, fontSize = 12.sp)
                    else -> data.recentReleases.forEach { rel ->
                        InsightStatRow(rel.tag, "${formatCount(rel.downloads)} (APK ${rel.apkDownloads} / IPA ${rel.ipaDownloads})")
                    }
                }
            }
        }

        if (data.topVersions.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = SuroColors.Surface, border = BorderStroke(1.dp, SuroColors.Divider), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ACTIVE APP VERSIONS", color = SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    data.topVersions.forEach { (ver, count) -> InsightStatRow(ver, "$count devices") }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun InsightKpiCard(title: String, value: String, sub: String, highlight: Boolean = false, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) SuroColors.SurfaceHighest else SuroColors.Surface,
        border = BorderStroke(1.dp, if (highlight) SuroColors.Brass.copy(alpha = 0.55f) else SuroColors.Divider),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, maxLines = 1)
            Text(value, color = if (highlight) SuroColors.GoldLight else SuroColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(sub, color = SuroColors.TextSecondary, fontSize = 11.sp, maxLines = 2)
        }
    }
}

@Composable
private fun InsightStatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = SuroColors.TextSecondary, fontSize = 12.sp)
        Text(value, color = SuroColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatCount(n: Long): String = when {
    n >= 1_000_000L -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 10_000L -> String.format(Locale.US, "%.1fK", n / 1_000.0)
    else -> n.toString()
}
