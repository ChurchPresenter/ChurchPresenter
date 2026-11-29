package org.churchpresenter.macros

import org.churchpresenter.showcontrol.Action

// The step edits of the Macro Builder: each on the macro picked, keeping the step picked in view.

/** Adds [action] after the step picked, and picks it. */
internal fun MacroBuilderModel.addStep(action: Action) {
    val macro = selected ?: return
    val at = if (macro.actions.isEmpty()) 0 else (step + 1).coerceAtMost(macro.actions.size)
    edit { it.copy(actions = it.actions.toMutableList().apply { add(at, action) }) }
    step = at
}

internal fun MacroBuilderModel.changeStep(index: Int, action: Action) =
    edit { it.copy(actions = it.actions.toMutableList().apply { set(index, action) }) }

internal fun MacroBuilderModel.removeStep(index: Int) {
    val macro = selected ?: return
    val action = macro.actions.getOrNull(index) ?: return
    removed = RemovedStep(macro.id, index, action)
    edit { it.copy(actions = it.actions.toMutableList().apply { removeAt(index) }) }
    step = step.coerceAtMost((macro.actions.size - 2).coerceAtLeast(0))
}

internal fun MacroBuilderModel.undoRemove() {
    val undo = removed ?: return
    removed = null
    val index = drafts.indexOfFirst { it.id == undo.macroId }
    if (index < 0) return
    val actions = drafts[index].actions.toMutableList()
    actions.add(undo.index.coerceAtMost(actions.size), undo.action)
    drafts[index] = drafts[index].copy(actions = actions)
    select(undo.macroId)
    step = undo.index
}

internal fun MacroBuilderModel.duplicateStep(index: Int) {
    val action = selected?.actions?.getOrNull(index) ?: return
    edit { it.copy(actions = it.actions.toMutableList().apply { add(index + 1, action) }) }
    step = index + 1
}

internal fun MacroBuilderModel.moveStep(from: Int, to: Int) {
    val size = selected?.actions?.size ?: return
    val target = to.coerceIn(0, size - 1)
    if (from == target) return
    edit { it.copy(actions = it.actions.toMutableList().apply { add(target, removeAt(from)) }) }
    step = target
}
