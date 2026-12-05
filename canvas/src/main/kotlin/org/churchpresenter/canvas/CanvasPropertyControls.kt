package org.churchpresenter.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.field.UnitField
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** A fraction from 0 to 1 under its label, shown and stepped as a percentage. */
@Composable
internal fun PropertySlider(label: String, value: Float, min: Float, max: Float, onValueChange: (Float) -> Unit) {
    Column {
        SliderLabel(label)
        val scale = PERCENT / (max - min)
        val percent = ((value - min) * scale).toDouble()
        Slider(
            value = percent,
            onValueChange = { onValueChange((it / scale).toFloat() + min) },
            contentDescription = label,
            modifier = Modifier.fillMaxWidth(),
            valueText = "${percent.roundToInt()}%",
        )
    }
}

/** A whole-number value under its label, with a field beside the slider for typing it. */
@Composable
internal fun PropertySliderWithInput(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    suffix: String = "",
    onValueChange: (Float) -> Unit,
) {
    val range = NumberRange(min.toDouble(), max.toDouble())
    val shown = value.coerceIn(min, max).roundToInt().toDouble()
    Column {
        SliderLabel(label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Slider(
                value = shown,
                onValueChange = { onValueChange(it.toFloat()) },
                contentDescription = label,
                modifier = Modifier.weight(1f),
                range = range,
                centered = min < 0f && max == -min,
            )
            UnitField(shown, { onValueChange(it.toFloat()) }, suffix, range)
        }
    }
}

/** A whole number in [range] with its label and step arrows; a typed value is kept inside the range. */
@Composable
internal fun PropertyIntField(
    label: String,
    value: Int,
    range: IntRange,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit,
) {
    NumberField(
        value = value.toDouble(),
        onValueChange = { onValueChange(it.roundToInt()) },
        label = label,
        range = NumberRange(range.first.toDouble(), range.last.toDouble()),
        actions = stepActions(label),
        modifier = modifier,
    )
}

/**
 * A fraction of the canvas shown in whole pixels of a side [pixels] long; a typed or stepped value goes
 * back as a fraction. A box may sit or reach as far as ten canvases off either edge.
 */
@Composable
internal fun PropertyPixelField(
    label: String,
    fraction: Float,
    pixels: Int,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit,
) {
    val limit = (pixels * OFF_CANVAS_LIMIT).toDouble()
    NumberField(
        value = (fraction * pixels).roundToInt().toDouble(),
        onValueChange = { onValueChange((it / pixels).toFloat()) },
        label = label,
        range = NumberRange(-limit, limit),
        actions = stepActions(label),
        modifier = modifier,
    )
}

/** The arrows' screen-reader names: `Increase Font Size`. */
@Composable
internal fun stepActions(label: String) = NumberFieldActions(
    increase = stringResource(Res.string.timer_step_increase, label),
    decrease = stringResource(Res.string.timer_step_decrease, label),
)

@Composable
private fun SliderLabel(label: String) {
    Text(label, style = AppTheme.typography.captionSmall, color = AppTheme.colors.onSurfaceVariant)
}

private const val PERCENT = 100f

/** How far off the canvas a source may sit or reach, as a multiple of the canvas. */
private const val OFF_CANVAS_LIMIT = 10
