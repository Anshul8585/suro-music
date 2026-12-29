package com.metrolist.android.ui.screens.settings

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.utils.AppIcon
import com.metrolist.shared.settings.Settings as SharedPreferences
import com.metrolist.android.suro.pass.SuroQrGenerator
import com.metrolist.shared.suro.SuroLiveConfig
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.sheets.AboutScreen as AboutScreenV3

@Composable
fun AndroidAboutScreen(
    onNavigateBack: () -> Unit,
    onDevtoolsUnlocked: () -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val passSnapshot by SuroPassManager.passState.collectAsState()
    val cfg = passSnapshot.config
    val releaseTitle by SuroLiveConfig.releaseNotesTitle.collectAsState()
    val releaseBody by SuroLiveConfig.releaseNotesBody.collectAsState()
    var showReleaseNotes by remember { mutableStateOf(false) }
    var showPrivacyPromise by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        SuroLiveConfig.refresh()
    }

    val activeAppIcon = AppIcon.fromPreference(SharedPreferences.shared.appIcon)
    val activeIconScale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activeAppIcon == AppIcon.ORIGINAL) 1.5f else 1f

    val versionLabel = remember(context) {
        val v = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
        if (v.startsWith("v", true)) v else "v${v.ifBlank { "14.2.1" }}"
    }

    Box(modifier = Modifier.fillMaxSize().padding(bottom = miniPlayerInset)) {
        AboutScreenV3(
            appVersion = versionLabel,
            tipUpiId = cfg.upiId,
            tipPayeeName = cfg.upiPayeeName,
            appIconRes = activeAppIcon.previewRes,
            appIconBgRes = activeAppIcon.previewBackgroundRes,
            appIconScale = activeIconScale,
            onBack = onNavigateBack,
            onOpenCommunity = { runCatching { uriHandler.openUri("https://instagram.com/suro.labs") } },
            onOpenWebsite = { runCatching { uriHandler.openUri("https://suromusic.vercel.app") } },
            onOpenReleaseNotes = { showReleaseNotes = true },
            onOpenPrivacy = { showPrivacyPromise = true },
            onSaveTipQr = { upiUri ->
                val amt = runCatching { Uri.parse(upiUri).getQueryParameter("am")?.toDoubleOrNull()?.toInt() }.getOrNull() ?: 49
                val bmp = SuroQrGenerator.generateUpiQrBitmap(cfg.upiId, cfg.upiPayeeName, amt)
                val ok = SuroQrGenerator.saveQrBitmapToGallery(context, bmp, "suro_tip_qr_$amt.png").isSuccess
                Toast.makeText(context, if (ok) "Tip QR saved to Gallery" else "Could not save QR", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showReleaseNotes) {
        val dialogTitle = releaseTitle.ifBlank { "What's New • $versionLabel" }
        val dialogBody =
            releaseBody.ifBlank {
                "You're running $versionLabel.\n\n• Smooth animated appearance & settings menus\n• Live Suro Themes & catalog sync\n• Performance and stability improvements"
            }
        AlertDialog(
            onDismissRequest = { showReleaseNotes = false },
            containerColor = SuroLuxuryColors.ElevatedSurface,
            titleContentColor = SuroLuxuryColors.BoneWhite,
            textContentColor = SuroLuxuryColors.BoneWhite.copy(alpha = 0.85f),
            title = {
                Text(
                    text = dialogTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = dialogBody,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showReleaseNotes = false }) {
                    Text("Got it", color = SuroLuxuryColors.WarmBrass, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    if (showPrivacyPromise) {
        AlertDialog(
            onDismissRequest = { showPrivacyPromise = false },
            containerColor = SuroLuxuryColors.ElevatedSurface,
            titleContentColor = SuroLuxuryColors.BoneWhite,
            textContentColor = SuroLuxuryColors.BoneWhite.copy(alpha = 0.85f),
            title = {
                Text(
                    text = "Fair Privacy Promise",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = "Suro Music is built for listeners, not advertisers.\n\n• Zero ads & zero third-party ad trackers\n• Your listening history, playlists, and downloads stay on your device\n• We never sell or share your personal data\n• Account & Suro Pass data is used strictly to verify your pass and sync live themes",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPromise = false }) {
                    Text("Understood", color = SuroLuxuryColors.WarmBrass, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}
