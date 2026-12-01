package org.churchpresenter.showcontrol

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimeOfDayTest {

    @Test
    fun `a time is read as an operator types it`() {
        assertEquals(LocalTime.of(6, 0), parseTimeOfDay("6:00"))
        assertEquals(LocalTime.of(6, 0), parseTimeOfDay("06:00"))
        assertEquals(LocalTime.of(18, 30, 15), parseTimeOfDay(" 18:30:15 "))
        assertEquals(LocalTime.of(18, 0), parseTimeOfDay("6:00 pm"))
        assertEquals(LocalTime.of(18, 0), parseTimeOfDay("6pm"))
        assertEquals(LocalTime.of(6, 30, 5), parseTimeOfDay("6:30:05am"))
        assertEquals(LocalTime.of(0, 15), parseTimeOfDay("12:15 AM"))
    }

    @Test
    fun `what is not a time is none`() {
        assertNull(parseTimeOfDay(""))
        assertNull(parseTimeOfDay("   "))
        assertNull(parseTimeOfDay("noon"))
        assertNull(parseTimeOfDay("25:00"))
        assertNull(parseTimeOfDay("6:7"))
    }
}
