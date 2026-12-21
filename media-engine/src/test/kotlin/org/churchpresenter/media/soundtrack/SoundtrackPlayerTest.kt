package org.churchpresenter.media.soundtrack

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventListener
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A deck that records what it was told; [openable] says which paths open. */
private class FakeAudioDeck : AudioDeck {
    val calls = mutableListOf<String>()
    val volumes = mutableListOf<Int>()
    var openable: Set<String> = setOf("a.mp3", "b.mp3", "c.mp3")
    var opened: String? = null
    var released = false
    var device = ""

    override fun open(path: String): Boolean {
        calls += "open $path"
        if (path !in openable) return false
        opened = path
        return true
    }

    override fun play() {
        calls += "play"
    }

    override fun pause() {
        calls += "pause"
    }

    override fun stop() {
        calls += "stop"
    }

    override fun seek(positionMs: Long) {
        calls += "seek $positionMs"
    }

    override fun setVolume(percent: Int) {
        volumes += percent
    }

    override fun setOutputDevice(deviceId: String) {
        device = deviceId
    }

    override var positionMs: Long = 0
    override var lengthMs: Long = 0
    override var onFinished: () -> Unit = {}

    override fun release() {
        released = true
    }
}

/**
 * [SoundtrackPlayer] on a [FakeAudioDeck], both its dispatchers on one test scheduler so every fade
 * step and position poll runs on virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SoundtrackPlayerTest {
    private val scheduler = TestCoroutineScheduler()
    private val dispatcher = StandardTestDispatcher(scheduler)
    private val deck = FakeAudioDeck()
    private var closed = false
    private val player = SoundtrackPlayer(
        deck = deck,
        deckDispatcher = dispatcher,
        mainDispatcher = dispatcher,
        probeSeconds = { if (it == "a.mp3") 225 else null },
        onClose = { closed = true },
    )

    @AfterTest
    fun tearDown() {
        player.close()
        scheduler.runCurrent()
    }

    private fun settle() = scheduler.runCurrent()

    /** Runs past a fade of [ms] and the publish after it. */
    private fun pass(ms: Long) {
        scheduler.advanceTimeBy(ms + 1)
        scheduler.runCurrent()
    }

    private val status get() = player.status.value

    private fun playing(vararg tracks: String, fadeMs: Int = 0) {
        player.load(tracks.toList())
        player.play(fadeMs)
        settle()
    }

    @Test
    fun `play opens the first track and fades in to the volume`() {
        player.setVolume(0.8f)
        playing("a.mp3", "b.mp3", fadeMs = 400)
        assertTrue("open a.mp3" in deck.calls)
        assertTrue("play" in deck.calls)
        assertEquals(0, deck.volumes.last(), "a fade in starts from silence")
        pass(400)
        assertEquals(80, deck.volumes.last())
        assertTrue(status.playing)
        assertEquals(listOf("a.mp3", "b.mp3"), status.tracks)
        assertEquals("a.mp3", status.currentTrack)
    }

    @Test
    fun `play with no fade starts at full volume`() {
        playing("a.mp3")
        assertEquals(100, deck.volumes.last())
    }

    @Test
    fun `play with nothing loaded does nothing`() {
        player.play(0)
        player.restart()
        player.nextTrack()
        settle()
        assertTrue(deck.calls.isEmpty())
        assertFalse(status.playing)
    }

    @Test
    fun `pause fades out, then pauses`() {
        playing("a.mp3")
        player.pause(200)
        settle()
        assertTrue(status.fading)
        pass(200)
        assertEquals("pause", deck.calls.last())
        assertFalse(status.playing)
        assertFalse(status.fading)
        assertEquals(0, deck.volumes.last(), "faded to silence before the pause")
    }

    @Test
    fun `pause when not playing does nothing`() {
        player.load(listOf("a.mp3"))
        player.pause(0)
        settle()
        assertFalse("pause" in deck.calls)
    }

    @Test
    fun `play during a fade out cancels it and plays on`() {
        playing("a.mp3")
        player.pause(400)
        scheduler.advanceTimeBy(100)
        player.play(0)
        pass(400)
        assertFalse("pause" in deck.calls)
        assertTrue(status.playing)
        assertFalse(status.fading)
    }

    @Test
    fun `stop while playing fades, then goes back to the first track`() {
        playing("a.mp3", "b.mp3")
        player.nextTrack()
        settle()
        assertEquals(1, status.trackIndex)
        player.stop(200)
        pass(200)
        assertEquals("stop", deck.calls.last())
        assertFalse(status.playing)
        assertEquals(0, status.trackIndex)
    }

    @Test
    fun `stop when not playing halts at once`() {
        player.load(listOf("a.mp3"))
        player.stop(2000)
        settle()
        assertEquals("stop", deck.calls.last())
        assertFalse(status.fading)
    }

    @Test
    fun `a track that ends moves to the next, and wraps round with loop on`() {
        playing("a.mp3", "b.mp3")
        deck.onFinished()
        settle()
        assertEquals("b.mp3", status.currentTrack)
        deck.onFinished()
        settle()
        assertEquals("a.mp3", status.currentTrack)
        assertTrue(status.playing)
    }

    @Test
    fun `with loop off the last track's end stops the list`() {
        player.setLoop(false)
        playing("a.mp3")
        deck.onFinished()
        settle()
        assertFalse(status.playing)
        assertEquals("stop", deck.calls.last())
    }

    @Test
    fun `an end that arrives after a pause is ignored`() {
        playing("a.mp3", "b.mp3")
        player.pause(0)
        pass(0)
        deck.onFinished()
        settle()
        assertEquals("a.mp3", status.currentTrack)
    }

    @Test
    fun `a track that will not open is passed over and named`() {
        deck.openable = setOf("b.mp3")
        playing("a.mp3", "b.mp3")
        assertEquals("b.mp3", status.currentTrack)
        assertEquals(setOf("a.mp3"), status.failedTracks)
    }

    @Test
    fun `when no track opens it says so and stays silent`() {
        deck.openable = emptySet()
        playing("a.mp3", "b.mp3")
        assertFalse(status.playing)
        assertFalse("play" in deck.calls)
        assertEquals(setOf("a.mp3", "b.mp3"), status.failedTracks)
    }

    @Test
    fun `when the next track will not open at a track's end the list stops`() {
        playing("a.mp3", "b.mp3")
        deck.openable = emptySet()
        deck.onFinished()
        settle()
        assertFalse(status.playing)
    }

    @Test
    fun `loading a list that still holds the playing track keeps playing it`() {
        playing("a.mp3", "b.mp3")
        player.load(listOf("c.mp3", "a.mp3"))
        settle()
        assertEquals(1, status.trackIndex)
        assertTrue(status.playing)
    }

    @Test
    fun `loading a list without the playing track stops`() {
        playing("a.mp3")
        player.load(listOf("b.mp3"))
        settle()
        assertFalse(status.playing)
        assertEquals("b.mp3", status.currentTrack)
    }

    @Test
    fun `restart goes back to the first track and plays on`() {
        playing("a.mp3", "b.mp3")
        player.nextTrack()
        player.restart()
        settle()
        assertEquals(0, status.trackIndex)
        assertEquals(listOf("open a.mp3", "play"), deck.calls.takeLast(2))
    }

    @Test
    fun `restart while stopped goes back without playing`() {
        player.load(listOf("a.mp3", "b.mp3"))
        player.nextTrack()
        player.restart()
        settle()
        assertEquals(0, status.trackIndex)
        assertFalse("play" in deck.calls)
    }

    @Test
    fun `restart or next track with no track that opens stays put`() {
        playing("a.mp3", "b.mp3")
        deck.openable = emptySet()
        val plays = deck.calls.count { it == "play" }
        player.restart()
        player.nextTrack()
        settle()
        assertEquals(plays, deck.calls.count { it == "play" })
    }

    @Test
    fun `next track while stopped opens it without playing`() {
        player.load(listOf("a.mp3", "b.mp3"))
        player.nextTrack()
        settle()
        assertEquals("b.mp3", status.currentTrack)
        assertFalse("play" in deck.calls)
    }

    @Test
    fun `seek moves an open track and shows the new position`() {
        player.load(listOf("a.mp3"))
        player.seek(5_000)
        settle()
        assertFalse(deck.calls.any { it.startsWith("seek") })
        playing("a.mp3")
        player.seek(5_000)
        settle()
        assertEquals("seek 5000", deck.calls.last())
        assertEquals(5_000, status.positionMs)
    }

    @Test
    fun `while playing the position and length are read`() {
        playing("a.mp3")
        deck.positionMs = 1_500
        deck.lengthMs = 225_000
        pass(POSITION_POLL_MS)
        assertEquals(1_500, status.positionMs)
        assertEquals(225_000, status.durationMs)
    }

    @Test
    fun `muting silences and unmuting restores the volume`() {
        player.setVolume(0.5f)
        playing("a.mp3")
        player.setMuted(true)
        settle()
        assertEquals(0, deck.volumes.last())
        player.setMuted(false)
        settle()
        assertEquals(50, deck.volumes.last())
        player.setVolume(2f)
        settle()
        assertEquals(100, deck.volumes.last())
    }

    @Test
    fun `track lengths come from the probe`() {
        assertEquals(225, player.trackSeconds("a.mp3"))
        assertNull(player.trackSeconds("b.mp3"))
    }

    @Test
    fun `the output device is passed to the deck`() {
        player.setOutputDevice("hdmi")
        settle()
        assertEquals("hdmi", deck.device)
    }

    @Test
    fun `close releases the deck`() {
        player.close()
        settle()
        assertTrue(deck.released)
        assertTrue(closed)
    }
}

