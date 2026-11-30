@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** A press on a verse is either a click, known on release, or a drag that must select nothing. */
class BibleVerseDragTest {

    private val verse = "1. In the beginning"

    private class Presses {
        val clicked = mutableListOf<Int>()
        val doubled = mutableListOf<Int>()
        val dragged = mutableListOf<Int>()
    }

    private fun column(draggable: Boolean = true, block: ComposeUiTest.(Presses) -> Unit) = runComposeUiTest {
        val presses = Presses()
        val row: (Int) -> ScheduleItem? = { index ->
            presses.dragged += index
            ScheduleItem.BibleVerseItem("row", "Genesis", 1, 1, "In the beginning")
        }
        setContent {
            MaterialTheme {
                BibleVerseColumn(
                    verses = listOf(verse),
                    selectedIndex = -1,
                    onItemSelected = { presses.clicked += it },
                    onItemDoubleClicked = { presses.doubled += it },
                    dragRow = row.takeIf { draggable },
                )
            }
        }
        // The row's gesture detectors start on the first event they see, so one is spent on a hover.
        mouse { moveTo(center) }
        block(presses)
    }

    private fun ComposeUiTest.mouse(input: MouseInjectionScope.() -> Unit) {
        onNodeWithText(verse).performMouseInput(input)
        waitForIdle()
    }

    private fun MouseInjectionScope.pressAndTravel(distance: Float) {
        moveTo(Offset(20.dp.toPx(), center.y))
        press()
        repeat(STEPS) { moveBy(Offset(distance / STEPS, 0f)) }
    }

    @Test
    fun `a plain click waits for the release`() = column { presses ->
        mouse { pressAndTravel(0f) }
        assertEquals(emptyList(), presses.clicked)

        mouse { release() }

        assertEquals(listOf(0), presses.clicked)
    }

    @Test
    fun `a shaky click is still a click`() = column { presses ->
        mouse {
            pressAndTravel(VerseDragDistance.toPx() / 2)
            release()
        }

        assertEquals(listOf(0), presses.clicked)
        assertEquals(emptyList(), presses.dragged)
    }

    @Test
    fun `a drag takes the row and clicks nothing`() = column { presses ->
        mouse {
            pressAndTravel(VerseDragDistance.toPx() * 4)
            release()
        }

        assertEquals(listOf(0), presses.dragged)
        assertEquals(emptyList(), presses.clicked)
        assertEquals(emptyList(), presses.doubled)
    }

    @Test
    fun `travelling away clicks nothing even where nothing drags`() = column(draggable = false) { presses ->
        mouse {
            pressAndTravel(VerseDragDistance.toPx() * 4)
            release()
        }

        assertEquals(emptyList(), presses.dragged)
        assertEquals(emptyList(), presses.clicked)
    }

    @Test
    fun `the second release of a double click double clicks`() = column { presses ->
        mouse {
            click()
            click()
        }

        assertEquals(listOf(0), presses.clicked)
        assertEquals(listOf(0), presses.doubled)
    }

    @Test
    fun `dragging a verse in the tab leaves the selection and the output alone`() = bibleTab { vm, reports ->
        val published = reports.selectedVerses.size

        val third = onNodeWithText("3. And God said, Let there be light.")
        third.performMouseInput { moveTo(center) }
        waitForIdle()

        third.performMouseInput {
            moveTo(Offset(20.dp.toPx(), center.y))
            press()
            repeat(STEPS) { moveBy(Offset(VerseDragDistance.toPx(), 0f)) }
            release()
        }
        waitForIdle()

        assertEquals(0, vm.selectedVerseIndex.value)
        assertEquals(published, reports.selectedVerses.size)
        assertEquals(emptyList(), reports.scheduled, "only a drop on the schedule adds a row")
    }

    private companion object {
        const val STEPS = 8
    }
}
