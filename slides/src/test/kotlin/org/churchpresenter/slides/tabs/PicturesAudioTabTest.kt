@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.slides.tabs

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.withKeyDown
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.testing.showsContainingText
import org.churchpresenter.slides.FakeSoundtrackOutput
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import java.io.File
import java.nio.file.Files
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.nio.file.Path as NioPath

/**
 * The Pictures tab's audio (#1175): the Add audio button, the strip under the controls with every
 * control on it, the Timing choice, the missing-file band and the two audio keys.
 *
 * The player is a [FakeSoundtrackOutput], so each click is checked by what reached the player and
 * what the strip shows after it. The native file dialog is stood in for as in `SlidesFileChooserTest`.
 */
class PicturesAudioTabTest {

    private class FakeChooser(private val picked: List<String>) : FileChooser() {
        @Volatile
        var answered: Int = 0
            private set

        override suspend fun chooseImpl(
            path: NioPath,
            filters: List<FileNameExtensionFilter>,
            title: String,
            selectDirectory: Boolean,
            multiple: Boolean,
        ): List<NioPath>? = picked.map { Path(it) }.also { answered++ }

        override suspend fun saveImpl(
            location: NioPath,
            suggestedName: String,
            filters: List<FileNameExtensionFilter>,
            title: String,
        ): NioPath? = null
    }

    private val music: File = Files.createTempDirectory("cp-pictures-music").toFile()
    private val a = track("a.mp3")
    private val b = track("b.mp3")
    private val c = track("c.mp3")
    private val output = FakeSoundtrackOutput(mapOf(a to 30, b to 60, c to 90))

    private fun track(name: String) = File(music, name).apply { writeText("audio") }.absolutePath

    @AfterTest
    fun cleanUp() {
        unmockkObject(FileChooser.Companion)
        music.deleteRecursively()
    }

    private fun chooserReturns(vararg picked: String): FakeChooser {
        mockkObject(FileChooser.Companion)
        return FakeChooser(picked.toList()).also { every { FileChooser.platformInstance } returns it }
    }

    private fun ComposeUiTest.awaitAnswered(chooser: FakeChooser, times: Int = 1) =
        waitUntil("the file dialog to answer", TIMEOUT_MS) { chooser.answered == times }

    private fun audioTab(block: ComposeUiTest.(vm: PicturesViewModel) -> Unit) =
        picturesTab(soundtrackOutput = output) { vm, _ -> block(vm) }

    /** A soundtrack of [tracks], its lengths read, the strip drawn. */
    private fun ComposeUiTest.withAudio(vm: PicturesViewModel, vararg tracks: String) {
        vm.addTracks(tracks.toList())
        waitUntil("the lengths to be read", TIMEOUT_MS) { vm.audioSeconds != null }
        waitForIdle()
    }

