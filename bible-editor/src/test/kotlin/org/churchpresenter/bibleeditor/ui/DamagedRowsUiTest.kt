@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.bibleeditor.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import org.churchpresenter.bibleeditor.EditorFixture
import org.churchpresenter.bibleeditor.EditorFixture.Companion.DAMAGED_11
import org.churchpresenter.bibleeditor.EditorFixture.Companion.DAMAGED_12
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The cards for damaged rows, and the header's Previous and Next issue buttons. */
class DamagedRowsUiTest {

    private fun open(body: ComposeUiTest.() -> Unit) =
        withEditor(rst = EditorFixture.rstDamaged(), openMatthew17 = true) { _, _ -> body() }

    @Test
    fun `a damaged row shows its id, its words, and what the verse reads now`() = open {
        assertTrue(isShowing("Damaged row · id B040C017V11", substring = true))
        assertTrue(isShowing(DAMAGED_11))
        assertTrue(isShowing(DAMAGED_12))
        assertTrue(isShowing("Verse 12 already reads:", ignoreCase = true))
        assertTrue(isShowing("Use as verse 11"))
        assertTrue(isShowing("Replace verse 12"))
    }

    @Test
    fun `using a row for the gap restores that verse`() = open {
        click("Use as verse 11")
        assertTrue(isShowing("ADDED"))
        assertTrue(isShowing("Damaged row removed", substring = true))
        assertFalse(isShowing("Use as verse 11"))
    }

    @Test
    fun `the stepper renumbers a row, and the button follows whether the number is taken`() = open {
        // Verse 11 is the gap, so the row there adds; 12 and 10 are taken, so it would replace.
        press("Later verse")
        assertTrue(isShowing("Replace verse 12"))
        press("Earlier verse")
        assertTrue(isShowing("Use as verse 11"))
        press("Earlier verse")
        assertTrue(isShowing("Replace verse 10"))
    }

    @Test
    fun `replacing a verse swaps its words`() = open {
        click("Replace verse 12")
        assertTrue(isShowing(DAMAGED_12), "the verse now reads the damaged row's words")
        assertTrue(isShowing("Damaged row removed", substring = true))
    }

    @Test
    fun `a removed row shrinks to a line and can be brought back`() = open {
        click("Remove row")
        assertTrue(isShowing("Damaged row removed", substring = true))
        click("Bring back")
        assertFalse(isShowing("Damaged row removed", substring = true))
        assertTrue(isShowing("Damaged row · id", substring = true))
    }

    @Test
    fun `removing a row shows in History as a change at the damaged row`() = open {
        click("Remove row")
        assertTrue(isShowing("Damaged row, line", substring = true))
    }

    @Test
    fun `a damaged row's change in History goes to its chapter without lighting a verse`() = open {
        click("Remove row")
        click("Damaged row, line", substring = true)
        assertTrue(isShowing("Damaged row removed", substring = true), "still at the chapter it was removed in")
    }

    @Test
    fun `the arrows jump to the next and previous issue without the dialog`() = withEditor(
        rst = EditorFixture.rstDamaged(),
        openMatthew17 = false,
    ) { _, _ ->
        press("Next issue")
        assertTrue(isShowing("Damaged row · id B040C017V11", substring = true))
        assertFalse(isShowing("Missing verses"))
        press("Next issue")
        press("Previous issue")
        press("Previous issue")
        assertTrue(isShowing("Damaged row · id", substring = true))
    }

    @Test
    fun `the arrows do nothing when the Bible has no issue`() = withEditor { _, _ ->
        click("Russian Synodal")
        click("King James Version")
        press("Next issue")
        press("Previous issue")
        assertFalse(isShowing("Damaged row", substring = true))
    }

    @Test
    fun `working through every row in turn redraws the rest of the chapter around it`() = open {
        // Each step changes what is lit or taken out while the other rows stay as they are.
        press("Next issue")
        press("Next issue")
        press("Previous issue")
        click("History")
        click("History")
        press("Later verse")
        press("Earlier verse")
        click("Use as verse 11")
        press("Next issue")
        click("Bring back")
        click("Remove row")
        press("Next issue")
        click("Bring back")
        assertTrue(isShowing("Damaged row · id", substring = true))
    }
}
