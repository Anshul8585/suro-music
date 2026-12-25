package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.metrolist.android.suro.pass.SuroExactExpiryClock
import com.metrolist.android.suro.pass.SuroOwnerAlertSummary
import com.metrolist.android.suro.pass.SuroPassSnapshot
import com.metrolist.android.suro.pass.SuroPassV2Repository
import com.metrolist.android.suro.pass.SuroPendingActivation
import com.metrolist.shared.ui.theme.SuroColors
import kotlinx.coroutines.delay

@Composable
fun SuroPassV2RuntimeOverlays(
    snapshot: SuroPassSnapshot,
    onOpenAdmin: () -> Unit,
    onOpenUpgrade: () -> Unit,
) {
    val user = FirebaseAuth.getInstance().currentUser
    val uid = user?.uid.orEmpty()
    val email = user?.email.orEmpty()
    var welcomeActivation by remember { mutableStateOf<SuroPendingActivation?>(null) }
    var showExpiredDialog by remember { mutableStateOf(false) }
    var ownerAlerts by remember { mutableStateOf(SuroOwnerAlertSummary()) }
    var dismissOwnerAlert by remember { mutableStateOf(false) }

    LaunchedEffect(uid) {
        if (uid.isBlank()) return@LaunchedEffect
        val pending = SuroPassV2Repository.fetchPendingActivation(uid)
        if (pending.needsCelebration) {
            welcomeActivation = SuroPassV2Repository.claimPendingActivation(uid) ?: pending
        }
    }

    LaunchedEffect(snapshot.hasPassAccess, snapshot.expiryTimestampMs) {
        if (!snapshot.hasPassAccess || snapshot.expiryTimestampMs <= 0L) return@LaunchedEffect
        while (true) {
            if (SuroExactExpiryClock.isExpired(snapshot.expiryTimestampMs)) {
                showExpiredDialog = true
                break
            }
            delay(15_000L)
        }
    }

    LaunchedEffect(email) {
        if (!SuroPassV2Repository.isOwnerEmail(email)) return@LaunchedEffect
        while (true) {
            ownerAlerts = SuroPassV2Repository.fetchOwnerAlertSummary(email)
            delay(45_000L)
        }
    }

    if (SuroPassV2Repository.isOwnerEmail(email) && ownerAlerts.hasAlerts && !dismissOwnerAlert) {
        Box(modifier = Modifier.fillMaxSize().padding(top = 42.dp, start = 14.dp, end = 14.dp)) {
            SuroShimmerGoldCard(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter), cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenAdmin() }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Owner Live Alert ✦", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${ownerAlerts.pendingOrdersCount} pending UTR • ${ownerAlerts.openMessagesCount} open support msgs — Tap to open",
                            color = SuroColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = "✕",
                        color = SuroColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { dismissOwnerAlert = true }.padding(start = 10.dp),
                    )
                }
            }
        }
    }

    welcomeActivation?.let { act ->
        SuroLuxuryBackdropDialog(onDismiss = { welcomeActivation = null }) { smoothClose ->
            SuroMetallicPassPill(text = "WELCOME TO SURO PASS ✦")
            Spacer(Modifier.height(10.dp))
            Text(text = "Congratulations! 🎉", color = SuroColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Thank you for supporting Suro Music. Your ${act.planLabel} (${act.pendingDays} days) is now active!",
                color = SuroColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(10.dp))
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = SuroColors.SurfaceRaised, border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Started: ${SuroExactExpiryClock.formatExactDateTime(act.activatedAtMs)}", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(text = "Valid Till: ${SuroExactExpiryClock.formatExactDateTime(act.expiresAtMs)}", color = SuroColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(modifier = Modifier.fillMaxWidth().clickable { smoothClose() }, shape = RoundedCornerShape(14.dp), color = SuroColors.Brass) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                    Text(text = "Start Enjoying Suro Pass ✦", color = SuroColors.Background, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }

    if (showExpiredDialog) {
        SuroLuxuryBackdropDialog(onDismiss = { showExpiredDialog = false }) { smoothClose ->
            SuroMetallicPassPill(text = "PASS EXPIRED")
            Spacer(Modifier.height(8.dp))
            Text(text = "Your Suro Pass Ended", color = SuroColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(text = "Your saved themes & settings are safe. Renew anytime to restore 16D Audio, Luxury Themes & Custom Icons.", color = SuroColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(14.dp))
            Surface(modifier = Modifier.fillMaxWidth().clickable { smoothClose(); onOpenUpgrade() }, shape = RoundedCornerShape(14.dp), color = SuroColors.Brass) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                    Text(text = "Renew Suro Pass ✦", color = SuroColors.Background, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
