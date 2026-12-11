package org.churchpresenter.slides

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the soundtrack player reports (#1175): a quiet start, and the track it is on. */
class SoundtrackStatusTest {

    @Test
    fun `a new status is stopped with nothing loaded`() {
        val status = SoundtrackStatus()
        assertTrue(status.tracks.isEmpty())
        assertFalse(status.playing)
        assertFalse(status.fading)
        assertEquals(0, status.positionMs)
        assertEquals(0, status.durationMs)
        assertTrue(status.failedTracks.isEmpty())
        assertNull(status.currentTrack)
    }

    @Test
    fun `the current track is the one at the index, or none past the end`() {
        val status = SoundtrackStatus(tracks = listOf("a.mp3", "b.mp3"), trackIndex = 1, playing = true)
        assertEquals("b.mp3", status.currentTrack)
        assertNull(status.copy(trackIndex = 2).currentTrack)
        assertEquals(status, status.copy())
    }
}
