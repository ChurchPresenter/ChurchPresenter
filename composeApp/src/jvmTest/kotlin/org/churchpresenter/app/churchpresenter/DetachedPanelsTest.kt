@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.FloatingWindowBounds
import org.churchpresenter.theme.AppThemeWrapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The panels popped out of the main window, with a stand-in for the window each one opens: which
 * windows open, what is in them, what closing one does, and when a moved window's bounds are kept.
 */
class DetachedPanelsTest {

    private class Opened(val title: String, val state: WindowState, val onClose: () -> Unit)

    private class Seen {
        val windows = mutableListOf<Opened>()
        val changes = mutableListOf<(AppSettings) -> AppSettings>()
        val geometries = mutableListOf<PreviewPanelGeometry>()
        fun applied(start: AppSettings) = changes.fold(start) { s, change -> change(s) }
    }

    private fun detached(settings: AppSettings, block: ComposeUiTest.(Seen) -> Unit) = runComposeUiTest {
        val seen = Seen()
        val host: DetachedWindowHost = { title, state, onClose, content ->
            seen.windows += Opened(title, state, onClose)
            content()
        }
        setContent {
            AppThemeWrapper {
                DetachedPanels(
                    appSettings = settings,
                    onSettingsChange = { seen.changes += it },
                    slots = MainDesktopPanelSlots(
                        scheduleSidebar = { modifier -> Box(modifier.testTag("schedule")) },
                        mainTabArea = { modifier -> Box(modifier.testTag("tabs")) },
                        previewSidebar = { geometry ->
                            seen.geometries += geometry
                            Box(Modifier.fillMaxHeight().testTag("preview"))
                        },
                    ),
                    windowFrame = { content: @Composable () -> Unit -> content() },
                    host = host,
                )
            }
        }
        waitForIdle()
        block(seen)
    }

    @Test
    fun `with nothing popped out no window opens`() = detached(AppSettings()) { seen ->
        assertTrue(seen.windows.isEmpty())
    }

    @Test
    fun `a popped out schedule gets a window holding the schedule`() =
        detached(AppSettings(scheduleDetached = true)) { seen ->
            assertEquals(1, seen.windows.size)
            assertEquals("Schedule — ChurchPresenter", seen.windows.single().title)
            onNodeWithTag("schedule").assertExists()
            assertTrue(seen.geometries.isEmpty(), "the preview stays where it was")
        }

    @Test
    fun `a popped out preview is drawn at the width of its window`() =
        detached(AppSettings(previewDetached = true)) { seen ->
            assertEquals("Live preview — ChurchPresenter", seen.windows.single().title)
            onNodeWithTag("preview").assertExists()
            val last = seen.geometries.last()
            assertFalse(last.collapsed)
            assertTrue(last.previewPanelPx > 0f, "the window's own width, not the side panel's")
            assertEquals(last.previewPanelPx, last.maxPreviewPx)
        }

    @Test
    fun `both panels can be popped out at once`() =
        detached(AppSettings(scheduleDetached = true, previewDetached = true)) { seen ->
            assertEquals(2, seen.windows.size)
        }

    @Test
    fun `closing a window docks its panel back and leaves the other alone`() = detached(
        AppSettings(scheduleDetached = true, previewDetached = true),
    ) { seen ->
        seen.windows.first { it.title.startsWith("Schedule") }.onClose()
        val after = seen.applied(AppSettings(scheduleDetached = true, previewDetached = true))
        assertFalse(after.scheduleDetached)
        assertTrue(after.previewDetached)
        seen.windows.first { it.title.startsWith("Live preview") }.onClose()
        assertFalse(seen.applied(AppSettings(previewDetached = true)).previewDetached)
    }

    @Test
    fun `a window never placed opens where the system puts it, at the size kept`() =
        detached(AppSettings(scheduleDetached = true)) { seen ->
            val state = seen.windows.single().state
            assertEquals(WindowPosition.PlatformDefault, state.position)
            assertEquals(DpSize(380.dp, 720.dp), state.size)
        }

    @Test
    fun `a window placed before opens at its kept position`() = detached(
        AppSettings(scheduleDetached = true, scheduleWindowBounds = FloatingWindowBounds(40, 60, 300, 500)),
    ) { seen ->
        val state = seen.windows.single().state
        assertEquals(WindowPosition(40.dp, 60.dp), state.position)
        assertEquals(DpSize(300.dp, 500.dp), state.size)
    }

    @Test
    fun `a moved window keeps its bounds once it has stayed put`() = detached(
        AppSettings(previewDetached = true, previewWindowBounds = FloatingWindowBounds(40, 60, 300, 500)),
    ) { seen ->
        val state = seen.windows.single().state
        state.position = WindowPosition(100.dp, 120.dp)
        state.size = DpSize(410.dp, 530.dp)
        mainClock.advanceTimeBy(300)
        assertTrue(seen.changes.isEmpty(), "still moving: nothing is saved yet")
        mainClock.advanceTimeBy(600)
        waitForIdle()
        assertEquals(
            FloatingWindowBounds(100, 120, 410, 530),
            seen.applied(AppSettings()).previewWindowBounds,
        )
    }

    @Test
    fun `a window the system placed saves nothing`() = detached(AppSettings(scheduleDetached = true)) { seen ->
        seen.windows.single().state.size = DpSize(500.dp, 600.dp)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        assertTrue(seen.changes.isEmpty(), "with no position of its own there is nothing to keep")
    }
}
