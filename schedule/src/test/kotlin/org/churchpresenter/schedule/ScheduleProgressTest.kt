@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How far the service has got: which rows are live, which are done, and how that shows. */
class ScheduleProgressTest {

    private val first = ScheduleItem.SongItem("a", 1, "First", "Hymnal")
    private val second = ScheduleItem.SongItem("b", 2, "Second", "Hymnal")
    private val verse = ScheduleItem.BibleVerseItem("v", "John", 3, 16, "For God so loved the world.")
    private val label = ScheduleItem.LabelItem("l", "Welcome", "#FFFFFF", "#203040")
    private val rows = listOf(label, first, second, verse)

    private fun advance(
        previous: ScheduleProgress,
        on: Set<String>,
        liveRowId: String? = null,
        selectedId: String? = null,
        still: Set<String> = on,
    ) = advanceProgress(
        previous,
        rows,
        ScheduleOnAir(liveRowId, selectedId, isOnAir = { it.id in on }, isStillOn = { it.id in still }),
    )

    @Test
    fun `a row on air is live, and done once it is replaced or cleared`() {
        val one = advance(ScheduleProgress(), setOf("a"))
        assertEquals(ScheduleProgress(liveIds = setOf("a")), one)

        val two = advance(one, setOf("b"))
        assertEquals(ScheduleProgress(liveIds = setOf("b"), doneIds = setOf("a")), two)

        val cleared = advance(two, emptySet())
        assertEquals(ScheduleProgress(doneIds = setOf("a", "b")), cleared)
    }

    @Test
    fun `a row gone back to is live again, and a skipped one is left alone`() {
        val after = advance(ScheduleProgress(doneIds = setOf("a")), setOf("a"))

        assertEquals(setOf("a"), after.liveIds)
        assertEquals(emptySet(), after.doneIds)
    }

    @Test
    fun `a song and a verse can both be live`() {
        assertEquals(setOf("a", "v"), advance(ScheduleProgress(), setOf("a", "v")).liveIds)
    }

    @Test
    fun `of two rows of a kind, the one the Schedule put up wins`() {
        assertEquals(setOf("b"), advance(ScheduleProgress(), setOf("a", "b"), liveRowId = "b").liveIds)
    }

    @Test
    fun `then the one already live, then the selected one, then the first not done`() {
        val already = ScheduleProgress(liveIds = setOf("b"))
        assertEquals(setOf("b"), advance(already, setOf("a", "b")).liveIds)
        assertEquals(setOf("b"), advance(ScheduleProgress(), setOf("a", "b"), selectedId = "b").liveIds)
        assertEquals(setOf("b"), advance(ScheduleProgress(doneIds = setOf("a")), setOf("a", "b")).liveIds)
        assertEquals(setOf("a"), advance(ScheduleProgress(doneIds = setOf("a", "b")), setOf("a", "b")).liveIds)
    }

    @Test
    fun `a live row stays live while it is still on, though no longer enough to start it`() {
        val live = ScheduleProgress(liveIds = setOf("a"))

        assertEquals(live, advance(live, on = emptySet(), still = setOf("a")))
    }

    @Test
    fun `a label is never live`() {
        assertEquals(ScheduleProgress(), advance(ScheduleProgress(), setOf("l")))
    }

    private fun ScheduleViewModel.songId() = scheduleItems.first { it is ScheduleItem.SongItem }.id

    private fun ScheduleViewModel.goOver() {
        trackProgress(isOnAir = { it.id == songId() }, isStillOn = { it.id == songId() })
        trackProgress(isOnAir = { false }, isStillOn = { false })
    }

    @Test
    fun `reset forgets the done rows and keeps the live ones`() = scheduleTab(seed = { seedService() }) { vm, _ ->
        runOnIdle {
            vm.progress = ScheduleProgress(liveIds = setOf("x"), doneIds = setOf(vm.songId()))
            vm.resetProgress()
        }

        assertEquals(ScheduleProgress(liveIds = setOf("x")), vm.progress)
    }

    @Test
    fun `mark not done forgets one row and keeps the others`() = scheduleTab(seed = { seedService() }) { vm, _ ->
        runOnIdle {
            vm.progress = ScheduleProgress(liveIds = setOf("x"), doneIds = setOf(vm.songId(), "y"))
            vm.markNotDone(vm.songId())
        }

        assertEquals(ScheduleProgress(liveIds = setOf("x"), doneIds = setOf("y")), vm.progress)
    }

    private fun ComposeUiTest.notDoneButtons() =
        onAllNodes(hasTestTag(SCHEDULE_ROW_NOT_DONE_TAG)).fetchSemanticsNodes(atLeastOneRootRequired = false).size

