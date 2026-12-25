package com.metrolist.android.suro.pass

import java.security.MessageDigest
import kotlin.math.ceil

enum class UtrRejectionReason {
    NOT_TWELVE_DIGITS,
    ALL_IDENTICAL_DIGITS,
    SEQUENTIAL_RUN,
    REPEATING_PATTERN,
}

sealed interface UtrValidationResult {
    data class Valid(
        val normalized: String,
    ) : UtrValidationResult

    data class Invalid(
        val reason: UtrRejectionReason,
    ) : UtrValidationResult
}

object SuroUtrValidator {
    private val twelveDigitsPattern = Regex("^[0-9]{12}$")

    fun validate(rawInput: String): UtrValidationResult {
        val normalized = rawInput.trim()
        if (!twelveDigitsPattern.matches(normalized)) {
            return UtrValidationResult.Invalid(UtrRejectionReason.NOT_TWELVE_DIGITS)
        }
        if (normalized.all { it == normalized[0] }) {
            return UtrValidationResult.Invalid(UtrRejectionReason.ALL_IDENTICAL_DIGITS)
        }
        if (isSequentialRun(normalized)) {
            return UtrValidationResult.Invalid(UtrRejectionReason.SEQUENTIAL_RUN)
        }
        if (isRepeatingPattern(normalized, period = 2) || isRepeatingPattern(normalized, period = 3)) {
            return UtrValidationResult.Invalid(UtrRejectionReason.REPEATING_PATTERN)
        }
        return UtrValidationResult.Valid(normalized)
    }

    private fun isSequentialRun(digits: String): Boolean {
        val values = digits.map { it - '0' }
        val ascending = (0 until values.lastIndex).all { i -> (values[i] + 1) % 10 == values[i + 1] }
        val descending = (0 until values.lastIndex).all { i -> (values[i] + 9) % 10 == values[i + 1] }
        return ascending || descending
    }

    private fun isRepeatingPattern(
        digits: String,
        period: Int,
    ): Boolean {
        val unit = digits.substring(0, period)
        return unit.repeat(digits.length / period) == digits
    }
}

enum class TrialEligibility {
    ELIGIBLE,
    NOT_SIGNED_IN,
    ALREADY_ACTIVE_OR_ADMIN,
    EMAIL_ALREADY_CLAIMED,
    DEVICE_ALREADY_CLAIMED,
}

object SuroTrialPolicy {
    const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000L

    fun evaluateEligibility(
        isSignedIn: Boolean,
        isAdmin: Boolean,
        currentTier: SuroPassTier,
        emailTrialClaimed: Boolean,
        deviceTrialClaimed: Boolean,
    ): TrialEligibility =
        when {
            !isSignedIn -> TrialEligibility.NOT_SIGNED_IN
            isAdmin || currentTier == SuroPassTier.ACTIVE_PASS || currentTier == SuroPassTier.TRIAL -> {
                TrialEligibility.ALREADY_ACTIVE_OR_ADMIN
            }
            emailTrialClaimed -> TrialEligibility.EMAIL_ALREADY_CLAIMED
            deviceTrialClaimed -> TrialEligibility.DEVICE_ALREADY_CLAIMED
            else -> TrialEligibility.ELIGIBLE
        }

    fun computeTrialExpiryMs(
        nowMs: Long,
        trialDays: Int = SuroPassConfig.DEFAULT_TRIAL_DAYS,
    ): Long = nowMs + trialDays.coerceAtLeast(1) * MILLIS_PER_DAY
}

data class DeviceSyncPlan(
    val kept: List<SuroRegisteredDevice>,
    val evicted: List<SuroRegisteredDevice>,
    val maxAllowed: Int,
)

object SuroDeviceSyncPolicy {
    fun maxDevicesForTier(
        tier: SuroPassTier,
        isAdmin: Boolean,
        config: SuroPassConfig = SuroPassConfig(),
    ): Int =
        if (isAdmin || tier == SuroPassTier.ACTIVE_PASS) {
            config.passMaxDevices.coerceAtLeast(1)
        } else {
            config.freeMaxDevices.coerceAtLeast(1)
        }

