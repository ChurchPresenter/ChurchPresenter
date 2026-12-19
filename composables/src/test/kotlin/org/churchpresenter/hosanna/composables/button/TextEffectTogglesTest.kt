@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.button

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextEffectTogglesTest {

    private fun toggleState(state: ToggleableState) =
        SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    @Test
    fun `the outline toggle turns the outline on and off and opens its options apart`() = runComposeUiTest {
        var checked by mutableStateOf(false)
        var opened = 0
        setContent {
            HosannaSurface {
                TextOutlineToggle(
                    checked,
                    { checked = it },
                    { opened++ },
                    "Outline",
                    "Outline options",
                    color = Color.Red,
                )
            }
        }
        onNodeWithContentDescription("Outline").assert(toggleState(ToggleableState.Off)).performClick()
        waitForIdle()
        assertTrue(checked)
        onNodeWithContentDescription("Outline").assert(toggleState(ToggleableState.On))
        onNodeWithContentDescription("Outline options").performClick()
        waitForIdle()
        assertEquals(1, opened)
        assertTrue(checked)
    }

    @Test
    fun `the backing toggle turns the backing on and off and opens its options apart`() = runComposeUiTest {
        var checked by mutableStateOf(true)
        var opened = 0
        setContent {
            HosannaSurface {
                TextBackingToggle(
                    checked,
                    { checked = it },
                    { opened++ },
                    "Backing",
                    "Backing options",
                    color = Color.Blue,
                )
            }
        }
        onNodeWithContentDescription("Backing").assert(toggleState(ToggleableState.On)).performClick()
        waitForIdle()
        assertFalse(checked)
        onNodeWithContentDescription("Backing options").performClick()
        waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun `disabled toggles ignore both parts`() = runComposeUiTest {
        var changes = 0
        setContent {
            HosannaSurface {
                Row {
                    val count: (Boolean) -> Unit = { changes++ }
                    TextOutlineToggle(false, count, { changes++ }, "Outline", "Outline options", enabled = false)
                    TextBackingToggle(false, count, { changes++ }, "Backing", "Backing options", enabled = false)
                }
            }
        }
        listOf("Outline", "Outline options", "Backing", "Backing options").forEach {
            onNodeWithContentDescription(it).assertIsNotEnabled().performClick()
        }
        assertEquals(0, changes)
    }

    @Test
    fun `each toggle's name shows as its tooltip when the keyboard reaches it`() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            HosannaSurface {
                Row {
                    TextOutlineToggle(false, {}, {}, "Outline", "Outline options")
                    TextBackingToggle(false, {}, {}, "Backing", "Backing options")
                }
            }
        }
        mainClock.advanceTimeBy(100)
        listOf("Outline", "Backing").forEach { name ->
            onNodeWithContentDescription(name).requestFocus()
            mainClock.advanceTimeBy(50)
            waitForIdle()
            onNodeWithText(name).assertExists()
        }
    }
}
