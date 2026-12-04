package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.IntrinsicSize
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.field.Dropdown
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Everything in the field that is not the value text: its two sides, the gap before the chevron, and
 *  the chevron itself. */
private val DROPDOWN_CHROME_WIDTH = 12.dp + 12.dp + 8.dp + 16.dp

/**
 * A width that fits the widest of [options], clamped between [min] and [max].
 *
 * For a column of fields that should line up as a block rather than each sizing to whatever value it
 * happens to hold — without the longest option being free to push whatever sits beside it off the
 * panel. Anything wider than [max] ellipsizes inside the field.
 */
@Composable
fun rememberDropdownWidthFor(options: List<String>, min: Dp = 160.dp, max: Dp = 280.dp): Dp {
    val measurer = rememberTextMeasurer()
    val style = AppTheme.typography.body
    val density = LocalDensity.current
    return remember(options, style, density, min, max) {
        val widest = options.maxOfOrNull { measurer.measure(it, style).size.width } ?: 0
        (with(density) { widest.toDp() } + DROPDOWN_CHROME_WIDTH).coerceIn(min, max)
    }
}

/**
 * [Dropdown] over a list of strings, each its own key.
 *
 * @param width fixes the field's width instead of letting it hug its widest line, for a column of fields
 *   that should line up as a block -- see [rememberDropdownWidthFor].
 */
@Composable
fun DropdownSettingsField(
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    label: String = "",
    modifier: Modifier = Modifier,
    width: Dp? = null,
) {
    Dropdown(
        entries = options.map { MenuEntry.Item(it, it) },
        selectedKey = value.takeIf { it in options },
        onSelect = onValueChange,
        modifier = modifier.then(if (width != null) Modifier.width(width) else Modifier.width(IntrinsicSize.Max)),
        label = label.ifEmpty { null },
        placeholder = value,
    )
}
