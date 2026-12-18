@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The main screen's three panels drawn on their own, with stand-in contents: the two collapse
 * toggles and the two drag handles, and which saved layout -- windowed or maximized -- each writes.
 */
class MainDesktopPanelsUiTest {

    private val collapse = "Collapse Schedule"
    private val expand = "Expand Schedule"

    private class Seen {
        val changes = mutableListOf<(AppSettings) -> AppSettings>()
        val geometries = mutableListOf<PreviewPanelGeometry>()
        fun applied(start: AppSettings = AppSettings()) = changes.fold(start) { s, change -> change(s) }
    }

    private fun panels(
        placement: WindowPlacement? = null,
        settings: AppSettings = AppSettings(),
        block: ComposeUiTest.(Seen) -> Unit,
    ) = runComposeUiTest {
        val seen = Seen()
        setContent {
            val window = placement?.let { WindowState(placement = it) }
            CompositionLocalProvider(LocalMainWindowState provides window) {
                MaterialTheme {
                    MainDesktopPanels(
                        appSettings = settings,
                        onSettingsChange = { seen.changes += it },
                        opensWindows = false,
                        slots = MainDesktopPanelSlots(
                            scheduleSidebar = { modifier -> Box(modifier.testTag("schedule")) },
                            mainTabArea = { modifier -> Box(modifier.testTag("tabs")) },
                            previewSidebar = { geometry ->
                                seen.geometries += geometry
                                // A stand-in with a size of its own, so where it sits can be told.
                                Box(Modifier.fillMaxHeight().width(80.dp).testTag("preview"))
                            },
                        ),
                    )
                }
            }
        }
        waitForIdle()
        block(seen)
    }

    /** Drags the handle whose collapse toggle is [index] by [dx], starting above the toggle. */
    private fun ComposeUiTest.dragHandle(index: Int, dx: Float) {
        val toggle = onAllNodesWithContentDescription(collapse)[index].fetchSemanticsNode().boundsInRoot
        val start = Offset(toggle.center.x, toggle.top - 80f)
        onRoot().performMouseInput {
            moveTo(start)
            press()
            repeat(5) { moveBy(Offset(dx / 5, 0f)) }
            release()
        }
        waitForIdle()
    }

    @Test
    fun `collapsing both panels writes the maximized layout when no window is known`() = panels { seen ->
        onAllNodesWithContentDescription(collapse)[0].performClick()
        waitForIdle()
        onAllNodesWithContentDescription(collapse)[0].performClick()
        waitForIdle()
        val settings = seen.applied()
        assertTrue(settings.maximizedLayout.schedulePanelCollapsed)
        assertTrue(settings.maximizedLayout.previewPanelCollapsed)
        assertEquals(AppSettings().windowedLayout, settings.windowedLayout, "the windowed layout is left alone")
        assertEquals(2, onAllNodesWithContentDescription(expand).fetchSemanticsNodes().size)
        assertTrue(seen.geometries.last().collapsed)
    }

    @Test
    fun `a floating window collapses and reopens the windowed layout`() =
        panels(placement = WindowPlacement.Floating) { seen ->
            onAllNodesWithContentDescription(collapse)[0].performClick()
            waitForIdle()
            assertTrue(seen.applied().windowedLayout.schedulePanelCollapsed)
            onAllNodesWithContentDescription(expand)[0].performClick()
            waitForIdle()
            assertEquals(false, seen.applied().windowedLayout.schedulePanelCollapsed)
            onNodeWithTag("schedule").assertExists()
        }

    @Test
    fun `dragging the schedule handle saves the new schedule width`() =
        panels(placement = WindowPlacement.Floating) { seen ->
            val before = AppSettings().windowedLayout.schedulePanelWidthDp
            dragHandle(index = 0, dx = 60f)
            val saved = seen.applied().windowedLayout.schedulePanelWidthDp
            assertNotEquals(before, saved, "the drag's end persists the width it reached")
        }

    @Test
    fun `dragging the preview handle left widens and saves the preview`() = panels { seen ->
        val before = AppSettings().maximizedLayout.previewPanelWidthDp
        dragHandle(index = 1, dx = -60f)
        val saved = seen.applied().maximizedLayout.previewPanelWidthDp
        assertNotEquals(before, saved)
        assertTrue(seen.geometries.last().previewPanelPx > 0f)
    }

    @Test
    fun `new settings and a new handler are taken without leaving`() = runComposeUiTest {
        var settings by mutableStateOf(AppSettings())
        var latest = 0
        var onChange by mutableStateOf<((AppSettings) -> AppSettings) -> Unit>({ latest = 1 })
        setContent {
            MaterialTheme {
                MainDesktopPanels(
                    appSettings = settings,
                    onSettingsChange = onChange,
                    slots = MainDesktopPanelSlots(
                        scheduleSidebar = { modifier -> Box(modifier.testTag("schedule")) },
                        mainTabArea = { modifier -> Box(modifier.testTag("tabs")) },
                        previewSidebar = { Box(Modifier.fillMaxHeight().testTag("preview")) },
                    ),
                )
            }
        }
        waitForIdle()
        settings = AppSettings(quickBackgroundsExpanded = true)
        waitForIdle()
        onChange = { latest = 2 }
        waitForIdle()
        onAllNodesWithContentDescription(collapse)[1].performClick()
        waitForIdle()
        assertEquals(2, latest, "the toggle after the swap reaches the new handler")
    }

