package com.metrolist.shared.suro
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.ui.suro.SharedSuroIntroOverlay
import com.metrolist.shared.ui.suro.SharedSuroIntroSession
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroHapticStyle
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIntroId
@Composable
fun IosSuroHost() {
    remember { IosSuroPlatform.hydrate(); true }
    val uriHandler = LocalUriHandler.current
    val hasPass by SuroPassGate.hasPassAccess.collectAsState()
    val showStudio by SuroPassGate.showCustomizeStudio.collectAsState()
    val unlockFeature by SuroPassGate.pendingUnlockFeature.collectAsState()
    var showLaunchIntro by remember { mutableStateOf(!SharedSuroIntroSession.completed) }
    var previewIntroFs by remember { mutableStateOf(null as SuroPassIntroId?) }; val bridgePreview by SuroPlatformBridge.previewIntro.collectAsState()
    var upiCfg by remember { mutableStateOf(IosUpiConfig()) }
    LaunchedEffect(Unit) { upiCfg = IosSuroPlatform.fetchLiveUpiConfig(); SuroLiveConfig.refresh() }
    if (showLaunchIntro || previewIntroFs != null || bridgePreview != null) {
        Box(Modifier.fillMaxSize().zIndex(99f)) {
            SharedSuroIntroOverlay(previewIntro = previewIntroFs ?: bridgePreview, onFinished = { showLaunchIntro = false; previewIntroFs = null; SuroPlatformBridge.clearIntroPreview() })
        }
    }
    if (showStudio) {
        var pTheme by remember { mutableStateOf(SuroCustomizationState.activeTheme) }
        var pFont by remember { mutableStateOf(SuroCustomizationState.activeFont) }
        var pIntro by remember { mutableStateOf(SuroCustomizationState.activeIntro) }
        var pHaptic by remember { mutableStateOf(SuroCustomizationState.activeHapticStyle) }
        val needsPass = pTheme.isPassOnly || pFont.isPassOnly || pIntro.isPassOnly || pHaptic.isPassOnly
        AlertDialog(
            onDismissRequest = { SuroPassGate.closeCustomizeStudio() },
            containerColor = SuroColors.Surface,
            title = { Text("Suro Studio", color = SuroColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("THEMES", color = SuroColors.Brass, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    SuroPaidThemes.allThemes.forEach { t -> IosPickRow(t.displayName, pTheme.id == t.id, t.isPassOnly && !hasPass) { pTheme = t } }
                    Text("FONTS", color = SuroColors.Brass, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    SuroPassFontId.entries.forEach { f -> IosPickRow(f.displayName, pFont == f, f.isPassOnly && !hasPass) { pFont = f } }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("INTROS", color = SuroColors.Brass, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { SuroPassGate.closeCustomizeStudio(); previewIntroFs = pIntro }) { Text("Preview Fullscreen", color = SuroColors.GoldLight) }
                    }
                    SuroPassIntroId.entries.forEach { i -> IosPickRow(i.displayName, pIntro == i, i.isPassOnly && !hasPass) { pIntro = i } }
                    Text("HAPTICS", color = SuroColors.Brass, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    SuroHapticStyle.entries.forEach { h -> IosPickRow(h.displayName, pHaptic == h, h.isPassOnly && !hasPass) { pHaptic = h } }
                }
            },
            confirmButton = {
                Button(colors = ButtonDefaults.buttonColors(containerColor = SuroColors.Brass, contentColor = Color(0xFF14120E)), onClick = {
                    if (needsPass && !hasPass) { SuroPassGate.closeCustomizeStudio(); SuroPassGate.requestUnlock(SuroGatedFeature.PAID_THEMES) }
                    else { IosSuroPlatform.saveCustomization(pTheme, pFont, pIntro, SuroCustomizationState.activeIcon, pHaptic); SuroPassGate.closeCustomizeStudio() }
                }) { Text(if (needsPass && !hasPass) "Unlock Pass" else "Apply Changes") }
            },
            dismissButton = { TextButton(onClick = { SuroPassGate.closeCustomizeStudio() }) { Text("Close", color = SuroColors.TextSecondary) } },
        )
    }
    val feat = unlockFeature
    if (feat != null && !hasPass) {
        var quarterly by remember { mutableStateOf(false) }
        val amt = if (quarterly) upiCfg.quarterlyInr else upiCfg.monthlyInr
        val qr = remember(upiCfg.upiId, upiCfg.payeeName, amt) { IosSuroPlatform.generateUpiQrBitmap(upiCfg.upiId, upiCfg.payeeName, amt) }
        Box(Modifier.fillMaxSize().zIndex(98f).background(Color.Black.copy(alpha = 0.68f)).clickable { SuroPassGate.consumePendingUnlock() }, contentAlignment = Alignment.BottomCenter) {
            Surface(modifier = Modifier.fillMaxWidth().clickable(enabled = false) {}, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = SuroColors.Surface, border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.55f))) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(SuroColors.Brass.copy(alpha = 0.55f)))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("SURO PASS ✦", color = SuroColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(feat.title, color = SuroColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { SuroPassGate.consumePendingUnlock() }) { Text("✕", color = SuroColors.TextSecondary) }
                    }
                    Text(feat.subtitle, color = SuroColors.TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
                    if (!IosSuroPlatform.isTrialClaimed()) {
                        Button(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = SuroColors.Brass, contentColor = Color(0xFF14120E)), onClick = {
                            IosSuroPlatform.claimFreeTrial(upiCfg.trialDays); SuroPassGate.consumePendingUnlock()
                        }) { Text("Start ${upiCfg.trialDays}-Day Free Trial ✦", fontWeight = FontWeight.SemiBold) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { quarterly = false }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (!quarterly) SuroColors.Brass else SuroColors.Divider), modifier = Modifier.weight(1f)) { Text("30d Rs.${upiCfg.monthlyInr}", color = if (!quarterly) SuroColors.GoldLight else SuroColors.TextSecondary) }
                        OutlinedButton(onClick = { quarterly = true }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (quarterly) SuroColors.Brass else SuroColors.Divider), modifier = Modifier.weight(1f)) { Text("90d Rs.${upiCfg.quarterlyInr}", color = if (quarterly) SuroColors.GoldLight else SuroColors.TextSecondary) }
                    }
                    if (qr != null) {
                        Box(Modifier.size(180.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp)) { Image(bitmap = qr, contentDescription = "Suro Pass UPI QR", modifier = Modifier.fillMaxSize()) }
                        Text(upiCfg.upiId, color = SuroColors.GoldLight, style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { IosSuroPlatform.copyText(upiCfg.upiId) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Copy UPI", color = SuroColors.TextPrimary) }
                            OutlinedButton(onClick = { runCatching { uriHandler.openUri("mailto:arlegend887@gmail.com?subject=Suro%20Pass%20iOS%20UTR") } }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Send UTR", color = SuroColors.TextPrimary) }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun IosPickRow(label: String, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), shape = RoundedCornerShape(12.dp), color = if (selected) SuroColors.Brass.copy(alpha = 0.16f) else SuroColors.SurfaceRaised, border = BorderStroke(1.dp, if (selected) SuroColors.Brass else SuroColors.Divider.copy(alpha = 0.6f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = SuroColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(if (selected) "Active" else if (locked) "Pass" else "", color = SuroColors.GoldLight, style = MaterialTheme.typography.labelSmall)
        }
    }
}
