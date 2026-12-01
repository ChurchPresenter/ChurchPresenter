package org.churchpresenter.settings

import org.churchpresenter.showcontrol.Action
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MacroFileTest {

    @Test
    fun `a macro keeps its icon, both its colors and its steps through the macros file`() {
        val macros = listOf(
            Macro(
                id = "m1",
                name = "Walk in",
                actions = listOf(Action.ClearAll, Action.Repeat(2), Action.Wait(1.0)),
                icon = "Church",
                color = "#5B8DEF",
                background = "#1E3540",
                keySlot = 1,
            ),
            Macro(id = "m2", name = "Blank"),
        )
        val read = macrosFromJson(macrosToJson(macros))
        assertEquals(macros, read)
        assertEquals("", read?.get(1)?.background, "no background is the theme's own key")
    }

    @Test
    fun `a file that is not a macros file is none`() {
        assertNull(macrosFromJson("{ not macros"))
    }
}
