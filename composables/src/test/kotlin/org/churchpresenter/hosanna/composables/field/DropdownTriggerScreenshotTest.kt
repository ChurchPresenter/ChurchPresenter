@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.foundation.ButtonState
import org.churchpresenter.hosanna.composables.testing.frozenSource
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import kotlin.test.Test

class DropdownTriggerScreenshotTest {

    @Test
    fun states() = hosannaComponent("field/dropdowntrigger", "states") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(ButtonState.Rest, ButtonState.Hovered, ButtonState.Focused).forEach { state ->
                DropdownTrigger(
                    expanded = false,
                    onClick = {},
                    modifier = Modifier.width(240.dp),
                    interactionSource = remember { frozenSource(state) },
                    label = "Font",
                ) { BasicText("Georgia") }
            }
            DropdownTrigger(expanded = true, onClick = {}, modifier = Modifier.width(240.dp)) { BasicText("Georgia") }
        }
    }
}
