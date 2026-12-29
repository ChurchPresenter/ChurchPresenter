package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.sharedui.composables.NumberSettingsTextField
import kotlin.math.roundToInt

private val DEFAULT_FIELD_WIDTH = 70.dp

/**
 * A slider paired with a [NumberSettingsTextField] reading and writing the same value --
 * for a range (like a reference-pixel offset) where a plain text field alone hides that negative
 * values are allowed and how far the range actually reaches. The slider makes both visible at a
 * glance; the field stays for anyone who wants to type an exact number, including a negative one.
 */
@Composable
fun SliderNumberField(
    name: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fieldWidth: Dp = DEFAULT_FIELD_WIDTH,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = value.toDouble(),
            onValueChange = { onValueChange(it.roundToInt()) },
            contentDescription = name,
            modifier = Modifier.weight(1f),
            range = NumberRange(range.first.toDouble(), range.last.toDouble()),
            // A range either side of zero fills from the middle.
            centered = range.first < 0,
        )
        NumberSettingsTextField(
            modifier = Modifier.width(fieldWidth),
            initialText = value,
            onValueChange = onValueChange,
            range = range,
        )
    }
}
