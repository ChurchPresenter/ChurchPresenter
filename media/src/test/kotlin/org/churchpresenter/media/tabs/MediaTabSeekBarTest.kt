@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.media.tabs

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.settings.utils.Constants
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Media tab's seek bar: clicking or dragging along it moves playback, and the times either side
 * follow it. Positions are asserted as fractions with a tolerance, never as pixels or milliseconds.
 */
class MediaTabSeekBarTest {

    /** A tab with something loaded and a known duration — the only state the bar needs to appear. */
    private fun seekBarTab(durationMs: Long = 200_000L, block: ComposeUiTest.(vm: MediaViewModel) -> Unit) =
        mediaTab { vm, _ ->
            vm.loadMedia("http://example.test/service.mp4", Constants.MEDIA_TYPE_URL)
            vm.position.setDuration(durationMs)
            waitForIdle()
            block(vm)
        }

    private fun ComposeUiTest.seekBar() = onNodeWithContentDescription("Seek media")

    /** Clicks at [fraction] across the track. */
    private fun ComposeUiTest.clickTrackAt(fraction: Float) {
        seekBar().performMouseInput {
            moveTo(Offset(width * fraction, centerY))
            press()
            release()
        }
        waitForIdle()
    }

    private fun assertNear(expectedFraction: Float, position: Long, duration: Long, tolerance: Float = 0.06f) {
        val actual = position.toFloat() / duration
        assertTrue(
            abs(actual - expectedFraction) <= tolerance,
            "expected about ${expectedFraction * 100}% of $duration ms, got $position (${actual * 100}%)",
        )
    }

    // ── Presence ────────────────────────────────────────────────────────────────

    @Test
    fun `the bar appears with the duration only once one is known`() = mediaTab { vm, _ ->
        vm.loadMedia("http://example.test/service.mp4", Constants.MEDIA_TYPE_URL)
        waitForIdle()
        assertTrue(
            onAllNodesWithText("3:20").fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty(),
            "with no duration reported yet there is nothing to seek along",
        )

        vm.position.setDuration(200_000L)
        waitForIdle()
        onNodeWithText("3:20").assertExists()
        onNodeWithText("0:00").assertExists()
    }

    @Test
    fun `the elapsed label follows playback without any interaction`() = seekBarTab { vm ->
        vm.position.setCurrentPosition(65_000L)
        waitForIdle()

        onNodeWithText("1:05").assertExists()
        onNodeWithText("3:20").assertExists()
    }

    @Test
    fun `an hour-long file is labelled in hours at both ends`() = seekBarTab(3_725_000L) { vm ->
        vm.position.setCurrentPosition(3_600_000L)
        waitForIdle()

        onNodeWithText("1:00:00").assertExists()
        onNodeWithText("1:02:05").assertExists()
    }

    // ── Clicking to seek ────────────────────────────────────────────────────────

    @Test
    fun `clicking the middle of the bar seeks to about half way`() = seekBarTab { vm ->
        clickTrackAt(0.5f)

        assertNear(0.5f, vm.currentPosition, vm.duration)
    }

    @Test
    fun `clicking further along seeks further along`() = seekBarTab { vm ->
        clickTrackAt(0.25f)
        val quarter = vm.currentPosition
        assertNear(0.25f, quarter, vm.duration)

        clickTrackAt(0.75f)
        assertNear(0.75f, vm.currentPosition, vm.duration)
        assertTrue(vm.currentPosition > quarter, "seeking right of the last position must move forward")
    }

    @Test
    fun `clicking near the left end rewinds to near the start`() = seekBarTab { vm ->
        vm.position.setCurrentPosition(150_000L)
        waitForIdle()

        clickTrackAt(0.05f)

        assertTrue(
            vm.currentPosition < vm.duration / 10,
            "a click at the left end should rewind to near the start, got ${vm.currentPosition}",
        )
    }

    @Test
    fun `a seek is reported to the player rather than only moving the label`() = seekBarTab { vm ->
        // seekVersion is what VideoPlayer watches; a bar that updated only the displayed position
        // would look identical on screen and never move the actual playback.
        val before = vm.seekVersion

        clickTrackAt(0.5f)

        assertTrue(vm.seekVersion > before, "the seek must be signalled to the player, not just drawn")
    }

    // ── Dragging to scrub ───────────────────────────────────────────────────────

    @Test
    fun `dragging across the bar scrubs to where the drag ends`() = seekBarTab { vm ->
        seekBar().performMouseInput {
            moveTo(Offset(width * 0.2f, centerY))
            press()
            moveTo(Offset(width * 0.5f, centerY))
            moveTo(Offset(width * 0.8f, centerY))
            release()
        }
        waitForIdle()

        assertNear(0.8f, vm.currentPosition, vm.duration)
    }

    @Test
    fun `dragging back towards the start scrubs backwards`() = seekBarTab { vm ->
        vm.position.setCurrentPosition(180_000L)
        waitForIdle()
        seekBar().performMouseInput {
            moveTo(Offset(width * 0.9f, centerY))
            press()
            moveTo(Offset(width * 0.3f, centerY))
            release()
        }
        waitForIdle()

        assertNear(0.3f, vm.currentPosition, vm.duration)
    }

    @Test
    fun `dragging past the ends clamps rather than running off the file`() = seekBarTab { vm ->
        seekBar().performMouseInput {
            moveTo(Offset(width * 0.5f, centerY))
            press()
            moveTo(Offset(width * 2f, centerY))
            release()
        }
        waitForIdle()

        assertEquals(vm.duration, vm.currentPosition, "a drag off the right end stops at the last frame")

        seekBar().performMouseInput {
            moveTo(Offset(width * 0.5f, centerY))
            press()
            moveTo(Offset(-width.toFloat(), centerY))
            release()
        }
        waitForIdle()

        assertEquals(0L, vm.currentPosition, "and a drag off the left end stops at the start")
    }
}
