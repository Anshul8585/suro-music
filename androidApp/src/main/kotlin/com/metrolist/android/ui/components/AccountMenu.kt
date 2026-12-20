package com.metrolist.android.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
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
    val suroUser = remember { FirebaseAuth.getInstance().currentUser }
    val initialFocusRequester = remember { FocusRequester() }
    var logoutAfterClose by remember { mutableStateOf(false) }
    RequestTvFocus(initialFocusRequester)

    val isSuroSignedIn = suroUser != null
    val resolvedName =
        authManager.accountName
            .ifBlank { suroUser?.displayName.orEmpty() }
            .ifBlank { suroUser?.email?.substringBefore("@").orEmpty() }
            .takeIf { it.isNotBlank() }
    val resolvedSubtitle =
        authManager.accountChannelHandle
            .ifBlank { authManager.accountEmail }
            .ifBlank { suroUser?.email.orEmpty() }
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
                if (isSuroSignedIn) FirebaseAuth.getInstance().signOut()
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