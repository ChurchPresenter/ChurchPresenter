package org.churchpresenter.slides.viewmodel

import kotlinx.coroutines.runBlocking
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import org.churchpresenter.slides.FakeSoundtrackOutput
import org.churchpresenter.slides.SoundtrackStatus
import org.churchpresenter.slides.data.SoundtrackStore
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The slideshow's soundtrack (#1175) as the view model keeps it: the track list and its settings,
 * what reaches the player, what is remembered per folder, and how the audio follows the pictures.
 *
 * Driven through a real [PicturesViewModel] over a folder of real pictures, with a
 * [FakeSoundtrackOutput] for the player and a [SoundtrackStore] in a temp folder.
 */
class PictureSoundtrackTest {
    private val root: File = Files.createTempDirectory("cp-soundtrack-vm").toFile()
    private val pictures = File(root, "pictures").apply {
        mkdirs()
        listOf("1.png", "2.png", "3.png").forEach {
            ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", File(this, it))
        }
    }
    private val a = audio("a.mp3")
    private val b = audio("b.mp3")
    private val c = audio("c.mp3")
    private val gone = File(root, "gone.mp3").absolutePath
    private val storeFile = File(root, "soundtracks.json")
    private val output = FakeSoundtrackOutput(mapOf(a to 30, b to 60, c to 90))
    private val created = mutableListOf<PicturesViewModel>()

    private fun audio(name: String): String = File(root, name).apply { writeText("not really audio") }.absolutePath

    private fun vm(withOutput: Boolean = true, store: SoundtrackStore = SoundtrackStore(storeFile)) =
        PicturesViewModel(
            soundtrackOutput = if (withOutput) output else null,
            soundtrackStore = store,
        ).also { created += it }

    private fun opened(vm: PicturesViewModel = vm()) = vm.apply { runBlocking { openFolder(pictures) } }

    @AfterTest
    fun cleanUp() {
        created.forEach { runCatching { it.dispose() } }
        root.deleteRecursively()
    }

    private fun awaitUntil(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError("timed out waiting for $what")
    }

    // ── The track list ──────────────────────────────────────────────────────────

    @Test
    fun `adding audio makes the soundtrack and hands it to the player`() {
        val vm = opened()
        assertTrue(vm.audioAvailable)
        assertNull(vm.soundtrack)
        vm.addTracks(listOf(a, b, a))
        assertEquals(listOf(a, b), vm.soundtrack?.tracks)
        assertEquals("load $a,$b", output.callsStarting("load").last())
        assertEquals(0.8f, output.lastVolume)
        assertEquals(false, output.lastMuted)
        assertEquals(true, output.lastLoop)
        awaitUntil("both lengths") { vm.audioSeconds == 90 }
        assertEquals(mapOf(a to 30, b to 60), vm.trackSeconds)
    }

    @Test
    fun `the folder remembers its audio and opening it again brings it back`() {
        opened().addTracks(listOf(a))
        awaitUntil("the store to be written") { SoundtrackStore(storeFile).soundtrack(pictures.absolutePath) != null }
        val again = opened(vm())
        assertEquals(listOf(a), again.soundtrack?.tracks)
    }

    @Test
    fun `a schedule row's own audio wins over the folder's`() {
        opened().addTracks(listOf(a))
        awaitUntil("the store to be written") { storeFile.isFile }
        val vm = vm()
        runBlocking { vm.openFolder(pictures, PictureSoundtrack(tracks = listOf(b))) }
        assertEquals(listOf(b), vm.soundtrack?.tracks)
    }

    @Test
    fun `a missing track is named and left out of the length`() {
        val vm = opened()
        vm.addTracks(listOf(a, gone))
        awaitUntil("the missing track") { vm.missingTracks == listOf(gone) }
        awaitUntil("the length") { vm.audioSeconds == 30 }
    }

    @Test
    fun `the length is unknown while a track's is, or with every track missing`() {
        val partial = FakeSoundtrackOutput(mapOf(a to 30))
        val vm = PicturesViewModel(soundtrackOutput = partial, soundtrackStore = SoundtrackStore(storeFile))
            .also { created += it }
            .apply { runBlocking { openFolder(pictures) } }
        vm.addTracks(listOf(a, b))
        awaitUntil("a's length") { vm.trackSeconds[a] == 30 }
        assertNull(vm.audioSeconds)
        vm.replaceTracks(listOf(gone))
        awaitUntil("the missing track") { vm.missingTracks == listOf(gone) }
        assertNull(vm.audioSeconds)
    }

    @Test
    fun `replace, move, relocate and remove change the list`() {
        val vm = opened()
        vm.replaceTracks(listOf(a, b, c))
        vm.moveTrack(2, 0)
        assertEquals(listOf(c, a, b), vm.soundtrack?.tracks)
        vm.moveTrack(0, 0)
        vm.moveTrack(5, 0)
        vm.moveTrack(0, 5)
        assertEquals(listOf(c, a, b), vm.soundtrack?.tracks)
        vm.relocateTrack(a, gone)
        assertEquals(listOf(c, gone, b), vm.soundtrack?.tracks)
        vm.removeTrack(gone)
        assertEquals(listOf(c, b), vm.soundtrack?.tracks)
        vm.removeTrack(c)
        vm.removeTrack(b)
        assertNull(vm.soundtrack, "taking out the last track takes the audio off")
    }

