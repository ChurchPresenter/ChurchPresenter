@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.foundation

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PressedFocusTest {

    @Test
    fun `a press hides the ring until focus leaves, and a keyboard visit keeps it`() = runComposeUiTest {
        val source = MutableInteractionSource()
        var pressed = false
        setContent {
            val state by rememberPressedSinceFocus(source)
            pressed = state
        }
        val focus = FocusInteraction.Focus()
        runBlocking { source.emit(focus) }
        waitForIdle()
        assertFalse(pressed, "focus alone is a keyboard visit")

        runBlocking { source.emit(PressInteraction.Press(Offset.Zero)) }
        waitForIdle()
        assertTrue(pressed, "a press hides the ring")

        runBlocking { source.emit(FocusInteraction.Unfocus(focus)) }
        waitForIdle()
        assertFalse(pressed, "leaving resets it")
    }
}
