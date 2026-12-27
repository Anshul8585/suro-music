package com.metrolist.android.ui.screens.settings

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroQrGenerator
import com.metrolist.shared.ui.theme.LocalMiniPlayerBottomInset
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
    val versionLabel = remember(context) {
        val v = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
        if (v.startsWith("v", true)) v else "v${v.ifBlank { "14.2.1" }}"
    }
    Box(modifier = Modifier.fillMaxSize().padding(bottom = miniPlayerInset)) {
        AboutScreenV3(
            appVersion = versionLabel,
            tipUpiId = cfg.upiId,
            onBack = onNavigateBack,
            onOpenCommunity = { runCatching { uriHandler.openUri("https://instagram.com/suro.labs") } },
            onOpenWebsite = { runCatching { uriHandler.openUri("https://github.com/Anshul8585/suro-releases") } },
            onOpenReleaseNotes = { runCatching { uriHandler.openUri("https://github.com/Anshul8585/suro-releases/releases") } },
            onOpenPrivacy = { runCatching { uriHandler.openUri("https://github.com/Anshul8585/suro-releases") } },
            onSaveTipQr = { upiUri ->
                val amt = runCatching { Uri.parse(upiUri).getQueryParameter("am")?.toDoubleOrNull()?.toInt() }.getOrNull() ?: 49
                val bmp = SuroQrGenerator.generateUpiQrBitmap(cfg.upiId, cfg.upiPayeeName, amt)
                val ok = SuroQrGenerator.saveQrBitmapToGallery(context, bmp, "suro_tip_qr_$amt.png").isSuccess
                Toast.makeText(context, if (ok) "Tip QR saved to Gallery" else "Could not save QR", Toast.LENGTH_SHORT).show()
            },
        )
    }
}
