package org.churchpresenter.lottiegen.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider

/** How finely an unstepped slider moves: a thousandth of its range. */
private const val FINE_STEPS = 1000.0
private const val FINE_DECIMALS = 3

/**
 * The generator's sliders, drawn by the app's own [Slider], over a [Float] range.
 *
 * @param value the value.
 * @param onValueChange called with the new value while dragging or stepping.
 * @param valueRange the allowed values.
 * @param contentDescription the slider's screen-reader name.
 * @param modifier applied to the slider.
 * @param steps the stops between the ends; 0 moves it freely.
 * @param valueText the value shown at the end of the track; none when null.
 * @param enabled whether it can be moved.
 */
@Composable
fun LottieSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    valueText: String? = null,
    enabled: Boolean = true,
) {
    val min = valueRange.start.toDouble()
    val max = valueRange.endInclusive.toDouble()
    val span = max - min
    val range = when {
        span <= 0.0 -> NumberRange(min, min + 1.0)
        steps > 0 -> NumberRange(min, max, step = span / (steps + 1), decimals = FINE_DECIMALS)
        else -> NumberRange(min, max, step = span / FINE_STEPS, decimals = FINE_DECIMALS)
    }
    Slider(
        value = value.toDouble(),
        onValueChange = { onValueChange(it.toFloat()) },
        contentDescription = contentDescription,
        modifier = modifier,
        range = range,
        valueText = valueText,
        enabled = enabled && span > 0.0,
    )
}
