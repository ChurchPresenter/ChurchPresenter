package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.selection.Switch
import org.churchpresenter.hosanna.composables.selection.RadioButton
import org.churchpresenter.hosanna.composables.selection.Checkbox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The design's gap between a checkbox or radio and its label; the box used to touch the text. */

/**
 * A checkbox, radio button or switch together with its label, where **the label is part of the
 * control**: one click target covering both, one semantics node, and a label announced with its state.
 *
 * They are `:composables`' [Checkbox], [RadioButton] and [Switch]; the look is theirs, so a caller says
 * only what the row holds — the label, an optional [supporting] line under it, and whether it is
 * [enabled].
 */
@Composable
fun LabeledCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supporting: String? = null,
) {
    Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = label,
        modifier = modifier,
        description = supporting,
        enabled = enabled,
    )
}

@Composable
fun LabeledRadioButton(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supporting: String? = null,
) {
    RadioButton(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        description = supporting,
        enabled = enabled,
    )
}

@Composable
fun LabeledSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supporting: String? = null,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = label,
        modifier = modifier,
        description = supporting,
        enabled = enabled,
    )
}

/**
 * A small caption and the control it names, held on one line.
 *
 * For a caption inside a `FlowRow`: flowed as two children the pair splits across the wrap, leaving
 * a label stranded at the end of one line and its control at the start of the next. Wrapped like
 * this the pair is one item and moves together.
 */
@Composable
fun LabeledControl(label: String, content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LABELED_CONTROL_GAP),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** The gap between a caption and its control, matching the rows [LabeledControl] was pulled from. */
private val LABELED_CONTROL_GAP = 10.dp
