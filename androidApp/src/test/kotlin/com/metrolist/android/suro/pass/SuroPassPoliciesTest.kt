package com.metrolist.android.suro.pass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuroPassPoliciesTest {
    @Test
    fun utrValidatorAcceptsRealTwelveDigitUtrs() {
        val validUtrs = listOf("435918274610", " 509182736451 ", "718293048192")
        validUtrs.forEach { raw ->
            val result = SuroUtrValidator.validate(raw)
            assertTrue("Expected valid UTR for $raw", result is UtrValidationResult.Valid)
            assertEquals(raw.trim(), (result as UtrValidationResult.Valid).normalized)
        }
    }

    @Test
    fun utrValidatorRejectsNonTwelveDigitAndNonNumericStrings() {
        val badLength = listOf("", "12345", "12345678901", "1234567890123", "43591827461A", "4359-1827-4610")
        badLength.forEach { raw ->
            assertEquals(
                UtrValidationResult.Invalid(UtrRejectionReason.NOT_TWELVE_DIGITS),
                SuroUtrValidator.validate(raw),
            )
        }
    }

    @Test
    fun utrValidatorRejectsAllIdenticalDigits() {
        listOf("000000000000", "111111111111", "999999999999").forEach { raw ->
            assertEquals(
                UtrValidationResult.Invalid(UtrRejectionReason.ALL_IDENTICAL_DIGITS),
                SuroUtrValidator.validate(raw),
            )
        }
    }

    @Test
    fun utrValidatorRejectsAscendingAndDescendingSequentialRuns() {
        listOf("123456789012", "012345678901", "987654321098", "876543210987").forEach { raw ->
            assertEquals(
                UtrValidationResult.Invalid(UtrRejectionReason.SEQUENTIAL_RUN),
                SuroUtrValidator.validate(raw),
            )
        }
    }

    @Test
    fun utrValidatorRejectsTwoDigitAndThreeDigitRepeatingPatterns() {
        listOf("121212121212", "909090909090", "123123123123", "456456456456").forEach { raw ->
            assertEquals(
                UtrValidationResult.Invalid(UtrRejectionReason.REPEATING_PATTERN),
                SuroUtrValidator.validate(raw),
            )
        }
    }

    @Test
    fun trialEligibilityEnforcesOneTimeEmailAndDeviceAntiAbuse() {
        assertEquals(
            TrialEligibility.NOT_SIGNED_IN,
            SuroTrialPolicy.evaluateEligibility(
                isSignedIn = false,
                isAdmin = false,
                currentTier = SuroPassTier.FREE,
                emailTrialClaimed = false,
                deviceTrialClaimed = false,
            ),
        )
        assertEquals(
            TrialEligibility.ALREADY_ACTIVE_OR_ADMIN,
            SuroTrialPolicy.evaluateEligibility(
                isSignedIn = true,
                isAdmin = true,
                currentTier = SuroPassTier.ACTIVE_PASS,
                emailTrialClaimed = false,
                deviceTrialClaimed = false,
            ),
        )
        assertEquals(
            TrialEligibility.EMAIL_ALREADY_CLAIMED,
            SuroTrialPolicy.evaluateEligibility(
                isSignedIn = true,
                isAdmin = false,
                currentTier = SuroPassTier.FREE,
                emailTrialClaimed = true,
                deviceTrialClaimed = false,
            ),
        )
        assertEquals(
            TrialEligibility.DEVICE_ALREADY_CLAIMED,
            SuroTrialPolicy.evaluateEligibility(
                isSignedIn = true,
                isAdmin = false,
                currentTier = SuroPassTier.FREE,
                emailTrialClaimed = false,
                deviceTrialClaimed = true,
            ),
        )
        assertEquals(
            TrialEligibility.ELIGIBLE,
            SuroTrialPolicy.evaluateEligibility(
                isSignedIn = true,
                isAdmin = false,
                currentTier = SuroPassTier.FREE,
                emailTrialClaimed = false,
                deviceTrialClaimed = false,
            ),
        )
        val now = 1_700_000_000_000L
        assertEquals(now + 3L * 24L * 60L * 60L * 1000L, SuroTrialPolicy.computeTrialExpiryMs(now, trialDays = 3))
    }

    @Test
    fun deviceSyncEnforcesTwoFreeDevicesAndAutoEvictsOldest() {
        val config = SuroPassConfig()
        assertEquals(2, SuroDeviceSyncPolicy.maxDevicesForTier(SuroPassTier.FREE, isAdmin = false, config))
        assertEquals(2, SuroDeviceSyncPolicy.maxDevicesForTier(SuroPassTier.TRIAL, isAdmin = false, config))
        assertEquals(3, SuroDeviceSyncPolicy.maxDevicesForTier(SuroPassTier.ACTIVE_PASS, isAdmin = false, config))
        assertEquals(3, SuroDeviceSyncPolicy.maxDevicesForTier(SuroPassTier.FREE, isAdmin = true, config))

        val existing =
            listOf(
                SuroRegisteredDevice(deviceHash = "old_phone", deviceName = "Pixel 6", lastActiveAtMs = 1000L),
                SuroRegisteredDevice(deviceHash = "recent_phone", deviceName = "Pixel 8", lastActiveAtMs = 5000L),
            )
        val incoming = SuroRegisteredDevice(deviceHash = "new_phone", deviceName = "Pixel 9", lastActiveAtMs = 9000L)

        val freePlan = SuroDeviceSyncPolicy.reconcileDevices(existing, incoming, maxAllowed = 2)
        assertEquals(listOf("new_phone", "recent_phone"), freePlan.kept.map { it.deviceHash })
        assertEquals(listOf("old_phone"), freePlan.evicted.map { it.deviceHash })
        assertTrue(freePlan.kept.first().isCurrentDevice)
    }

    @Test
    fun deviceSyncAllowsThreePassDevicesAndEvictsOldestOnFourth() {
        val existing =
            listOf(
                SuroRegisteredDevice(deviceHash = "d1", deviceName = "Phone 1", lastActiveAtMs = 1000L),
                SuroRegisteredDevice(deviceHash = "d2", deviceName = "Phone 2", lastActiveAtMs = 3000L),
                SuroRegisteredDevice(deviceHash = "d3", deviceName = "Phone 3", lastActiveAtMs = 2000L),
            )
        val incoming = SuroRegisteredDevice(deviceHash = "d4", deviceName = "Phone 4", lastActiveAtMs = 9000L)

        val passPlan = SuroDeviceSyncPolicy.reconcileDevices(existing, incoming, maxAllowed = 3)
        assertEquals(listOf("d4", "d2", "d3"), passPlan.kept.map { it.deviceHash })
        assertEquals(listOf("d1"), passPlan.evicted.map { it.deviceHash })

        // Re-signing on an existing device refreshes it in place with zero evictions.
        val refreshPlan =
            SuroDeviceSyncPolicy.reconcileDevices(
                existing,
                SuroRegisteredDevice(deviceHash = "d1", deviceName = "Phone 1", lastActiveAtMs = 10_000L),
                maxAllowed = 3,
            )
        assertEquals(3, refreshPlan.kept.size)
        assertTrue(refreshPlan.evicted.isEmpty())
    }

    @Test
    fun adminEmailAndCooldownAndDeviceHashWorkStrictly() {
        assertTrue(isSuroAdminEmail("arlegend887@gmail.com"))
        assertTrue(isSuroAdminEmail("  ARLEGEND887@GMAIL.COM  "))
        assertFalse(isSuroAdminEmail("arlegend887@yahoo.com"))
        assertFalse(isSuroAdminEmail("fake+arlegend887@gmail.com"))
        assertFalse(isSuroAdminEmail(null))

        val now = 1_700_000_000_000L
        assertEquals(
            OrderSubmissionGate.PENDING_ORDER_EXISTS,
            SuroOrderPolicy.evaluateSubmissionGate(hasPendingOrder = true, cooldownUntilMs = 0L, nowMs = now),
        )
        assertEquals(
            OrderSubmissionGate.COOLDOWN_ACTIVE,
            SuroOrderPolicy.evaluateSubmissionGate(hasPendingOrder = false, cooldownUntilMs = now + 60_000L, nowMs = now),
        )
        assertEquals(
            OrderSubmissionGate.ALLOWED,
            SuroOrderPolicy.evaluateSubmissionGate(hasPendingOrder = false, cooldownUntilMs = now - 1L, nowMs = now),
        )

        val h1 = SuroDeviceFingerprint.hashDeviceId("android-id-123")
        val h2 = SuroDeviceFingerprint.hashDeviceId("android-id-123")
        val h3 = SuroDeviceFingerprint.hashDeviceId("android-id-456")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }
}