    /** Only a done row offers the ↺, and pressing it brings back that row alone. */
    private fun ComposeUiTest.markNotDoneFromTheRow(vm: ScheduleViewModel) {
        assertEquals(0, notDoneButtons(), "no row is done, so none offers it")

        runOnIdle { vm.goOver() }
        waitForIdle()
        assertEquals(1, notDoneButtons(), "the done row offers it")

        taggedButton(SCHEDULE_ROW_NOT_DONE_TAG).performClick()
        waitForIdle()

        assertTrue(vm.progress.doneIds.isEmpty())
        assertEquals(0, onAllNodes(saysDone).fetchSemanticsNodes(atLeastOneRootRequired = false).size)
        assertEquals(0, notDoneButtons(), "and once it is not done it stops offering it")
    }

    @Test
    fun `a done row's hover buttons put it back`() =
        scheduleTab(seed = { seedService() }) { vm, _ -> markNotDoneFromTheRow(vm) }

    @Test
    fun `a done row's buttons under the title put it back`() =
        scheduleTab(rowButtons = ScheduleRowButtons.UNDER_TITLE, seed = { seedService() }) { vm, _ ->
            markNotDoneFromTheRow(vm)
        }

    @Test
    fun `the toolbar's Reset progress waits for a done row, then forgets them all`() =
        scheduleTab(seed = { seedService() }) { vm, _ ->
            taggedButton(ScheduleToolbarTags.RESET_PROGRESS).assertIsNotEnabled()

            runOnIdle { vm.goOver() }
            waitForIdle()
            taggedButton(ScheduleToolbarTags.RESET_PROGRESS).assertIsEnabled().performClick()
            waitForIdle()

            assertTrue(vm.progress.doneIds.isEmpty())
            taggedButton(ScheduleToolbarTags.RESET_PROGRESS).assertIsNotEnabled()
        }

    @Test
    fun `the toolbar's Reset progress can be hidden`() =
        scheduleTab(
            hiddenToolbarButtons = setOf(ScheduleToolbarButton.RESET_PROGRESS.name),
            seed = { seedService() },
        ) { _, _ ->
            assertEquals(0, onAllNodes(hasTestTag(ScheduleToolbarTags.RESET_PROGRESS)).fetchSemanticsNodes(false).size)
        }

    @Test
    fun `clearing or starting a new schedule forgets progress`() =
        scheduleTab(seed = { seedService() }) { vm, _ ->
            runOnIdle { vm.goOver() }
            assertEquals(1, vm.progress.doneIds.size)

            runOnIdle { vm.clearSchedule() }
            assertEquals(ScheduleProgress(), vm.progress)

            runOnIdle {
                vm.seedService()
                vm.goOver()
                vm.newSchedule()
            }
            assertEquals(ScheduleProgress(), vm.progress)
        }

    @Test
    fun `a row pinned to a time shows it as fixed, not estimated`() = scheduleTab { vm, _ ->
        runOnIdle { vm.addRow(first, RowTiming(startAt = "10:30")) }

        val time = vm.rowTimes().values.single()

        assertFalse(time.estimated)
        assertTrue("10:30" in time.text, time.text)
    }

    @Test
    fun `a done row under the pointer is still said to be done`() = scheduleTab(seed = { seedService() }) { vm, _ ->
        runOnIdle { vm.goOver() }
        waitForIdle()

        onNodeWithText("Amazing Grace", substring = true).performMouseInput { moveTo(center) }
        waitForIdle()

        onAllNodes(saysDone)[0].assertIsDisplayed()
    }

    private val saysDone = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Done")

    /** The menu's Reset progress action, not its namesake in the Buttons show/hide list. */
    private val resetAction = hasText("Reset progress") and !isToggleable()

    @Test
    fun `a done row says so, and Reset progress puts it back`() = scheduleTab(seed = { seedService() }) { vm, _ ->
        fun done() = onAllNodes(saysDone).fetchSemanticsNodes(atLeastOneRootRequired = false).size
        assertEquals(0, done())

        runOnIdle { vm.goOver() }
        waitForIdle()
        assertEquals(1, done())

        taggedButton(ScheduleToolbarTags.OPTIONS).performClick()
        waitForIdle()
        onNode(resetAction).performClick()
        waitForIdle()

        assertEquals(0, done())
        assertTrue(vm.progress.doneIds.isEmpty())
    }

    @Test
    fun `with nothing done the menu offers no reset`() = scheduleTab(seed = { seedService() }) { _, _ ->
        taggedButton(ScheduleToolbarTags.OPTIONS).performClick()
        waitForIdle()

        assertEquals(0, onAllNodes(resetAction).fetchSemanticsNodes(false).size)
    }

    @Test
    fun `rows with no start have no times, and a timed service gives its rows theirs`() =
        scheduleTab(seed = { seedService() }) { vm, _ ->
            assertTrue(vm.rowTimes().isEmpty())

            runOnIdle { vm._serviceStartTime.value = "10:00" }

            val times = vm.rowTimes()
            assertTrue(times.isNotEmpty())
            assertFalse(times.values.any { it.text.isBlank() })
        }
}
