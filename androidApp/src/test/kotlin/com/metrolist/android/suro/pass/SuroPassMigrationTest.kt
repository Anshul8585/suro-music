package com.metrolist.android.suro.pass

import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.ui.player.SuroPlayerMode
import com.metrolist.shared.ui.player.SuroStoryCardStyle
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.SuroProfileBadgeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuroPassMigrationTest {
    @Test
    fun `free upgraded user falls back from Vintage 16D PaidTheme to Modern 4D ObsidianOlive`() {
        val v1419State =
            SuroMigratablePrefs(
                stage = SuroPlayerMode.VINTAGE,
                audioMode = Suro4DMode.THEATRE,
                shareCardStyle = SuroStoryCardStyle.VINYL,
                theme = SuroPaidThemes.RaatResham,
                font = SuroPassFontId.FRAUNCES_MANROPE,
                intro = SuroPassIntroId.RAAT_RESHAM,
                icon = SuroPassIconId.RAAT_RESHAM,
                badge = SuroProfileBadgeId.VINYL,
                brassProfileRing = true,
            )

        val migrated = SuroPassMigrationPolicy.normalize(v1419State, hasPassAccess = false)

        assertEquals(SuroPlayerMode.MODERN, migrated.stage)
        assertEquals(Suro4DMode.STUDIO, migrated.audioMode)
        assertEquals(SuroStoryCardStyle.OBSIDIAN, migrated.shareCardStyle)
        assertEquals(SuroPaidThemes.ObsidianOlive, migrated.theme)
        assertEquals(SuroPassFontId.MANROPE_DEFAULT, migrated.font)
        assertEquals(SuroPassIntroId.OBSIDIAN_ORBIT, migrated.intro)
        assertEquals(SuroPassIconId.DEFAULT, migrated.icon)
        assertEquals(SuroProfileBadgeId.NONE, migrated.badge)
        assertFalse(migrated.brassProfileRing)
    }

    @Test
    fun `free user with Cassette and LIVE falls back to Modern and 4D`() {
        val state =
            SuroMigratablePrefs(
                stage = SuroPlayerMode.CASSETTE,
                audioMode = Suro4DMode.LIVE,
                shareCardStyle = SuroStoryCardStyle.POLAROID,
            )

        val migrated = SuroPassMigrationPolicy.normalize(state, hasPassAccess = false)

        assertEquals(SuroPlayerMode.MODERN, migrated.stage)
        assertEquals(Suro4DMode.STUDIO, migrated.audioMode)
        assertEquals(SuroStoryCardStyle.OBSIDIAN, migrated.shareCardStyle)
    }

    @Test
    fun `free user who chose OFF spatial audio keeps OFF`() {
        val state =
            SuroMigratablePrefs(
                stage = SuroPlayerMode.MODERN,
                audioMode = Suro4DMode.OFF,
                shareCardStyle = SuroStoryCardStyle.OBSIDIAN,
            )

        val migrated = SuroPassMigrationPolicy.normalize(state, hasPassAccess = false)

        assertEquals(Suro4DMode.OFF, migrated.audioMode)
    }

    @Test
    fun `active pass or trial user keeps all Pass preferences untouched`() {
        val passState =
            SuroMigratablePrefs(
                stage = SuroPlayerMode.CASSETTE,
                audioMode = Suro4DMode.THEATRE,
                shareCardStyle = SuroStoryCardStyle.POLAROID,
                theme = SuroPaidThemes.KyotoEspresso,
                font = SuroPassFontId.JAKARTA_WARM,
                intro = SuroPassIntroId.AURUM_NOIR,
                icon = SuroPassIconId.AURUM_NOIR,
                badge = SuroProfileBadgeId.FOUNDER,
                brassProfileRing = true,
            )

        val migrated = SuroPassMigrationPolicy.normalize(passState, hasPassAccess = true)

        assertEquals(passState, migrated)
        assertTrue(migrated.brassProfileRing)
    }
}
