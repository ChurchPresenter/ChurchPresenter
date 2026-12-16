package org.churchpresenter.sharedui.composables

import androidx.compose.runtime.Composable
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ChipColor
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.split_browse_chip
import org.churchpresenter.strings.generated.resources.split_browse_hint
import org.jetbrains.compose.resources.stringResource

/**
 * The Split chip a tab's top bar carries: on, what is live keeps a column of its own while the
 * operator browses. Filled in the theme's live colour while on, so it reads as the switch for that
 * column.
 */
@Composable
fun SplitBrowseChip(on: Boolean, onToggle: () -> Unit) {
    Tooltip(text = stringResource(Res.string.split_browse_hint)) {
        FilterChip(
            label = stringResource(Res.string.split_browse_chip),
            selected = on,
            onSelectedChange = { onToggle() },
            color = ChipColor.Live,
        )
    }
}
