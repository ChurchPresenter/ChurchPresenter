package org.churchpresenter.lottiegen.band.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.lottiegen.ui.components.LottieSlider
import org.churchpresenter.lottiegen.ui.components.colorFieldLabels
import org.churchpresenter.lottiegen.ui.components.colorHex
import org.churchpresenter.lottiegen.ui.components.hexColor
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.DefaultAppShapes
import kotlin.math.roundToInt

/*
 * The band generator's own chrome: the small pieces every section is built from, drawn to the
 * v2 reference — flat, thin, captioned — over the shared palette so the light theme follows.
 */

private const val CAPTION_TRACKING = 0.1f
internal val FIELD_SHAPE = DefaultAppShapes.tile
internal val CARD_SHAPE = DefaultAppShapes.row
internal val MENU_SHAPE = DefaultAppShapes.card
internal val FIELD_HEIGHT = 29.dp

/** The tiny uppercase heading over a group of controls. */
@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        fontSize = AppTheme.typography.micro.fontSize,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (9.5f * CAPTION_TRACKING).sp,
        color = Tokens.HintText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The one-pixel rule between groups. */
@Composable
internal fun Hairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.Divider))
}

/** A slider with its name, value and unit on the line above a thin track. */
@Composable
internal fun ThinSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    unit: String = "",
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing02)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing06)) {
            Text(
                label,
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = Tokens.LabelText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                format(value),
                style = AppTheme.typography.captionSmallBold,
                color = Tokens.PrimaryText,
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Text(
                    unit,
                    fontSize = AppTheme.typography.micro.fontSize,
                    color = Tokens.HintText,
                    maxLines = 1,
                )
            }
        }
        LottieSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            contentDescription = label,
        )
    }
}

/** A slider with its name to the left and the value to the right, all on one line. */
@Composable
internal fun InlineSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    unit: String = "",
    labelWidth: Dp = 42.dp,
    swatch: Color? = null,
    contentDescription: String = label,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        if (swatch != null) Box(Modifier.size(13.dp).clip(AppTheme.shapes.tag).background(swatch))
        Text(
            label,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = Tokens.LabelText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(labelWidth),
        )
        LottieSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            contentDescription = contentDescription,
            modifier = Modifier.weight(1f),
        )
        Text(
            format(value),
            style = AppTheme.typography.captionSmallBold,
            color = Tokens.PrimaryText,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(28.dp),
        )
        if (unit.isNotEmpty()) {
            Text(
                unit,
                fontSize = AppTheme.typography.micro.fontSize,
                color = Tokens.HintText,
                maxLines = 1,
            )
        }
    }
}

/**
 * A colour whose opacity is stored apart from it (0–100), edited in one kit colour field with its
 * opacity control; [onChange] gets the opaque `#RRGGBB` and the opacity.
 */
@Composable
internal fun HexAlphaField(
    label: String,
    color: String,
    alphaPercent: Int,
    onChange: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ColorField(
        color = hexColor(color, alphaPercent),
        onColorChange = { picked ->
            picked?.let { onChange(colorHex(it), (it.alpha * FULL_PERCENT).roundToInt()) }
        },
        label = label,
        labels = colorFieldLabels(),
        modifier = modifier,
        allowOpacity = true,
    )
}

private const val FULL_PERCENT = 100

/** A check with its label, the full width of the pane. */
@Composable
internal fun BandCheckbox(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Checkbox(checked, onCheckedChange, label, Modifier.fillMaxWidth(), compact = true)
}
