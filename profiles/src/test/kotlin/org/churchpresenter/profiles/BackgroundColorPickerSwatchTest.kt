package org.churchpresenter.profiles

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.sharedui.composables.RecentColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** The one-click colours under a background's colour field, found by the names a screen reader says. */
@OptIn(ExperimentalTestApi::class)
class BackgroundColorPickerSwatchTest {

    @Test
    fun `a swatch sets its colour, and the current one reads as selected`() = runComposeUiTest {
        val swatches = backgroundSwatches(RecentColors.colors)
        val picked = mutableListOf<String>()
        setContent {
            MaterialTheme {
                BackgroundColorPicker(caption = "Colour", color = swatches.first(), onColorChange = { picked += it })
            }
        }

        onNodeWithContentDescription(swatches.first()).assertIsSelected()
        onNodeWithContentDescription(swatches.last()).performClick()
        waitForIdle()

        assertEquals(listOf(swatches.last()), picked)
    }
}
