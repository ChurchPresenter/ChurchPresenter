package org.churchpresenter.profiles

import kotlin.test.Test
import kotlin.test.assertEquals

class OpacityColorFieldTest {

    @Test
    fun `the opacity goes in front of the colour as its alpha byte`() {
        assertEquals("#80112233", withOpacity("#112233", 0.5f))
        assertEquals("#FF112233", withOpacity("#112233", 2f))
        assertEquals("#00112233", withOpacity("#112233", -1f))
    }

    @Test
    fun `a value that is not a colour is passed through`() {
        assertEquals("not a colour", withOpacity("not a colour", 0.5f))
    }
}
