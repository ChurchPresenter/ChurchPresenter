@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.surface

import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import org.churchpresenter.hosanna.composables.text.Text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AlertDialogTest {

    @Test
    fun `both buttons answer, Back before Go, and a press outside dismisses`() = runComposeUiTest {
        var confirmed = 0
        var backed = 0
        var dismissed = 0
        setContent {
            HosannaSurface {
                AlertDialog(
                    onDismissRequest = { dismissed++ },
                    confirmButton = { StandardButton("Go", { confirmed++ }) },
                    dismissButton = { StandardButton("Back", { backed++ }) },
                    title = { Text("Delete?") },
                    text = { Text("This cannot be undone.") },
                )
            }
        }
        onNodeWithText("Delete?").assertExists()
        onNodeWithText("This cannot be undone.").assertExists()
        assertTrue(
            onNodeWithText("Back").getBoundsInRoot().left < onNodeWithText("Go").getBoundsInRoot().left,
        )
        onNodeWithText("Go").performClick()
        onNodeWithText("Back").performClick()
        waitForIdle()
        assertEquals(1 to 1, confirmed to backed)
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun `an icon centres the heading under it`() = runComposeUiTest {
        var withIcon by mutableStateOf(false)
        setContent {
            HosannaSurface {
                AlertDialog(
                    onDismissRequest = {},
                    confirmButton = { StandardButton("OK", {}) },
                    title = { Text("Hi") },
                    icon = if (withIcon) {
                        { Text("*") }
                    } else {
                        null
                    },
                )
            }
        }
        val plain = onNodeWithText("Hi").getBoundsInRoot().left
        withIcon = true
        waitForIdle()
        assertTrue(onNodeWithText("Hi").getBoundsInRoot().left > plain + 40.dp)
        onNodeWithText("*").assertExists()
    }

    @Test
    fun `the confirm button alone is enough`() = runComposeUiTest {
        setContent { HosannaSurface { AlertDialog({}, { StandardButton("Only", {}) }) } }
        onNodeWithText("Only").assertExists()
    }
}