/**
 * The VLC deck. Without a player every call is safe; with one, each call reaches it. A real libVLC
 * player cannot be made on a machine without VLC, so a relaxed mock stands in for it, and what it
 * was told is asserted along with what the deck answers.
 */
class VlcAudioDeckTest {
    private val dir = Files.createTempDirectory("cp-deck").toFile()
    private val song = File(dir, "song.mp3").apply { writeText("audio") }.absolutePath

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun `with no player every call is a no-op`() {
        val deck = VlcAudioDeck { null }
        assertFalse(deck.open(File(dir, "none.mp3").absolutePath), "a missing file never opens")
        assertFalse(deck.open(song), "no player, nothing opens")
        deck.play()
        deck.pause()
        deck.seek(10)
        deck.setVolume(50)
        deck.setOutputDevice("")
        deck.setOutputDevice("hdmi")
        deck.stop()
        assertEquals(0, deck.positionMs)
        assertEquals(0, deck.lengthMs)
        deck.release()
    }

    @Test
    fun `with a player each call reaches it, and its end is reported`() {
        val mp = mockk<MediaPlayer>(relaxed = true)
        val listener = slot<MediaPlayerEventListener>()
        every { mp.events().addMediaPlayerEventListener(capture(listener)) } returns Unit
        every { mp.media().prepare(song) } returns true
        every { mp.status().time() } returns 4_000
        every { mp.status().length() } returns -1
        var made = 0
        val deck = VlcAudioDeck {
            made++
            mp
        }
        deck.setOutputDevice("hdmi")
        var ended = 0
        deck.onFinished = { ended++ }

        assertTrue(deck.open(song))
        assertTrue(deck.open(song))
        assertEquals(1, made, "one player, made on the first open")
        deck.play()
        deck.pause()
        deck.seek(1_500)
        deck.setVolume(70)
        deck.setOutputDevice("speakers")
        deck.stop()
        assertEquals(4_000, deck.positionMs)
        assertEquals(0, deck.lengthMs, "an unknown length reads as 0")
        listener.captured.finished(mp)
        listener.captured.error(mp)
        assertEquals(2, ended)
        verify {
            mp.audio().setOutputDevice(null, "hdmi")
            mp.controls().play()
            mp.controls().setPause(true)
            mp.controls().setTime(1_500)
            mp.audio().setVolume(70)
            mp.audio().setOutputDevice(null, "speakers")
            mp.controls().stop()
        }
        deck.release()
        verify { mp.release() }
        assertEquals(0, deck.positionMs, "released: no player")
    }

    @Test
    fun `the app's deck and player can be made and closed`() {
        val deck = VlcAudioDeck()
        assertFalse(deck.open(File(dir, "none.mp3").absolutePath))
        // With VLC this makes a real player and opens the (not really audio) file; without, nothing opens.
        deck.open(song)
        deck.release()
        SoundtrackPlayer.create().close()
    }
}
