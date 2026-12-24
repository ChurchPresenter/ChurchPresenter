package org.churchpresenter.schedule

import kotlin.test.Test
import kotlin.test.assertEquals

class ScheduleRowButtonsTest {

    @Test
    fun `a saved choice wins over the old switch`() {
        ScheduleRowButtons.entries.forEach {
            assertEquals(it, ScheduleRowButtons.fromSettings(it.name, underTitle = true))
        }
    }

    @Test
    fun `with nothing saved the old switch decides`() {
        assertEquals(ScheduleRowButtons.UNDER_TITLE, ScheduleRowButtons.fromSettings("", underTitle = true))
        assertEquals(ScheduleRowButtons.OVER_TITLE, ScheduleRowButtons.fromSettings("", underTitle = false))
    }

    @Test
    fun `a name this build does not know falls back to the old switch`() {
        assertEquals(ScheduleRowButtons.UNDER_TITLE, ScheduleRowButtons.fromSettings("LATER", underTitle = true))
    }
}
