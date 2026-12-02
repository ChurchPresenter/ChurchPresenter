package org.churchpresenter.macros

import androidx.compose.ui.graphics.Color
import org.churchpresenter.schedule.ActionKind
import org.churchpresenter.settings.Macro
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MacroHelpersTest {

    @Test
    fun `parseMacroColor reads only #RRGGBB`() {
        assertEquals(Color(0xFF112233), parseMacroColor(" #112233 "))
        assertNull(parseMacroColor("#1122"))
        assertNull(parseMacroColor(""))
    }

    @Test
    fun `macroColor takes its own, its place's, or the first swatch`() {
        assertEquals(Color(0xFF112233), macroColor(Macro("a", "A", color = "#112233"), 0))
        assertEquals(parseMacroColor(MACRO_SWATCHES[1]), macroColor(Macro("a", "A"), 1))
        assertEquals(parseMacroColor(MACRO_SWATCHES[0]), macroColor(Macro("a", "A", color = "red"), 3))
    }

    @Test
    fun `macroBackground is null for the theme's key`() {
        assertNull(macroBackground(Macro("a", "A")))
        assertEquals(Color(0xFF000000), macroBackground(Macro("a", "A", background = "#000000")))
    }

    @Test
    fun `initials take two words' first letters or one word's first two`() {
        assertEquals("AC", initials("Altar  Call now"))
        assertEquals("SE", initials("Sermon"))
        assertEquals("?", initials("   "))
    }

    @Test
    fun `iconLabel reads a code name as words`() {
        assertEquals("Music note", iconLabel("MusicNote"))
        assertEquals("3d rotation", iconLabel("_3dRotation"))
        assertEquals("Tv", iconLabel("Tv"))
        assertEquals("Hdr on", iconLabel("HDROn"))
        assertEquals("__", iconLabel("__"))
    }

    @Test
    fun `MacroIcons finds an icon once, and none for a blank or unknown name`() {
        val church = assertNotNull(MacroIcons.icon("Church"))
        assertSame(church, MacroIcons.icon("Church"))
        assertNull(MacroIcons.icon(""))
        assertNull(MacroIcons.icon("NoSuchIconAtAll"))
        assertNull(MacroIcons.icon("NoSuchIconAtAll"))
    }

    @Test
    fun `allNames lists the suggested first, then every other icon once`() {
        val names = MacroIcons.allNames()
        assertEquals(MacroIcons.suggested, names.take(MacroIcons.suggested.size))
        assertTrue(names.size > 1000)
        assertTrue("Add" in names)
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `a kind's group is the one listing it, flow for none`() {
        assertEquals(MacroActionGroup.DISPLAY, MacroActionGroup.of(ActionKind.CLEAR_ALL))
        assertEquals(MacroActionGroup.NAVIGATION, MacroActionGroup.of(ActionKind.SELECT_TAB))
        assertEquals(MacroActionGroup.FLOW, MacroActionGroup.of(null))
        assertEquals(MacroActionGroup.FLOW, MacroActionGroup.of(ActionKind.MESSAGE))
    }

    @Test
    fun `run progress goes from the first step to done`() {
        assertEquals(0.5f, MacroRunStatus("a", 0, 2).progress)
        assertEquals(1f, MacroRunStatus("a", 0, 0).progress)
    }
}
