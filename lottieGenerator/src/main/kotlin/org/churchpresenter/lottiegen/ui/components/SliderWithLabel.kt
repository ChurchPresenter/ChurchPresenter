package org.churchpresenter.lottiegen.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08

/**
 * A labelled slider row: name on the left, the current value (emphasised) and its unit on the
 * right, with the track underneath.
 */
@Composable
fun SliderWithLabel(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    unit: String = "",
    format: (Float) -> String = { "%.1f".format(it) }
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(spacing08)
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                fontSize = AppTheme.typography.caption.fontSize,
                color = Tokens.LabelText,
                maxLines = 1
            )
            Text(
                format(value),
                fontSize = AppTheme.typography.caption.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = Tokens.PrimaryText
            )
            if (unit.isNotEmpty()) {
                Text(unit, fontSize = AppTheme.typography.overline.fontSize, color = Tokens.UnitText)
            }
        }
        Spacer(Modifier.height(7.dp))
        LottieSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            contentDescription = label,
            steps = steps,
        )
    }
}
