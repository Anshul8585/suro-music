package com.metrolist.android.suro.pass

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.BuildConfig
import com.metrolist.android.suro.pass.ui.SuroPassSheetContainer
import com.metrolist.android.suro.pass.ui.SuroPassSheetHeader
import com.metrolist.shared.ui.theme.SuroColors

enum class SuroDebugPreset(
    val label: String,
    val detail: String,
) {
    FREE("FREE", "Free Core only, trial eligible"),
    TRIAL("TRIAL", "3-day trial active"),
    ACTIVE_PASS("ACTIVE_PASS", "90-day Suro Pass active"),
    EXPIRED("EXPIRED", "Expired Pass (triggers graceful fallback)"),
    ADMIN("ADMIN", "Owner admin state (arlegend887@gmail.com)"),
}

/**
 * Strictly BuildConfig.DEBUG-only DevTools switcher for local QA of all Suro Pass states.
 * Completely unreachable and stripped out in release / foss release builds.
 */
object SuroPassDebugTools {
    fun applyPreset(
        context: Context,
        preset: SuroDebugPreset,
    ) {
        if (!BuildConfig.DEBUG) return
        val nowMs = System.currentTimeMillis()
        val baseConfig = SuroPassManager.passState.value.config
        val snapshot =
            when (preset) {
                SuroDebugPreset.FREE ->
                    SuroPassSnapshot(
                        tier = SuroPassTier.FREE,
                        expiryTimestampMs = 0L,
                        daysLeft = 0,
                        activeDevicesCount = 1,
                        maxDevices = baseConfig.freeMaxDevices,
                        isAdmin = false,
                        trialClaimed = false,
                        config = baseConfig,
                        lastSyncedAtMs = nowMs,
                    )

                SuroDebugPreset.TRIAL ->
                    SuroPassSnapshot(
                        tier = SuroPassTier.TRIAL,
                        expiryTimestampMs = nowMs + 3L * SuroTrialPolicy.MILLIS_PER_DAY,
                        daysLeft = 3,
                        activeDevicesCount = 1,
                        maxDevices = baseConfig.passMaxDevices,
                        isAdmin = false,
                        trialClaimed = true,
                        config = baseConfig,
                        lastSyncedAtMs = nowMs,
                    )

                SuroDebugPreset.ACTIVE_PASS ->
                    SuroPassSnapshot(
                        tier = SuroPassTier.ACTIVE_PASS,
                        expiryTimestampMs = nowMs + 90L * SuroTrialPolicy.MILLIS_PER_DAY,
                        daysLeft = 90,
                        activeDevicesCount = 2,
                        maxDevices = baseConfig.passMaxDevices,
                        isAdmin = false,
                        trialClaimed = true,
                        config = baseConfig,
                        lastSyncedAtMs = nowMs,
                    )

                SuroDebugPreset.EXPIRED ->
                    SuroPassSnapshot(
                        tier = SuroPassTier.EXPIRED,
                        expiryTimestampMs = nowMs - SuroTrialPolicy.MILLIS_PER_DAY,
                        daysLeft = 0,
                        activeDevicesCount = 1,
                        maxDevices = baseConfig.freeMaxDevices,
                        isAdmin = false,
                        trialClaimed = true,
                        config = baseConfig,
                        lastSyncedAtMs = nowMs,
                    )

                SuroDebugPreset.ADMIN ->
                    SuroPassSnapshot(
                        tier = SuroPassTier.ACTIVE_PASS,
                        expiryTimestampMs = nowMs + 365L * SuroTrialPolicy.MILLIS_PER_DAY,
                        daysLeft = 365,
                        activeDevicesCount = 1,
                        maxDevices = baseConfig.passMaxDevices,
                        isAdmin = true,
                        trialClaimed = true,
                        config = baseConfig,
                        lastSyncedAtMs = nowMs,
                    )
            }
        SuroPassManager.applyDebugSnapshot(context, snapshot)
    }
}

@Composable
fun SuroPassDebugSheet(onDismiss: () -> Unit) {
    if (!BuildConfig.DEBUG) return
    val context = LocalContext.current

    SuroPassSheetContainer(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SuroPassSheetHeader(
                title = "Suro Pass DevTools",
                subtitle = "DEBUG build only • stripped from release & foss builds",
                badgeText = "DEBUG",
                onClose = onDismiss,
            )

            SuroDebugPreset.entries.forEach { preset ->
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                SuroPassDebugTools.applyPreset(context, preset)
                                onDismiss()
                            },
                    shape = RoundedCornerShape(16.dp),
                    color = SuroColors.Surface,
                    border = BorderStroke(1.dp, SuroColors.Divider),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.label,
                                color = SuroColors.GoldLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = preset.detail,
                                color = SuroColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            text = "Apply",
                            color = SuroColors.Brass,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
