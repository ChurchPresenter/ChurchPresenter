@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter.screenshot

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import org.churchpresenter.media.composables.isVlcAvailable
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.utils.FfmpegBinary
import kotlin.test.Test

class AppPreviewMediaScreenshotTest {

    /**
     * The media tab with a library loaded — deliberately **not** playing anything.
     *
     * This used to double-click the video and then spin for three seconds
     * (`repeat(60) { … Thread.sleep(50) }`) hoping a frame had decoded before the shot. Three
     * things are wrong with that, and the first one bites hardest:
     *
     * - **It crashes the JVM without the pause.** The double-click starts libvlc, and tearing the
     *   composition down while it is still initialising dies in native code —
     *   `SIGBUS … libvlccore.9.dylib vlc_object_hold`, exit 134. The sleep was load-bearing: it was
     *   not waiting for a frame so much as keeping the process alive long enough for VLC to settle.
     *   So the fix is not to shorten the wait, it is not to start playback.
     * - **`Thread.sleep` is forbidden here** — it asserts on timing rather than behaviour, so a
     *   loaded machine captures whatever happens to be on screen.
     * - **It could never have worked on CI**, where no workflow installs VLC. The pause was three
     *   seconds spent waiting for something that cannot happen there.
     *
     * A decoded frame is also the wrong thing to photograph: which frame arrives depends on how
     * fast the machine got there, so every run would differ and the comparison would report a
     * change on every pull request. Worse, it is a state CI can never reach, so the baseline would
     * only ever be reproducible on a developer's machine. The idle tab is identical everywhere,
     * which is what a baseline has to be.
     */
    @Test
    fun `the media tab`() = appPreview("media", Tabs.MEDIA) {
        // Its thumbnails are read off the UI thread; without VLC or ffmpeg there are none to wait for.
        if (isVlcAvailable && FfmpegBinary.isAvailable) {
            listOf("Welcome Loop.mp4", "Baptism Testimony.mp4").forEach { name ->
                waitUntil("$name has its length and picture", 20_000L) {
                    onAllNodes(hasContentDescription(name) and hasText(":", substring = true))
                        .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() && hasPicture(name)
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.hasPicture(name: String): Boolean {
        val pixels = onNodeWithContentDescription(name).captureToImage().toPixelMap()
        // The sky, left of the cross in the middle of the clip.
        return pixels[pixels.width / 8, pixels.height * 2 / 5].luminance() > DARK
    }

    private companion object {
        const val DARK = 0.02f
    }
}