    private fun ComposeUiTest.click(description: String) {
        onNodeWithContentDescription(description).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.clickText(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    // ── Adding audio ────────────────────────────────────────────────────────────

    @Test
    fun `with no player there is no audio button`() = picturesTab { _, _ ->
        assertFalse(hasPictureButton(ADD_AUDIO))
    }

    @Test
    fun `add audio opens the chooser and draws the strip`() = audioTab { vm ->
        val chooser = chooserReturns(a)
        click(ADD_AUDIO)
        awaitAnswered(chooser)
        waitUntil("the strip", TIMEOUT_MS) { showsContainingText("a.mp3") }
        assertEquals(listOf(a), vm.soundtrack?.tracks)
        assertFalse(hasPictureButton(ADD_AUDIO), "the button gives way to the strip")
        assertTrue(showsContainingText("MP3 · fades in and out over 2 s"))
        assertTrue(showsContainingText("Loops: pictures every"))
        assertTrue(hasPictureButton("Play pictures and audio"))
    }

    // ── The strip ───────────────────────────────────────────────────────────────

    @Test
    fun `audio only plays and pauses`() = audioTab { vm ->
        withAudio(vm, a)
        click("Play audio only")
        assertEquals("play 2000", output.calls.last())
        click("Pause audio only")
        assertEquals("pause 2000", output.calls.last())
    }

    @Test
    fun `mute shows the chip and the line under the name`() = audioTab { vm ->
        withAudio(vm, a)
        click("Mute audio")
        assertEquals(true, output.lastMuted)
        assertTrue(showsContainingText("Muted"))
        assertTrue(showsContainingText("Still playing silently"))
        click("Unmute audio")
        assertEquals(false, output.lastMuted)
    }

    @Test
    fun `loop audio turns off and the summary says so`() = audioTab { vm ->
        vm.isLooping = false
        withAudio(vm, a)
        assertTrue(showsContainingText("Loops: audio on its own, pictures play once"))
        click("Loop audio: on")
        assertEquals(false, output.lastLoop)
        assertTrue(showsContainingText("Loops: off, pictures and audio play once"))
        vm.isLooping = true
        waitForIdle()
        assertTrue(showsContainingText("audio plays once"))
    }

    @Test
    fun `the fade is chosen from the list`() = audioTab { vm ->
        withAudio(vm, a)
        openTile("FADE")
        clickText("5 s")
        assertEquals(5_000, vm.soundtrack?.fadeMs)
    }

    @Test
    fun `the volume slider sets the volume`() = audioTab { vm ->
        withAudio(vm, a)
        onNodeWithContentDescription("Audio volume")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }
        waitForIdle()
        assertEquals(0.4f, output.lastVolume, 0.01f)
    }

    @Test
    fun `the seek bar waits for the track, then seeks`() = audioTab { vm ->
        withAudio(vm, a)
        assertTrue(showsContainingText("0:30"), "the file's length shows before it plays")
        onNodeWithContentDescription("Audio position").assertIsNotEnabled()
        output.state.value = output.state.value.copy(playing = true, durationMs = 30_000, positionMs = 1_000)
        waitForIdle()
        onNodeWithContentDescription("Audio position")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(12f) }
        waitForIdle()
        assertEquals("seek 12000", output.calls.last())
    }

    @Test
    fun `a fade out shows its chip`() = audioTab { vm ->
        withAudio(vm, a)
        output.state.value = output.state.value.copy(playing = true, fading = true)
        waitForIdle()
        assertTrue(showsContainingText("Fading out…"))
        assertTrue(showsContainingText("Stopping"))
        assertTrue(hasPictureButton("Play audio only"), "play during a fade brings the music back")
    }

    @Test
    fun `the menu replaces, adds and removes the audio`() = audioTab { vm ->
        withAudio(vm, a)
        val chooser = chooserReturns(b)
        click("More audio options")
        clickText("Replace audio…")
        awaitAnswered(chooser)
        waitUntil("the replaced track", TIMEOUT_MS) { vm.soundtrack?.tracks == listOf(b) }
        click("More audio options")
        clickText("Add tracks…")
        awaitAnswered(chooser, times = 2)
        waitUntil("the same track, not twice", TIMEOUT_MS) { output.callsStarting("load").size >= 3 }
        assertEquals(listOf(b), vm.soundtrack?.tracks)
        click("More audio options")
        clickText("Remove audio")
        assertNull(vm.soundtrack)
        assertTrue(hasPictureButton(ADD_AUDIO))
    }

    // ── Several tracks ──────────────────────────────────────────────────────────

    @Test
    fun `with several tracks the list opens, and next track moves on`() = audioTab { vm ->
        withAudio(vm, a, b)
        assertTrue(showsContainingText("Track 1 of 2 · 1:30 in all"))
        click("Next track")
        assertEquals("next", output.calls.last())
        clickText("Tracks 2")
        assertTrue(showsContainingText("Now playing"))
        assertTrue(showsContainingText("1:00"))
        clickText("Tracks 2")
        assertFalse(showsContainingText("Now playing"))
    }