    private val stacked = AppSettings(mainLayoutMode = Constants.MAIN_LAYOUT_STACKED)

    private fun ComposeUiTest.bounds(tag: String) = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun AppSettings.withCollapsed(schedule: Boolean, preview: Boolean) = copy(
        maximizedLayout = maximizedLayout.copy(
            schedulePanelCollapsed = schedule,
            previewPanelCollapsed = preview,
        ),
    )

    @Test
    fun `the stacked layout puts the schedule and the preview over the tabs`() = panels(settings = stacked) {
        val schedule = bounds("schedule")
        val preview = bounds("preview")
        val tabs = bounds("tabs")
        assertTrue(schedule.bottom <= tabs.top && preview.bottom <= tabs.top, "both sit above the tabs")
        assertTrue(schedule.right <= preview.left, "the schedule first, the preview filling the rest")
        assertEquals(onRoot().fetchSemanticsNode().boundsInRoot.width, tabs.width, "the tabs span the window")
    }

    @Test
    fun `the stacked layout swapped puts the preview first`() =
        panels(settings = stacked.copy(mainLayoutSwapped = true)) {
            assertTrue(bounds("preview").right <= bounds("schedule").left)
        }

    @Test
    fun `stacked with the preview hidden the schedule fills the row`() =
        panels(settings = stacked.withCollapsed(schedule = false, preview = true)) {
            onNodeWithTag("preview").assertDoesNotExist()
            assertEquals(onRoot().fetchSemanticsNode().boundsInRoot.width, bounds("schedule").width)
        }

    @Test
    fun `stacked with both hidden the tabs take the whole window`() =
        panels(settings = stacked.withCollapsed(schedule = true, preview = true)) {
            onNodeWithTag("schedule").assertDoesNotExist()
            onNodeWithTag("preview").assertDoesNotExist()
            assertEquals(onRoot().fetchSemanticsNode().boundsInRoot.height, bounds("tabs").height)
        }

    @Test
    fun `dragging the divider under the stacked panels saves the height of the top row`() =
        panels(settings = stacked) { seen ->
            val before = bounds("tabs").top
            val start = Offset(bounds("tabs").center.x, before - 2f)
            onRoot().performMouseInput {
                moveTo(start)
                press()
                repeat(5) { moveBy(Offset(0f, 8f)) }
                release()
            }
            waitForIdle()
            assertTrue(bounds("tabs").top > before, "the tabs moved down with the divider")
            assertNotEquals(stacked.stackedTopHeightDp, seen.applied(stacked).stackedTopHeightDp)
        }

    @Test
    fun `swapped columns mirror the panels`() = panels(settings = AppSettings(mainLayoutSwapped = true)) {
        assertTrue(bounds("preview").right <= bounds("tabs").left)
        assertTrue(bounds("tabs").right <= bounds("schedule").left)
    }

    @Test
    fun `a schedule popped out leaves the main window, tabs and preview behind`() =
        panels(settings = AppSettings(scheduleDetached = true)) {
            onNodeWithTag("schedule").assertDoesNotExist()
            onNodeWithTag("tabs").assertExists()
            onNodeWithTag("preview").assertExists()
        }

    @Test
    fun `a preview popped out leaves the main window, schedule and tabs behind`() =
        panels(settings = AppSettings(previewDetached = true)) { seen ->
            onNodeWithTag("preview").assertDoesNotExist()
            onNodeWithTag("schedule").assertExists()
            assertTrue(seen.geometries.isEmpty())
        }

    @Test
    fun `stacked with the schedule popped out has only the preview above the tabs`() =
        panels(settings = stacked.copy(scheduleDetached = true)) {
            onNodeWithTag("schedule").assertDoesNotExist()
            assertTrue(bounds("preview").bottom <= bounds("tabs").top)
        }

    @Test
    fun `Show schedule from the menu reopens a panel that was collapsed`() = runComposeUiTest {
        var settings by mutableStateOf(AppSettings().withCollapsed(schedule = true, preview = false))
        setContent {
            MaterialTheme {
                MainDesktopPanels(
                    appSettings = settings,
                    onSettingsChange = {},
                    opensWindows = false,
                    slots = MainDesktopPanelSlots(
                        scheduleSidebar = { modifier -> Box(modifier.testTag("schedule")) },
                        mainTabArea = { modifier -> Box(modifier.testTag("tabs")) },
                        previewSidebar = { Box(Modifier.fillMaxHeight().testTag("preview")) },
                    ),
                )
            }
        }
        waitForIdle()
        onNodeWithTag("schedule").assertDoesNotExist()
        settings = AppSettings().withCollapsed(schedule = false, preview = false)
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("schedule").assertExists()
    }
}
