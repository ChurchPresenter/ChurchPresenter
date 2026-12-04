@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.selection

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag

class RadioButtonTest {

    @Test
    fun `the whole row selects, and shows which is chosen`() = runComposeUiTest {
        var chosen by mutableStateOf("a")
        setContent {
            HosannaSurface {
                Column {
                    RadioButton(chosen == "a", { chosen = "a" }, "Apple", description = "Red", trailing = "3")
                    RadioButton(chosen == "b", { chosen = "b" }, "Banana", compact = true)
                    RadioButton(false, {}, "Cherry", enabled = false)
                }
            }
        }
        onNodeWithText("Apple").assertIsSelected()
        onNodeWithText("Banana").assertIsNotSelected().performClick()
        waitForIdle()
        assertEquals("b", chosen)
        onNodeWithText("Cherry").assertIsNotEnabled()
    }

    @Test
    fun `the bare circle takes a press only when given one`() = runComposeUiTest {
        var presses = 0
        setContent {
            HosannaSurface {
                Column {
                    RadioControl(false, { presses++ }, Modifier.testTag("own"))
                    RadioControl(true, null, Modifier.testTag("row"))
                }
            }
        }
        onNodeWithTag("own").performClick()
        onNodeWithTag("row").performClick()
        waitForIdle()
        assertEquals(1, presses)
    }

    @Test
    fun `the bare checkbox and switch take a press only when given one`() = runComposeUiTest {
        var checks = 0
        var switches = 0
        setContent {
            HosannaSurface {
                Column {
                    CheckboxControl(false, { checks++ }, Modifier.testTag("check"))
                    CheckboxControl(true, null, Modifier.testTag("rowCheck"))
                    SwitchControl(false, { switches++ }, Modifier.testTag("switch"))
                    SwitchControl(true, null, Modifier.testTag("rowSwitch"), compact = true, showCheck = true)
                }
            }
        }
        listOf("check", "rowCheck", "switch", "rowSwitch").forEach { onNodeWithTag(it).performClick() }
        waitForIdle()
        assertEquals(1 to 1, checks to switches)
    }

    @Test
    fun `a switch shows why the last change did not take`() = runComposeUiTest {
        setContent { HosannaSurface { Switch(false, {}, "Start with the computer", error = "Not allowed") } }
        onNodeWithText("Not allowed", useUnmergedTree = true).assertExists()
    }
}
