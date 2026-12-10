package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Moves the keyboard into a tab's search box from code -- opening the tab, or the search ⇄ live
 * key -- with the whole query selected, so typing replaces it and Backspace clears it.
 *
 * A click into the field selects it all too, when the field did not have the keyboard -- see
 * [selectAllOnFirstClick]. A click while it has the keyboard places the caret as usual.
 */
@Stable
class SearchFieldFocus {
    val requester = FocusRequester()
    internal var selectAllSignal by mutableIntStateOf(0)

    /** Whether the field has the keyboard, kept by [selectAllOnFirstClick]. */
    internal var hasFocus = false

    /**
     * Asks the field to take the keyboard. The field does it from its own effect rather than here:
     * a search box drawn inside `BoxWithConstraints` is composed during layout, after the effect
     * that opens the tab, so its requester is not attached yet when that effect runs.
     */
    fun focusAndSelectAll() {
        selectAllSignal++
    }
}

/**
 * The search field's value: [query], with the caret at its end whenever the query is changed from
 * outside the field, and all of it selected each time [focus] asks for that.
 *
 * Give the field this value and `Modifier.focusRequester(focus.requester)`, and in its
 * `onValueChange` assign the new value here before reporting the text, so the caret and selection
 * the user makes are kept. This is also where the field takes the keyboard when [focus] asks.
 */
@Composable
fun rememberSearchFieldValue(query: String, focus: SearchFieldFocus): MutableState<TextFieldValue> {
    val state = remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    if (state.value.text != query) state.value = TextFieldValue(query, TextRange(query.length))
    LaunchedEffect(focus.selectAllSignal) {
        if (focus.selectAllSignal > 0) {
            focus.requester.requestFocus()
            state.value = state.value.copy(selection = TextRange(0, state.value.text.length))
        }
    }
    return state
}

/**
 * The first click into the search field, when it does not have the keyboard, selects the whole
 * query instead of placing the caret -- as a browser's address bar does -- so typing starts a new
 * search and Backspace clears the old one. Clicks after that place the caret as usual.
 *
 * Put it on the text field's own modifier, ahead of `focusRequester(focus.requester)`: it takes the
 * press before the field does, so the field never moves the caret for that one click.
 */
fun Modifier.selectAllOnFirstClick(focus: SearchFieldFocus): Modifier = this
    .onFocusChanged { focus.hasFocus = it.isFocused }
    .pointerInput(focus) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (focus.hasFocus) return@awaitEachGesture
            down.consume()
            focus.focusAndSelectAll()
            waitForUpOrCancellation(PointerEventPass.Initial)?.consume()
        }
    }
