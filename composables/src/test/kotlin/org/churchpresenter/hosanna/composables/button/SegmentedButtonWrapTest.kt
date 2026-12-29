@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.button

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.hosanna.composables.model.segmentLines
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SegmentedButtonWrapTest {

    private val three = listOf(SegmentedOption("Number"), SegmentedOption("Title"), SegmentedOption("Section"))

    @Test
    fun `segments go on as many lines as the room needs, and none make no lines`() {
        assertEquals(emptyList(), segmentLines(emptyList(), 2, 100))
        assertEquals(listOf(2, 1), segmentLines(listOf(40, 40, 40), 2, 100))
        assertEquals(listOf(1, 1), segmentLines(listOf(40, 40), 2, 81), "the gap counts")
        assertEquals(listOf(1, 1), segmentLines(listOf(150, 150), 2, 100), "too wide still gets a line")
    }

    @Test
    fun `a narrow wrapping row continues below and still picks`() = runComposeUiTest {
        var picked by mutableIntStateOf(0)
        setContent {
            HosannaSurface {
                SegmentedButton(three, picked, { picked = it }, Modifier.width(140.dp), wrap = true)
            }
        }
        val first = onNodeWithText("Number").getUnclippedBoundsInRoot()
        val last = onNodeWithText("Section").getUnclippedBoundsInRoot()
        assertTrue(last.top > first.bottom, "the third segment must be on a lower line")
        onNodeWithText("Section").performClick()
        waitForIdle()
        assertEquals(2, picked)
    }

    @Test
    fun `an option with a tooltip shows it on hover and still picks`() = runComposeUiTest {
        var picked by mutableIntStateOf(0)
        setContent {
            HosannaSurface {
                SegmentedButton(
                    listOf(SegmentedOption("Off"), SegmentedOption("On", tooltip = "Turns it on")),
                    picked,
                    { picked = it },
                )
            }
        }
        onNodeWithText("On").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(TOOLTIP_WAIT)
        waitForIdle()
        onNodeWithText("Turns it on").assertExists()
        onNodeWithText("On").performClick()
        waitForIdle()
        assertEquals(1, picked)
    }

    @Test
    fun `a filled row gives a segment with a tooltip its full share`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                SegmentedButton(
                    listOf(SegmentedOption("A"), SegmentedOption("B", tooltip = "Second")),
                    0,
                    {},
                    Modifier.width(208.dp),
                    fillWidth = true,
                )
            }
        }
        val width = onNodeWithText("A").getUnclippedBoundsInRoot().let { it.right - it.left }
        onNodeWithText("B").assertWidthIsEqualTo(width)
    }

    private companion object {
        const val TOOLTIP_WAIT = 2_000L
    }
}
