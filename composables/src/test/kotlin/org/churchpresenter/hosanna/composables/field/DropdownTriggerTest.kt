@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals

class DropdownTriggerTest {

    @Test
    fun `it shows its label and value and reports a press`() = runComposeUiTest {
        var presses = 0
        setContent {
            HosannaSurface {
                DropdownTrigger(expanded = false, onClick = { presses++ }, label = "Font") { BasicText("Georgia") }
            }
        }
        onNodeWithText("FONT", useUnmergedTree = true).assertExists()
        onNodeWithText("Georgia").performClick()
        waitForIdle()
        assertEquals(1, presses)
    }

    @Test
    fun `a trigger with a name and no label is found by it, open or not`() = runComposeUiTest {
        var expanded by mutableStateOf(false)
        setContent {
            HosannaSurface {
                Column(Modifier.width(220.dp)) {
                    DropdownTrigger(
                        expanded = expanded,
                        onClick = { expanded = !expanded },
                        name = "Plays Welcome",
                        fillWidth = false,
                    ) { BasicText("Welcome") }
                }
            }
        }
        onNodeWithContentDescription("Plays Welcome").performClick()
        waitForIdle()
        assertEquals(true, expanded)
    }
}
