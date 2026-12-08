package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.window.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Asking for a tool window shows it and raises its counter, so one already open comes to the front. */
class ToolWindowRaiseTest {

    private val scope = CoroutineScope(SupervisorJob())
    private val root = AppRootState(
        object : ApplicationScope {
            override fun exitApplication() = Unit
        },
        scope,
        secondaryDisplays = { emptyList() },
    )

    @AfterTest
    fun cleanUp() {
        root.signageController?.stop()
        scope.cancel()
    }

    @Test
    fun `asking for the song library shows it and raises it each time`() {
        root.openSongLibrary()
        root.openSongLibrary()
        assertTrue(root.showSongLibraryWindow)
        assertEquals(2, root.songLibraryRaise)
    }

    @Test
    fun `asking for the style editor and memory monitor raises only their own counters`() {
        root.openStyleEditor()
        root.openMemoryMonitor()
        root.openMemoryMonitor()
        assertTrue(root.showStyleEditorWindow)
        assertTrue(root.showMemoryMonitorWindow)
        assertEquals(1, root.styleEditorRaise)
        assertEquals(2, root.memoryMonitorRaise)
        assertEquals(0, root.songLibraryRaise)
        assertEquals(0, root.converterRaise)
    }
}
