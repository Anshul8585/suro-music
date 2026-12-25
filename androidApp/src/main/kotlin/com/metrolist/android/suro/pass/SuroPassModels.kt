package com.metrolist.android.suro.pass

import kotlinx.serialization.Serializable

const val SURO_ADMIN_EMAIL = "arlegend887@gmail.com"
const val SURO_PASS_PREFS_NAME = "suro_pass_cache"
const val SURO_PASS_TRIAL_PREFS_NAME = "suro_pass_trial_guard"

fun isSuroAdminEmail(email: String?): Boolean =
    email?.trim()?.equals(SURO_ADMIN_EMAIL, ignoreCase = true) == true

@Serializable
enum class SuroPassTier {
    FREE,
    TRIAL,
    ACTIVE_PASS,
    EXPIRED,
}

@Serializable
enum class SuroPassPlan(
    val id: String,
    val defaultPriceInr: Int,
    val defaultDays: Int,
) {
    MONTHLY(id = "monthly", defaultPriceInr = 39, defaultDays = 30),
    QUARTERLY(id = "quarterly", defaultPriceInr = 89, defaultDays = 90),
    ;

    fun priceInr(config: SuroPassConfig): Int =
        when (this) {
            MONTHLY -> config.monthlyPriceInr
            QUARTERLY -> config.quarterlyPriceInr
        }

    fun durationDays(config: SuroPassConfig): Int =
        when (this) {
            MONTHLY -> config.monthlyDays
            QUARTERLY -> config.quarterlyDays
        }

    companion object {
        fun fromId(id: String?): SuroPassPlan =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MONTHLY
    }
}

@Serializable
enum class SuroOrderStatus {
    PENDING,
    APPROVED,
    DENIED,
    DENIED_FAKE,
}

@Serializable
data class SuroPassConfig(
    val upiId: String = DEFAULT_UPI_ID,
    val upiPayeeName: String = DEFAULT_UPI_PAYEE_NAME,
    val monthlyPriceInr: Int = DEFAULT_MONTHLY_PRICE_INR,
    val monthlyDays: Int = DEFAULT_MONTHLY_DAYS,
    val quarterlyPriceInr: Int = DEFAULT_QUARTERLY_PRICE_INR,
    val quarterlyDays: Int = DEFAULT_QUARTERLY_DAYS,
    val trialDays: Int = DEFAULT_TRIAL_DAYS,
    val freeMaxDevices: Int = DEFAULT_FREE_MAX_DEVICES,
    val passMaxDevices: Int = DEFAULT_PASS_MAX_DEVICES,
) {
    companion object {
        const val DEFAULT_UPI_ID = "surolabs@okaxis"
        const val DEFAULT_UPI_PAYEE_NAME = "Suro Music"
        const val DEFAULT_MONTHLY_PRICE_INR = 39
        const val DEFAULT_MONTHLY_DAYS = 30
        const val DEFAULT_QUARTERLY_PRICE_INR = 89
        const val DEFAULT_QUARTERLY_DAYS = 90
        const val DEFAULT_TRIAL_DAYS = 3
        const val DEFAULT_FREE_MAX_DEVICES = 2
        const val DEFAULT_PASS_MAX_DEVICES = 3
    }
}

@Serializable
data class SuroPassOrder(
    val orderId: String = "",
    val uid: String = "",
    val email: String = "",
    val planId: String = SuroPassPlan.MONTHLY.id,
    val amountInr: Int = SuroPassConfig.DEFAULT_MONTHLY_PRICE_INR,
    val durationDays: Int = SuroPassConfig.DEFAULT_MONTHLY_DAYS,
    val utr: String = "",
    val status: SuroOrderStatus = SuroOrderStatus.PENDING,
    val createdAtMs: Long = 0L,
    val reviewedAtMs: Long = 0L,
    val reviewedBy: String = "",
    val denialReason: String = "",
)

@Serializable
data class SuroRegisteredDevice(
    val deviceHash: String = "",
    val deviceName: String = "",
    val lastActiveAtMs: Long = 0L,
    val isCurrentDevice: Boolean = false,
)

@Serializable
data class SuroPassSnapshot(
    val uid: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val tier: SuroPassTier = SuroPassTier.FREE,
    val expiryTimestampMs: Long = 0L,
    val daysLeft: Int = 0,
    val trialClaimed: Boolean = false,
    val activeDevicesCount: Int = 0,
    val maxDevices: Int = SuroPassConfig.DEFAULT_FREE_MAX_DEVICES,
    val devices: List<SuroRegisteredDevice> = emptyList(),
    val pendingOrder: SuroPassOrder? = null,
    val lastDeniedOrderMessage: String? = null,
    val cooldownUntilMs: Long = 0L,
    val config: SuroPassConfig = SuroPassConfig(),
    val isAdmin: Boolean = false,
    val isLifetimePass: Boolean = false,
    val memberNumber: Int = 0,
    val streakMonths: Int = 0,
    val isFromCache: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
) {
    val isSignedIn: Boolean get() = !uid.isNullOrBlank()
    val hasPassAccess: Boolean
        get() = isAdmin || isLifetimePass || tier == SuroPassTier.TRIAL || tier == SuroPassTier.ACTIVE_PASS
    val ogBadgeText: String?
        get() {
            if (memberNumber <= 0) return null
            val num = memberNumber.toString().padStart(3, '0')
            return if (streakMonths > 0) {
                "PASS #$num • $streakMonths MO STREAK"
            } else {
                "PASS #$num"
            }
        }

    fun isInCooldown(nowMs: Long = System.currentTimeMillis()): Boolean = cooldownUntilMs > nowMs
}

sealed interface SuroAuthResult {
    data class Success(
        val uid: String,
        val email: String?,
        val displayName: String?,
    ) : SuroAuthResult

    data object Cancelled : SuroAuthResult

    data class Unavailable(
        val message: String,
    ) : SuroAuthResult

    data class Failure(
        val message: String,
    ) : SuroAuthResult
}

sealed interface SuroTrialResult {
    data class Activated(
        val expiresAtMs: Long,
    ) : SuroTrialResult

    data class NotEligible(
        val reason: TrialEligibility,
    ) : SuroTrialResult

    data class Failure(
        val message: String,
    ) : SuroTrialResult
}

sealed interface SuroOrderSubmitResult {
    data class Submitted(
        val order: SuroPassOrder,
    ) : SuroOrderSubmitResult

    data class InvalidUtr(
        val reason: UtrRejectionReason,
    ) : SuroOrderSubmitResult

    data object PendingOrderExists : SuroOrderSubmitResult

    data class CooldownActive(
        val cooldownUntilMs: Long,
    ) : SuroOrderSubmitResult

    data class Failure(
        val message: String,
    ) : SuroOrderSubmitResult
}

sealed interface SuroPassKeyResult {
    data class Redeemed(
        val durationDays: Int,
        val newExpiryMs: Long,
    ) : SuroPassKeyResult

    data class InvalidKey(
        val message: String,
    ) : SuroPassKeyResult

    data class Failure(
        val message: String,
    ) : SuroPassKeyResult
}
