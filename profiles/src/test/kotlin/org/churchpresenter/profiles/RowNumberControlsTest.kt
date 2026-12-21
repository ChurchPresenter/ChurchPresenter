@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RowNumberControlsTest {

    @Test
    fun `a typed number is stored only when it is a whole number in range`() = runComposeUiTest {
        var value by mutableIntStateOf(10)
        var writes = 0
        setContent {
            MaterialTheme {
                RowNumberField(
                    value = value,
                    onValueChange = {
                        writes++
                        value = it
                    },
                    range = -5..50,
                    unit = "px",
                    caption = "Top",
                    width = 80.dp,
                    testTag = "field",
                )
            }
        }
        onNodeWithText("Top").assertExists()
        onNodeWithText("px").assertExists()
        onNodeWithTag("field").performTextReplacement("2a5")
        waitForIdle()
        assertEquals(25, value, "letters are dropped as they are typed")
        onNodeWithTag("field").performTextReplacement("-3")
        waitForIdle()
        assertEquals(-3, value)
        onNodeWithTag("field").performTextReplacement("99")
        waitForIdle()
        assertEquals(-3, value, "out of range is shown, not stored")
        onNodeWithTag("field").performTextReplacement("-")
        waitForIdle()
        onNodeWithTag("field").performTextReplacement("")
        waitForIdle()
        assertEquals(-3, value)
        assertEquals(2, writes)
    }

    @Test
    fun `the field is as wide as its digits`() = runComposeUiTest {
        // The width is counted from the text, not asked of the layout: an intrinsic-width query lays a
        // paragraph out on every measure (CHURCH-PRESENTER-DESKTOP-1F0, -1F1).
        setContent {
            MaterialTheme {
                Column {
                    RowNumberField(value = 7, onValueChange = {}, range = 0..99_999, testTag = "short")
                    RowNumberField(value = 12_345, onValueChange = {}, range = 0..99_999, testTag = "long")
                }
            }
        }
        waitForIdle()
        val short = onNodeWithTag("short").fetchSemanticsNode().size.width
        val long = onNodeWithTag("long").fetchSemanticsNode().size.width
        assertTrue(long > short, "five digits take more room than one ($long vs $short)")
        val fiveDigits = with(density) { (5 * 8).dp.roundToPx() }
        assertTrue(long >= fiveDigits, "five digits fit without scrolling ($long < $fiveDigits)")
    }

    @Test
    fun `the stepper keys clamp to the range and stop at its ends`() = runComposeUiTest {
        var value by mutableIntStateOf(4)
        setContent {
            MaterialTheme {
                Column {
                    RowStepper(
                        value = value,
                        onValueChange = { value = it },
                        range = 0..10,
                        step = 4,
                        unit = "pt",
                        testTag = "s",
                    )
                }
            }
        }
        val plus = onAllNodes(hasContentDescription("Increment"))[0]
        val minus = onAllNodes(hasContentDescription("Decrement"))[0]
        repeat(2) {
            plus.performClick()
            waitForIdle()
        }
        assertEquals(10, value)
        plus.performClick()
        waitForIdle()
        assertEquals(10, value, "disabled at the top")
        repeat(3) {
            minus.performClick()
            waitForIdle()
        }
        assertEquals(0, value)
    }

    @Test
    fun `a four-digit number is drawn, not scrolled out of its field`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                RowNumberField(value = 3840, onValueChange = {}, range = 0..9999, testTag = "field")
            }
        }
        val ink = lightColorScheme().onSurface
        val field = onNodeWithTag("field").captureToImage().toPixelMap()
        // How far across the ink reaches, not how many pixels it covers: anti-aliasing differs by platform.
        val inkedColumns = (0 until field.width).filter { x -> (0 until field.height).any { isInk(field[x, it], ink) } }
        val reach = if (inkedColumns.isEmpty()) 0 else inkedColumns.last() - inkedColumns.first()
        assertTrue(reach >= FOUR_DIGITS_PX, "all four digits must be drawn inside the field; ink reaches $reach px")
    }

    private fun isInk(c: Color, ink: Color): Boolean {
        val near = abs(c.red - ink.red) < INK_TOLERANCE && abs(c.green - ink.green) < INK_TOLERANCE
        return near && abs(c.blue - ink.blue) < INK_TOLERANCE && c.alpha > 0.5f
    }

    private companion object {
        const val INK_TOLERANCE = 0.2f
        const val FOUR_DIGITS_PX = 20
    }
}
