@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.metrolist.shared.suro
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroHapticStyle
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.SuroThemePalette
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import platform.CoreGraphics.CGAffineTransformMakeScale
import platform.CoreImage.*
import platform.CoreImage.CIContext
import platform.CoreImage.CIFilter
import platform.CoreImage.filterWithName
import platform.Foundation.NSDate
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setValue
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.*
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UIPasteboard
import platform.posix.memcpy
data class IosUpiConfig(val upiId: String = "", val payeeName: String = "Suro Music", val monthlyInr: Int = 39, val quarterlyInr: Int = 89, val trialDays: Int = 3)
object IosSuroPlatform {
    private val defs get() = NSUserDefaults.standardUserDefaults
    private fun nowMs(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
    fun hydrate() {
        SuroCustomizationState.activeTheme = SuroPaidThemes.byId(defs.stringForKey("suro_theme"))
        SuroCustomizationState.activeFont = SuroPassFontId.byId(defs.stringForKey("suro_font"))
        SuroCustomizationState.activeIntro = SuroPassIntroId.byId(defs.stringForKey("suro_intro"))
        SuroCustomizationState.activeIcon = SuroPassIconId.byId(defs.stringForKey("suro_icon"))
        SuroCustomizationState.activeHapticStyle = SuroHapticStyle.byId(defs.stringForKey("suro_haptic"))
        SuroPassGate.updateAccess(defs.doubleForKey("suro_pass_until_ms").toLong() > nowMs()); SuroCustomizationState.activeBadge = com.metrolist.shared.ui.theme.SuroProfileBadgeId.byId(defs.stringForKey("suro_badge")); SuroCustomizationState.brassProfileRingEnabled = defs.boolForKey("suro_brass_ring"); SuroCustomizationState.dayNightSchedule = SuroCustomizationState.dayNightSchedule.copy(enabled = defs.boolForKey("suro_day_night")); registerIosSuroBridge()
    }
    fun saveCustomization(theme: SuroThemePalette, font: SuroPassFontId, intro: SuroPassIntroId, icon: SuroPassIconId, haptic: SuroHapticStyle) {
        defs.setObject(theme.id, forKey = "suro_theme"); defs.setObject(font.id, forKey = "suro_font")
        defs.setObject(intro.id, forKey = "suro_intro"); defs.setObject(icon.id, forKey = "suro_icon"); defs.setObject(haptic.id, forKey = "suro_haptic")
        SuroCustomizationState.activeTheme = theme; SuroCustomizationState.activeFont = font
        SuroCustomizationState.activeIntro = intro; SuroCustomizationState.activeIcon = icon; SuroCustomizationState.activeHapticStyle = haptic
        if (haptic != SuroHapticStyle.OFF) UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium).impactOccurred()
        val altIcon = when (icon) { SuroPassIconId.DEFAULT -> null; else -> "AURUM_DARK" }
        val app = UIApplication.sharedApplication
        app.setAlternateIconName(altIcon, completionHandler = null)
    }
    fun isTrialClaimed(): Boolean = defs.boolForKey("suro_trial_claimed")
    fun claimFreeTrial(days: Int = 3) {
        if (isTrialClaimed()) return
        defs.setBool(true, forKey = "suro_trial_claimed")
        defs.setDouble((nowMs() + days * 86400000L).toDouble(), forKey = "suro_pass_until_ms")
        SuroPassGate.updateAccess(true)
    }
    fun copyText(text: String) { UIPasteboard.generalPasteboard.string = text }
    suspend fun fetchLiveUpiConfig(): IosUpiConfig = runCatching {
        val raw = kotlinx.coroutines.withTimeout(8_000L) { HttpClient().use { it.get("https://firestore.googleapis.com/v1/projects/suro-music-e098a/databases/(default)/documents/suro_config/pass").bodyAsText() } }
        val f = Json.parseToJsonElement(raw).jsonObject["fields"]?.jsonObject ?: return@runCatching IosUpiConfig()
        val upi = f["upiId"]?.jsonObject?.get("stringValue")?.jsonPrimitive?.content.orEmpty()
        val safeUpi = if (upi.equals("surolabs@okaxis", true)) "" else upi
        IosUpiConfig(
            upiId = safeUpi,
            payeeName = f["upiPayeeName"]?.jsonObject?.get("stringValue")?.jsonPrimitive?.content ?: "Suro Music",
            monthlyInr = f["monthlyPriceInr"]?.jsonObject?.get("integerValue")?.jsonPrimitive?.content?.toIntOrNull() ?: 39,
            quarterlyInr = f["quarterlyPriceInr"]?.jsonObject?.get("integerValue")?.jsonPrimitive?.content?.toIntOrNull() ?: 89,
            trialDays = f["trialDays"]?.jsonObject?.get("integerValue")?.jsonPrimitive?.content?.toIntOrNull() ?: 3,
        )
    }.getOrDefault(IosUpiConfig())
    fun generateUpiQrBitmap(upiId: String, payeeName: String, amountInr: Int): ImageBitmap? = runCatching {
        if (upiId.isBlank() || upiId.equals("surolabs@okaxis", true)) return null
        val am = if (amountInr > 0) "&am=$amountInr.00" else ""
        val uri = "upi://pay?pa=$upiId&pn=${payeeName.replace(" ", "%20")}$am&cu=INR"
        val data = NSString.create(string = uri).dataUsingEncoding(NSUTF8StringEncoding) ?: return null
        val filter = CIFilter.filterWithName("CIQRCodeGenerator") ?: return null
        filter.setValue(data, forKey = "inputMessage"); filter.setValue("M", forKey = "inputCorrectionLevel")
        val ci = filter.outputImage?.imageByApplyingTransform(CGAffineTransformMakeScale(12.0, 12.0)) ?: return null
        val cg = CIContext().createCGImage(ci, fromRect = ci.extent) ?: return null
        val png = UIImagePNGRepresentation(UIImage.imageWithCGImage(cg)) ?: return null
        val bytes = ByteArray(png.length.toInt()).apply { usePinned { memcpy(it.addressOf(0), png.bytes, png.length) } }
        org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
}
internal fun registerIosSuroBridge() {
    val defs = NSUserDefaults.standardUserDefaults
    SuroPlatformBridge.onApplyTheme = { id -> val t = SuroPaidThemes.byId(id); defs.setObject(t.id, forKey = "suro_theme"); SuroCustomizationState.activeTheme = t }
    SuroPlatformBridge.onApplyFont = { id -> val f = SuroPassFontId.byId(id); defs.setObject(f.id, forKey = "suro_font"); SuroCustomizationState.activeFont = f }
    SuroPlatformBridge.onApplyIntro = { id -> val i = SuroPassIntroId.byId(id); defs.setObject(i.id, forKey = "suro_intro"); SuroCustomizationState.activeIntro = i }
    SuroPlatformBridge.onApplyIcon = { id -> val ic = SuroPassIconId.byId(id); defs.setObject(ic.id, forKey = "suro_icon"); SuroCustomizationState.activeIcon = ic; val paired = SuroPassIntroId.byId(ic.pairedIntroId); defs.setObject(paired.id, forKey = "suro_intro"); SuroCustomizationState.activeIntro = paired; val alt = if (ic == SuroPassIconId.DEFAULT) null else "AURUM_DARK"; UIApplication.sharedApplication.setAlternateIconName(alt, completionHandler = null) }
    SuroPlatformBridge.onApplyBadge = { id -> val b = com.metrolist.shared.ui.theme.SuroProfileBadgeId.byId(id); defs.setObject(b.id, forKey = "suro_badge"); SuroCustomizationState.activeBadge = b }
    SuroPlatformBridge.onApplyBrassRing = { en -> defs.setBool(en, forKey = "suro_brass_ring"); SuroCustomizationState.brassProfileRingEnabled = en }
    SuroPlatformBridge.onApplyDayNight = { en -> defs.setBool(en, forKey = "suro_day_night"); SuroCustomizationState.dayNightSchedule = SuroCustomizationState.dayNightSchedule.copy(enabled = en) }
    SuroPlatformBridge.onResetDefaults = { IosSuroPlatform.saveCustomization(SuroPaidThemes.ObsidianOlive, SuroPassFontId.MANROPE_DEFAULT, SuroPassIntroId.OBSIDIAN_ORBIT, SuroPassIconId.DEFAULT, SuroHapticStyle.OFF); SuroPlatformBridge.onApplyBadge?.invoke(com.metrolist.shared.ui.theme.SuroProfileBadgeId.NONE.id); SuroPlatformBridge.onApplyBrassRing?.invoke(false); SuroPlatformBridge.onApplyDayNight?.invoke(false) }
}
