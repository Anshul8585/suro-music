package music.suro.pass.core

import androidx.compose.runtime.Immutable

/**
 * Single source of truth for Suro Pass pricing, trial durations, and UPI payment links.
 * Every paywall, contextual unlock sheet, and upgrade CTA reads from here so legacy
 * prices never drift out of sync.
 */
enum class SuroPassPlan(
    val id: String,
    val title: String,
    val pressingLabel: String,
    val priceInr: Int,
    val durationDays: Int,
    val badgeText: String? = null
) {
    MONTHLY(
        id = "suro_pass_monthly_39",
        title = "Monthly Pass",
        pressingLabel = "the monthly pressing",
        priceInr = 39,
        durationDays = 30,
        badgeText = null
    ),
    QUARTERLY(
        id = "suro_pass_quarterly_89",
        title = "Quarterly Pass",
        pressingLabel = "the quarterly pressing",
        priceInr = 89,
        durationDays = 90,
        badgeText = "save 24%"
    )
}

@Immutable
object SuroPassPricing {
    const val CURRENCY_SYMBOL: String = "₹"
    @Volatile var MONTHLY_INR: Int = 39
    @Volatile var QUARTERLY_INR: Int = 89
    @Volatile var FREE_TRIAL_DAYS: Int = 3
    const val LIVE_TASTE_SECONDS: Int = 60
    const val LIVE_TASTE_URGENCY_THRESHOLD_SECONDS: Int = 8
    const val MAX_SYNC_DEVICES: Int = 3

    @Volatile var UPI_ID: String = "suromusic@upi"
    @Volatile var UPI_MERCHANT_NAME: String = "Suro Music"
    const val SUPPORT_HANDLE: String = "@suro.labs"
    const val WEBSITE_URL: String = "https://suromusic.vercel.app"

    /** A1–A5 vinyl tracklist shown on Tab 04 (SuroUpgradeSheet). */
    val vinylTracklistPerks: List<Pair<String, String>> = listOf(
        "A1" to "16D and Live Arena audio",
        "A2" to "Vinyl and Cassette stages",
        "A3" to "6 themes and 5 fonts",
        "A4" to "6 cinematic intros with icons",
        "A5" to "Sync across 3 devices"
    )

    /** Tip amounts for Tab 10 (AboutScreen). */
    val tipAmountsInr: List<Int> = listOf(29, 49, 99)

    fun priceFor(plan: SuroPassPlan): Int = if (plan == SuroPassPlan.MONTHLY) MONTHLY_INR else QUARTERLY_INR
    fun syncFromRemote(monthlyInr: Int, quarterlyInr: Int, trialDays: Int, upiId: String, merchantName: String) { MONTHLY_INR = monthlyInr; QUARTERLY_INR = quarterlyInr; FREE_TRIAL_DAYS = trialDays; if (upiId.isNotBlank()) UPI_ID = upiId; if (merchantName.isNotBlank()) UPI_MERCHANT_NAME = merchantName }
    fun formatPrice(amountInr: Int): String = "$CURRENCY_SYMBOL$amountInr"

    fun buildUpiDeepLink(
        plan: SuroPassPlan,
        note: String = "Suro Pass ${plan.title}"
    ): String {
        val encodedName = UPI_MERCHANT_NAME.replace(" ", "%20")
        val encodedNote = note.replace(" ", "%20")
        return "upi://pay?pa=$UPI_ID&pn=$encodedName&am=${priceFor(plan)}&cu=INR&tn=$encodedNote"
    }

    fun buildTipUpiDeepLink(amountInr: Int): String {
        val encodedName = UPI_MERCHANT_NAME.replace(" ", "%20")
        return "upi://pay?pa=$UPI_ID&pn=$encodedName&am=$amountInr&cu=INR&tn=Suro%20Music%20Tip"
    }

    /** Strictly validates 12-digit numeric UTR reference numbers. */
    fun sanitizeUtrInput(raw: String): String = raw.filter { it.isDigit() }.take(12)

    fun isValidUtr(utr: String): Boolean = utr.length == 12 && utr.all { it.isDigit() }
}