package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.CornerPin
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.UnitPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The warp editor's rows: each one writes the shape of the mode it is shown in. */
@OptIn(ExperimentalTestApi::class)
class WallWarpEditorTest {

    private fun editor(start: TileCorrection, body: ComposeUiTest.(current: () -> TileCorrection) -> Unit) =
        runComposeUiTest {
            var correction by mutableStateOf(start)
            setContent {
                MaterialTheme {
                    Column(Modifier.width(420.dp).verticalScroll(rememberScrollState())) {
                        WallWarpEditor(correction) { change -> correction = change(correction) }
                    }
                }
            }
            waitForIdle()
            body { correction }
        }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.stepUpLast() {
        onAllNodesWithContentDescription("Increment").onLast().performScrollTo().performClick()
        waitForIdle()
    }

    /** The fields in order: which point, across, down. */
    private fun ComposeUiTest.type(field: Int, value: String) {
        onAllNodes(hasSetTextAction())[field].performScrollTo().performTextReplacement(value)
        waitForIdle()
    }

    @Test
    fun `typing a corner's position moves it, and reset puts it back`() = editor(TileCorrection()) { current ->
        type(1, "100")
        type(2, "200")

        assertNotEquals(CornerPin(), current().corners)

        tap("Reset shape")

        assertEquals(CornerPin(), current().corners)
    }

    @Test
    fun `the grid size and a mesh point can be changed`() = editor(TileCorrection()) { current ->
        tap("Mesh")
        type(1, "100")
        val columns = assertNotNull(current().mesh).columns

        stepUpLast()

        assertEquals(columns + 1, assertNotNull(current().mesh).columns)

        tap("Reset shape")

        assertNull(current().mesh)
    }

    @Test
    fun `the mask's edge, inversion and corners can be changed`() {
        val start = TileCorrection()
        val points = listOf(UnitPoint(0.1f, 0.1f), UnitPoint(0.9f, 0.1f), UnitPoint(0.5f, 0.9f))

        editor(start.copy(mask = start.mask.copy(points = points))) { current ->
            tap("Mask")
            type(1, "200")
            assertNotEquals(points, current().mask.points)

            stepUpLast()
            assertEquals(1, current().mask.featherPx)

            tap("Hide everything outside the shape")
            assertTrue(current().mask.invert)

            tap("Remove last corner")
            assertEquals(2, current().mask.points.size)

            tap("Clear mask")
            assertTrue(current().mask.points.isEmpty())
        }
    }
}
