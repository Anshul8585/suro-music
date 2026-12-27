package com.metrolist.android.suro.pass.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroPassV2Repository
import kotlinx.coroutines.launch
import music.suro.pass.sheets.SuroSupportSheet as SuroSupportSheetV3

@Composable
fun SuroSupportDialog(
    userEmail: String,
    prefilledUtr: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.navigationBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroSupportSheetV3(
                    accountEmail = userEmail.ifBlank { "Guest Listener" },
                    pendingUtrCode = prefilledUtr.ifBlank { null },
                    onSendTicket = { tag, msg -> scope.launch { val body = if (tag.isNullOrBlank()) msg else "[$tag] $msg"; SuroPassV2Repository.submitSupportTicket(userEmail, body, prefilledUtr) } },
                    onOpenInstagramDm = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/suro.labs"))) } },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}
