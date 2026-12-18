package com.metrolist.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.metrolist.android.suro.LocalSuroOverlayController
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.AccountPopupDialog
import com.metrolist.shared.ui.tv.RequestTvFocus
import com.metrolist.shared.ui.tv.tvFocusHighlight

@Composable
fun AccountMenu(
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val suroController = LocalSuroOverlayController.current
    val suroUser = remember { FirebaseAuth.getInstance().currentUser }
    val initialFocusRequester = remember { FocusRequester() }
    var logoutAfterClose by remember { mutableStateOf(false) }
    RequestTvFocus(initialFocusRequester)

    val isSuroSignedIn = suroUser != null
    val resolvedName =
        authManager.accountName
            .ifBlank { suroUser?.displayName.orEmpty() }
            .ifBlank { suroController?.userName.orEmpty() }
            .ifBlank { suroUser?.email?.substringBefore("@").orEmpty() }
            .takeIf { it.isNotBlank() }
    val resolvedSubtitle =
        authManager.accountChannelHandle
            .ifBlank { authManager.accountEmail }
            .ifBlank { suroUser?.email.orEmpty() }
            .ifBlank { suroController?.userEmail.orEmpty() }
            .takeIf { it.isNotBlank() }
    val resolvedImageUrl =
        authManager.accountThumbnail
            .ifBlank { suroUser?.photoUrl?.toString().orEmpty() }
            .takeIf { it.isNotBlank() }

    AccountPopupDialog(
        isSignedIn = authManager.isLoggedIn || isSuroSignedIn,
        accountName = resolvedName,
        accountSubtitle = resolvedSubtitle,
        accountImageUrl = resolvedImageUrl,
        onDismiss = {
            onClose()
            if (logoutAfterClose) {
                if (authManager.isLoggedIn) onLogout()
                suroController?.signOutSuro()
            }
        },
        onSignIn = onNavigateToLogin,
        onTokenLogin = onNavigateToTokenLogin,
        onSwitchChannel = onNavigateToSwitchChannel,
        onNavigateToStatistics = onNavigateToStatistics,
        onNavigateToIntegrations = onNavigateToIntegrations,
        onNavigateToSettings = onNavigateToSettings,
        onLogout = { onSuccess ->
            logoutAfterClose = true
            onSuccess()
        },
        initialFocusRequester = initialFocusRequester,
        focusModifier = { shape -> Modifier.tvFocusHighlight(shape) },
        afterMenuContent = { dismiss ->
            // Admin Dashboard visible STRICTLY for arlegend887@gmail.com ONLY
            if (suroController?.isAdmin == true) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x2238BDF8))
                            .border(1.dp, Color(0x4838BDF8), RoundedCornerShape(16.dp))
                            .clickable {
                                dismiss { suroController.openAdmin() }
                            }.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Suro Admin Dashboard",
                        color = Color(0xFF38BDF8),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "→",
                        color = Color(0xFF38BDF8),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (!authManager.isLoggedIn) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                            .clickable {
                                dismiss { onNavigateToLogin() }
                            }.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Sync Cloud Library (Optional)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Connect",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
    )
}