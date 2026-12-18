
package com.metrolist.android.suro

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.BuildConfig
import com.metrolist.android.extensions.findActivity
import kotlinx.coroutines.launch

private val SuroVoid = Color(0xFF03050C)
private val SuroGlass = Color(0xFF0B1020)
private val SuroBorder = Color(0x2838BDF8)
private val SuroCyan = Color(0xFF38BDF8)
private val SuroIndigo = Color(0xFF818CF8)
private val SuroText = Color(0xFFF1F5F9)
private val SuroMuted = Color(0xFF94A3B8)
private val SuroDanger = Color(0xFFF87171)
private val SuroSuccess = Color(0xFF34D399)

@Composable
fun SuroAccessGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { SuroAccessManager(context.applicationContext) }
    val state by manager.state.collectAsState()
    var showAdminPanel by remember { mutableStateOf(false) }
    var showSuroHub by remember { mutableStateOf(false) }
    var showLivingCanvas by remember { mutableStateOf(false) }
    var showBlendDialog by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var inPocketMode by remember { mutableStateOf(false) }
    var bannerDismissed by remember(state.appConfig.broadcastMessage) { mutableStateOf(false) }

    DisposableEffect(Unit) {
        manager.start()
        onDispose { manager.stopListeners() }
    }

    val needsForceUpdate =
        !state.isAdmin &&
            state.appConfig.minVersionCode > BuildConfig.VERSION_CODE
    val isMaintenance = !state.isAdmin && state.appConfig.maintenanceMode

    when {
        state.status == SuroAccessStatus.LOADING -> {
            SuroFullScreenShell {
                CircularProgressIndicator(color = SuroCyan, strokeWidth = 2.5.dp)
                Spacer(Modifier.height(16.dp))
                Text("Opening Suro…", color = SuroMuted, fontSize = 14.sp)
            }
        }

        state.status == SuroAccessStatus.SIGNED_OUT -> {
            SuroFullScreenShell {
                Text(
                    text = "SURO",
                    color = SuroCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 4.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Private Listening Room",
                    color = SuroText,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Sign in with Google to request access.",
                    color = SuroMuted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = {
                        val activity = context.findActivity() ?: return@Button
                        scope.launch { manager.signInWithGoogle(activity) }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = SuroCyan,
                            contentColor = SuroVoid,
                        ),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                ) {
                    Text("Continue with Google", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                if (!state.errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = SuroDanger,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        state.status == SuroAccessStatus.PENDING -> {
            SuroFullScreenShell {
                Text(
                    text = "ACCESS PENDING",
                    color = SuroCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Waiting for Approval",
                    color = SuroText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${state.userEmail}\nYou'll unlock automatically the moment the admin approves you.",
                    color = SuroMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(24.dp))
                OutlinedButton(
                    onClick = { manager.signOut() },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Switch Account", color = SuroText)
                }
            }
        }

        state.status == SuroAccessStatus.BLOCKED -> {
            SuroFullScreenShell {
                Text(
                    text = "ACCESS REVOKED",
                    color = SuroDanger,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "This account is blocked",
                    color = SuroText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(22.dp))
                OutlinedButton(
                    onClick = { manager.signOut() },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Sign Out", color = SuroText)
                }
            }
        }

        isMaintenance -> {
            SuroFullScreenShell {
                Text(
                    text = "MAINTENANCE",
                    color = SuroIndigo,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.appConfig.maintenanceMessage,
                    color = SuroText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }

        needsForceUpdate -> {
            SuroFullScreenShell {
                Text(
                    text = "UPDATE REQUIRED",
                    color = SuroCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "A newer version of Suro is required to continue.",
                    color = SuroText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(state.appConfig.forceUpdateUrl))
                        context.startActivity(intent)
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuroCyan, contentColor = SuroVoid),
                ) {
                    Text("Download Update", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        else -> {
            Box(Modifier.fillMaxSize()) {
                content()

                // Live Broadcast Banner (from Admin Super-Controls)
                AnimatedVisibility(
                    visible = state.appConfig.broadcastMessage.isNotBlank() && !bannerDismissed,
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SuroGlass.copy(alpha = 0.94f))
                                .border(1.dp, SuroBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SuroCyan),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = state.appConfig.broadcastMessage,
                            color = SuroText,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "✕",
                            color = SuroMuted,
                            fontSize = 13.sp,
                            modifier =
                                Modifier
                                    .clickable { bannerDismissed = true }
                                    .padding(start = 8.dp),
                        )
                    }
                }

                // Discreet Admin Chip (visible ONLY to arlegend887@gmail.com)
                if (state.isAdmin) {
                    val pendingCount = state.allUsers.count { it.status == "pending" }
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(
                                    top = if (state.appConfig.broadcastMessage.isNotBlank() && !bannerDismissed) 62.dp else 10.dp,
                                    end = 12.dp,
                                ).clip(RoundedCornerShape(999.dp))
                                .background(SuroGlass.copy(alpha = 0.88f))
                                .border(1.dp, SuroBorder, RoundedCornerShape(999.dp))
                                .clickable { showAdminPanel = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (pendingCount > 0) "Admin · $pendingCount" else "Admin",
                            color = if (pendingCount > 0) SuroCyan else SuroText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Discreet Suro Studio Hub Pill (Canvas, Blend, Ambient & Pocket Mode)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(
                                top = if (state.isAdmin) 50.dp else 10.dp,
                                end = 12.dp,
                            ).clip(CircleShape)
                            .background(SuroGlass.copy(alpha = 0.85f))
                            .border(1.dp, SuroBorder, CircleShape)
                            .clickable { showSuroHub = true }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text("✦", color = SuroCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                if (showAdminPanel && state.isAdmin) {
                    SuroAdminDialog(
                        state = state,
                        onDismiss = { showAdminPanel = false },
                        onSetStatus = { uid, newStatus -> manager.setUserStatus(uid, newStatus) },
                        onSaveConfig = { cfg -> manager.updateAppConfig(cfg) },
                    )
                }

                if (showSuroHub) {
                    Dialog(onDismissRequest = { showSuroHub = false }) {
                        Surface(
                            color = SuroGlass,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.border(1.dp, SuroBorder, RoundedCornerShape(22.dp)),
                        ) {
                            Column(
                                Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("Suro Studio", color = SuroText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Button(
                                    onClick = {
                                        showSuroHub = false
                                        showLivingCanvas = true
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuroCyan, contentColor = SuroVoid),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Living Story Canvas", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        showSuroHub = false
                                        showBlendDialog = true
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Suro Blend (Vibe Match)", color = SuroText)
                                }
                                OutlinedButton(
                                    onClick = {
                                        showSuroHub = false
                                        showToolsDialog = true
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Ambient Sound & Pocket Mode", color = SuroText)
                                }
                            }
                        }
                    }
                }

                if (showBlendDialog) {
                    SuroBlendDialog(onDismiss = { showBlendDialog = false })
                }
                if (showToolsDialog) {
                    SuroToolsDialog(
                        onDismiss = { showToolsDialog = false },
                        onEnterPocketMode = { inPocketMode = true },
                    )
                }
                if (showLivingCanvas) {
                    SuroLivingCanvasScreen(
                        songKey = "suro_now_playing",
                        songTitle = "Now Playing · Suro",
                        activeLyric = "Feel the music come alive in Suro",
                        onClose = { showLivingCanvas = false },
                    )
                }
                if (inPocketMode) {
                    SuroPocketModeOverlay(onExit = { inPocketMode = false })
                }
            }
        }
    }
}

@Composable
private fun SuroFullScreenShell(content: @Composable () -> Unit) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A1228), SuroVoid, SuroVoid),
                    ),
                ).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(SuroGlass.copy(alpha = 0.88f))
                    .border(1.dp, SuroBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun SuroAdminDialog(
    state: SuroGateState,
    onDismiss: () -> Unit,
    onSetStatus: (String, String) -> Unit,
    onSaveConfig: (SuroAppConfig) -> Unit,
) {
    var tab by remember { mutableStateOf("pending") }
    var broadcast by remember(state.appConfig.broadcastMessage) { mutableStateOf(state.appConfig.broadcastMessage) }
    var maintenance by remember(state.appConfig.maintenanceMode) { mutableStateOf(state.appConfig.maintenanceMode) }
    val filtered = state.allUsers.filter { it.status == tab }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = SuroGlass,
            shape = RoundedCornerShape(24.dp),
            modifier =
                Modifier
                    .fillMaxWidth(0.94f)
                    .padding(vertical = 24.dp)
                    .border(1.dp, SuroBorder, RoundedCornerShape(24.dp)),
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Suro Admin", color = SuroText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Active Users: ${state.allUsers.count { it.status == "approved" }}",
                            color = SuroMuted,
                            fontSize = 12.sp,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = SuroCyan)
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = broadcast,
                    onValueChange = { broadcast = it },
                    label = { Text("Live Broadcast Banner", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Maintenance / Kill Switch", color = SuroText, fontSize = 13.sp)
                    Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onSaveConfig(
                            state.appConfig.copy(
                                broadcastMessage = broadcast,
                                maintenanceMode = maintenance,
                            ),
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuroCyan, contentColor = SuroVoid),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save Controls", fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("pending", "approved", "blocked").forEach { key ->
                        val active = tab == key
                        val count = state.allUsers.count { it.status == key }
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) SuroCyan else Color(0x14FFFFFF))
                                    .clickable { tab = key }
                                    .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${key.replaceFirstChar { it.uppercase() }} ($count)",
                                color = if (active) SuroVoid else SuroText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.uid }) { user ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x10FFFFFF))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(user.name, color = SuroText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(user.email, color = SuroMuted, fontSize = 11.sp)
                            }
                            if (tab != "approved") {
                                TextButton(onClick = { onSetStatus(user.uid, "approved") }) {
                                    Text("Approve", color = SuroSuccess, fontSize = 12.sp)
                                }
                            }
                            if (tab != "blocked" && !user.email.equals(SURO_ADMIN_EMAIL, ignoreCase = true)) {
                                TextButton(onClick = { onSetStatus(user.uid, "blocked") }) {
                                    Text("Block", color = SuroDanger, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