    @Test
    fun `a track is taken out from the list, but not the playing one`() = audioTab { vm ->
        withAudio(vm, a, b, c)
        clickText("Tracks 3")
        click("Play audio only")
        onNodeWithContentDescription("Can’t remove the playing track").assertIsNotEnabled()
        click("Remove c.mp3")
        assertEquals(listOf(a, b), vm.soundtrack?.tracks)
    }

    @Test
    fun `add tracks from the list adds to the end`() = audioTab { vm ->
        withAudio(vm, a, b)
        clickText("Tracks 2")
        val chooser = chooserReturns(c)
        onNodeWithText("Add tracks…").performClick()
        awaitAnswered(chooser)
        waitUntil("the added track", TIMEOUT_MS) { vm.soundtrack?.tracks == listOf(a, b, c) }
    }

    @Test
    fun `dragging a track's handle down moves it`() = audioTab { vm ->
        withAudio(vm, a, b)
        clickText("Tracks 2")
        onNodeWithContentDescription("Drag a.mp3 to reorder").performTouchInput {
            // One row and a little: past the touch slop, short of a second row.
            swipeDown(startY = centerY, endY = centerY + 60f)
        }
        waitForIdle()
        assertEquals(listOf(b, a), vm.soundtrack?.tracks)
    }

    // ── Timing ──────────────────────────────────────────────────────────────────

    @Test
    fun `fit to audio spreads the pictures across the audio`() = audioTab { vm ->
        withAudio(vm, a)
        assertTrue(showsContainingText("Audio: 0:30"))
        openTile("TIMING")
        clickText("Fit to audio")
        assertEquals(true, vm.soundtrack?.fitToAudio)
        assertTrue(showsContainingText("pictures across 0:30 (10 s each)"))
        assertTrue(showsContainingText("Loops: pictures and audio restart together"))
        assertTrue(hasPictureButton("Loop audio follows Loop pictures with Fit to audio"))
        vm.isLooping = false
        waitForIdle()
        assertTrue(showsContainingText("Loops: off"))
    }

    @Test
    fun `the summary waits for the audio's length`() = audioTab { vm ->
        vm.addTracks(listOf(File(music, "unreadable.mp3").apply { writeText("x") }.absolutePath))
        waitForIdle()
        assertTrue(showsContainingText("Reading the audio’s length…"))
    }

    // ── A missing file ──────────────────────────────────────────────────────────

    @Test
    fun `a missing file can be found again`() = audioTab { vm ->
        val gone = File(music, "gone.mp3").absolutePath
        vm.addTracks(listOf(gone))
        waitUntil("the band", TIMEOUT_MS) { showsContainingText("Audio file not found: gone.mp3") }
        val chooser = chooserReturns(a)
        clickText("Locate file…")
        awaitAnswered(chooser)
        waitUntil("the found track", TIMEOUT_MS) { vm.soundtrack?.tracks == listOf(a) }
        waitUntil("the band to go", TIMEOUT_MS) { !showsContainingText("Audio file not found") }
    }

    @Test
    fun `a missing file's audio can be removed from the band`() = audioTab { vm ->
        vm.addTracks(listOf(File(music, "gone.mp3").absolutePath))
        waitUntil("the band", TIMEOUT_MS) { showsContainingText("Audio file not found") }
        clickText("Remove audio")
        assertNull(vm.soundtrack)
    }

    // ── Keys ────────────────────────────────────────────────────────────────────

    @Test
    fun `shift space plays the audio only and M mutes it`() = audioTab { vm ->
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Spacebar) } }
        assertTrue(output.callsStarting("play").isEmpty(), "no soundtrack, no audio keys")
        withAudio(vm, a)
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Spacebar) } }
        waitForIdle()
        assertEquals("play 2000", output.calls.last())
        assertFalse(vm.isPlaying, "the pictures stay as they were")
        onRoot().performKeyInput { pressKey(Key.M) }
        waitForIdle()
        assertEquals(true, vm.soundtrack?.muted)
        assertTrue(showsContainingText("mute audio"))
        assertTrue(showsContainingText("audio only"))
    }

    private companion object {
        const val ADD_AUDIO = "Add audio…"
        const val TIMEOUT_MS = 5_000L
    }
}
