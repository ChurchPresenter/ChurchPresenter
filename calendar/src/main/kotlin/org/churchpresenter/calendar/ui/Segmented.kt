package org.churchpresenter.calendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.model.SegmentedOption

/** One choice of [options], as the kit's segmented button, each labelled by [label]. */
@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedButton(
        options = options.map { SegmentedOption(label(it)) },
        selectedIndex = options.indexOf(selected),
        onSelectionChange = { onSelect(options[it]) },
        modifier = modifier,
    )
}
