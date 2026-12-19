@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.canvas

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performMouseInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CanvasTabToolTooltipTest {

    private val tools = listOf("Select", "Rectangle", "Ellipse", "Line", "Arrow", "Freehand")

    private fun ComposeUiTest.countOf(text: String) =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes(false).size

    private fun ComposeUiTest.hover(name: String) {
        onAllNodesWithContentDescription(name)[0].performMouseInput { moveTo(center) }
        waitForIdle()
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    @Test
    fun `every drawing tool is named by its tooltip`() {
        tools.forEach { name ->
            canvasTab(seed = { addScene("Tools") }) { _, _ ->
                assertTrue(
                    onAllNodesWithContentDescription(name).fetchSemanticsNodes(false).isNotEmpty(),
                    "the $name button should be on the toolbar",
                )
                val before = countOf(name)

                hover(name)

                assertEquals(before + 1, countOf(name), "hovering $name should show its tooltip")
            }
        }
    }

    @Test
    fun `hovering one tool does not name another`() {
        canvasTab(seed = { addScene("Tools") }) { _, _ ->
            val beforeRectangle = countOf("Rectangle")

            hover("Select")

            assertEquals(
                beforeRectangle,
                countOf("Rectangle"),
                "only the hovered tool's tooltip should be drawn",
            )
        }
    }
}
