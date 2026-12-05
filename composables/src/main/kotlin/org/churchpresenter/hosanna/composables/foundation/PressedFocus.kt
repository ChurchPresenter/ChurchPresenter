package org.churchpresenter.hosanna.composables.foundation

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Whether the control has been pressed since it last gained focus. Focus that a click brings is not a
 * keyboard visit, so a control hides its focus ring while this is true; one reached with Tab keeps it
 * until it is pressed.
 */
@Composable
internal fun rememberPressedSinceFocus(interactionSource: InteractionSource): State<Boolean> {
    val pressed = remember(interactionSource) { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect {
            when (it) {
                is PressInteraction.Press -> pressed.value = true
                is FocusInteraction.Unfocus -> pressed.value = false
            }
        }
    }
    return pressed
}
