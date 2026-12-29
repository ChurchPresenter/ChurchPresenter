@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

class ToolbarKeyStylesTest {

    private val icon = ColorPainter(Color.Black)

    @Test
    fun `every style presses when enabled and not when disabled`() = runComposeUiTest {
        val pressed = mutableListOf<String>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                Row {
                    ToolbarKeyStyle.entries.forEach { style ->
                        ToolbarKey(icon, "on $style", { pressed += "on" }, style = style, open = true)
                        ToolbarKey(icon, "off $style", { pressed += "off" }, style = style, enabled = false)
                    }
                }
            }
        }
        ToolbarKeyStyle.entries.forEach { style ->
            onNodeWithContentDescription("on $style").performMouseInput { moveTo(center) }
            mainClock.advanceTimeBy(TOOLTIP_WAIT)
            waitForIdle()
            onNodeWithText("on $style").assertExists()
            onNodeWithContentDescription("on $style").performClick()
            onNodeWithContentDescription("off $style").performClick()
        }
        waitForIdle()
        assertEquals(List(ToolbarKeyStyle.entries.size) { "on" }, pressed)
    }

    private companion object {
        const val TOOLTIP_WAIT = 2_000L
    }
}
