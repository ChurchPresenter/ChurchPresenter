@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import kotlinx.coroutines.runBlocking
import org.churchpresenter.app.churchpresenter.remote.SlideCommand
import org.churchpresenter.app.churchpresenter.remote.SlideshowSettings
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.liveoutput.PresenterManager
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
