package com.metrolist.android.suro.pass

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuroPassPromptCadenceTest {
    private val baseNowMs = 1_700_000_000_000L

    private fun baseInput(
        tier: SuroPassTier = SuroPassTier.FREE,
        isAdmin: Boolean = false,
        dayOfWeek: Int = Calendar.WEDNESDAY,
        hourOfDay: Int = 9,
        nowMs: Long = baseNowMs,
        lastShownAtMs: Long = 0L,
        isPlaybackActive: Boolean = false,
        isIntroVisible: Boolean = false,
        isOnboardingVisible: Boolean = false,
    ): PromptCadenceInput =
        PromptCadenceInput(
            tier = tier,
            isAdmin = isAdmin,
            dayOfWeek = dayOfWeek,
            hourOfDay = hourOfDay,
            nowMs = nowMs,
            lastShownAtMs = lastShownAtMs,
            isPlaybackActive = isPlaybackActive,
            isIntroVisible = isIntroVisible,
            isOnboardingVisible = isOnboardingVisible,
        )

    @Test
    fun allowsFreeUsersOnWorkingDayMorningsBetweenSevenAndEleven() {
        val workingDays =
            listOf(
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY,
            )
        workingDays.forEach { day ->
            for (hour in 7..10) {
                assertEquals(
                    "Expected ELIGIBLE on day=$day hour=$hour",
                    PromptSuppressionReason.ELIGIBLE,
                    SuroPassPromptCadence.evaluate(baseInput(dayOfWeek = day, hourOfDay = hour)),
                )
            }
        }
    }

    @Test
    fun rejectsWeekendsEvenDuringMorningWindow() {
        listOf(Calendar.SATURDAY, Calendar.SUNDAY).forEach { weekendDay ->
            assertEquals(
                PromptSuppressionReason.WEEKEND,
                SuroPassPromptCadence.evaluate(baseInput(dayOfWeek = weekendDay, hourOfDay = 9)),
            )
        }
    }

    @Test
    fun rejectsOutsideMorningWindowHours() {
        listOf(0, 6, 11, 12, 18, 23).forEach { hour ->
            assertEquals(
                "Expected OUTSIDE_MORNING_WINDOW for hour=$hour",
                PromptSuppressionReason.OUTSIDE_MORNING_WINDOW,
                SuroPassPromptCadence.evaluate(baseInput(hourOfDay = hour)),
            )
        }
    }

    @Test
    fun suppressesDuringActivePlaybackIntroOnboardingAndCooldown() {
        assertEquals(
            PromptSuppressionReason.PLAYBACK_ACTIVE,
            SuroPassPromptCadence.evaluate(baseInput(isPlaybackActive = true)),
        )
        assertEquals(
            PromptSuppressionReason.INTRO_OR_ONBOARDING_VISIBLE,
            SuroPassPromptCadence.evaluate(baseInput(isIntroVisible = true)),
        )
        assertEquals(
            PromptSuppressionReason.INTRO_OR_ONBOARDING_VISIBLE,
            SuroPassPromptCadence.evaluate(baseInput(isOnboardingVisible = true)),
        )
        assertEquals(
            PromptSuppressionReason.COOLDOWN_ACTIVE,
            SuroPassPromptCadence.evaluate(
                baseInput(
                    nowMs = baseNowMs,
                    lastShownAtMs = baseNowMs - (12L * 60 * 60 * 1000L),
                ),
            ),
        )
        assertEquals(
            PromptSuppressionReason.ELIGIBLE,
            SuroPassPromptCadence.evaluate(
                baseInput(
                    nowMs = baseNowMs,
                    lastShownAtMs = baseNowMs - SuroPassPromptCadence.DEFAULT_COOLDOWN_MILLIS,
                ),
            ),
        )
    }

    @Test
    fun suppressesForTrialActivePassExpiredAndAdminUsers() {
        assertEquals(
            PromptSuppressionReason.NOT_FREE_TIER,
            SuroPassPromptCadence.evaluate(baseInput(tier = SuroPassTier.TRIAL)),
        )
        assertEquals(
            PromptSuppressionReason.NOT_FREE_TIER,
            SuroPassPromptCadence.evaluate(baseInput(tier = SuroPassTier.ACTIVE_PASS)),
        )
        assertEquals(
            PromptSuppressionReason.NOT_FREE_TIER,
            SuroPassPromptCadence.evaluate(baseInput(tier = SuroPassTier.FREE, isAdmin = true)),
        )
    }

    @Test
    fun localQrGeneratorProducesValidSquareMatrixWithFinderPatterns() {
        val uri = SuroQrGenerator.buildUpiPaymentUri("surolabs@okaxis", "Suro Music", 39)
        assertTrue(uri.startsWith("upi://pay?pa="))
        assertTrue(uri.contains("am=39"))
        assertTrue(uri.contains("cu=INR"))

        val matrix = SuroQrGenerator.encodeMatrix(uri)
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
        // Top-left 7x7 finder center (3,3) and corners (0,0), (0,6), (6,0), (6,6) must be dark.
        assertTrue(matrix[0][0])
        assertTrue(matrix[3][3])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[6][6])
    }
}
