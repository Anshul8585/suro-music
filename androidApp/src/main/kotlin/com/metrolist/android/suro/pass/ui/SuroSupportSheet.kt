package com.metrolist.android.suro.pass.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroPassV2Repository
import com.metrolist.shared.ui.theme.SuroColors
import kotlinx.coroutines.launch

@Composable
fun SuroFairBillingGuaranteeCard() {
    SuroShimmerGoldCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SuroMetallicPassPill(text = "FAIR-BILLING GUARANTEE ✦")
            Text(
                text = "Your Pass timer starts ONLY after payment verification AND when you next open Suro — you never lose a single minute waiting.",
                color = SuroColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
fun SuroSupportDialog(
    userEmail: String,
    prefilledUtr: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var sentOk by remember { mutableStateOf(false) }

    SuroLuxuryBackdropDialog(onDismiss = onDismiss) { smoothClose ->
        SuroMetallicPassPill(text = "SURO SUPPORT ✦")
        Spacer(Modifier.height(8.dp))
        Text(text = "Need Help?", color = SuroColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Account: ${userEmail.ifBlank { "Not signed in" }}${if (prefilledUtr.isNotBlank()) " • UTR $prefilledUtr" else ""}",
            color = SuroColors.GoldLight,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = message,
            onValueChange = { message = it.take(500) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5,
            label = { Text("Describe your issue (payment, UTR, or Pass)") },
        )
        statusText?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, color = if (sentOk) SuroColors.GoldLight else SuroColors.Error, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(enabled = !sending && message.isNotBlank()) {
                scope.launch {
                    sending = true
                    val ok = SuroPassV2Repository.submitSupportTicket(userEmail, message, prefilledUtr).isSuccess
                    sending = false
                    sentOk = ok
                    statusText = if (ok) "Sent! Our team will review and reply shortly." else "Could not send right now. Please DM @suro.labs on Instagram."
                    if (ok) message = ""
                }
            },
            shape = RoundedCornerShape(14.dp),
            color = SuroColors.Brass,
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(text = if (sending) "Sending..." else "Send to Suro Team ✦", color = SuroColors.Background, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier.weight(1f).clickable {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SuroPassV2Repository.SUPPORT_INSTAGRAM_URL))) }
                },
                shape = RoundedCornerShape(12.dp),
                color = SuroColors.SurfaceRaised,
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.5f)),
            ) {
                Row(modifier = Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                    Text(text = "DM @suro.labs", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(
                modifier = Modifier.weight(0.6f).clickable { smoothClose() },
                shape = RoundedCornerShape(12.dp),
                color = SuroColors.Surface,
                border = BorderStroke(1.dp, SuroColors.Divider),
            ) {
                Row(modifier = Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                    Text(text = "Close", color = SuroColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}
