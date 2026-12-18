package com.metrolist.android.suro

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private val BlendBg = Color(0xFF0B1020)
private val BlendBorder = Color(0x2838BDF8)
private val BlendCyan = Color(0xFF38BDF8)
private val BlendText = Color(0xFFF1F5F9)
private val BlendMuted = Color(0xFF94A3B8)

@Composable
fun SuroBlendDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inviteCode by remember { mutableStateOf("") }
    var joinInput by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SuroBlendResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = BlendBg,
            shape = RoundedCornerShape(24.dp),
            modifier =
                Modifier
                    .fillMaxWidth(0.94f)
                    .border(1.dp, BlendBorder, RoundedCornerShape(24.dp)),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Suro Blend", color = BlendText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = BlendCyan)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            errorMsg = null
                            runCatching { SuroBlendManager.createBlendInvite() }
                                .onSuccess { inviteCode = it }
                                .onFailure { errorMsg = it.localizedMessage }
                            busy = false
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BlendCyan, contentColor = Color(0xFF03050C)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (inviteCode.isBlank()) "Create Blend Invite Code" else "Code: $inviteCode (Tap to regenerate)",
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (inviteCode.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            val share =
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Join my Suro Blend! Code: $inviteCode")
                                }
                            context.startActivity(Intent.createChooser(share, "Share Suro Blend"))
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Share Code $inviteCode", color = BlendText)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it.uppercase() },
                        label = { Text("Enter SURO-XXXX", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = !busy && joinInput.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                errorMsg = null
                                runCatching { SuroBlendManager.joinAndComputeBlend(joinInput) }
                                    .onSuccess { result = it }
                                    .onFailure { errorMsg = it.localizedMessage }
                                busy = false
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BlendCyan, contentColor = Color(0xFF03050C)),
                    ) {
                        Text("Join", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMsg.orEmpty(), color = Color(0xFFF87171), fontSize = 12.sp)
                }

                result?.let { blend ->
                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x1838BDF8))
                                .border(1.dp, BlendBorder, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                    ) {
                        Text(
                            "${blend.friendAName} × ${blend.friendBName}",
                            color = BlendMuted,
                            fontSize = 12.sp,
                        )
                        if (blend.isLocked) {
                            Text(
                                "Play ${blend.songsNeeded} more songs to unlock real Vibe Match",
                                color = BlendText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Text(
                                "${blend.totalMatchPercent}% Vibe Match",
                                color = BlendCyan,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Songs ${blend.commonSongsPercent}% · Artists ${blend.sharedArtistsPercent}% · Timing ${blend.timingMatchPercent}%",
                                color = BlendMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    if (blend.blendedSongs.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(
                            modifier = Modifier.height(160.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(blend.blendedSongs, key = { it.id }) { song ->
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x10FFFFFF))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(song.title, color = BlendText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(song.artist, color = BlendMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
