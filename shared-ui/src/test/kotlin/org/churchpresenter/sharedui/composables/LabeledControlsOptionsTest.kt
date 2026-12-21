package org.churchpresenter.sharedui.composables

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class LabeledControlsOptionsTest {

    @Test
    fun `a checkbox toggles from its label and shows the line under it`() = runComposeUiTest {
        val changes = mutableListOf<Boolean>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                LabeledCheckbox(
                    checked = true,
                    onCheckedChange = { changes += it },
                    label = "Show reference",
                    supporting = "Under each verse",
                )
            }
        }
        onNodeWithText("Under each verse").assertExists()
        onNodeWithText("Show reference").performClick()
        waitForIdle()
        assertEquals(listOf(false), changes)
    }

    @Test
    fun `a radio button selects from its label and shows the line under it`() = runComposeUiTest {
        var clicks = 0
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.DARK) {
                LabeledRadioButton(
                    selected = false,
                    onClick = { clicks++ },
                    label = "Verse only",
                    supporting = "One per slide",
                )
            }
        }
        onNodeWithText("One per slide").assertExists()
        onNodeWithText("Verse only").performClick()
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun `a switch toggles from its label and shows the line under it`() = runComposeUiTest {
        val changes = mutableListOf<Boolean>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                LabeledSwitch(
                    checked = false,
                    onCheckedChange = { changes += it },
                    label = "Loop",
                    supporting = "Until stopped",
                )
            }
        }
        onNodeWithText("Until stopped").assertExists()
        onNodeWithText("Loop").performClick()
        waitForIdle()
        assertEquals(listOf(true), changes)
    }

    @Test
    fun `a disabled control reports itself disabled and ignores presses`() = runComposeUiTest {
        val changes = mutableListOf<Boolean>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                LabeledCheckbox(checked = false, onCheckedChange = { changes += it }, label = "Locked", enabled = false)
            }
        }
        onNodeWithText("Locked").assertIsNotEnabled()
        onNodeWithText("Locked").performClick()
        waitForIdle()
        assertEquals(emptyList(), changes)
    }

    @Test
    fun `a labeled control shows its label beside its content`() = runComposeUiTest {
        setContent { MaterialTheme { LabeledControl("Size") { Text("Large") } } }
        onNodeWithText("Size").assertExists()
        onNodeWithText("Large").assertExists()
    }
}
