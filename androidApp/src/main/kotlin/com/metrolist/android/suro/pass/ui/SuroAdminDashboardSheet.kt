package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.buddy.SuroBuddyWorker
import com.metrolist.android.suro.pass.SuroAuthManager
import com.metrolist.android.suro.pass.SuroOrderRepository
import com.metrolist.android.suro.pass.SuroPassConfig
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroPassOrder
import com.metrolist.android.suro.pass.isSuroAdminEmail
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.suroPressScale
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminTab(val label: String) {
    ORDERS("Orders"),
    USERS_KEYS("Users"),
    CONFIG_BUILD("Config"),
    MESSAGES("Support"), FEEDBACK("Feedback"), NOTICE("Notice"), STYLE("Style"), INSIGHTS("Insights"), SECURITY("Security"),
}

/**
 * Owner-only Admin Dashboard strictly gated to arlegend887@gmail.com (case-insensitive trim).
 */
@Composable
fun SuroAdminDashboardSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser = remember { SuroAuthManager.currentUserOrNull(context) }
    if (!isSuroAdminEmail(currentUser?.email)) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val passSnapshot by SuroPassManager.passState.collectAsState()
    var activeTab by remember { mutableStateOf(AdminTab.ORDERS) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    // Tab 1 state
    var pendingOrders by remember { mutableStateOf<List<SuroPassOrder>>(emptyList()) }

    // Tab 2 state
    var userSearchQuery by remember { mutableStateOf("") }
    var userResults by remember { mutableStateOf<List<SuroOrderRepository.AdminUserRecord>>(emptyList()) }
    var passKeys by remember { mutableStateOf<List<SuroOrderRepository.AdminPassKeyRecord>>(emptyList()) }
    var keyDurationDays by remember { mutableStateOf("30") }
    var lifetimeEmailInput by remember { mutableStateOf("") }
    var lifetimeGrants by remember { mutableStateOf<List<SuroOrderRepository.AdminLifetimeGrantRecord>>(emptyList()) }

    // Tab 3 state
    var upiId by remember(passSnapshot.config) { mutableStateOf(passSnapshot.config.upiId) }
    var upiPayeeName by remember(passSnapshot.config) { mutableStateOf(passSnapshot.config.upiPayeeName) }
    var monthlyPrice by remember(passSnapshot.config) { mutableStateOf(passSnapshot.config.monthlyPriceInr.toString()) }
    var quarterlyPrice by remember(passSnapshot.config) { mutableStateOf(passSnapshot.config.quarterlyPriceInr.toString()) }
    var trialDays by remember(passSnapshot.config) { mutableStateOf(passSnapshot.config.trialDays.toString()) }
    var receiveTestUpdates by remember { mutableStateOf(Settings.shared.receiveTestUpdates) }

    fun reloadOrders() {
        scope.launch {
            isBusy = true
            SuroOrderRepository
                .fetchPendingOrdersForAdmin(context)
                .onSuccess { pendingOrders = it }
                .onFailure { feedbackMessage = it.message ?: "Failed to load orders." }
            isBusy = false
        }
    }

    fun reloadUsersAndKeys() {
        scope.launch {
            isBusy = true
            SuroOrderRepository
                .searchUsersAsAdmin(context, userSearchQuery)
                .onSuccess { userResults = it }
                .onFailure { feedbackMessage = it.message }
            SuroOrderRepository
                .fetchPassKeysAsAdmin(context)
                .onSuccess { passKeys = it }
                .onFailure { feedbackMessage = it.message }
            SuroOrderRepository
                .fetchLifetimeGrantsAsAdmin(context)
                .onSuccess { lifetimeGrants = it }
                .onFailure { feedbackMessage = it.message }
            isBusy = false
        }
    }

    LaunchedEffect(activeTab) {
        feedbackMessage = null
        when (activeTab) {
            AdminTab.ORDERS -> reloadOrders()
            AdminTab.USERS_KEYS -> reloadUsersAndKeys()
            AdminTab.CONFIG_BUILD -> Unit
            AdminTab.MESSAGES -> Unit; AdminTab.FEEDBACK -> Unit; AdminTab.NOTICE -> Unit; AdminTab.STYLE -> Unit; AdminTab.INSIGHTS -> Unit; AdminTab.SECURITY -> Unit
        }
    }

    SuroPassSheetContainer(onDismiss = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SuroPassSheetHeader(
                title = "Suro Owner Console",
                subtitle = currentUser?.email.orEmpty(),
                badgeText = "ADMIN",
                onClose = onDismiss,
            )

            // 4 clean grouped tabs + contextual sub-switcher
            val adminGroup = when (activeTab) {
                AdminTab.ORDERS, AdminTab.USERS_KEYS -> 0
                AdminTab.MESSAGES, AdminTab.FEEDBACK -> 1
                AdminTab.STYLE, AdminTab.NOTICE -> 2
                AdminTab.INSIGHTS -> 3
                AdminTab.CONFIG_BUILD -> 4
                AdminTab.SECURITY -> 5
            }
            val groupMeta = listOf(
                "Sales" to AdminTab.ORDERS,
                "Inbox" to AdminTab.MESSAGES,
                "Live" to AdminTab.STYLE,
                "Stats" to AdminTab.INSIGHTS,
                "Config" to AdminTab.CONFIG_BUILD,
                "Sec" to AdminTab.SECURITY,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                groupMeta.forEachIndexed { idx, (label, defaultTab) ->
                    val selected = adminGroup == idx
                    val interaction = remember { MutableInteractionSource() }
                    val bg by animateColorAsState(
                        targetValue = if (selected) SuroColors.SurfaceHighest else SuroColors.Surface,
                        animationSpec = SuroPassMotion.colorSpec(),
                        label = "adminGroupBg_$idx",
                    )
                    Surface(
                        modifier =
                            Modifier
                                .weight(1f)
                                .suroPressScale(interaction)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(interactionSource = interaction, indication = null) {
                                    if (!selected) activeTab = defaultTab
                                },
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(1.dp, if (selected) SuroColors.Brass else SuroColors.Divider.copy(alpha = 0.6f)),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            val subTabs = when (adminGroup) {
                0 -> listOf(AdminTab.ORDERS, AdminTab.USERS_KEYS)
                1 -> listOf(AdminTab.MESSAGES, AdminTab.FEEDBACK)
                2 -> listOf(AdminTab.STYLE, AdminTab.NOTICE)
                else -> emptyList()
            }
            if (subTabs.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    subTabs.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) SuroColors.Accent.copy(alpha = 0.16f) else SuroColors.Surface.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) SuroColors.Accent else SuroColors.Divider.copy(alpha = 0.4f)),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            val lastCrashLog = remember { com.metrolist.android.suro.pass.SuroCrashRecorder.readLastCrash(context) }; if (lastCrashLog != null) { Surface(modifier = Modifier.fillMaxWidth().clickable { (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("suro_crash", lastCrashLog)); feedbackMessage = "Last crash log copied to clipboard ✓" }, shape = RoundedCornerShape(14.dp), color = SuroColors.SurfaceRaised, border = BorderStroke(1.dp, SuroColors.Brass)) { Text(text = "⚠ Crash log captured — tap to copy stacktrace", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) } }; if (feedbackMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SuroColors.SurfaceRaised,
                    border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = feedbackMessage.orEmpty(),
                        color = SuroColors.GoldLight,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            SuroPassAnimatedTabContent(
                targetState = activeTab,
                label = "adminTabBody",
            ) { currentAdminTab ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (currentAdminTab) {
                AdminTab.ORDERS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "PENDING UTR ORDERS (${pendingOrders.size})",
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                        )
                        Text(
                            text = if (isBusy) "Refreshing..." else "Refresh",
                            color = SuroColors.Brass,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(enabled = !isBusy) { reloadOrders() },
                        )
                    }

                    if (pendingOrders.isEmpty() && !isBusy) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SuroColors.Surface,
                            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = "No pending UTR submissions right now.",
                                color = SuroColors.TextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        pendingOrders.forEach { order ->
                            AdminPendingOrderCard(
                                order = order,
                                enabled = !isBusy,
                                onCopyUtr = {
                                    copyToClipboard(context, "Suro UTR", order.utr)
                                    feedbackMessage = "Copied UTR: ${order.utr}"
                                },
                                onApprove = {
                                    scope.launch {
                                        isBusy = true
                                        SuroOrderRepository
                                            .approveOrderAsAdmin(context, order.orderId)
                                            .onSuccess {
                                                feedbackMessage = "Approved ${order.email} (+${order.durationDays}d)."
                                                reloadOrders()
                                            }.onFailure {
                                                feedbackMessage = it.message
                                                isBusy = false
                                            }
                                    }
                                },
                                onApprove30d = {
                                    scope.launch {
                                        isBusy = true
                                        SuroOrderRepository
                                            .approveOrderAsAdmin(context, order.orderId, overrideDurationDays = 30)
                                            .onSuccess {
                                                feedbackMessage = "Approved ${order.email} as Monthly (+30d)."
                                                reloadOrders()
                                            }.onFailure {
                                                feedbackMessage = it.message
                                                isBusy = false
                                            }
                                    }
                                },
                                onDeny = {
                                    scope.launch {
                                        isBusy = true
                                        SuroOrderRepository
                                            .denyOrderAsAdmin(context, order.orderId)
                                            .onSuccess {
                                                feedbackMessage = "Denied order ${order.utr}."
                                                reloadOrders()
                                            }.onFailure {
                                                feedbackMessage = it.message
                                                isBusy = false
                                            }
                                    }
                                },
                                onDenyFake = {
                                    scope.launch {
                                        isBusy = true
                                        SuroOrderRepository
                                            .denyOrderAsFakeAdmin(context, order.orderId)
                                            .onSuccess {
                                                feedbackMessage = "Denied as fake (24h cooldown applied to ${order.email})."
                                                reloadOrders()
                                            }.onFailure {
                                                feedbackMessage = it.message
                                                isBusy = false
                                            }
                                    }
                                },
                            )
                        }
                    }
                }

                AdminTab.USERS_KEYS -> {
                    Text(
                        text = "PERMANENT LIFETIME PASS (BY GMAIL)",
                        color = SuroColors.GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SuroColors.SurfaceRaised,
                        border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "arlegend887@gmail.com",
                                    color = SuroColors.GoldLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                SuroPassBrassBadge(text = "OWNER ✦")
                            }
                            SuroPassTextField(
                                value = lifetimeEmailInput,
                                onValueChange = { lifetimeEmailInput = it },
                                label = "Add VIP Gmail (works even before first sign-in)",
                                placeholder = "friend@gmail.com",
                            )
                            SuroPassPrimaryButton(
                                text = "Grant Permanent Pass ✦",
                                enabled = !isBusy && lifetimeEmailInput.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        SuroOrderRepository
                                            .grantLifetimePassByEmailAsAdmin(context, lifetimeEmailInput)
                                            .onSuccess { grantedEmail ->
                                                feedbackMessage = "Permanent Lifetime Pass granted to $grantedEmail ✦"
                                                lifetimeEmailInput = ""
                                                reloadUsersAndKeys()
                                            }.onFailure {
                                                feedbackMessage = it.message ?: "Could not grant permanent pass."
                                                isBusy = false
                                            }
                                    }
                                },
                            )
                            lifetimeGrants.forEach { grant ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = grant.email,
                                            color = SuroColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = "Permanent VIP • Active",
                                            color = SuroColors.Sage,
                                            fontSize = 10.sp,
                                        )
                                    }
                                    Text(
                                        text = "Revoke",
                                        color = SuroColors.Brass,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier =
                                            Modifier.clickable(enabled = !isBusy) {
                                                scope.launch {
                                                    isBusy = true
                                                    SuroOrderRepository
                                                        .revokeLifetimePassByEmailAsAdmin(context, grant.email)
                                                        .onSuccess {
                                                            feedbackMessage = "Revoked permanent pass for ${grant.email}."
                                                            reloadUsersAndKeys()
                                                        }.onFailure {
                                                            feedbackMessage = it.message
                                                            isBusy = false
                                                        }
                                                }
                                            },
                                    )
                                }
                            }
                        }
                    }

                    SuroPassSectionDivider()

                    Text(
                        text = "SEARCH USER PASS STATUS",
                        color = SuroColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    SuroPassTextField(
                        value = userSearchQuery,
                        onValueChange = { userSearchQuery = it },
                        label = "Filter by email",
                        placeholder = "user@gmail.com",
                    )
                    SuroPassSecondaryButton(
                        text = "Search Users",
                        enabled = !isBusy,
                        onClick = { reloadUsersAndKeys() },
                    )

                    userResults.take(10).forEach { user ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SuroColors.Surface,
                            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.6f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = user.email.ifBlank { user.uid },
                                    color = SuroColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Tier: ${user.tier} • Expires: ${formatAdminDate(user.passExpiresAtMs)}",
                                    color = SuroColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SuroPassPrimaryButton(
                                        text = "+30d",
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                isBusy = true
                                                SuroOrderRepository
                                                    .grantOrRevokeUserPassAsAdmin(context, user.uid, 30)
                                                    .onSuccess {
                                                        feedbackMessage = "Granted +30d to ${user.email}."
                                                        reloadUsersAndKeys()
                                                    }.onFailure {
                                                        feedbackMessage = it.message
                                                        isBusy = false
                                                    }
                                            }
                                        },
                                    )
                                    SuroPassSecondaryButton(
                                        text = "+90d",
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                isBusy = true
                                                SuroOrderRepository
                                                    .grantOrRevokeUserPassAsAdmin(context, user.uid, 90)
                                                    .onSuccess {
                                                        feedbackMessage = "Granted +90d to ${user.email}."
                                                        reloadUsersAndKeys()
                                                    }.onFailure {
                                                        feedbackMessage = it.message
                                                        isBusy = false
                                                    }
                                            }
                                        },
                                    )
                                    SuroPassSecondaryButton(
                                        text = "Revoke",
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                isBusy = true
                                                SuroOrderRepository
                                                    .grantOrRevokeUserPassAsAdmin(context, user.uid, null)
                                                    .onSuccess {
                                                        feedbackMessage = "Revoked Pass for ${user.email}."
                                                        reloadUsersAndKeys()
                                                    }.onFailure {
                                                        feedbackMessage = it.message
                                                        isBusy = false
                                                    }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    SuroPassSectionDivider()

                    Text(
                        text = "SINGLE-USE PASS KEYS",
                        color = SuroColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SuroPassTextField(
                                value = keyDurationDays,
                                onValueChange = { keyDurationDays = it.filter(Char::isDigit).take(3) },
                                label = "Days",
                                placeholder = "30",
                            )
                        }
                        SuroPassPrimaryButton(
                            text = "Generate Key",
                            enabled = !isBusy,
                            modifier = Modifier.weight(1.4f),
                            onClick = {
                                val days = keyDurationDays.toIntOrNull()?.coerceIn(1, 365) ?: 30
                                scope.launch {
                                    isBusy = true
                                    SuroOrderRepository
                                        .generatePassKeyAsAdmin(context, days)
                                        .onSuccess { code ->
                                            copyToClipboard(context, "Suro Pass Key", code)
                                            feedbackMessage = "Generated & copied key: $code ($days days)"
                                            reloadUsersAndKeys()
                                        }.onFailure {
                                            feedbackMessage = it.message
                                            isBusy = false
                                        }
                                }
                            },
                        )
                    }

                    passKeys.take(10).forEach { keyRecord ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = SuroColors.Surface,
                            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = keyRecord.key,
                                        color = if (keyRecord.active) SuroColors.GoldLight else SuroColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text =
                                            if (keyRecord.active) {
                                                "Active • ${keyRecord.durationDays} days"
                                            } else {
                                                "Used/Revoked • ${keyRecord.redeemedByEmail.ifBlank { "Disabled" }}"
                                            },
                                        color = SuroColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Copy",
                                        color = SuroColors.Accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier =
                                            Modifier.clickable {
                                                copyToClipboard(context, "Suro Pass Key", keyRecord.key)
                                                feedbackMessage = "Copied ${keyRecord.key}"
                                            },
                                    )
                                    if (keyRecord.active) {
                                        Text(
                                            text = "Revoke",
                                            color = SuroColors.Error,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier =
                                                Modifier.clickable(enabled = !isBusy) {
                                                    scope.launch {
                                                        isBusy = true
                                                        SuroOrderRepository
                                                            .revokePassKeyAsAdmin(context, keyRecord.key)
                                                            .onSuccess {
                                                                feedbackMessage = "Revoked ${keyRecord.key}"
                                                                reloadUsersAndKeys()
                                                            }.onFailure {
                                                                feedbackMessage = it.message
                                                                isBusy = false
                                                            }
                                                    }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.MESSAGES -> { SuroAdminSupportInboxPanel() }; AdminTab.FEEDBACK -> { SuroAdminFeedbackPanel() }; AdminTab.NOTICE -> { SuroAdminNoticePanel() }; AdminTab.STYLE -> { SuroAdminStylePanel() }; AdminTab.INSIGHTS -> { SuroAdminInsightsPanel() }; AdminTab.SECURITY -> { SuroSecurityCenterTab() }
                AdminTab.CONFIG_BUILD -> {
                    SuroAdminUpiWarningAndBroadcastPanel(currentUpiId = upiId)
                    Text(
                        text = "LIVE FIRESTORE CONFIG (suro_config/pass)",
                        color = SuroColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    SuroPassTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = "UPI ID",
                        placeholder = "surolabs@okaxis",
                    )
                    SuroPassTextField(
                        value = upiPayeeName,
                        onValueChange = { upiPayeeName = it },
                        label = "Payee Name",
                        placeholder = "Suro Music",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            SuroPassTextField(
                                value = monthlyPrice,
                                onValueChange = { monthlyPrice = it.filter(Char::isDigit).take(4) },
                                label = "Monthly ₹",
                                placeholder = "39",
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            SuroPassTextField(
                                value = quarterlyPrice,
                                onValueChange = { quarterlyPrice = it.filter(Char::isDigit).take(4) },
                                label = "Quarterly ₹",
                                placeholder = "89",
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            SuroPassTextField(
                                value = trialDays,
                                onValueChange = { trialDays = it.filter(Char::isDigit).take(2) },
                                label = "Trial Days",
                                placeholder = "3",
                            )
                        }
                    }
                    SuroPassPrimaryButton(
                        text = "Save Live Pass Config",
                        enabled = !isBusy,
                        onClick = {
                            val updated =
                                SuroPassConfig(
                                    upiId = upiId.trim().ifBlank { SuroPassConfig().upiId },
                                    upiPayeeName = upiPayeeName.trim().ifBlank { SuroPassConfig().upiPayeeName },
                                    monthlyPriceInr = monthlyPrice.toIntOrNull() ?: SuroPassConfig().monthlyPriceInr,
                                    quarterlyPriceInr = quarterlyPrice.toIntOrNull() ?: SuroPassConfig().quarterlyPriceInr,
                                    trialDays = trialDays.toIntOrNull()?.coerceIn(0, 30) ?: SuroPassConfig().trialDays,
                                )
                            scope.launch {
                                isBusy = true
                                SuroOrderRepository
                                    .updateRemotePassConfigAsAdmin(context, updated)
                                    .onSuccess {
                                        SuroPassManager.refresh(context)
                                        feedbackMessage = "Live Pass config published to Firestore."
                                    }.onFailure {
                                        feedbackMessage = it.message ?: "Failed to update config."
                                    }
                                isBusy = false
                            }
                        },
                    )

                    SuroPassSectionDivider()

                    // Owner-only self-test pre-release channel toggle (wired to Part 1 Settings.shared.receiveTestUpdates)
                    val toggleInteraction = remember { MutableInteractionSource() }
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .suroPressScale(toggleInteraction)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(interactionSource = toggleInteraction, indication = null) {
                                    receiveTestUpdates = !receiveTestUpdates
                                    Settings.shared.receiveTestUpdates = receiveTestUpdates
                                    feedbackMessage =
                                        if (receiveTestUpdates) {
                                            "Private -rc / -beta self-test updates enabled on this device."
                                        } else {
                                            "Switched back to strict public stable releases only."
                                        }
                                },
                        shape = RoundedCornerShape(18.dp),
                        color = SuroColors.Surface,
                        border = BorderStroke(1.dp, if (receiveTestUpdates) SuroColors.Brass else SuroColors.Divider),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Receive Pre-Release Self-Test Updates",
                                    color = SuroColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Owner-only flag for -rc / -beta GitHub builds. Hidden from public users.",
                                    color = SuroColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            Spacer(Modifier.size(10.dp))
                            Box(
                                modifier =
                                    Modifier
                                        .size(width = 46.dp, height = 26.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (receiveTestUpdates) SuroColors.Brass else SuroColors.SurfaceRaised)
                                        .border(1.dp, SuroColors.Divider, RoundedCornerShape(999.dp))
                                        .padding(3.dp),
                                contentAlignment = if (receiveTestUpdates) Alignment.CenterEnd else Alignment.CenterStart,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (receiveTestUpdates) SuroColors.Background else SuroColors.TextSecondary),
                                )
                            }
                        }
                    }

                    // 1-tap Suro Buddy live notification & selected app logo verification
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SuroColors.Surface,
                        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Suro Buddy Live Test",
                                color = SuroColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Fires a real Suro Buddy notification right now with your active selected app logo & Warm Brass accent.",
                                color = SuroColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                            SuroPassPrimaryButton(
                                text = "Send Test Buddy Ping ✦",
                                enabled = !isBusy,
                                onClick = {
                                    val sent = SuroBuddyWorker.sendTestPingNow(context)
                                    feedbackMessage =
                                        if (sent) {
                                            "Test Suro Buddy ping sent with your active app logo!"
                                        } else {
                                            "Notification permission is OFF — enable notifications for Suro in Android Settings."
                                        }
                                },
                            )
                        }
                    }
                }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AdminPendingOrderCard(
    order: SuroPassOrder,
    enabled: Boolean,
    onCopyUtr: () -> Unit,
    onApprove: () -> Unit,
    onApprove30d: () -> Unit,
    onDeny: () -> Unit,
    onDenyFake: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SuroColors.Surface,
        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = order.email.ifBlank { order.uid },
                    color = SuroColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                SuroPassBrassBadge(text = "₹${order.amountInr} / ${order.durationDays}d")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "UTR: ${order.utr}  •  ${formatAdminDate(order.createdAtMs)}",
                    color = SuroColors.GoldLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Copy UTR",
                    color = SuroColors.Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onCopyUtr),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SuroPassPrimaryButton(
                    text = "Approve",
                    enabled = enabled,
                    modifier = Modifier.weight(1.1f),
                    onClick = onApprove,
                )
                SuroPassSecondaryButton(
                    text = "Deny",
                    enabled = enabled,
                    modifier = Modifier.weight(0.9f),
                    onClick = onDeny,
                )
                SuroPassSecondaryButton(
                    text = "Fake (24h)",
                    enabled = enabled,
                    modifier = Modifier.weight(1.1f),
                    onClick = onDenyFake,
                )
            }
            if (order.durationDays > 30) {
                SuroPassSecondaryButton(
                    text = "Paid ₹39 instead? Approve as 30d",
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onApprove30d,
                )
            }
        }
    }
}

private fun formatAdminDate(ms: Long): String {
    if (ms <= 0L) return "None"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(ms))
}

private fun copyToClipboard(
    context: Context,
    label: String,
    text: String,
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
