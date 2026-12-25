package com.metrolist.shared.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseVersionTest {
    @Test
    fun comparesStableVersionsCorrectly() {
        assertTrue(ReleaseVersion.compare("14.2.0", "14.1.9")!! > 0)
        assertTrue(ReleaseVersion.compare("14.10.0", "14.2.0")!! > 0)
        assertTrue(ReleaseVersion.compare("14.1.9", "14.2.0")!! < 0)
        assertEquals(0, ReleaseVersion.compare("14.1.9", "14.1.9"))
    }

    @Test
    fun ordersStableAbovePreReleasesAndRanksCandidates() {
        val ordered =
            listOf(
                "14.1.9",
                "14.2.0-alpha.1",
                "14.2.0-beta.1",
                "14.2.0-beta2",
                "14.2.0-rc1",
                "14.2.0-rc2",
                "14.2.0-rc10",
                "14.2.0",
            )
        for (i in 0 until ordered.lastIndex) {
            val lower = ordered[i]
            val higher = ordered[i + 1]
            assertTrue(
                ReleaseVersion.compare(higher, lower)!! > 0,
                "Expected $higher > $lower",
            )
            assertTrue(
                ReleaseVersion.compare(lower, higher)!! < 0,
                "Expected $lower < $higher",
            )
        }
    }

    @Test
    fun normalizesLeadingVPrefixAndPreReleaseForms() {
        assertEquals(0, ReleaseVersion.compare("v14.2.0", "14.2.0"))
        assertEquals(0, ReleaseVersion.compare("V14.2.0-RC1", "14.2.0-rc.1"))
        assertEquals(0, ReleaseVersion.compare(" v14.2.0-rc-2 ", "14.2.0-rc2"))
        assertTrue(ReleaseVersion.compare("v14.2.0-RC2", "v14.2.0-rc1")!! > 0)
    }

    @Test
    fun classifiesStableVsPreReleaseTagsAndRejectsMalformedInputWithoutThrowing() {
        val stable = assertNotNull(ReleaseVersion.parse("v14.2.0"))
        assertTrue(stable.isStable)
        assertFalse(stable.isPreRelease)
        assertFalse(ReleaseVersion.hasPreReleaseTagMarker("v14.2.0"))

        val rc = assertNotNull(ReleaseVersion.parse("v14.2.0-rc1"))
        assertFalse(rc.isStable)
        assertTrue(rc.isPreRelease)
        assertTrue(ReleaseVersion.hasPreReleaseTagMarker("v14.2.0-rc1"))
        assertTrue(ReleaseVersion.hasPreReleaseTagMarker("v14.2.0-BETA.2"))
        assertTrue(ReleaseVersion.hasPreReleaseTagMarker("v14.2.0-alpha1"))

        val nonStableMaintenance = assertNotNull(ReleaseVersion.parse("v14.1.9-stable"))
        assertFalse(nonStableMaintenance.isStable)

        val malformed =
            listOf(
                "",
                "   ",
                "nightly",
                "not-a-version",
                "v14.2",
                "v14.2.x",
                "v14.2.0-",
                "v14.2.0-rc..1",
                "v99999999999999999999.0.0",
            )
        malformed.forEach { raw ->
            assertNull(ReleaseVersion.parse(raw), "Expected null for malformed tag: $raw")
            assertNull(ReleaseVersion.compare(raw, "14.1.9"))
        }
    }
}
