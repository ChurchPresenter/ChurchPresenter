package org.churchpresenter.hosanna.composables.interaction

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/**
 * A tab or segment with content of its own.
 *
 * @param enabled whether it can be pressed.
 * @param onClickLabel what pressing it does, for screen readers.
 * @param role what it is, for screen readers.
 * @param interactionSource pass one to draw states of your own from it.
 * @param wash whether the theme's hover, press and focus wash is drawn.
 * @param onClick called when it is pressed.
 */
fun Modifier.tabClick(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    wash: Boolean = true,
    onClick: () -> Unit,
): Modifier = press(PressOptions(enabled, role, interactionSource, wash, onClickLabel), onClick)

/** A tab or segment that says whether it is the one showing: [rowClick]'s parameters, and which is chosen. */
fun Modifier.tabSelect(
    selected: Boolean,
    enabled: Boolean = true,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    wash: Boolean = true,
    onClick: () -> Unit,
): Modifier = choose(selected, PressOptions(enabled, role, interactionSource, wash), onClick)