    /**
     * Upserts [incoming] and automatically evicts the oldest inactive device(s)
     * whenever the active count exceeds [maxAllowed], never locking out the new phone.
     */
    fun reconcileDevices(
        existing: List<SuroRegisteredDevice>,
        incoming: SuroRegisteredDevice,
        maxAllowed: Int,
    ): DeviceSyncPlan {
        val limit = maxAllowed.coerceAtLeast(1)
        val others =
            existing
                .filterNot { it.deviceHash == incoming.deviceHash }
                .map { it.copy(isCurrentDevice = false) }
                .sortedWith(
                    compareByDescending<SuroRegisteredDevice> { it.lastActiveAtMs }
                        .thenBy { it.deviceHash },
                )
        val current = incoming.copy(isCurrentDevice = true)
        val allowedOthersCount = (limit - 1).coerceAtLeast(0)
        val keptOthers = others.take(allowedOthersCount)
        val evicted = others.drop(allowedOthersCount)
        return DeviceSyncPlan(
            kept = listOf(current) + keptOthers,
            evicted = evicted,
            maxAllowed = limit,
        )
    }
}

enum class OrderSubmissionGate {
    ALLOWED,
    PENDING_ORDER_EXISTS,
    COOLDOWN_ACTIVE,
}

object SuroOrderPolicy {
    const val FAKE_UTR_COOLDOWN_MILLIS = 24L * 60 * 60 * 1000L

    fun evaluateSubmissionGate(
        hasPendingOrder: Boolean,
        cooldownUntilMs: Long,
        nowMs: Long,
    ): OrderSubmissionGate =
        when {
            hasPendingOrder -> OrderSubmissionGate.PENDING_ORDER_EXISTS
            cooldownUntilMs > nowMs -> OrderSubmissionGate.COOLDOWN_ACTIVE
            else -> OrderSubmissionGate.ALLOWED
        }
}

object SuroTierResolver {
    fun resolveTierAndExpiry(
        isSignedIn: Boolean,
        isAdmin: Boolean,
        passExpiresAtMs: Long,
        trialExpiresAtMs: Long,
        trialClaimed: Boolean,
        nowMs: Long,
    ): Pair<SuroPassTier, Long> {
        if (!isSignedIn) return SuroPassTier.FREE to 0L
        if (isAdmin) return SuroPassTier.ACTIVE_PASS to maxOf(passExpiresAtMs, 0L)
        if (passExpiresAtMs > nowMs) return SuroPassTier.ACTIVE_PASS to passExpiresAtMs
        if (trialExpiresAtMs > nowMs) return SuroPassTier.TRIAL to trialExpiresAtMs
        if (passExpiresAtMs > 0L || (trialClaimed && trialExpiresAtMs > 0L)) {
            return SuroPassTier.EXPIRED to maxOf(passExpiresAtMs, trialExpiresAtMs)
        }
        return SuroPassTier.FREE to 0L
    }

    fun computeDaysLeft(
        expiryMs: Long,
        nowMs: Long,
    ): Int {
        val remainingMs = expiryMs - nowMs
        if (remainingMs <= 0L) return 0
        return ceil(remainingMs.toDouble() / SuroTrialPolicy.MILLIS_PER_DAY.toDouble()).toInt()
    }
}

object SuroDeviceFingerprint {
    private const val DEFAULT_APP_SALT = "suro-music-v14-device-salt"

    fun hashDeviceId(
        rawAndroidId: String,
        appSalt: String = DEFAULT_APP_SALT,
    ): String {
        val normalized = rawAndroidId.trim().ifEmpty { "unknown-device" }
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$normalized:$appSalt".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { byte -> "%02x".format(byte) }
    }
}
