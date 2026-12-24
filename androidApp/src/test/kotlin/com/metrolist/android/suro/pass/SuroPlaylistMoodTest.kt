package com.metrolist.android.suro.pass

import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.ui.player.SuroPlayerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuroPlaylistMoodTest {
    @Test
    fun `playlist mood serializes and deserializes cleanly`() {
        val mood = SuroPlaylistMood(stage = SuroPlayerMode.CASSETTE, audio = Suro4DMode.THEATRE)
        val raw = mood.serialize()
        val parsed = SuroPlaylistMood.deserialize(raw)
        assertEquals(mood, parsed)
        assertNull(SuroPlaylistMood.deserialize("INVALID"))
        assertNull(SuroPlaylistMood.deserialize(null))
    }

    @Test
    fun `receipt formatter formats duration and total listening hours`() {
        assertEquals("3:05", SuroReceiptFormatter.formatDurationLabel(185))
        assertEquals("0:00", SuroReceiptFormatter.formatDurationLabel(-4))
        assertEquals("45m", SuroReceiptFormatter.formatTotalTime(45))
        assertEquals("2h 15m", SuroReceiptFormatter.formatTotalTime(135))
    }
}
