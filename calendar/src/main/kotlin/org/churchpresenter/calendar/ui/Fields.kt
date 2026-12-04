package org.churchpresenter.calendar.ui

import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.churchpresenter.theme.AppTheme

/**
 * The caption above a field.
 *
 * Uppercase, heavy and letter-spaced — the design's own spec (`9.5px/800/0.09em`), the same
 * treatment it gives `RUN OF SHOW` and `SERVICE TYPES`. Sentence-case body text here is what made
 * the sheets read as a web form rather than as this window.
 */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = AppTheme.typography.captionSmall.copy(
            fontSize = AppTheme.typography.micro.fontSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.85.sp,
        ),
        color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.75f),
        modifier = modifier,
    )
}

/**
 * Commits an in-place edit when the field is left, or when Enter is pressed.
 *
 * Two things this gets right that the obvious version does not:
 *
 * - **The first unfocused callback is ignored.** `onFocusChanged` fires once with `hasFocus=false`
 *   as a field attaches, before anything has been typed or focused. Acting on it commits — or, with
 *   an open editor, closes the field the instant it opens.
 * - **Nothing is written per keystroke.** Every commit here rewrites `calendar.json`; half of
 *   `10:00` is `10:`, which is not a time, so intermediate states must not be stored either.
 *
 * [hasChanges] keeps a field that was merely tabbed through from writing anything.
 */
fun Modifier.commitOnExit(hasChanges: Boolean, onCommit: () -> Unit): Modifier = composed {
    var everFocused by remember { mutableStateOf(false) }
    val changed by rememberUpdatedState(hasChanges)
    val commit by rememberUpdatedState(onCommit)

    onFocusChanged { focus ->
        if (focus.hasFocus) {
            everFocused = true
        } else if (everFocused && changed) {
            commit()
        }
    }.onPreviewKeyEvent { event ->
        val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
        if (event.type == KeyEventType.KeyDown && isEnter) {
            if (changed) commit()
            true
        } else {
            false
        }
    }
}
