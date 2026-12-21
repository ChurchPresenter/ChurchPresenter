package org.churchpresenter.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.field.UnitField
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.cpTryParseHex
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_opacity
import org.churchpresenter.strings.generated.resources.color_field_invalid
import org.churchpresenter.strings.generated.resources.color_field_recent
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.theme
import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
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
 * back as a fraction. A box may sit or reach as far as ten canvases off either edge, and no higher
 * than [maxPixels] when one is given.
 */
@Composable
internal fun PropertyPixelField(
    label: String,
    fraction: Float,
    pixels: Int,
    modifier: Modifier = Modifier,
    maxPixels: Int? = null,
    onValueChange: (Float) -> Unit,
) {
    val limit = (pixels * OFF_CANVAS_LIMIT).toDouble()
    NumberField(
        value = (fraction * pixels).roundToInt().toDouble(),
        onValueChange = { onValueChange((it / pixels).toFloat()) },
        label = label,
        range = NumberRange(-limit, maxPixels?.toDouble() ?: limit),
        actions = stepActions(label),
        modifier = modifier,
    )
}

/**
 * A source's color, stored as `#RRGGBB` text, or `#AARRGGBB` when [allowOpacity] lets it be see-through;
 * otherwise its opacity is a slider of its own. With [allowNone] the field offers None, stored as
 * transparent, for a background that may be left out.
 */
@Composable
internal fun CanvasColorField(
    color: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    allowNone: Boolean = false,
    allowOpacity: Boolean = false,
) {
    val shown = if (color.equals(Constants.COLOR_VALUE_TRANSPARENT, ignoreCase = true)) null else cpTryParseHex(color)
    ColorField(
        color = shown?.takeUnless { allowNone && it.alpha == 0f },
        onColorChange = { picked -> onColorChange(picked?.let(::canvasHex) ?: Constants.COLOR_VALUE_TRANSPARENT) },
        label = label,
        labels = colorFieldLabels(),
        modifier = modifier,
        allowOpacity = allowOpacity,
        allowNone = allowNone,
    )
}

/**
 * A color stored as `#RRGGBB` text beside its own [opacity], from 0 to 1: one field picks both, the
 * opacity on the color's own slider. [onChange] gets the color and the opacity together; with
 * [allowNone], None is an opacity of 0.
 */
@Composable
internal fun CanvasColorOpacityField(
    color: String,
    opacity: Float,
    label: String,
    modifier: Modifier = Modifier,
    allowNone: Boolean = false,
    onChange: (color: String, opacity: Float) -> Unit,
) {
    val shown = cpTryParseHex(color)?.copy(alpha = opacity.coerceIn(0f, 1f))
    ColorField(
        // Fully see-through is None when None is offered: nothing is drawn either way.
        color = shown?.takeUnless { allowNone && it.alpha == 0f },
        onColorChange = { picked ->
            // None keeps the color and drops the opacity, so picking it again brings the same color back.
            if (picked == null) onChange(color, 0f) else onChange(canvasHex(picked.copy(alpha = 1f)), picked.alpha)
        },
        label = label,
        labels = colorFieldLabels(),
        modifier = modifier,
        allowOpacity = true,
        allowNone = allowNone,
    )
}

/** A color as the text a scene stores: `#RRGGBB`, or `#AARRGGBB` when it is see-through. */
internal fun canvasHex(color: Color): String =
    if (color.alpha < 1f) "#%08X".format(color.toArgb()) else "#%06X".format(color.toArgb() and RGB_MASK)

@Composable
private fun colorFieldLabels() = ColorFieldLabels(
    pick = stringResource(Res.string.dialog_choose_color),
    none = stringResource(Res.string.none),
    opacity = stringResource(Res.string.canvas_opacity),
    theme = stringResource(Res.string.theme),
    recent = stringResource(Res.string.color_field_recent),
    invalid = stringResource(Res.string.color_field_invalid),
)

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
private const val RGB_MASK = 0xFFFFFF

/** How far off the canvas a source may sit or reach, as a multiple of the canvas. */
private const val OFF_CANVAS_LIMIT = 10
