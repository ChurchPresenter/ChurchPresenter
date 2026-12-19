package org.churchpresenter.hosanna.composables.foundation

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Whether the control has focus that the keyboard brought, which is when its focus ring shows. A
 * mouse click focuses a control and presses it in the same frame; focus that arrives that way is not
 * shown, the way a native desktop control hides its ring after a click. Focus reached with Tab shows,
 * and keeps showing when Space or Enter then presses the control.
 */
@Composable
internal fun InteractionSource.collectIsKeyboardFocusedAsState(): State<Boolean> {
    val tracker = remember(this) { KeyboardFocusTracker() }
    LaunchedEffect(this) { interactions.collect { tracker.on(it, this) } }
    return tracker.visible
}

private class KeyboardFocusTracker {
    private var focused by mutableStateOf(false)
    private var byPointer by mutableStateOf(false)
    private var focusThisFrame = false
    private var pressThisFrame = false

    val visible: State<Boolean> = derivedStateOf { focused && !byPointer }

    fun on(interaction: Interaction, scope: CoroutineScope) {
        when (interaction) {
            is FocusInteraction.Focus -> {
                focused = true
                if (pressThisFrame) byPointer = true
                focusThisFrame = true
                scope.launch {
                    withFrameNanos {}
                    focusThisFrame = false
                }
            }
            is FocusInteraction.Unfocus -> {
                focused = false
                byPointer = false
            }
            is PressInteraction.Press -> {
                if (focusThisFrame) byPointer = true
                pressThisFrame = true
                scope.launch {
                    withFrameNanos {}
                    pressThisFrame = false
                }
            }
        }
    }
}
