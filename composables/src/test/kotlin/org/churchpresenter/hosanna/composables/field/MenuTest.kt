@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuTest {

    @Test
    fun `a closed menu draws nothing`() = runComposeUiTest {
        setContent { HosannaSurface { Menu(expanded = false, onDismiss = {}) { MenuItem("Cut", {}) } } }
        onNodeWithText("Cut").assertDoesNotExist()
    }

    @Test
    fun `an open menu draws its header, items and second lines, and a press picks one`() = runComposeUiTest {
        var picked = ""
        setContent {
            HosannaSurface {
                Menu(expanded = true, onDismiss = {}) {
                    MenuHeader("Edit")
                    MenuItem("Cut", { picked = "cut" }, supporting = "Removes the text", selected = true)
                    MenuDivider()
                    MenuItem(
                        "Paste",
                        { picked = "paste" },
                        supporting = "Long words",
                        supportingLines = 3,
                        leading = { BasicText("L") },
                        trailing = { BasicText("T") },
                    )
                }
            }
        }
        onNodeWithText("EDIT").assertExists()
        onNodeWithText("Removes the text", useUnmergedTree = true).assertExists()
        onNodeWithText("L", useUnmergedTree = true).assertExists()
        onNodeWithText("T", useUnmergedTree = true).assertExists()
        onNodeWithText("Paste").performClick()
        waitForIdle()
        assertEquals("paste", picked)
    }

    @Test
    fun `a disabled item cannot be pressed`() = runComposeUiTest {
        setContent { HosannaSurface { Menu(expanded = true, onDismiss = {}) { MenuItem("Cut", {}, enabled = false) } } }
        onNodeWithText("Cut").assertIsNotEnabled()
    }

    @Test
    fun `a menu opened at a point still shows its items`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Box(Modifier.width(200.dp)) {
                    Menu(expanded = true, onDismiss = {}, offset = DpOffset(10.dp, 20.dp), alignEnd = true) {
                        MenuItem("Cut", {})
                    }
                }
            }
        }
        onNodeWithText("Cut").assertExists()
    }
}
