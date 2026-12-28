package org.churchpresenter.app.churchpresenter.dialogs

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull

/** What is wrong with a control for someone who cannot see it, or null: no name, no role, or no state. */
internal fun SemanticsNode.accessibilityProblem(): String? {
    val description = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" ")
    val text = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
    val editable = config.getOrNull(SemanticsProperties.EditableText)
    val name = listOf(description, text, editable?.text.orEmpty()).joinToString(" ").trim()
    val role = config.getOrNull(SemanticsProperties.Role)
    val toggled = config.getOrNull(SemanticsProperties.ToggleableState) != null
    val selected = config.getOrNull(SemanticsProperties.Selected) != null
    val problem = when {
        name.isBlank() -> "no name"
        role == null -> if (toggled || selected || editable != null) null else "no role"
        role in setOf(Role.Checkbox, Role.Switch) && !toggled -> "a $role with no on or off state"
        role in setOf(Role.RadioButton, Role.Tab) && !selected && !toggled -> "a $role not saying if chosen"
        else -> null
    }
    return problem?.let { "'${name.take(60)}' at $boundsInRoot: $it" }
}
