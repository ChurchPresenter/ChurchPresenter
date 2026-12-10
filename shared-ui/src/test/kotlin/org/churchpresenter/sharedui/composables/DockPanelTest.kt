package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.settings.PanelLayoutStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [DockPanels] driven with the mouse: a panel dragged by its heading or its title bar lands where
 * it is dropped, its bar's buttons pop it out or close it, and a handle between stacked panels
 * saves the new heights once, when it is let go.
 */
@OptIn(ExperimentalTestApi::class)
class DockPanelTest {

    private val changes = mutableListOf<PanelLayout>()
    private var closed = 0

    private fun panel(id: String, title: String) = DockPanel(id, title, onClose = { closed++ }) {
        Box(Modifier.width(150.dp).fillMaxHeight().testTag(id)) { Text(title) }
    }

    private fun ComposeUiTest.show(layout: PanelLayout, style: PanelLayoutStyle) {
        setContent {
            MaterialTheme {
                Box(Modifier.size(600.dp, 300.dp)) {
                    DockPanels(
                        panels = listOf(panel("a", "Alpha"), panel("b", "Beta")),
                        layout = layout,
                        style = style,
                        onLayoutChange = { changes += it },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /** Presses at [from] and lets go at [to], both in the window, moving in steps past the touch slop. */
    private fun ComposeUiTest.dragInRoot(from: Offset, to: Offset) {
        onRoot().performMouseInput {
            moveTo(from)
            press()
            for (step in 1..STEPS) moveTo(from + (to - from) * (step / STEPS.toFloat()))
            release()
        }
        waitForIdle()
    }

    @Test
    fun `in the simple style a panel dragged by its heading lands beside the one it is dropped on`() =
        runComposeUiTest {
            show(PanelLayout(), PanelLayoutStyle.SIMPLE)
            val a = bounds("a")
            val b = bounds("b")
            dragInRoot(Offset(a.left + 20f, a.top + 10f), Offset(b.right - 10f, b.center.y))
            assertEquals(listOf(listOf("b"), listOf("a")), changes.single().columns)
        }

    @Test
    fun `in the simple style a press below the heading moves nothing`() = runComposeUiTest {
        show(PanelLayout(), PanelLayoutStyle.SIMPLE)
        val a = bounds("a")
        val b = bounds("b")
        dragInRoot(Offset(a.left + 20f, a.center.y), Offset(b.right - 10f, b.center.y))
        assertTrue(changes.isEmpty(), "the panel's own content keeps its drags")
    }

    @Test
    fun `in the docking style a panel dragged by its title bar stacks under the one it is dropped on`() =
        runComposeUiTest {
            show(PanelLayout(), PanelLayoutStyle.DOCKING)
            val a = bounds("a")
            val b = bounds("b")
            // The bar sits just above the panel's content.
            dragInRoot(Offset(a.left + 40f, a.top - 10f), Offset(b.center.x, b.bottom - 20f))
            assertEquals(listOf(listOf("b", "a")), changes.single().columns)
        }

    @Test
    fun `the title bar's buttons pop a panel out and close it`() = runComposeUiTest {
        show(PanelLayout(), PanelLayoutStyle.DOCKING)
        onNode(hasContentDescription("Pop Alpha out into its own window")).performClick()
        waitForIdle()
        assertEquals(listOf("a"), changes.single().floating)

        onNode(hasContentDescription("Remove Beta from this layout")).performClick()
        waitForIdle()
        assertEquals(1, closed)
    }

    @Test
    fun `the simple style has no title bars`() = runComposeUiTest {
        show(PanelLayout(), PanelLayoutStyle.SIMPLE)
        assertTrue(
            onAllNodes(hasContentDescription("Pop Alpha out into its own window"))
                .fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun `the handle between stacked panels saves their new heights once, on release`() = runComposeUiTest {
        show(PanelLayout(columns = listOf(listOf("a", "b"))), PanelLayoutStyle.SIMPLE)
        val a = bounds("a")
        val between = Offset(a.center.x, a.bottom + 4f)
        dragInRoot(between, between + Offset(0f, 60f))
        val saved = changes.single()
        assertTrue(saved.heights.getValue("a") > saved.heights.getValue("b"), "the upper panel grew: $saved")
    }

    private companion object {
        const val STEPS = 8
    }
}
