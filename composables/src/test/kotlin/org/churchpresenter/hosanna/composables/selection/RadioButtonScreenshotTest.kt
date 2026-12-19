@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.selection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.foundation.ButtonState
import org.churchpresenter.hosanna.composables.testing.frozenSource
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import kotlin.test.Test

class RadioButtonScreenshotTest {

    private val section = "selection/radio"

    @Test
    fun states() = hosannaComponent(section, "states") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ButtonState.Rest, ButtonState.Hovered, ButtonState.Pressed, ButtonState.Focused).forEach { state ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RadioButton(false, {}, "Off", interactionSource = remember { frozenSource(state) })
                    RadioButton(true, {}, "On", interactionSource = remember { frozenSource(state) })
                }
            }
            RadioButton(true, {}, "Disabled", enabled = false)
            RadioButton(false, {}, "Described", description = "A second line", trailing = "12")
            RadioButton(true, {}, "Compact", compact = true)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                RadioControl(false, null)
                RadioControl(true, null)
            }
        }
    }
}
