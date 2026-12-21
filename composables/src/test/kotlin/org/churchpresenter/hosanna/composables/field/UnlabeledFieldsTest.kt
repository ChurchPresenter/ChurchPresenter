@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.defaults.FieldDefaults
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals

class UnlabeledFieldsTest {

    private val labels =
        ColorFieldLabels("Pick a color", "None", "Opacity", "Theme", "Recent", "Use a color like #1F5BB0")

    @Test
    fun `fields with no label drop the label line and stand compact`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                Column {
                    NumberField(
                        100.0,
                        {},
                        "",
                        NumberRange(50.0, 200.0),
                        NumberFieldActions("Larger", "Smaller"),
                        Modifier.width(200.dp).testTag(NUMBER),
                    )
                    ColorField(Color.Red, {}, "", labels, Modifier.width(200.dp).testTag(COLOR))
                    NumberField(
                        100.0,
                        {},
                        "Size",
                        NumberRange(50.0, 200.0),
                        NumberFieldActions("Up", "Down"),
                        Modifier.width(200.dp).testTag(LABELED),
                    )
                }
            }
        }
        onNodeWithTag(NUMBER).assertHeightIsEqualTo(FieldDefaults.CompactHeight)
        onNodeWithTag(COLOR).assertHeightIsEqualTo(FieldDefaults.CompactHeight)
        onNodeWithTag(LABELED).assertHeightIsEqualTo(FieldDefaults.LabeledHeight)
    }

    @Test
    fun `an unlabeled number field still steps with its arrows`() = runComposeUiTest {
        var value by mutableDoubleStateOf(100.0)
        setContent {
            HosannaSurface {
                NumberField(
                    value,
                    { value = it },
                    "",
                    NumberRange(50.0, 200.0, step = 10.0),
                    NumberFieldActions("Larger", "Smaller"),
                    Modifier.width(200.dp),
                )
            }
        }
        onNodeWithContentDescription("Larger").performClick()
        waitForIdle()
        assertEquals(110.0, value)
    }
}

private const val NUMBER = "number"
private const val COLOR = "color"
private const val LABELED = "labeled"
