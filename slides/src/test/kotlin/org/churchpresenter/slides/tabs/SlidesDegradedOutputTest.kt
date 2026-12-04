@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.slides.tabs

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.FakeSlidesOutput
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val WAIT_MS = 5_000L
private const val PRESENTATION_ROOT = "presentation_root"

/**
 * What the output is given when a slide cannot be drawn, when a screen shows the presentation only
 * because it is locked to it, and when there is no output at all.
 */
class SlidesDegradedOutputTest {

    /** Slide files that are not pictures, as a half-written or damaged cache would leave them. */
    private fun withDamagedSlides(
        output: FakeSlidesOutput,
        block: ComposeUiTest.(vm: PresentationViewModel) -> Unit,
    ) {
        val dir = Files.createTempDirectory("cp-damaged-slides").toFile()
        val files = (1..3).map { File(dir, "slide-$it.jpg").apply { writeText("not a picture") } }
        try {
            presentationTab(presenterManager = output) { vm, _ ->
                vm.slideFiles.addAll(files)
                waitForIdle()
                block(vm)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a screen locked to the presentation is given the slide, blank when it cannot be read`() {
        val output = FakeSlidesOutput()
        output.setScreenLock(1, Presenting.PRESENTATION)
        withDamagedSlides(output) { vm ->
            waitUntil("the first slide pushed", WAIT_MS) { output.liveSlide.value != null }
            assertNull(output.selectedSlide.value)
            assertNull(output.nextSlide.value)

            vm.selectSlide(1)
            waitUntil("the second slide pushed", WAIT_MS) { output.liveSlide.value?.second == 1 }
            assertNull(output.selectedSlide.value)
        }
    }

    @Test
    fun `going live with a slide that cannot be read still puts the presentation on air`() {
        val output = FakeSlidesOutput()
        withDamagedSlides(output) { _ ->
            onNodeWithTag(PRESENTATION_ROOT).requestFocus()
            onNodeWithTag(PRESENTATION_ROOT).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()

            waitUntil("the slide pushed", WAIT_MS) { output.liveSlide.value != null }
            assertEquals(Presenting.PRESENTATION, output.onAir.value)
            assertNull(output.selectedSlide.value)
        }
    }

    @Test
    fun `a screen locked to the presentation is sent each readable slide and the one after it`() {
        val output = FakeSlidesOutput()
        output.setScreenLock(1, Presenting.PRESENTATION)
        val (dir, files) = fakeSlideFiles(2)
        try {
            presentationTab(presenterManager = output) { vm, _ ->
                vm.slideFiles.addAll(files)
                waitUntil("the first slide and its next", WAIT_MS) { output.nextSlide.value != null }
                assertNotNull(output.selectedSlide.value)

                vm.selectSlide(1)
                waitUntil("nothing after the last slide", WAIT_MS) { output.nextSlide.value == null }
                assertEquals(1, output.liveSlide.value?.second)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `the go live key does nothing with no output to go live on`() {
        picturesTab { vm, reports ->
            onRoot().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(0, vm.selectedImageIndex)
            assertEquals(0, reports.settingsChanges)
        }
        presentationTab { vm, reports ->
            vm.slideFiles.add(File("missing.jpg"))
            waitForIdle()
            onRoot().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(0, vm.selectedSlideIndex)
            assertEquals(0, reports.settingsChanges)
        }
    }
}
