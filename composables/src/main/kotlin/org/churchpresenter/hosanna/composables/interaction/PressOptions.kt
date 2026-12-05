package org.churchpresenter.hosanna.composables.interaction

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

// What every modifier in this package is made of.

/**
 * How a control answers: whether it can be used, what it tells a screen reader it is, and whether
 * the theme draws its states -- [wash] -- or the caller does, from [interactionSource].
 */
internal data class PressOptions(
    val enabled: Boolean,
    val role: Role?,
    val interactionSource: MutableInteractionSource?,
    val wash: Boolean,
    val onClickLabel: String? = null,
)

internal fun Modifier.press(options: PressOptions, onClick: () -> Unit): Modifier = with(options) {
    if (wash) {
        clickable(enabled, onClickLabel, role, interactionSource, onClick)
    } else {
        clickable(interactionSource, null, enabled, onClickLabel, role, onClick)
    }
}

internal fun Modifier.toggle(value: Boolean, options: PressOptions, onValueChange: (Boolean) -> Unit): Modifier =
    with(options) {
        if (wash) {
            toggleable(value, enabled, role, interactionSource, onValueChange)
        } else {
            toggleable(value, interactionSource, null, enabled, role, onValueChange)
        }
    }

internal fun Modifier.choose(selected: Boolean, options: PressOptions, onClick: () -> Unit): Modifier =
    with(options) {
        if (wash) {
            selectable(selected, enabled, role, interactionSource, onClick)
        } else {
            selectable(selected, interactionSource, null, enabled, role, onClick)
        }
    }