    @Test
    fun `with no soundtrack the list changes and settings do nothing`() {
        val vm = opened()
        vm.removeTrack(a)
        vm.moveTrack(0, 1)
        vm.relocateTrack(a, b)
        vm.setAudioVolume(0.1f)
        vm.toggleAudioMute()
        vm.setAudioFade(100)
        vm.setFitToAudio(true)
        vm.toggleLoopAudio()
        vm.toggleAudioOnly()
        vm.fadeOutAudio()
        vm.isLooping = !vm.isLooping
        assertNull(vm.soundtrack)
        assertTrue(output.callsStarting("play").isEmpty())
    }

    @Test
    fun `the playing track cannot be taken out`() {
        val vm = opened()
        vm.addTracks(listOf(a, b))
        vm.toggleAudioOnly()
        vm.removeTrack(a)
        assertEquals(listOf(a, b), vm.soundtrack?.tracks)
        vm.removeTrack(b)
        assertEquals(listOf(a), vm.soundtrack?.tracks)
    }

    @Test
    fun `remove audio fades it out and forgets it for the folder`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        awaitUntil("the store to be written") { SoundtrackStore(storeFile).soundtrack(pictures.absolutePath) != null }
        vm.removeAudio()
        assertNull(vm.soundtrack)
        assertEquals("stop 2000", output.calls.last())
        awaitUntil("the folder to forget it") { SoundtrackStore(storeFile).soundtrack(pictures.absolutePath) == null }
    }

    // ── Playing ─────────────────────────────────────────────────────────────────

    @Test
    fun `audio only plays and pauses with the fade`() {
        val vm = opened()
        vm.addTracks(listOf(a, b))
        vm.toggleAudioOnly()
        assertEquals("play 2000", output.calls.last())
        assertTrue(vm.soundtrackStatus.playing)
        vm.toggleAudioOnly()
        assertEquals("pause 2000", output.calls.last())
        assertFalse(vm.isPlaying, "the pictures stay as they were")
    }

    @Test
    fun `next track and seek go to the player`() {
        val vm = opened()
        vm.addTracks(listOf(a, b))
        vm.nextTrack()
        vm.seekAudio(1_234)
        assertEquals(listOf("next", "seek 1234"), output.calls.takeLast(2))
    }

    @Test
    fun `volume, mute and fade are kept in range and sent to the player`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        vm.setAudioVolume(1.5f)
        assertEquals(1f, vm.soundtrack?.volume)
        assertEquals(1f, output.lastVolume)
        vm.toggleAudioMute()
        assertEquals(true, vm.soundtrack?.muted)
        assertEquals(true, output.lastMuted)
        vm.setAudioFade(-5)
        assertEquals(0, vm.soundtrack?.fadeMs)
    }

    @Test
    fun `a change while the music plays keeps it playing`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        vm.toggleAudioOnly()
        vm.replaceTracks(listOf(b))
        assertEquals("play 2000", output.calls.last())
        assertTrue(vm.soundtrackStatus.playing)
    }

    @Test
    fun `the audio loops on its own, or with the pictures under Fit to audio`() {
        val vm = opened()
        vm.isLooping = false
        vm.addTracks(listOf(a))
        assertEquals(true, output.lastLoop)
        vm.toggleLoopAudio()
        assertEquals(false, output.lastLoop)
        vm.setFitToAudio(true)
        assertEquals(false, output.lastLoop, "fit follows the pictures' loop, which is off")
        vm.isLooping = true
        assertEquals(true, output.lastLoop)
    }

    @Test
    fun `fit to audio shares the audio over the visible pictures`() {
        val vm = opened()
        vm.autoScrollInterval = 5f
        vm.addTracks(listOf(a, b))
        assertEquals(5f, vm.effectiveInterval)
        vm.setFitToAudio(true)
        awaitUntil("the lengths") { vm.audioSeconds == 90 }
        assertEquals(30f, vm.effectiveInterval)
        vm.toggleHidden(vm.images.first())
        assertEquals(45f, vm.effectiveInterval)
    }

    @Test
    fun `fit to audio with no player or no length keeps the interval`() {
        val noPlayer = opened(vm(withOutput = false))
        noPlayer.autoScrollInterval = 4f
        noPlayer.addTracks(listOf(a))
        noPlayer.setFitToAudio(true)
        assertFalse(noPlayer.audioAvailable)
        assertEquals(4f, noPlayer.effectiveInterval)
        assertEquals(listOf(a), noPlayer.soundtrack?.tracks, "kept, so a row passing through keeps its audio")

        // A store of its own: the first one may still be saving that folder's audio, which this
        // view model would otherwise read back when it opens the folder.
        val unknown = opened(vm(store = SoundtrackStore(File(root, "unknown.json"))))
        unknown.autoScrollInterval = 4f
        unknown.addTracks(listOf(gone))
        unknown.setFitToAudio(true)
        assertEquals(4f, unknown.effectiveInterval)
    }

    @Test
    fun `fading out only stops music that plays`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        vm.fadeOutAudio()
        assertTrue(output.callsStarting("stop").isEmpty())
        vm.toggleAudioOnly()
        vm.fadeOutAudio()
        assertEquals("stop 2000", output.calls.last())
    }

    @Test
    fun `with no player every control keeps the soundtrack and plays nothing`() {
        val vm = opened(vm(withOutput = false))
        vm.isLooping = false
        vm.addTracks(listOf(a, b))
        assertEquals(SoundtrackStatus(), vm.soundtrackStatus)
        vm.toggleAudioOnly()
        vm.nextTrack()
        vm.seekAudio(10)
        vm.setAudioVolume(0.3f)
        vm.toggleAudioMute()
        vm.setAudioFade(500)
        vm.toggleLoopAudio()
        vm.setFitToAudio(true)
        vm.isLooping = true
        vm.fadeOutAudio()
        vm.togglePlayPause()
        repeat(3) { vm.nextImage() }
        vm.togglePlayPause()
        vm.isLooping = false
        vm.togglePlayPause()
        repeat(3) { vm.nextImage() }
        vm.removeAudio()
        assertNull(vm.soundtrack)
        awaitUntil("no lengths without a player") { vm.trackSeconds.isEmpty() }
    }

    @Test
    fun `a change with the folder unset is kept but not remembered`() {
        val vm = vm()
        vm.addTracks(listOf(a))
        assertEquals(listOf(a), vm.soundtrack?.tracks)
        awaitUntil("the length") { vm.audioSeconds == 30 }
        assertFalse(storeFile.exists(), "no folder, nothing to remember it under")
    }

    @Test
    fun `fit to audio with every picture hidden keeps the interval`() {
        val vm = opened()
        vm.autoScrollInterval = 4f
        vm.addTracks(listOf(a))
        vm.setFitToAudio(true)
        awaitUntil("the length") { vm.audioSeconds == 30 }
        vm.images.toList().forEach { vm.toggleHidden(it) }
        assertEquals(4f, vm.effectiveInterval)
    }

    // ── Following the slideshow ─────────────────────────────────────────────────

    @Test
    fun `play and pause on the slideshow play and pause the audio`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        vm.togglePlayPause()
        assertEquals("play 2000", output.calls.last())
        vm.togglePlayPause()
        assertEquals("pause 2000", output.calls.last())
    }

    @Test
    fun `the end of the run stops the audio`() {
        val vm = opened()
        vm.isLooping = false
        vm.addTracks(listOf(a))
        vm.togglePlayPause()
        repeat(3) { vm.nextImage() }
        assertFalse(vm.isPlaying)
        assertEquals("stop 2000", output.calls.last())
    }

    @Test
    fun `with fit to audio a new pass of the pictures starts the audio again`() {
        val vm = opened()
        vm.isLooping = true
        vm.addTracks(listOf(a))
        vm.togglePlayPause()
        repeat(3) { vm.nextImage() }
        assertTrue(output.callsStarting("restart").isEmpty(), "without fit the audio runs on its own")
        vm.setFitToAudio(true)
        repeat(3) { vm.nextImage() }
        assertEquals("restart", output.calls.last())
    }

    @Test
    fun `a cue that starts the slideshow starts the audio`() {
        val vm = vm()
        vm.requestPlayback(plays = 1, folderPath = pictures.absolutePath)
        runBlocking { vm.openFolder(pictures, PictureSoundtrack(tracks = listOf(a))) }
        assertTrue(vm.isPlaying)
        assertEquals("play 2000", output.calls.last())
    }

    @Test
    fun `opening another folder pauses the audio with the slideshow`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        // Opening the folder again reads its audio back from the store, which is written off the thread.
        awaitUntil("the store to be written") { SoundtrackStore(storeFile).soundtrack(pictures.absolutePath) != null }
        vm.togglePlayPause()
        runBlocking { vm.openFolder(pictures) }
        assertFalse(vm.isPlaying)
        assertEquals("pause 2000", output.calls.last())
    }

    @Test
    fun `with no soundtrack the slideshow sends nothing to the player`() {
        val vm = opened()
        vm.isLooping = false
        vm.togglePlayPause()
        repeat(3) { vm.nextImage() }
        vm.togglePlayPause()
        vm.togglePlayPause()
        assertTrue(output.calls.none { it.startsWith("play") || it.startsWith("pause") || it.startsWith("stop") })
    }

    @Test
    fun `a mirrored folder plays no audio`() {
        val vm = opened()
        vm.addTracks(listOf(a))
        vm.loadPictureFromRemote("cp-soundtrack-test", "/primary/pictures", 0) { null }
        assertNull(vm.soundtrack)
        assertEquals("load ", output.callsStarting("load").last())
    }
}
