@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.utils.ShortcutMap
import kotlin.test.Test
import kotlin.test.assertEquals

class MacroPanelSplitterTest {

    @Test
    fun `a drag widens or narrows a left column within its limits`() {
        assertEquals(250.dp, resizedColumnWidth(200.dp, 50.dp, invert = false, min = 180.dp, max = 400.dp))
        assertEquals(180.dp, resizedColumnWidth(200.dp, (-80).dp, invert = false, min = 180.dp, max = 400.dp))
        assertEquals(400.dp, resizedColumnWidth(380.dp, 50.dp, invert = false, min = 180.dp, max = 400.dp))
    }

    @Test
    fun `a right column grows when dragged left`() {
        assertEquals(350.dp, resizedColumnWidth(300.dp, (-50).dp, invert = true, min = 240.dp, max = 500.dp))
        assertEquals(240.dp, resizedColumnWidth(300.dp, 100.dp, invert = true, min = 240.dp, max = 500.dp))
    }

    @Test
    fun `the cap wins when the window cannot fit the minimum`() {
        assertEquals(150.dp, resizedColumnWidth(200.dp, 10.dp, invert = false, min = 180.dp, max = 150.dp))
    }

    @Test
    fun `dragging the left splitter resizes the macro list`() = builder {
        val before = width("New macro")

        drag(fromX = LIST_SPLITTER_X, byX = 100f)
        assertEquals(before + 100f, width("New macro"), 1f)

        drag(fromX = LIST_SPLITTER_X + 100f, byX = -400f)
        assertEquals(before - (228f - 180f), width("New macro"), 1f)
    }

    @Test
    fun `dragging the right splitter resizes the action library`() = builder {
        val before = left("ACTION LIBRARY")

        drag(fromX = WIDTH - 300f - 5f, byX = -100f)

        assertEquals(before - 100f, left("ACTION LIBRARY"), 1f)
    }

    private fun builder(block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(WIDTH.toInt(), HEIGHT) {
        val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")
        val model = MacroBuilderModel(listOf(Macro("walk", "Walk in")), startNew = false)
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    MacroBuilderContent(
                        model,
                        MacroBuilderContext(listOf(song), ShortcutMap.DEFAULT, "", null) {},
                        onSave = {},
                        onDismiss = {},
                    )
                }
            }
        }
        waitForIdle()
        block()
    }

    private fun ComposeUiTest.width(text: String) = onNodeWithText(text).fetchSemanticsNode().boundsInRoot.width

    private fun ComposeUiTest.left(text: String) = onNodeWithText(text).fetchSemanticsNode().boundsInRoot.left

    private fun ComposeUiTest.drag(fromX: Float, byX: Float) {
        onRoot().performMouseInput {
            moveTo(Offset(fromX, DRAG_Y))
            press()
            moveTo(Offset(fromX + byX / 2f, DRAG_Y))
            moveTo(Offset(fromX + byX, DRAG_Y))
            release()
        }
        waitForIdle()
    }
}

private const val WIDTH = 1500f
private const val HEIGHT = 1000
private const val DRAG_Y = 400f
private const val LIST_SPLITTER_X = 232f
