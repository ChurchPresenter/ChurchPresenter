@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.runBlocking
import org.churchpresenter.calendar.model.PlanDrift
import org.churchpresenter.core.models.schedule.ScheduleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleLocalsDefaultsTest {

    @Test
    fun `outside the app the tab's locals open nothing, picture nothing and mark no drift`() {
        var thumbnails: ScheduleThumbnails? = null
        var drift: PlanDrift? = PlanDrift(seconds = 1, exact = true)
        var opened = false
        runComposeUiTest {
            setContent {
                LocalOpenCalendar.current()
                opened = true
                thumbnails = LocalScheduleThumbnails.current
                drift = LocalLiveDrift.current
            }
            waitForIdle()
        }
        assertTrue(opened)
        assertNull(drift)
        assertNull(runBlocking { checkNotNull(thumbnails).thumbnail(ScheduleItem.SongItem("s", 1, "T", "B", "B::1")) })
    }

    @Test
    fun `a schedule file is written as version 2`() {
        assertEquals(2, ScheduleFileV2(items = emptyList()).version)
    }
}
