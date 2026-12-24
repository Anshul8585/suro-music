package com.metrolist.android.suro.pass

import com.metrolist.shared.ui.theme.SuroDayNightSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuroDayNightScheduleTest {
    @Test
    fun `overnight schedule detects day and night hours accurately`() {
        val schedule =
            SuroDayNightSchedule(
                enabled = true,
                dayPresetId = "preset_kyoto_espresso",
                nightPresetId = "preset_raat_resham",
                dayStartHour = 6,
                nightStartHour = 20,
            )

        assertTrue(schedule.isNightHour(20))
        assertTrue(schedule.isNightHour(23))
        assertTrue(schedule.isNightHour(0))
        assertTrue(schedule.isNightHour(5))
        assertFalse(schedule.isNightHour(6))
        assertFalse(schedule.isNightHour(12))
        assertFalse(schedule.isNightHour(19))

        assertEquals("preset_raat_resham", schedule.activePresetIdForHour(22))
        assertEquals("preset_kyoto_espresso", schedule.activePresetIdForHour(10))
    }

    @Test
    fun `ogBadgeText formats member number and renewal streak cleanly`() {
        val noMember = SuroPassSnapshot(tier = SuroPassTier.FREE, memberNumber = 0, streakMonths = 0)
        assertNull(noMember.ogBadgeText)

        val singleMonth = SuroPassSnapshot(tier = SuroPassTier.ACTIVE_PASS, memberNumber = 7, streakMonths = 1)
        assertEquals("PASS #007 • 1 MO STREAK", singleMonth.ogBadgeText)

        val multiMonth = SuroPassSnapshot(tier = SuroPassTier.ACTIVE_PASS, memberNumber = 142, streakMonths = 4)
        assertEquals("PASS #142 • 4 MO STREAK", multiMonth.ogBadgeText)

        val memberWithoutStreak = SuroPassSnapshot(tier = SuroPassTier.ACTIVE_PASS, memberNumber = 18, streakMonths = 0)
        assertEquals("PASS #018", memberWithoutStreak.ogBadgeText)
    }
}
