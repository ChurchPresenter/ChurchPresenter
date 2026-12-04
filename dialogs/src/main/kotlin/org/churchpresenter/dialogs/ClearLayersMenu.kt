package org.churchpresenter.dialogs

import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.churchpresenter.liveshow.Layer
import org.churchpresenter.settings.ClearGroup
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.clear_groups_edit
import org.jetbrains.compose.resources.stringResource

/**
 * What the sidebar's Clear layers button drops down: the saved clear groups, then each layer on
 * its own (dimmed when nothing is on it), then the way into [ClearGroupsDialog].
 */
@Composable
fun ClearLayersMenuItems(
    groups: List<ClearGroup>,
    onAir: Set<Layer>,
    onClearGroup: (ClearGroup) -> Unit,
    onClearLayer: (Layer) -> Unit,
    /** The layers offered, in stack order -- see `clearableLayers`. */
    layers: List<Layer>,
    onEdit: () -> Unit,
) {
    groups.forEach { group ->
        MenuItem(
            label = group.name,
            onClick = { onClearGroup(group) },
            modifier = Modifier.testTag(clearGroupItemTag(group.id)),
        )
    }
    if (groups.isNotEmpty()) HorizontalDivider()
    layers.forEach { layer ->
        MenuItem(
            label = stringResource(layer.clearLabel),
            onClick = { onClearLayer(layer) },
            enabled = layer in onAir,
            modifier = Modifier.testTag(clearLayerItemTag(layer)),
        )
    }
    HorizontalDivider()
    MenuItem(
        label = stringResource(Res.string.clear_groups_edit),
        onClick = onEdit,
        modifier = Modifier.testTag(CLEAR_GROUPS_EDIT_TAG),
    )
}

const val CLEAR_GROUPS_EDIT_TAG = "clear_groups_edit"

fun clearGroupItemTag(id: String) = "clear_group_item_$id"

fun clearLayerItemTag(layer: Layer) = "clear_layer_item_${layer.name}"
