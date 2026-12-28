package com.metrolist.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.metrolist.android.BuildConfig
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroPassTier
import com.metrolist.android.suro.pass.ui.SuroPassUiController
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.AccountPopupDialog
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroProfileBadgeId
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
    val passSnapshot by SuroPassManager.passState.collectAsState()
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
                if (isSuroSignedIn) SuroPassManager.signOut(context)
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
            Spacer(Modifier.height(8.dp))
            val passSubtitle =
                when {
                    passSnapshot.isAdmin -> "Owner Access • Permanent ✦"
                    passSnapshot.isLifetimePass -> "Lifetime Pass • Permanent ✦"
                    passSnapshot.tier == SuroPassTier.ACTIVE_PASS -> "Active Pass • ${passSnapshot.daysLeft}d left"
                    passSnapshot.tier == SuroPassTier.TRIAL -> "Free Trial • ${passSnapshot.daysLeft}d left"
                    else -> "Free Core • Upgrade for Themes, 16D & Studio"
                }
            val isExpiringSoon =
                !passSnapshot.isAdmin &&
                    !passSnapshot.isLifetimePass &&
                    (passSnapshot.tier == SuroPassTier.ACTIVE_PASS || passSnapshot.tier == SuroPassTier.TRIAL) &&
                    passSnapshot.daysLeft in 1..3
            val badgeLabel =
                when {
                    isExpiringSoon -> "RENEW • ${passSnapshot.daysLeft}d"
                    passSnapshot.hasPassAccess && SuroCustomizationState.activeBadge != SuroProfileBadgeId.NONE ->
                        SuroCustomizationState.activeBadge.label
                    passSnapshot.hasPassAccess -> "SURO PASS ✦"
                    else -> "UPGRADE"
                }

            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            dismiss {
                                when {
                                    isExpiringSoon -> SuroPassUiController.openUpgrade()
                                    passSnapshot.hasPassAccess -> SuroPassUiController.openCustomizeStudio()
                                    else -> SuroPassUiController.openFreeVsPass()
                                }
                            }
                        },
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.SurfaceRaised,
                border =
                    BorderStroke(
                        width = if (passSnapshot.hasPassAccess && SuroCustomizationState.brassProfileRingEnabled) 2.dp else 1.dp,
                        color = if (passSnapshot.hasPassAccess && SuroCustomizationState.brassProfileRingEnabled) SuroColors.Brass else SuroColors.Brass.copy(alpha = 0.65f),
                    ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Suro Pass",
                            color = SuroColors.GoldLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = passSubtitle,
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                        passSnapshot.ogBadgeText?.let { ogText ->
                            Text(
                                text = ogText,
                                color = SuroColors.Brass,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(
                        text = badgeLabel,
                        color = SuroColors.Brass,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }


            Spacer(Modifier.height(8.dp))
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            dismiss { SuroPassUiController.openReceipt() }
                        },
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.Surface,
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Weekly Suro Receipt ✦",
                        color = SuroColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "9:16 Story Card",
                        color = SuroColors.Brass,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (passSnapshot.isAdmin) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                dismiss { SuroPassUiController.openAdmin() }
                            },
                    shape = RoundedCornerShape(18.dp),
                    color = SuroColors.BgSecondary,
                    border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Owner Console",
                            color = SuroColors.GoldLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "ADMIN",
                            color = SuroColors.Brass,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Surface(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { dismiss { com.metrolist.android.suro.pass.SuroFeedbackController.openReportProblem() } }, shape = RoundedCornerShape(18.dp), color = SuroColors.BgSecondary, border = BorderStroke(1.dp, SuroColors.Divider)) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Report a Problem", color = SuroColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Bug or issue? Tell the Suro team", color = SuroColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text("Report", color = SuroColors.Brass, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { dismiss { com.metrolist.android.suro.pass.SuroFeedbackController.openFeedback() } }, shape = RoundedCornerShape(18.dp), color = SuroColors.BgSecondary, border = BorderStroke(1.dp, SuroColors.Divider)) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Feedback", color = SuroColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Share ideas or rate Suro", color = SuroColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text("Send", color = SuroColors.Brass, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                dismiss { SuroPassUiController.openDebugTools() }
                            },
                    shape = RoundedCornerShape(18.dp),
                    color = SuroColors.BgSecondary,
                    border = BorderStroke(1.dp, SuroColors.Divider),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Pass DevTools",
                            color = SuroColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "DEBUG",
                            color = SuroColors.Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
