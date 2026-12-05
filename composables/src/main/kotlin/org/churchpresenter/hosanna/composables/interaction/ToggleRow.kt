package org.churchpresenter.hosanna.composables.interaction

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/** A whole row that switches the control in it. The parameters are [rowClick]'s, with the state it flips. */
fun Modifier.toggleRow(
    value: Boolean,
    enabled: Boolean = true,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    wash: Boolean = true,
    onValueChange: (Boolean) -> Unit,
): Modifier = toggle(value, PressOptions(enabled, role, interactionSource, wash), onValueChange)

/**
 * A whole row that switches the control in it, which reports the state itself.
 *
 * @param enabled whether it can be pressed.
 * @param onClickLabel what pressing it does, for screen readers.
 * @param role what it is, for screen readers.
 * @param interactionSource pass one to draw states of your own from it.
 * @param wash whether the theme's hover, press and focus wash is drawn.
 * @param onClick called when it is pressed.
 */
fun Modifier.toggleRowClick(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    wash: Boolean = true,
    onClick: () -> Unit,
): Modifier = press(PressOptions(enabled, role, interactionSource, wash, onClickLabel), onClick)
