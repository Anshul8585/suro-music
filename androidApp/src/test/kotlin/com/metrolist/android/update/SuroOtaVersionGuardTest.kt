package com.metrolist.android.update

import com.metrolist.shared.update.ReleaseVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuroOtaVersionGuardTest {

    @Test
    fun stableBeatsPreReleaseOfSameVersion() {
        val cmp = ReleaseVersion.compare("14.2.3", "14.2.3-beta1") ?: 0
        assertTrue("Stable 14.2.3 must be newer than 14.2.3-beta1", cmp > 0)
    }

    @Test
    fun newerBetaBeatsOlderBeta() {
        val cmp = ReleaseVersion.compare("14.2.3-beta2", "14.2.3-beta1") ?: 0
        assertTrue("14.2.3-beta2 must be newer than 14.2.3-beta1", cmp > 0)
    }

    @Test
    fun numericSemverBeatsLexicographicalOrder() {
        val cmp = ReleaseVersion.compare("14.2.10", "14.2.3") ?: 0
        assertTrue("14.2.10 must be newer than 14.2.3", cmp > 0)
    }

    @Test
    fun identicalVersionsPreventInfiniteUpdateLoop() {
        assertEquals(0, ReleaseVersion.compare("14.2.3", "14.2.3") ?: -1)
        assertEquals(0, ReleaseVersion.compare("14.2.3-beta2", "14.2.3-beta2") ?: -1)
    }

    @Test
    fun channelStabilityDetectionIsAccurate() {
        assertTrue(ReleaseVersion.parse("v14.2.3")?.isStable == true)
        assertFalse(ReleaseVersion.parse("v14.2.3-beta2")?.isStable == true)
        assertTrue(ReleaseVersion.hasPreReleaseTagMarker("v14.2.3-beta2"))
    }
}
