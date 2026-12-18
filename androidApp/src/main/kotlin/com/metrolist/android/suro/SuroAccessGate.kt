package com.metrolist.android.suro

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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

data class SuroOverlayController(
    val isAdmin: Boolean,
    val userEmail: String,
    val userName: String,
    val openAdmin: () -> Unit,
    val openBlend: () -> Unit,
    val signOutSuro: () -> Unit,
)

val LocalSuroOverlayController = staticCompositionLocalOf<SuroOverlayController?> { null }

@Composable
fun SuroAccessGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { SuroAccessManager(context.applicationContext) }
    val state by manager.state.collectAsState()
    var showAdminPanel by remember { mutableStateOf(false) }
    var showBlendScreen by remember { mutableStateOf(false) }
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
            val overlayController =
                remember(state.isAdmin, state.userEmail, state.userName) {
                    SuroOverlayController(
                        isAdmin = state.isAdmin,
                        userEmail = state.userEmail,
                        userName = state.userName,
                        openAdmin = {
                            if (state.isAdmin) showAdminPanel = true
                        },
                        openBlend = { showBlendScreen = true },
                        signOutSuro = { manager.signOut() },
                    )
                }

            CompositionLocalProvider(LocalSuroOverlayController provides overlayController) {
                Box(Modifier.fillMaxSize()) {
                    content()

                    // Live Broadcast Banner (from Admin Super-Controls)
                    AnimatedVisibility(
                        visible = state.appConfig.broadcastMessage.isNotBlank() && !bannerDismissed,
                        enter = fadeIn(tween(260)) + slideInVertically { -it / 2 },
                        exit = fadeOut(tween(200)) + slideOutVertically { -it / 2 },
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

                    // Smoothly Animated Full-Screen Suro Blend Overlay
                    AnimatedVisibility(
                        visible = showBlendScreen,
                        enter =
                            fadeIn(tween(300)) +
                                slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                                    initialOffsetY = { it / 6 },
                                ),
                        exit =
                            fadeOut(tween(220)) +
                                slideOutVertically(
                                    animationSpec = tween(220),
                                    targetOffsetY = { it / 8 },
                                ),
                    ) {
                        SuroBlendScreen(onDismiss = { showBlendScreen = false })
                    }

                    // Smoothly Animated Admin Dashboard Overlay (STRICTLY arlegend887@gmail.com ONLY)
                    AnimatedVisibility(
                        visible = showAdminPanel && state.isAdmin,
                        enter =
                            fadeIn(tween(280)) +
                                slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                                    initialOffsetY = { it / 6 },
                                ),
                        exit =
                            fadeOut(tween(220)) +
                                slideOutVertically(
                                    animationSpec = tween(220),
                                    targetOffsetY = { it / 8 },
                                ),
                    ) {
                        SuroAdminSheet(
                            state = state,
                            onDismiss = { showAdminPanel = false },
                            onSetStatus = { uid, newStatus -> manager.setUserStatus(uid, newStatus) },
                            onSaveConfig = { cfg -> manager.updateAppConfig(cfg) },
                        )
                    }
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
private fun SuroAdminSheet(
    state: SuroGateState,
    onDismiss: () -> Unit,
    onSetStatus: (String, String) -> Unit,
    onSaveConfig: (SuroAppConfig) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var tab by remember { mutableStateOf("pending") }
    var broadcast by remember(state.appConfig.broadcastMessage) { mutableStateOf(state.appConfig.broadcastMessage) }
    var maintenance by remember(state.appConfig.maintenanceMode) { mutableStateOf(state.appConfig.maintenanceMode) }
    var savedFeedback by remember { mutableStateOf(false) }
    val filtered = state.allUsers.filter { it.status == tab }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A1228), SuroVoid, Color(0xFF02040A)),
                    ),
                ).statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "SURO ADMIN",
                        color = SuroCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.5.sp,
                    )
                    Text(
                        text = "Control Center",
                        color = SuroText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Active Users: ${state.allUsers.count { it.status == "approved" }}",
                        color = SuroMuted,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x18FFFFFF))
                            .border(1.dp, SuroBorder, RoundedCornerShape(999.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("Close", color = SuroText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SuroGlass.copy(alpha = 0.85f))
                        .border(1.dp, SuroBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
            ) {
                OutlinedTextField(
                    value = broadcast,
                    onValueChange = {
                        broadcast = it
                        savedFeedback = false
                    },
                    label = { Text("Live Broadcast Banner", fontSize = 12.sp) },
                    singleLine = true,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SuroCyan,
                            unfocusedBorderColor = SuroBorder,
                            focusedTextColor = SuroText,
                            unfocusedTextColor = SuroText,
                            focusedLabelColor = SuroCyan,
                            unfocusedLabelColor = SuroMuted,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Maintenance / Kill Switch", color = SuroText, fontSize = 14.sp)
                    Switch(
                        checked = maintenance,
                        onCheckedChange = {
                            maintenance = it
                            savedFeedback = false
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveConfig(
                            state.appConfig.copy(
                                broadcastMessage = broadcast,
                                maintenanceMode = maintenance,
                            ),
                        )
                        savedFeedback = true
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuroCyan, contentColor = SuroVoid),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Text(
                        if (savedFeedback) "Controls Saved ✓" else "Save Controls",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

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
                                .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${key.replaceFirstChar { it.uppercase() }} ($count)",
                            color = if (active) SuroVoid else SuroText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.uid }) { user ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x12FFFFFF))
                                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(user.name, color = SuroText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(user.email, color = SuroMuted, fontSize = 12.sp)
                        }
                        if (tab != "approved") {
                            TextButton(onClick = { onSetStatus(user.uid, "approved") }) {
                                Text("Approve", color = SuroSuccess, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (tab != "blocked" && !user.email.equals(SURO_ADMIN_EMAIL, ignoreCase = true)) {
                            TextButton(onClick = { onSetStatus(user.uid, "blocked") }) {
                                Text("Block", color = SuroDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}