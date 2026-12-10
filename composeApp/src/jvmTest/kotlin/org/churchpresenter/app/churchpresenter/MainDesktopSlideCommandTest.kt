@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import kotlinx.coroutines.runBlocking
import org.churchpresenter.app.churchpresenter.remote.SlideCommand
import org.churchpresenter.app.churchpresenter.remote.SlideshowSettings
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MainDesktopSlideCommandTest : MainDesktopComposeHarness() {

    @Test
    fun `picture steps show a folder at its picture, step it and play it with their settings`() {
        val flows = Flows()
        val wiring = Wiring()
        val pm = PresenterManager()
        val folder = pictureFolder()
        root(flows = flows, wiring = wiring, presenterManager = pm) {
            fun send(command: SlideCommand) {
                runBlocking { flows.slideCommand.emit(command) }
                waitForIdle()
            }
            send(SlideCommand.ShowFolder(folder.path, "image-2.png"))
            waitUntil(timeoutMillis = 5_000) { pm.selectedImagePath.value?.endsWith("image-2.png") == true }
            send(SlideCommand.ShowFolder(folder.path, "gone.png"))
            send(SlideCommand.ShowPicture(1))
            waitUntil(timeoutMillis = 5_000) { pm.selectedImagePath.value?.endsWith("image-1.png") == true }
            send(SlideCommand.StepPicture(forward = true))
            send(SlideCommand.StepPicture(forward = false))
            send(SlideCommand.PlaySlideshow(SlideshowSettings(true, 3f, 200f, AnimationType.FADE)))
            send(SlideCommand.Slideshow(play = null))
            send(SlideCommand.Slideshow(play = false))
            send(SlideCommand.Slideshow(play = true))
            send(SlideCommand.PlaySlideshow(SlideshowSettings()))
            assertTrue(wiring.settingsChanges.size >= 2, "the slideshow's settings are saved as the tab saves them")
            val saved = wiring.settingsChanges.fold(settings()) { s, change -> change(s) }.pictureSettings
            assertEquals(true, saved.isLooping)
            assertEquals(3f, saved.autoScrollInterval)
            assertEquals(AnimationType.FADE.name, saved.animationType)
        }
    }

    @Test
    fun `an advance steps the pictures on air and hands over to the schedule at either end of the folder`() {
        val flows = Flows()
        val wiring = Wiring()
        val pm = PresenterManager()
        val folder = pictureFolder()
        root(flows = flows, wiring = wiring, presenterManager = pm) {
            fun send(command: SlideCommand) {
                runBlocking { flows.slideCommand.emit(command) }
                waitForIdle()
            }
            send(SlideCommand.ShowFolder(folder.path, "image-1.png"))
            waitUntil(timeoutMillis = 5_000) { pm.selectedImagePath.value?.endsWith("image-1.png") == true }
            send(SlideCommand.Advance(forward = true))
            waitUntil(timeoutMillis = 5_000) { pm.selectedImagePath.value?.endsWith("image-2.png") == true }
            assertTrue(wiring.advancePastEnds.isEmpty(), "a picture was left to step to")
            send(SlideCommand.Advance(forward = true))
            assertEquals(listOf(true), wiring.advancePastEnds, "the last picture is the end of the folder")
            send(SlideCommand.ShowPicture(0))
            waitUntil(timeoutMillis = 5_000) { pm.selectedImagePath.value?.endsWith("image-0.png") == true }
            send(SlideCommand.Advance(forward = false))
            assertEquals(listOf(true, false), wiring.advancePastEnds, "back from the first picture leaves the folder")
            assertTrue(pm.selectedImagePath.value?.endsWith("image-0.png") == true, "it does not wrap to the last")
        }
    }

    @Test
    fun `an advance with a deck or nothing on air steps the deck or goes by the schedule`() {
        val flows = Flows()
        val wiring = Wiring()
        val pm = PresenterManager()
        root(flows = flows, wiring = wiring, presenterManager = pm) {
            fun send(command: SlideCommand) {
                runBlocking { flows.slideCommand.emit(command) }
                waitForIdle()
            }
            send(SlideCommand.Advance(forward = true))
            assertEquals(listOf(true), wiring.advancePastEnds, "nothing of the tabs is on air")
            pm.setPresentingMode(Presenting.PRESENTATION)
            send(SlideCommand.Advance(forward = false))
            send(SlideCommand.Advance(forward = true))
            assertEquals(listOf(true, false, true), wiring.advancePastEnds, "a deck with no slides has no step")
        }
    }

    @Test
    fun `presentation steps play, step, loop and clear the open deck as its controls do`() {
        val flows = Flows()
        val wiring = Wiring()
        root(flows = flows, wiring = wiring) {
            listOf(
                SlideCommand.GoToSlide(0), SlideCommand.StepSlide(forward = true),
                SlideCommand.StepSlide(forward = false),
                SlideCommand.Play(play = true), SlideCommand.Play(play = null), SlideCommand.Play(play = false),
                SlideCommand.PlayDeck(SlideshowSettings(false, 4f, 100f, AnimationType.NONE)),
                SlideCommand.PlayDeck(SlideshowSettings()), SlideCommand.Loop(on = null), SlideCommand.Loop(on = false),
                SlideCommand.ClearPresentation,
            ).forEach { command ->
                runBlocking { flows.slideCommand.emit(command) }
                waitForIdle()
            }
            val saved = wiring.settingsChanges.fold(settings()) { s, change -> change(s) }.presentationSettings
            assertEquals(false, saved.isLooping)
            assertEquals(4f, saved.autoScrollInterval)
            assertEquals(AnimationType.NONE.name, saved.animationType)
        }
    }
}
