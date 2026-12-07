@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.foundation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyboardFocusTest {

    private fun ComposeUiTest.target(): () -> Boolean {
        val source = MutableInteractionSource()
        var shown = false
        setContent {
            val ring by source.collectIsKeyboardFocusedAsState()
            shown = ring
            Column {
                Box(Modifier.size(40.dp).testTag(TARGET).clickable(source, null) {})
                Box(Modifier.size(40.dp).testTag(OTHER).clickable {})
            }
        }
        return { shown }
    }

    @Test
    fun `a click focuses without showing the ring`() = runComposeUiTest {
        val shown = target()
        onNodeWithTag(TARGET).performClick()
        waitForIdle()
        assertFalse(shown())
    }

    @Test
    fun `focus from the keyboard shows the ring and Space keeps it`() = runComposeUiTest {
        val shown = target()
        onNodeWithTag(TARGET).requestFocus()
        waitForIdle()
        assertTrue(shown())
        onNodeWithTag(TARGET).performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertTrue(shown(), "pressing it from the keyboard keeps the ring")
    }

    @Test
    fun `after a click, coming back with the keyboard shows the ring again`() = runComposeUiTest {
        val shown = target()
        onNodeWithTag(TARGET).performClick()
        onNodeWithTag(OTHER).requestFocus()
        waitForIdle()
        onNodeWithTag(TARGET).requestFocus()
        waitForIdle()
        assertTrue(shown())
    }
}

private const val TARGET = "target"
private const val OTHER = "other"
