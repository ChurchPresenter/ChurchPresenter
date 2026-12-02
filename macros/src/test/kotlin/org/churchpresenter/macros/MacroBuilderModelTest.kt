package org.churchpresenter.macros

import org.churchpresenter.settings.MACRO_KEY_SLOTS
import org.churchpresenter.settings.Macro
import org.churchpresenter.showcontrol.Action
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MacroBuilderModelTest {

    private val wait = Action.Wait(2.0)
    private val next = Action.NextItem
    private val clear = Action.ClearAll

    private fun macros(count: Int) = (1..count).map { Macro(id = "m$it", name = "Macro $it") }

    @Test
    fun `an empty list starts with a new untitled macro picked`() {
        val model = MacroBuilderModel(emptyList(), startNew = false)
        assertEquals(1, model.drafts.size)
        assertEquals("", model.drafts[0].name)
        assertEquals(model.drafts[0].id, model.selectedId)
        assertEquals(1, model.drafts[0].keySlot)
        assertEquals(MACRO_SWATCHES[0], model.drafts[0].color)
    }

    @Test
    fun `opening with macros picks the first and numbers their slots by place`() {
        val model = MacroBuilderModel(macros(2).map { it.copy(keySlot = 9) }, startNew = false)
        assertEquals("m1", model.selectedId)
        assertEquals(listOf(1, 2), model.drafts.map { it.keySlot })
    }

    @Test
    fun `starting new adds a macro after the others and picks it`() {
        val model = MacroBuilderModel(macros(2), startNew = true)
        assertEquals(3, model.drafts.size)
        assertEquals("macro3", model.selectedId)
        assertEquals(3, model.drafts.last().keySlot)
        assertEquals(MACRO_SWATCHES[2], model.drafts.last().color)
    }

    @Test
    fun `select picks a macro and its first step`() {
        val model = MacroBuilderModel(macros(2), startNew = false)
        model.step = 3
        model.select("m2")
        assertEquals("m2", model.selected?.id)
        assertEquals(0, model.step)
    }

    @Test
    fun `edit changes only the macro picked, and nothing when none is`() {
        val model = MacroBuilderModel(macros(2), startNew = false)
        model.edit { it.copy(name = "Walk in") }
        assertEquals(listOf("Walk in", "Macro 2"), model.drafts.map { it.name })
        model.selectedId = "gone"
        model.edit { it.copy(name = "x") }
        assertEquals(listOf("Walk in", "Macro 2"), model.drafts.map { it.name })
        assertNull(model.selected)
    }

    @Test
    fun `deleting picks the one in its place, renumbers, and does nothing when none is picked`() {
        val model = MacroBuilderModel(macros(3), startNew = false)
        model.select("m2")
        model.step = 1
        model.delete(model.selectedId.orEmpty())
        assertEquals(listOf("m1", "m3"), model.drafts.map { it.id })
        assertEquals(listOf(1, 2), model.drafts.map { it.keySlot })
        assertEquals("m3", model.selectedId)
        assertEquals(0, model.step)
        model.delete(model.selectedId.orEmpty())
        assertEquals("m1", model.selectedId)
        model.delete(model.selectedId.orEmpty())
        assertTrue(model.drafts.isEmpty())
        assertNull(model.selectedId)
        model.delete(model.selectedId.orEmpty())
        assertTrue(model.drafts.isEmpty())
    }

    @Test
    fun `move reorders and renumbers, clamped, ignoring a bad place`() {
        val model = MacroBuilderModel(macros(3), startNew = false)
        model.move(0, 2)
        assertEquals(listOf("m2", "m3", "m1"), model.drafts.map { it.id })
        assertEquals(listOf(1, 2, 3), model.drafts.map { it.keySlot })
        model.move(2, -5)
        assertEquals(listOf("m1", "m2", "m3"), model.drafts.map { it.id })
        model.move(1, 1)
        model.move(7, 0)
        model.move(-1, 0)
        assertEquals(listOf("m1", "m2", "m3"), model.drafts.map { it.id })
    }

    @Test
    fun `macros past the last key slot get none`() {
        val model = MacroBuilderModel(macros(MACRO_KEY_SLOTS + 1), startNew = false)
        assertEquals(MACRO_KEY_SLOTS, model.drafts[MACRO_KEY_SLOTS - 1].keySlot)
        assertEquals(0, model.drafts.last().keySlot)
    }

    @Test
    fun `import adds each macro with an id of its own and picks the last`() {
        val model = MacroBuilderModel(macros(2), startNew = false)
        model.import(listOf(Macro(id = "m1", name = "Copy"), Macro(id = "other", name = "Other")))
        assertEquals(listOf("m1", "m2", "macro3", "macro4"), model.drafts.map { it.id })
        assertEquals(listOf(1, 2, 3, 4), model.drafts.map { it.keySlot })
        assertEquals("macro4", model.selectedId)
        val empty = MacroBuilderModel(emptyList(), startNew = false)
        empty.delete(empty.selectedId.orEmpty())
        empty.import(emptyList())
        assertNull(empty.selectedId)
    }

    @Test
    fun `saved names a blank macro by its id and trims the rest`() {
        val model = MacroBuilderModel(listOf(Macro("a", "  Walk in "), Macro("b", "  ")), startNew = false)
        assertEquals(listOf("Walk in", "b"), model.saved().map { it.name })
    }

    @Test
    fun `newMacroId skips ids already taken`() {
        assertEquals("macro1", newMacroId(emptyList()))
        assertEquals("macro3", newMacroId(listOf(Macro("macro2", ""), Macro("x", ""))))
        assertEquals("macro4", newMacroId(listOf(Macro("macro3", ""), Macro("x", ""))))
    }

    @Test
    fun `bySlotPosition numbers by place`() {
        assertEquals(listOf(1, 2), bySlotPosition(macros(2).map { it.copy(keySlot = 5) }).map { it.keySlot })
    }

    @Test
    fun `addStep adds after the step picked and picks it`() {
        val model = MacroBuilderModel(macros(1), startNew = false)
        model.addStep(wait)
        assertEquals(listOf<Action>(wait), model.selected?.actions)
        assertEquals(0, model.step)
        model.addStep(next)
        model.step = 0
        model.addStep(clear)
        assertEquals(listOf(wait, clear, next), model.selected?.actions)
        assertEquals(1, model.step)
        model.step = 10
        model.addStep(wait)
        assertEquals(4, model.selected?.actions?.size)
        assertEquals(3, model.step)
        model.selectedId = null
        model.addStep(wait)
        assertEquals(4, model.drafts[0].actions.size)
    }

    @Test
    fun `changeStep replaces a step`() {
        val model = MacroBuilderModel(listOf(Macro("a", "A", listOf(wait, next))), startNew = false)
        model.changeStep(1, clear)
        assertEquals(listOf(wait, clear), model.selected?.actions)
    }

    @Test
    fun `removeStep keeps it for undo and keeps the step picked in range`() {
        val model = MacroBuilderModel(listOf(Macro("a", "A", listOf(wait, next, clear))), startNew = false)
        model.step = 2
        model.removeStep(2)
        assertEquals(listOf(wait, next), model.selected?.actions)
        assertEquals(RemovedStep("a", 2, clear), model.removed)
        assertEquals(1, model.step)
        model.removeStep(9)
        assertEquals(2, model.selected?.actions?.size)
        model.removeStep(0)
        model.removeStep(0)
        assertEquals(0, model.step)
        model.selectedId = null
        model.removeStep(0)
        assertEquals(RemovedStep("a", 0, next), model.removed)
    }

    @Test
    fun `undoRemove puts the step back and picks its macro`() {
        val model = MacroBuilderModel(listOf(Macro("a", "A", listOf(wait, next)), Macro("b", "B")), startNew = false)
        model.removeStep(1)
        model.select("b")
        model.undoRemove()
        assertEquals("a", model.selectedId)
        assertEquals(listOf(wait, next), model.selected?.actions)
        assertEquals(1, model.step)
        assertNull(model.removed)
        model.undoRemove()
        assertEquals(2, model.selected?.actions?.size)
    }

    @Test
    fun `undoRemove clamps the place and forgets a deleted macro`() {
        val model = MacroBuilderModel(listOf(Macro("a", "A", listOf(wait, next)), Macro("b", "B")), startNew = false)
        model.removeStep(1)
        model.edit { it.copy(actions = emptyList()) }
        model.undoRemove()
        assertEquals(listOf<Action>(next), model.selected?.actions)
        model.removeStep(0)
        model.delete(model.selectedId.orEmpty())
        model.undoRemove()
        assertNull(model.removed)
        assertEquals(listOf("b"), model.drafts.map { it.id })
    }

    @Test
    fun `duplicateStep copies a step after itself`() {
        val model = MacroBuilderModel(listOf(Macro("a", "A", listOf(wait, next))), startNew = false)
        model.duplicateStep(0)
        assertEquals(listOf(wait, wait, next), model.selected?.actions)
        assertEquals(1, model.step)
        model.duplicateStep(9)
        assertEquals(3, model.selected?.actions?.size)
        model.selectedId = null
        model.duplicateStep(0)
        assertEquals(3, model.drafts[0].actions.size)
    }

    @Test
    fun `moveStep reorders, clamped, and ignores a move in place`() {
        val model = MacroBuilderModel(listOf(Macro("a", "A", listOf(wait, next, clear))), startNew = false)
        model.moveStep(0, 9)
        assertEquals(listOf(next, clear, wait), model.selected?.actions)
        assertEquals(2, model.step)
        model.moveStep(1, 1)
        assertEquals(listOf(next, clear, wait), model.selected?.actions)
        model.selectedId = null
        model.moveStep(0, 1)
        assertEquals(listOf(next, clear, wait), model.drafts[0].actions)
    }

    @Test
    fun `duplicating puts a renamed copy with an id of its own just after the original, and picks it`() {
        val model = MacroBuilderModel(
            listOf(
                Macro(id = "m1", name = "Walk in", actions = listOf(Action.NextItem)),
                Macro(id = "m2", name = "Out"),
            ),
            startNew = false,
        )
        model.step = 1
        model.duplicate("m1", "Walk in (copy)")
        assertEquals(listOf("m1", "macro3", "m2"), model.drafts.map { it.id })
        assertEquals(listOf(1, 2, 3), model.drafts.map { it.keySlot })
        assertEquals("Walk in (copy)", model.selected?.name)
        assertEquals(listOf<Action>(Action.NextItem), model.selected?.actions)
        assertEquals(0, model.step)
        model.duplicate("gone", "x")
        assertEquals(3, model.drafts.size)
    }

    @Test
    fun `deleting a macro that is not picked keeps the pick, and drops its undo`() {
        val model = MacroBuilderModel(macros(3), startNew = false)
        model.select("m3")
        model.step = 0
        model.removed = RemovedStep("m1", 0, Action.NextItem)
        model.delete("m1")
        assertEquals(listOf("m2", "m3"), model.drafts.map { it.id })
        assertEquals("m3", model.selectedId)
        assertNull(model.removed)
        model.removed = RemovedStep("m3", 0, Action.NextItem)
        model.delete("m2")
        assertEquals(RemovedStep("m3", 0, Action.NextItem), model.removed)
    }

    @Test
    fun `undo does nothing once the macro its step came from is gone`() {
        val model = MacroBuilderModel(macros(1), startNew = false)
        model.removed = RemovedStep("gone", 0, Action.NextItem)
        model.undoRemove()
        assertNull(model.removed)
        assertEquals(listOf("m1"), model.drafts.map { it.id })
        assertEquals(emptyList(), model.drafts.single().actions)
    }
}
