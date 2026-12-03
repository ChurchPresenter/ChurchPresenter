package org.churchpresenter.dialogs

import androidx.compose.ui.graphics.Color
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.models.ShortcutAction
import kotlin.test.Test
import kotlin.test.assertEquals

class ShortcutMacroOwnersTest {
    @Test
    fun `only a slot with a macro in it has an owner`() {
        val owners = macroOwners(listOf(Macro(id = "a", name = "Welcome", color = "#FF0000", keySlot = 2)))

        assertEquals(setOf(ShortcutAction.MACRO_2), owners.keys)
        assertEquals("Welcome" to Color(0xFFFF0000), owners[ShortcutAction.MACRO_2])
    }
}
