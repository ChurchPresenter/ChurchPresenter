@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.theme.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test

class ControlTooltipAndToggleRowTest {

    @Test
    fun `a tooltip shows its text`() = runComposeUiTest {
        setContent { ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) { ControlTooltip("Bold") } }
        onNodeWithText("Bold").assertExists()
    }

    @Test
    fun `a click anywhere on a toggle row flips it, unless it is disabled`() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.DARK) {
                Column {
                    Row(Modifier.toggleRow(checked, { checked = it }, remember { MutableInteractionSource() })) {
                        Text("Loop")
                    }
                    Row(Modifier.toggleRow(false, {}, remember { MutableInteractionSource() }, enabled = false)) {
                        Text("Off limits")
                    }
                }
            }
        }
        onNodeWithText("Loop").performClick()
        onNodeWithText("Loop").assertIsOn()
        onNodeWithText("Off limits").assertIsNotEnabled()
    }
}
