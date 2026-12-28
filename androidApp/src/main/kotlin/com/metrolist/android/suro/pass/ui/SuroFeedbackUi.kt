package com.metrolist.android.suro.pass.ui
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.*
import com.metrolist.shared.ui.theme.SuroColors
import kotlinx.coroutines.launch
@Composable fun SuroFeedbackOverlaysHost() {
    val mode by SuroFeedbackController.mode.collectAsState(); if (mode == null) return
    val isProblem = mode == "problem"; val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var text by remember(mode) { mutableStateOf("") }; var rating by remember(mode) { mutableStateOf(5) }; var sending by remember(mode) { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (!sending) SuroFeedbackController.dismiss() }, containerColor = SuroColors.Surface, shape = RoundedCornerShape(22.dp),
        title = { Text(if (isProblem) "Report a Problem" else "Send Feedback", color = SuroColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (isProblem) "Describe the issue - it goes straight to the Suro team." else "Rate Suro and share your thoughts.", color = SuroColors.TextSecondary, fontSize = 12.sp)
            if (!isProblem) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..5).forEach { s -> Text(if (s <= rating) "★" else "☆", color = if (s <= rating) SuroColors.Brass else SuroColors.TextSecondary, fontSize = 26.sp, modifier = Modifier.clickable { rating = s }) } } }
            OutlinedTextField(value = text, onValueChange = { text = it }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth(), placeholder = { Text(if (isProblem) "What happened?" else "Write your feedback...") })
        } },
        confirmButton = { TextButton(enabled = !sending && text.isNotBlank(), onClick = { sending = true; scope.launch { val res = if (isProblem) SuroFeedbackRepository.submitProblem(text) else SuroFeedbackRepository.submitFeedback(rating, text); sending = false; Toast.makeText(ctx, if (res.isSuccess) (if (isProblem) "Report sent. Thank you!" else "Feedback sent. Thank you!") else (res.exceptionOrNull()?.message ?: "Failed to send"), Toast.LENGTH_SHORT).show(); if (res.isSuccess) SuroFeedbackController.dismiss() } }) { Text(if (sending) "Sending..." else "Submit", color = SuroColors.Brass, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { if (!sending) SuroFeedbackController.dismiss() }) { Text("Cancel", color = SuroColors.TextSecondary) } })
}
@Composable fun SuroAdminFeedbackPanel() {
    val scope = rememberCoroutineScope(); var items by remember { mutableStateOf(emptyList<SuroFeedbackItem>()) }; var loading by remember { mutableStateOf(true) }; var errorMsg by remember { mutableStateOf<String?>(null) }
    fun reload() { scope.launch { loading = true; SuroFeedbackRepository.fetchAndPruneFeedbackResult().onSuccess { items = it; errorMsg = null }.onFailure { errorMsg = it.message ?: "Failed to load feedback" }; loading = false } }
    LaunchedEffect(Unit) { reload() }; val unseen = items.count { !it.seen }; val seen = items.size - unseen
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = SuroColors.BgSecondary, border = BorderStroke(1.dp, SuroColors.Divider)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("User Feedback", color = SuroColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold); Text("$unseen unseen (72h) • $seen seen (24h)", color = SuroColors.TextSecondary, fontSize = 11.sp) }
                TextButton(onClick = { reload() }) { Text("Refresh", color = SuroColors.Brass, fontWeight = FontWeight.Bold) }
            }
        }
        if (loading) { Text("Loading feedback...", color = SuroColors.TextSecondary, fontSize = 12.sp) } else if (errorMsg != null) { Text("Error: $errorMsg", color = SuroColors.Error, fontSize = 12.sp) } else if (items.isEmpty()) { Text("No active feedback right now.", color = SuroColors.TextSecondary, fontSize = 12.sp) } else {
            items.forEach { item -> Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = SuroColors.BgSecondary, border = BorderStroke(1.dp, if (item.seen) SuroColors.Divider else SuroColors.Brass.copy(alpha = 0.55f))) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("★".repeat(item.rating.coerceIn(1, 5)), color = SuroColors.Brass, fontSize = 13.sp)
                        Text(if (item.seen) "SEEN • ${item.hoursLeft}h left" else "NEW • ${item.hoursLeft}h left", color = if (item.seen) SuroColors.TextSecondary else SuroColors.Brass, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(item.email, color = SuroColors.TextSecondary, fontSize = 11.sp); Text(item.message, color = SuroColors.TextPrimary, fontSize = 13.sp)
                    if (!item.seen) { TextButton(onClick = { scope.launch { SuroFeedbackRepository.markSeen(item.id); reload() } }, contentPadding = PaddingValues(0.dp)) { Text("Mark Seen (24h auto-delete) ✓", color = SuroColors.Brass, fontSize = 11.sp, fontWeight = FontWeight.Bold) } }
                }
            } }
        }
    }
}
