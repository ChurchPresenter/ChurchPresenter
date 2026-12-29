package org.churchpresenter.sharedui.composables

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.field.PositionPicker
import org.churchpresenter.hosanna.composables.model.ScreenPosition
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.position_showing_at
import org.jetbrains.compose.resources.stringResource

/**
 * Where on the output something is shown, picked on the kit's miniature screen, which names the
 * chosen spot beside its "showing at" label.
 *
 * [positions] are value-to-name pairs in reading order, top-left first.
 */
@Composable
fun ScreenPositionPicker(
    positions: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val index = positions.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    PositionPicker(
        position = ScreenPosition.entries[index],
        onPositionChange = { onSelect(positions[it.ordinal].first) },
        label = stringResource(Res.string.position_showing_at),
        positionName = { positions[it.ordinal].second },
        modifier = modifier,
    )
}
