package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.SoundtrackOutput
import org.churchpresenter.slides.SoundtrackStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The picture slideshow's audio as the app runs it (#1175): what going on air fades it out, and the
 * Instance Link follower that never plays it.
 */
class SoundtrackWiringTest {

    @Test
    fun `slide content going live fades the music out`() {
        val pictures = setOf(Presenting.PICTURES)
        SOUNDTRACK_STOPPERS.forEach { mode ->
            assertTrue(soundtrackShouldFade(pictures, pictures + mode), "$mode going live")
        }
    }

    @Test
    fun `an overlay over the pictures leaves the music playing`() {
        val pictures = setOf(Presenting.PICTURES)
        val overlays = Presenting.entries.toSet() - SOUNDTRACK_STOPPERS - Presenting.PICTURES - Presenting.NONE
        overlays.forEach { mode ->
            assertFalse(soundtrackShouldFade(pictures, pictures + mode), "$mode going live")
        }
        assertFalse(soundtrackShouldFade(pictures + Presenting.LYRICS, pictures), "a stopper going off")
    }

    @Test
    fun `the pictures coming off fade the music out`() {
        assertTrue(soundtrackShouldFade(setOf(Presenting.PICTURES), emptySet()))
        assertFalse(soundtrackShouldFade(emptySet(), emptySet()))
    }

    @Test
    fun `a follower passes everything on but play`() {
        val calls = mutableListOf<String>()
        val inner = object : SoundtrackOutput {
            override val status: State<SoundtrackStatus> = mutableStateOf(SoundtrackStatus())
            override fun setVolume(volume: Float) { calls += "volume" }
            override fun setMuted(muted: Boolean) { calls += "muted" }
            override fun setLoop(loop: Boolean) { calls += "loop" }
            override fun trackSeconds(path: String): Int? = 7
            override fun load(tracks: List<String>) { calls += "load" }
            override fun play(fadeMs: Int) { calls += "play" }
            override fun pause(fadeMs: Int) { calls += "pause" }
            override fun stop(fadeMs: Int) { calls += "stop" }
            override fun restart() { calls += "restart" }
            override fun nextTrack() { calls += "next" }
            override fun seek(positionMs: Long) { calls += "seek" }
        }
        var following = true
        val output = FollowerSilentSoundtrack(inner) { following }
        output.load(listOf("a.mp3"))
        output.play(0)
        output.pause(0)
        assertEquals(listOf("load", "pause"), calls)
        assertEquals(7, output.trackSeconds("a.mp3"))
        following = false
        output.play(0)
        assertEquals("play", calls.last())
    }
}
