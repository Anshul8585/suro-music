package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroExactExpiryClock
import com.metrolist.android.suro.pass.SuroPassV2Repository
import com.metrolist.android.suro.pass.SuroSupportTicket
import com.metrolist.shared.ui.theme.SuroColors
import kotlinx.coroutines.launch

@Composable
fun SuroAdminUpiWarningAndBroadcastPanel(currentUpiId: String) {
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("all") }
    var status by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (currentUpiId.trim().equals("surolabs@okaxis", ignoreCase = true) || currentUpiId.isBlank()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = Color(0xFF331818), border = BorderStroke(1.dp, SuroColors.Error)) {
                Text(
                    text = "⚠ Placeholder UPI active (surolabs@okaxis). Replace with your real UPI ID below and tap Save before public launch!",
                    color = Color(0xFFFFB4AB),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        SuroShimmerGoldCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SuroMetallicPassPill(text = "CUSTOM BROADCAST ✦")
                OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text("Notification Title") }, singleLine = true)
                OutlinedTextField(value = body, onValueChange = { body = it.take(240) }, modifier = Modifier.fillMaxWidth(), label = { Text("Broadcast Message") }, minLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("all", "free", "pass").forEach { t ->
                        Surface(
                            modifier = Modifier.clickable { target = t },
                            shape = RoundedCornerShape(999.dp),
                            color = if (target == t) SuroColors.Brass else SuroColors.Surface,
                            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.5f)),
                        ) {
                            Text(text = t.uppercase(), color = if (target == t) SuroColors.Background else SuroColors.GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !sending && title.isNotBlank() && body.isNotBlank()) {
                        scope.launch {
                            sending = true
                            val res = SuroPassV2Repository.publishBroadcast(title, body, target)
                            sending = false
                            if (res.isSuccess) { status = "Broadcast published to ${target.uppercase()} users!"; title = ""; body = ""; runCatching { com.metrolist.android.buddy.SuroBuddyWorker.checkAndDeliverBroadcast(ctx) } } else { status = "Failed: ${res.exceptionOrNull()?.message ?: "Check Firestore rules"}" }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = SuroColors.Brass,
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                        Text(text = if (sending) "Publishing..." else "Publish Broadcast ✦", color = SuroColors.Background, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                status?.let { Text(text = it, color = SuroColors.GoldLight, fontSize = 11.sp) }
            }
        }
    }
}

@Composable
fun SuroAdminSupportInboxPanel() {
    val scope = rememberCoroutineScope()
    var tickets by remember { mutableStateOf<List<SuroSupportTicket>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            loading = true
            SuroPassV2Repository.fetchSupportTicketsResult().onSuccess { tickets = it; errorMsg = null }.onFailure { errorMsg = it.message ?: "Failed to load support messages" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "SUPPORT MESSAGES (${tickets.size})", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(text = "Refresh", color = SuroColors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { reload() })
        }
        if (loading) {
            Text(text = "Loading support inbox...", color = SuroColors.TextSecondary, fontSize = 12.sp)
        } else if (errorMsg != null) {
            Text(text = "Error: $errorMsg", color = SuroColors.Error, fontSize = 12.sp)
        } else if (tickets.isEmpty()) {
            Text(text = "No support messages yet.", color = SuroColors.TextSecondary, fontSize = 12.sp)
        } else {
            tickets.forEach { t ->
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = SuroColors.Surface, border = BorderStroke(1.dp, if (t.status == "open") SuroColors.Brass.copy(alpha = 0.6f) else SuroColors.Divider)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = t.email.ifBlank { "Unknown" }, color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = t.status.uppercase(), color = if (t.status == "open") SuroColors.Brass else SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        if (t.utr.isNotBlank()) Text(text = "UTR: ${t.utr}", color = SuroColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text(text = t.message, color = SuroColors.TextSecondary, fontSize = 12.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = SuroExactExpiryClock.formatExactDateTime(t.createdAtMs), color = SuroColors.TextSecondary, fontSize = 10.sp)
                            if (t.status == "open") {
                                Text(text = "Mark Resolved ✓", color = SuroColors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { scope.launch { SuroPassV2Repository.markTicketResolved(t.id); reload() } })
                            }
                        }
                    }
                }
            }
        }
    }
}
