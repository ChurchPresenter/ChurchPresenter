@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The row menu -- opened by a row's ⋮ under Play and menu, and by a right-click in every layout --
 * and the choice of which buttons a row shows.
 */
class ScheduleRowMenuTest {

    private fun titles(items: List<ScheduleItem>) = items.map { it.displayText }

    private fun ComposeUiTest.row(text: String) = onAllNodes(hasText(text, substring = true))[0]

    private fun ComposeUiTest.rightClick(text: String) {
        row(text).performMouseInput { click(center, MouseButton.Secondary) }
        waitForIdle()
    }

    /** The menu's own line, not the hover button of the same name, which is an icon. */
    private fun ComposeUiTest.pick(label: String) {
        onNodeWithText(label).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.openMore(index: Int) {
        onAllNodesWithTag(SCHEDULE_ROW_MORE_BUTTON_TAG)[index].performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun ComposeUiTest.count(description: String) =
        onAllNodesWithContentDescription(description).fetchSemanticsNodes().size

    private fun menuTab(
        rowButtons: ScheduleRowButtons = ScheduleRowButtons.OVER_TITLE,
        block: ComposeUiTest.(ScheduleViewModel, ScheduleReports) -> Unit,
    ) = scheduleTab(rowButtons = rowButtons, seed = { seedService() }, block = block)

    @Test
    fun `play and menu leaves each row only its first button and the menu`() =
        menuTab(ScheduleRowButtons.PLAY_AND_MENU) { vm, _ ->
            val rows = vm.scheduleItems.size
            assertEquals(rows, onAllNodesWithTag(SCHEDULE_ROW_MORE_BUTTON_TAG).fetchSemanticsNodes().size)
            assertEquals(rows - 1, count(ScheduleLabel.GO_LIVE), "every item keeps Go Live")
            assertEquals(1, count(ScheduleLabel.EDIT_LABEL), "the section keeps Edit Label")
            assertEquals(0, count(ScheduleLabel.REMOVE))
            assertEquals(0, count(ScheduleLabel.MOVE_UP))
        }

    @Test
    fun `the other layouts have no menu button`() = menuTab { _, _ ->
        assertEquals(0, onAllNodesWithTag(SCHEDULE_ROW_MORE_BUTTON_TAG).fetchSemanticsNodes().size)
    }

    @Test
    fun `the menu button moves and removes its own row`() =
        menuTab(ScheduleRowButtons.PLAY_AND_MENU) { vm, _ ->
            val before = titles(vm.scheduleItems)

            openMore(1)
            pick(ScheduleLabel.MOVE_DOWN)
            assertEquals(listOf(before[0], before[2], before[1], before[3]), titles(vm.scheduleItems))

            openMore(2)
            pick(ScheduleLabel.MOVE_UP)
            assertEquals(before, titles(vm.scheduleItems))

            openMore(1)
            pick(ScheduleLabel.REMOVE)
            assertEquals(before - before[1], titles(vm.scheduleItems))
        }

    @Test
    fun `a right-click opens the menu without selecting or presenting`() = menuTab { vm, reports ->
        rightClick("Amazing Grace")
        onNodeWithText(ScheduleLabel.GO_LIVE).assertExists()
        assertEquals(null, vm.selectedItemId)
        assertTrue(reports.clicked.isEmpty() && reports.presented.isEmpty())
    }

    @Test
    fun `two quick right-clicks do not put a row live`() = menuTab { _, reports ->
        row("Amazing Grace").performMouseInput {
            click(center, MouseButton.Secondary)
            click(center, MouseButton.Secondary)
        }
        waitForIdle()
        assertTrue(reports.presented.isEmpty())
    }

    @Test
    fun `go live from the menu presents that row`() = menuTab { _, reports ->
        rightClick("Amazing Grace")
        pick(ScheduleLabel.GO_LIVE)
        assertEquals(listOf("Amazing Grace"), reports.presented.map { (it as ScheduleItem.SongItem).title })
    }

    @Test
    fun `note from the menu opens the note editor`() = menuTab { _, _ ->
        rightClick("Amazing Grace")
        pick(ScheduleLabel.NOTE)
        button(ScheduleLabel.NOTE_SAVE).assertExists()
    }

    @Test
    fun `a section's menu edits its label`() = menuTab { _, reports ->
        rightClick("Welcome")
        onNodeWithText(ScheduleLabel.GO_LIVE).assertDoesNotExist()
        pick(ScheduleLabel.EDIT_LABEL)
        assertEquals(1, reports.editedLabels.size)
    }

    /** Composed on its own: the dialog the pick opens is a window, which a headless run cannot make. */
    @Test
    fun `actions in the menu asks for the actions editor, and closes the menu`() = runComposeUiTest {
        val asked = mutableListOf<String>()
        val item = ScheduleItem.SongItem("s", 42, "Amazing Grace", "Hymnal")
        val actions = RowMenuActions({}, {}, {}, {}, {}, { asked += "actions" }, null, {})
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalShowControlEnabled provides true) {
                    ScheduleRowMenu(item, actions) { asked += "closed" }
                }
            }
        }
        pick("Actions")
        assertEquals(listOf("closed", "actions"), asked)
    }

    @Test
    fun `a done row's menu marks it not done`() = menuTab { vm, _ ->
        val id = vm.scheduleItems[1].id
        runOnIdle { vm.progress = ScheduleProgress(doneIds = setOf(id)) }
        waitForIdle()

        rightClick("Amazing Grace")
        pick("Mark as not done")
        assertTrue(vm.progress.doneIds.isEmpty())
    }

    @Test
    fun `the line under the title opens the menu too`() = menuTab(ScheduleRowButtons.UNDER_TITLE) { _, reports ->
        onAllNodesWithTag(SCHEDULE_ROW_LEGACY_ACTIONS_TAG)[1]
            .performMouseInput { click(center, MouseButton.Secondary) }
        waitForIdle()
        onNodeWithText(ScheduleLabel.REMOVE).assertExists()
        assertTrue(reports.clicked.isEmpty())
    }

    @Test
    fun `the options menu asks for play and menu`() = menuTab { _, reports ->
        taggedButton(ScheduleToolbarTags.OPTIONS).performClick()
        waitForIdle()
        taggedButton(ScheduleRowButtons.PLAY_AND_MENU.menuTag).performClick()
        waitForIdle()
        assertEquals(listOf(ScheduleRowButtons.PLAY_AND_MENU), reports.rowButtonsChanges)
    }
}
