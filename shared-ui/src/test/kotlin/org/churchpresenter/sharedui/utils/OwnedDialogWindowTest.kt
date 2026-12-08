@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.sharedui.utils

import androidx.compose.ui.Alignment
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogState
import androidx.compose.ui.window.WindowPosition
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.awt.Component
import java.awt.event.ComponentEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where a dialog window is put, and how it follows and reports its state, without a window to put it in. */
class OwnedDialogWindowTest {

    private class Placed(override var width: Int = 0, override var height: Int = 0) : PlaceableWindow {
        override var x = 0
        override var y = 0
        val calls = mutableListOf<String>()
        override fun resizeTo(width: Int, height: Int) {
            calls += "size $width x $height"
            this.width = width
            this.height = height
        }
        override fun packToContent() { calls += "pack" }
        override fun moveTo(x: Int, y: Int) {
            calls += "move $x,$y"
            this.x = x
            this.y = y
        }
        override fun centerOnOwner() { calls += "center" }
        override fun letPlatformChoose() { calls += "platform" }
    }

    @Test
    fun `a window is resized only when its size is set and differs`() {
        val size = DpSize(300.dp, 200.dp)
        assertTrue(needsResize(size, 100, 200), "width differs")
        assertTrue(needsResize(size, 300, 100), "height differs")
        assertFalse(needsResize(size, 300, 200), "already that size")
        assertFalse(needsResize(DpSize.Unspecified, 1, 1), "no size asked for")
    }

    @Test
    fun `a window is moved to an absolute place it is not at`() {
        val place = WindowPosition(40.dp, 50.dp)
        assertTrue(needsMove(place, 0, 50), "x differs")
        assertTrue(needsMove(place, 40, 0), "y differs")
        assertFalse(needsMove(place, 40, 50), "already there")
    }

    @Test
    fun `following a size resizes the window to each new size and skips one it already has`() = runTest {
        val resized = mutableListOf<Pair<Int, Int>>()
        followSize(flowOf(DpSize(300.dp, 200.dp), DpSize(100.dp, 100.dp)), { 100 }, { 100 }) { w, h ->
            resized += w to h
        }
        assertEquals(listOf(300 to 200), resized)
    }

    @Test
    fun `following a position moves the window to each new place and skips one it is already at`() = runTest {
        val moved = mutableListOf<Pair<Int, Int>>()
        val positions = flowOf(
            WindowPosition(10.dp, 20.dp),
            WindowPosition(5.dp, 5.dp),
            WindowPosition.PlatformDefault,
            WindowPosition.Aligned(Alignment.Center),
        )
        followPosition(positions, { 5 }, { 5 }) { x, y -> moved += x to y }
        assertEquals(listOf(10 to 20), moved)
    }

    @Test
    fun `placing a window with a size and an absolute place sizes and moves it`() {
        val window = Placed()
        window.place(DialogState(position = WindowPosition(7.dp, 8.dp), size = DpSize(640.dp, 480.dp)))
        assertEquals(listOf("size 640 x 480", "move 7,8"), window.calls)
    }

    @Test
    fun `placing a window with no size packs it, and an aligned one centers on its owner`() {
        val window = Placed()
        window.place(
            DialogState(position = WindowPosition(Alignment.Center), size = DpSize.Unspecified),
        )
        assertEquals(listOf("pack", "center"), window.calls)
    }

    @Test
    fun `placing a window with the platform's own place lets the platform choose`() {
        val window = Placed()
        window.place(DialogState(position = WindowPosition.PlatformDefault, size = DpSize(10.dp, 10.dp)))
        assertEquals(listOf("size 10 x 10", "platform"), window.calls)
    }

    @Test
    fun `the person resizing or moving the window is written back to its state`() {
        val state = DialogState(position = WindowPosition.PlatformDefault, size = DpSize.Unspecified)
        val part = object : Component() {}
        part.setBounds(30, 40, 500, 400)
        val writer = StateWriter(state)

        writer.componentResized(ComponentEvent(part, ComponentEvent.COMPONENT_RESIZED))
        writer.componentMoved(ComponentEvent(part, ComponentEvent.COMPONENT_MOVED))

        assertEquals(DpSize(500.dp, 400.dp), state.size)
        assertEquals(WindowPosition(30.dp, 40.dp), state.position)
    }

    @Test
    fun `a window follows its state when the code changes the size or the place`() = runDesktopComposeUiTest {
        val window = Placed(width = 100, height = 100)
        val state = DialogState(position = WindowPosition(0.dp, 0.dp), size = DpSize(100.dp, 100.dp))
        setContent { FollowState(window, state) }
        waitForIdle()
        window.calls.clear()

        state.size = DpSize(320.dp, 240.dp)
        state.position = WindowPosition(15.dp, 25.dp)
        waitForIdle()

        assertTrue("size 320 x 240" in window.calls, "resized: ${window.calls}")
        assertTrue("move 15,25" in window.calls, "moved: ${window.calls}")
    }
}
