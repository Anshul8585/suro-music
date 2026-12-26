package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.metrolist.android.BuildConfig
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.android.suro.pass.SuroQrGenerator
import com.metrolist.android.suro.pass.ui.passIconDrawableRes
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomizationState

@Composable
fun AndroidAboutScreen(
    onNavigateBack: () -> Unit,
    onDevtoolsUnlocked: () -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val hasTopBar = LocalSettingsPageHasTopBar.current
    val passSnapshot by SuroPassManager.passState.collectAsState()
    val config = passSnapshot.config

    var devTaps by remember { mutableIntStateOf(0) }
    var showDonateDialog by remember { mutableStateOf(false) }

    val isBeta =
        BuildConfig.APPLICATION_ID.endsWith(".test") ||
            BuildConfig.VERSION_NAME.contains("beta", ignoreCase = true)
    val buildTag = if (BuildConfig.DEBUG) "Debug" else if (isBeta) "Beta" else "Release"
    val abi = remember { Build.SUPPORTED_ABIS.firstOrNull() ?: "universal" }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = miniPlayerInset + 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (!hasTopBar) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onNavigateBack) {
                    Text(text = "Back", color = SuroColors.TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SuroColors.SurfaceRaised,
            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
            modifier =
                Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        devTaps += 1
                        if (devTaps == 7) {
                            devTaps = 0
                            onDevtoolsUnlocked()
                        }
                    },
        ) {
            Image(
                painter = painterResource(id = passIconDrawableRes(SuroCustomizationState.activeIcon)),
                contentDescription = "Suro App Icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Suro",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = SuroColors.TextPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AboutPill(text = "v${BuildConfig.VERSION_NAME}")
                AboutPill(text = buildTag)
                AboutPill(text = abi)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SuroColors.SurfaceRaised.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "DEVELOPER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.Brass,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Anshul Raj",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = SuroColors.TextPrimary,
                    )
                    Text(
                        text = "Creator & Developer · @suro.labs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuroColors.TextSecondary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showDonateDialog = true },
                        modifier = Modifier.weight(1.25f),
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = SuroColors.Brass,
                                contentColor = Color(0xFF14120E),
                            ),
                    ) {
                        Text(text = "Donate Developer", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { uriHandler.openUri("https://instagram.com/suro.labs") }
                        },
                        modifier = Modifier.weight(0.95f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SuroColors.Divider),
                    ) {
                        Text(text = "@suro.labs", color = SuroColors.TextPrimary)
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SuroColors.SurfaceRaised.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.65f)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "ABOUT SURO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.Brass,
                )
                Text(
                    text =
                        "Suro is a crafted, distraction-free music experience built for listeners who care about sound, atmosphere, and thoughtful design. Every detail from adaptive themes and tactile audio to synced lyrics is tuned to keep the focus on your music.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SuroColors.TextSecondary,
                )
            }
        }

        var buddyOn by remember { mutableStateOf(com.metrolist.android.buddy.SuroBuddyEngine.isEnabled(context)) }; Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = SuroColors.SurfaceRaised.copy(alpha = 0.7f), border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.65f))) { Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(text = "Suro Buddy Notifications", style = MaterialTheme.typography.bodyMedium, color = SuroColors.TextPrimary); Switch(checked = buddyOn, onCheckedChange = { buddyOn = it; com.metrolist.android.buddy.SuroBuddyEngine.setEnabled(context, it) }) } }
        Spacer(modifier = Modifier.height(4.dp))
        if (isBeta) { OutlinedButton(onClick = { val s = Uri.encode("Suro Beta v${BuildConfig.VERSION_NAME} Bug Report"); val b = Uri.encode("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}) | App: v${BuildConfig.VERSION_NAME} ($abi) | Issue: "); runCatching { uriHandler.openUri("mailto:arlegend887@gmail.com?subject=$s&body=$b") } }, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f))) { Text(text = "Report Beta Bug", color = SuroColors.GoldLight) } }

        Text(
            text = "Suro is licensed under GPL-3.0",
            style = MaterialTheme.typography.labelMedium,
            color = SuroColors.TextSecondary.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
    }

    if (showDonateDialog) {
        val hasValidUpi =
            config.upiId.isNotBlank() &&
                !config.upiId.equals("surolabs@okaxis", ignoreCase = true)
        val donateQr =
            remember(config.upiId, config.upiPayeeName, hasValidUpi) {
                if (!hasValidUpi) {
                    null
                } else {
                    runCatching {
                        SuroQrGenerator.generateUpiQrBitmap(
                            upiId = config.upiId,
                            payeeName = config.upiPayeeName,
                            amountInr = 0,
                        )
                    }.getOrNull()
                }
            }

        AlertDialog(
            onDismissRequest = { showDonateDialog = false },
            containerColor = SuroColors.Surface,
            title = {
                Text(
                    text = "Support Suro",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.TextPrimary,
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Scan with any UPI app and enter any amount you wish.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SuroColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    if (donateQr != null) {
                        Box(
                            modifier =
                                Modifier
                                    .size(220.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = donateQr.asImageBitmap(),
                                contentDescription = "Donate UPI QR",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Text(
                            text = config.upiId,
                            style = MaterialTheme.typography.labelLarge,
                            color = SuroColors.GoldLight,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        SuroQrGenerator.saveQrBitmapToGallery(
                                            context,
                                            donateQr,
                                            "Suro_Donate_QR_${System.currentTimeMillis() % 10000}.png",
                                        )
                                    }
                                    Toast.makeText(context, "QR saved to Gallery", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SuroColors.Divider),
                            ) {
                                Text(text = "Save QR", color = SuroColors.TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Suro UPI", config.upiId))
                                    Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SuroColors.Divider),
                            ) {
                                Text(text = "Copy UPI", color = SuroColors.TextPrimary)
                            }
                        }
                    } else {
                        Text(
                            text = "UPI details are syncing. Please connect to the internet and try again in a moment.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuroColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            },
            dismissButton = { if (donateQr == null) { TextButton(onClick = { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { SuroPassManager.refresh(context) } } }) { Text(text = "Retry", color = SuroColors.Brass) } } },
            confirmButton = {
                TextButton(onClick = { showDonateDialog = false }) {
                    Text(text = "Close", color = SuroColors.GoldLight)
                }
            },
        )
    }
}

@Composable
private fun AboutPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = SuroColors.SurfaceRaised,
        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = SuroColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
