@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals

class NumberFieldUnitTest {

    @Test
    fun `a unit is shown beside the number, which is typed through its own modifier and stepped`() =
        runComposeUiTest {
            var value by mutableDoubleStateOf(10.0)
            setContent {
                HosannaSurface {
                    NumberField(
                        value,
                        { value = it },
                        "",
                        NumberRange(0.0, 100.0, step = 5.0),
                        NumberFieldActions("Increase", "Decrease"),
                        unit = "px",
                        inputModifier = Modifier.testTag("input"),
                    )
                }
            }
            onNodeWithText("px").assertExists()
            onNodeWithTag("input").performTextReplacement("40")
            waitForIdle()
            assertEquals(40.0, value)
            onNodeWithContentDescription("Increase").performClick()
            waitForIdle()
            assertEquals(45.0, value)
        }
}
