@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import org.churchpresenter.hosanna.composables.model.ComboBoxLabels

class ComboBoxTest {

    private val labels = ComboBoxLabels("Clear", "Show list") { "Nothing matches $it" }
    private val options = listOf("Apple", "Banana", "Cherry")

    @Test
    fun `matching keeps every option for a blank query and ignores case otherwise`() {
        assertEquals(options, matching(options, " "))
        assertEquals(listOf("Banana"), matching(options, "BAN"))
        assertEquals(emptyList(), matching(options, "kiwi"))
    }

    @Test
    fun `the arrow opens and closes the list, and a press picks`() = runComposeUiTest {
        var value by mutableStateOf("Apple")
        setContent { HosannaSurface { ComboBox(value, options, { value = it }, labels, Modifier.width(260.dp)) } }
        onNodeWithContentDescription("Show list").performClick()
        waitForIdle()
        onNodeWithText("Cherry").assertExists()
        onNodeWithContentDescription("Show list").performClick()
        waitForIdle()
        onNodeWithText("Cherry").assertDoesNotExist()
        Thread.sleep(REOPEN_GUARD_MILLIS * 2)
        onNodeWithContentDescription("Show list").performClick()
        waitForIdle()
        onNodeWithText("Cherry").performClick()
        waitForIdle()
        assertEquals("Cherry", value)
    }

    @Test
    fun `typing narrows the list, says when nothing matches, and Done takes the only match`() = runComposeUiTest {
        var value by mutableStateOf("Apple")
        setContent {
            HosannaSurface { ComboBox(value, options, { value = it }, labels, label = "Fruit") }
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextInput("kiwi")
        waitForIdle()
        onNodeWithText("Nothing matches kiwi").assertExists()
        field.performImeAction()
        waitForIdle()
        assertEquals("Apple", value)
    }

    @Test
    fun `Done on a single match picks it`() = runComposeUiTest {
        var value by mutableStateOf("Apple")
        setContent { HosannaSurface { ComboBox(value, options, { value = it }, labels) } }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performTextInput("cher")
        field.performImeAction()
        waitForIdle()
        assertEquals("Cherry", value)
    }

    @Test
    fun `the clear button appears only when clearing is offered, and reports the press`() = runComposeUiTest {
        var cleared = 0
        var offered by mutableStateOf(false)
        setContent {
            HosannaSurface {
                ComboBox("Apple", options, {}, labels, onClear = if (offered) ({ cleared++ }) else null)
            }
        }
        onNodeWithContentDescription("Clear").assertDoesNotExist()
        offered = true
        waitForIdle()
        onNodeWithContentDescription("Clear").performClick()
        waitForIdle()
        assertEquals(1, cleared)
    }
}
