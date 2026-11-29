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
    val drafts = mutableStateListOf<Macro>().apply { addAll(withKeySlots(initial)) }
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
        val used = drafts.map { it.keySlot }.toSet()
        val macro = Macro(
            id = newMacroId(drafts),
            name = name,
            color = MACRO_SWATCHES[drafts.size % MACRO_SWATCHES.size],
            keySlot = (1..MACRO_KEY_SLOTS).firstOrNull { it !in used } ?: 0,
        )
        drafts += macro
        select(macro.id)
    }

    fun deleteSelected() {
        val index = drafts.indexOfFirst { it.id == selectedId }
        if (index < 0) return
        drafts.removeAt(index)
        selectedId = drafts.getOrNull(index.coerceAtMost(drafts.lastIndex))?.id
        step = 0
    }

    /** Gives the macro picked the Run Macro key [slot], taking it from any other that had it. */
    fun setKeySlot(slot: Int) {
        drafts.indices.forEach { i ->
            val macro = drafts[i]
            if (macro.id != selectedId && slot > 0 && macro.keySlot == slot) drafts[i] = macro.copy(keySlot = 0)
        }
        edit { it.copy(keySlot = slot) }
    }

    /** Adds [macros] from a file, each with an id and a key slot of its own here. */
    fun import(macros: List<Macro>) {
        macros.forEach { macro ->
            val used = drafts.map { it.keySlot }.toSet()
            val copy = macro.copy(
                id = newMacroId(drafts),
                keySlot = macro.keySlot.takeIf { it > 0 && it !in used } ?: 0,
            )
            drafts += copy
        }
        drafts.lastOrNull()?.let { select(it.id) }
    }

    /** The macros as saved: a blank name takes the macro's id. */
    fun saved(): List<Macro> = drafts.map { it.copy(name = it.name.trim().ifBlank { it.id }) }
}

/**
 * [macros] with the key slots they already answer: settings saved before slots existed run macro
 * N from the Nth in the list, so each of the first [MACRO_KEY_SLOTS] gets that slot written in.
 */
internal fun withKeySlots(macros: List<Macro>): List<Macro> =
    if (macros.any { it.keySlot > 0 }) {
        macros
    } else {
        macros.mapIndexed { i, m -> if (i < MACRO_KEY_SLOTS) m.copy(keySlot = i + 1) else m }
    }

/** An id no macro has. */
internal fun newMacroId(macros: List<Macro>): String =
    generateSequence(macros.size + 1) { it + 1 }.map { "macro$it" }.first { id -> macros.none { it.id == id } }
