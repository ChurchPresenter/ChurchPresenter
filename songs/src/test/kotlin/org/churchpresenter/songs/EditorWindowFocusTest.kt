@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.ui.test.v2.runComposeUiTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import kotlin.test.Test
import kotlin.test.assertTrue

/** An editor's window takes the keyboard when it opens, and again when it is clicked without it. */
class EditorWindowFocusTest {

    private fun window(focused: Boolean): Window = mockk<Window>(relaxed = true).also {
        every { it.isFocused } returns focused
        every { it.components } returns emptyArray()
    }

    @Test
    fun `opening the window brings it to the front and gives it the keyboard`() = runComposeUiTest {
        val window = window(focused = true)
        setContent { TakesKeyboard(window) }
        waitForIdle()
        verify(exactly = 1) { window.toFront() }
        verify(exactly = 1) { window.requestFocus() }
    }

    @Test
    fun `a press in a window without the keyboard asks for it, and one in a window with it does not`() =
        runComposeUiTest {
            val listener = slot<java.awt.event.MouseListener>()
            val without = window(focused = false)
            every { without.addMouseListener(capture(listener)) } returns Unit
            setContent { TakesKeyboard(without) }
            waitForIdle()
            assertTrue(listener.isCaptured, "the window listens for presses")
            val press = MouseEvent(without, MouseEvent.MOUSE_PRESSED, 0L, 0, 1, 1, 1, false)
            (listener.captured as MouseAdapter).mousePressed(press)
            verify(exactly = 2) { without.requestFocus() }

            val with = window(focused = true)
            val other = slot<java.awt.event.MouseListener>()
            every { with.addMouseListener(capture(other)) } returns Unit
            setContent { TakesKeyboard(with) }
            waitForIdle()
            val withPress = MouseEvent(with, MouseEvent.MOUSE_PRESSED, 0L, 0, 1, 1, 1, false)
            (other.captured as MouseAdapter).mousePressed(withPress)
            verify(exactly = 1) { with.requestFocus() }
        }

    @Test
    fun `the listener comes off when the window closes`() = runComposeUiTest {
        val window = window(focused = true)
        val shown = androidx.compose.runtime.mutableStateOf(true)
        setContent { if (shown.value) TakesKeyboard(window) }
        waitForIdle()
        shown.value = false
        waitForIdle()
        verify { window.removeMouseListener(any()) }
    }
}
