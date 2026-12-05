package org.churchpresenter.lottiegen.ui.components

import kotlin.math.roundToInt
import java.text.MessageFormat
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.field.NumberField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction

/**
 * A number field that keeps what is typed in it -- empty, a lone "1", "2," -- and commits to
 * [onCommit] only a complete number inside [min]..[max] as it goes, then clamps on Enter or when it
 * loses focus, reverting to [value] if the text is not a number. A comma is a decimal mark.
 */
@Composable
fun LottieNumberField(
    label: String,
    value: Double,
    onCommit: (Double) -> Unit,
    min: Double,
    max: Double,
    modifier: Modifier = Modifier,
    whole: Boolean = false,
) {
    val current by rememberUpdatedState(value)
    val commit by rememberUpdatedState(onCommit)
    var text by remember { mutableStateOf(NumberInput.format(value)) }
    var focused by remember { mutableStateOf(false) }

    // The config changed from outside (a preset, a canvas size button): show it, unless the typist is mid-edit.
    LaunchedEffect(value, focused) {
        if (!focused) text = NumberInput.format(value)
    }

    fun finish() {
        val done = NumberInput.finish(text, min, max, whole)
        if (done != null && done != current) commit(done)
        text = NumberInput.format(done ?: current)
    }

    LottieTextField(
        value = text,
        onValueChange = { typed ->
            text = typed
            val live = NumberInput.live(typed, min, max, whole)
            if (live != null && live != current) commit(live)
        },
        label = label,
        modifier = modifier.onFocusChanged {
            val left = focused && !it.hasFocus
            focused = it.hasFocus
            if (left) finish()
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finish() }),
    )
}

/** The screen-reader names of a number field's arrows, named after the field's [label]. */
private fun stepActions(label: String) = NumberFieldActions(
    increase = MessageFormat.format(Strings.numberIncrease, label),
    decrease = MessageFormat.format(Strings.numberDecrease, label),
)

/**
 * The app's number field, with step arrows, over an [Int] setting.
 *
 * @param label the field's label.
 * @param value the setting.
 * @param onCommit called with each new value inside [range].
 * @param range the allowed values.
 * @param modifier applied to the field.
 */
@Composable
fun LottieIntField(
    label: String,
    value: Int,
    onCommit: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
) {
    NumberField(
        value = value.toDouble(),
        onValueChange = { onCommit(it.roundToInt()) },
        label = label,
        range = NumberRange(range.first.toDouble(), range.last.toDouble()),
        actions = stepActions(label),
        modifier = modifier,
    )
}

/**
 * The app's number field, with step arrows, over a [Float] setting; the float's own digits, not
 * its widened double's.
 *
 * @param label the field's label.
 * @param value the setting.
 * @param onCommit called with each new value inside [range].
 * @param range the allowed values.
 * @param step how far an arrow moves it.
 * @param decimals the digits shown after the decimal mark.
 * @param modifier applied to the field.
 */
@Composable
fun LottieFloatField(
    label: String,
    value: Float,
    onCommit: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    step: Double,
    decimals: Int,
    modifier: Modifier = Modifier,
) {
    NumberField(
        value = value.toString().toDouble(),
        onValueChange = { onCommit(it.toFloat()) },
        label = label,
        range = NumberRange(
            range.start.toString().toDouble(),
            range.endInclusive.toString().toDouble(),
            step = step,
            decimals = decimals,
        ),
        actions = stepActions(label),
        modifier = modifier,
    )
}
