package org.churchpresenter.macros

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.churchpresenter.settings.MACRO_KEY_SLOTS
import org.churchpresenter.settings.Macro
import org.churchpresenter.showcontrol.Action

/** A step the operator removed, kept until Undo or the next removal. */
internal data class RemovedStep(val macroId: String, val index: Int, val action: Action)

/**
 * What the Macro Builder is editing: a copy of the macros, saved only on Apply or OK, the one
 * picked, its step picked, the search, and the last step removed.
 */
internal class MacroBuilderModel(initial: List<Macro>, startNew: Boolean) {
    val drafts = mutableStateListOf<Macro>().apply { addAll(bySlotPosition(initial)) }
    var selectedId by mutableStateOf(drafts.firstOrNull()?.id)
    var step by mutableStateOf(0)
    var query by mutableStateOf("")
    var removed by mutableStateOf<RemovedStep?>(null)

    init {
        if (startNew || drafts.isEmpty()) addMacro("")
    }

    val selected: Macro? get() = drafts.firstOrNull { it.id == selectedId }

    fun select(id: String) {
        selectedId = id
        step = 0
    }

    /** Changes the macro picked. */
    fun edit(change: (Macro) -> Macro) {
        val index = drafts.indexOfFirst { it.id == selectedId }
        if (index >= 0) drafts[index] = change(drafts[index])
    }

    fun addMacro(name: String) {
        val macro = Macro(
            id = newMacroId(drafts),
            name = name,
            color = MACRO_SWATCHES[drafts.size % MACRO_SWATCHES.size],
            keySlot = slotFor(drafts.size),
        )
        drafts += macro
        select(macro.id)
    }

    /** Removes the macro [id]; the one after it is picked if it was the one picked. */
    fun delete(id: String) {
        val index = drafts.indexOfFirst { it.id == id }
        if (index < 0) return
        drafts.removeAt(index)
        renumber()
        if (selectedId == id) {
            selectedId = drafts.getOrNull(index.coerceAtMost(drafts.lastIndex))?.id
            step = 0
        }
        if (removed?.macroId == id) removed = null
    }

    /** Puts a copy of the macro [id] just after it, called [name], and picks it. */
    fun duplicate(id: String, name: String) {
        val index = drafts.indexOfFirst { it.id == id }
        if (index < 0) return
        val copy = drafts[index].copy(id = newMacroId(drafts), name = name)
        drafts.add(index + 1, copy)
        renumber()
        select(copy.id)
    }

    /** Moves the macro at [from] to [to]: its place in the list is its place on the deck and its key slot. */
    fun move(from: Int, to: Int) {
        if (from !in drafts.indices) return
        val target = to.coerceIn(0, drafts.lastIndex)
        if (target == from) return
        drafts.add(target, drafts.removeAt(from))
        renumber()
    }

    /** Adds [macros] from a file after those here, each with an id of its own. */
    fun import(macros: List<Macro>) {
        macros.forEach { macro -> drafts += macro.copy(id = newMacroId(drafts)) }
        renumber()
        drafts.lastOrNull()?.let { select(it.id) }
    }

    private fun renumber() {
        drafts.indices.forEach { i ->
            val slot = slotFor(i)
            if (drafts[i].keySlot != slot) drafts[i] = drafts[i].copy(keySlot = slot)
        }
    }

    /** The macros as saved: a blank name takes the macro's id. */
    fun saved(): List<Macro> = drafts.map { it.copy(name = it.name.trim().ifBlank { it.id }) }
}

/** [macros] with each one's key slot its place in the list: the first [MACRO_KEY_SLOTS] get 1 to 12. */
internal fun bySlotPosition(macros: List<Macro>): List<Macro> =
    macros.mapIndexed { i, m -> m.copy(keySlot = slotFor(i)) }

/** The Run Macro key slot of the macro at [index] in the list, or 0 past the last slot. */
private fun slotFor(index: Int): Int = if (index < MACRO_KEY_SLOTS) index + 1 else 0

/** An id no macro has. */
internal fun newMacroId(macros: List<Macro>): String =
    generateSequence(macros.size + 1) { it + 1 }.map { "macro$it" }.first { id -> macros.none { it.id == id } }
