@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package org.churchpresenter.media.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondary
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round

/** Reports a right-click, and keeps it from selecting what is under it. */
@Composable
internal fun Modifier.onContextClick(report: (IntOffset) -> Unit): Modifier {
    val latest by rememberUpdatedState(report)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            var held = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press && event.button?.isSecondary == true) {
                    held = true
                    latest(event.changes.first().position.round())
                }
                if (held) event.changes.forEach { it.consume() }
                if (event.type == PointerEventType.Release) held = false
            }
        }
    }
}
