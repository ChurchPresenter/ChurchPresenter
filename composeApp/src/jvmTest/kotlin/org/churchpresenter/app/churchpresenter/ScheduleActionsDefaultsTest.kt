package org.churchpresenter.app.churchpresenter

import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What the schedule's actions do before the tab has published its own: nothing, harmlessly. */
class ScheduleActionsDefaultsTest {

    @Test
    fun `with no schedule tab yet there is nothing to copy and nothing is opened or added`() = runBlocking {
        val actions = ScheduleActions()
        assertEquals(0, actions.libraryCopiesPending())
        actions.copyMediaIntoLibrary()
        assertFalse(actions.openScheduleFile(Paths.get("service.sched")))
        assertEquals(listOf("a.mp4"), actions.addFiles(listOf(File("a.mp4"))), "every file is reported as unusable")
    }

    @Test
    fun `two actions built alike are equal, since their defaults are shared`() {
        assertEquals(ScheduleActions(), ScheduleActions())
    }
}
