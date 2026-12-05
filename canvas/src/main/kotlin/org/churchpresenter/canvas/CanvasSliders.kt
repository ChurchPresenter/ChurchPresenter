package org.churchpresenter.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.field.UnitField
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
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

@Composable
private fun SliderLabel(label: String) {
    Text(label, style = AppTheme.typography.captionSmall, color = AppTheme.colors.onSurfaceVariant)
}

private const val PERCENT = 100f
