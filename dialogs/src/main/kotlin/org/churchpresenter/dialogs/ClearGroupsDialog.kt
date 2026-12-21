package org.churchpresenter.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.liveoutput.CLEARABLE_LAYERS
import org.churchpresenter.liveoutput.knownLayers
import org.churchpresenter.liveshow.Layer
import org.churchpresenter.settings.ClearGroup
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.clear_group_clear
import org.churchpresenter.strings.generated.resources.clear_groups_add
import org.churchpresenter.strings.generated.resources.clear_groups_empty
import org.churchpresenter.strings.generated.resources.clear_groups_layers
import org.churchpresenter.strings.generated.resources.clear_groups_name
import org.churchpresenter.strings.generated.resources.clear_groups_save
import org.churchpresenter.strings.generated.resources.clear_groups_title
import org.churchpresenter.strings.generated.resources.clear_layer_announcements
import org.churchpresenter.strings.generated.resources.clear_layer_captions
import org.churchpresenter.strings.generated.resources.clear_layer_graphics
import org.churchpresenter.strings.generated.resources.clear_layer_media
import org.churchpresenter.strings.generated.resources.clear_layer_messages
import org.churchpresenter.strings.generated.resources.clear_layer_props
import org.churchpresenter.strings.generated.resources.clear_layer_slide
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.delete_saved_string
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing24
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Keeps the clear groups (`docs/SHOW_CONTROL.md`, Clear groups): named sets of layers cleared together. */
@Composable
fun ClearGroupsDialog(
    isVisible: Boolean,
    groups: List<ClearGroup>,
    onGroupsChange: (List<ClearGroup>) -> Unit,
    onClearGroup: (ClearGroup) -> Unit,
    onDismiss: () -> Unit,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
    /** The layers a group may hold, in stack order -- see `clearableLayers`. */
    layers: List<Layer>,
) {
    if (!isVisible) return
    val dialogState = rememberCenteredDialogState(LocalMainWindowState.current, CLEAR_DIALOG_WIDTH, CLEAR_DIALOG_HEIGHT)
    val title = stringResource(Res.string.clear_groups_title)
    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = dialogState,
            title = title,
        ),
    ) {
        ProvideUiScale {
            ClearGroupsDialogContent(groups, onGroupsChange, onClearGroup, layers, onDismiss)
        }
    }
}

/** The dialog's body, apart from its window so it can be drawn headless. */
@Composable
internal fun ClearGroupsDialogContent(
    groups: List<ClearGroup>,
    onGroupsChange: (List<ClearGroup>) -> Unit,
    onClearGroup: (ClearGroup) -> Unit,
    layers: List<Layer>,
    onDismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf<ClearGroup?>(null) }
    val labels = CLEARABLE_LAYERS.associate { it.name to stringResource(it.clearLabel) }
    Panel(modifier = Modifier.fillMaxWidth(), color = AppTheme.colors.surface) {
        Column(modifier = Modifier.padding(spacing24)) {
            Text(stringResource(Res.string.clear_groups_title), style = AppTheme.typography.headline)
            Spacer(Modifier.padding(top = spacing12))
            HorizontalDivider()
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = spacing12),
                verticalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                if (groups.isEmpty() && editing == null) {
                    Text(stringResource(Res.string.clear_groups_empty), style = AppTheme.typography.body)
                }
                groups.forEach { group ->
                    ClearGroupRow(group, editing?.id == group.id, { onClearGroup(group) }) { editing = group }
                }
                editing?.let { draft ->
                    HorizontalDivider()
                    ClearGroupEditor(draft, layers) { editing = it }
                }
            }
            HorizontalDivider()
            Spacer(Modifier.padding(top = spacing12))
            ClearGroupButtons(
                editing = editing,
                isSaved = editing?.let { draft -> groups.any { it.id == draft.id } } == true,
                onAdd = { editing = ClearGroup(id = newClearGroupId(groups), name = "") },
                onSave = { draft ->
                    val named = draft.layers.mapNotNull(labels::get).joinToString(" + ")
                    val saved = draft.copy(name = draft.name.ifBlank { named })
                    val isNew = groups.none { it.id == saved.id }
                    onGroupsChange(if (isNew) groups + saved else groups.map { if (it.id == saved.id) saved else it })
                    editing = null
                },
                onDelete = { draft ->
                    onGroupsChange(groups.filterNot { it.id == draft.id })
                    editing = null
                },
                onDismiss = onDismiss,
            )
        }
    }
}

/** One group: its Clear button, then its name and layers; clicking the name opens it for editing. */
@Composable
private fun ClearGroupRow(group: ClearGroup, editing: Boolean, onClear: () -> Unit, onEdit: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        StandardButton(
            text = stringResource(Res.string.clear_group_clear),
            onClick = onClear,
            modifier = Modifier.testTag(clearGroupButtonTag(group.id)),
        )
        Spacer(Modifier.width(12.dp))
        val layers = group.knownLayers().map { stringResource(it.clearLabel) }
        FilterChip(
            label = group.name + "  ·  " + layers.joinToString(" + "),
            selected = editing,
            onSelectedChange = { onEdit() },
            modifier = Modifier.testTag(clearGroupEditTag(group.id)),
        )
    }
}

/** The name and the layers of the group being added or edited. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearGroupEditor(draft: ClearGroup, offered: List<Layer>, onChange: (ClearGroup) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing10)) {
        TextField(
            value = draft.name,
            onValueChange = { onChange(draft.copy(name = it)) },
            label = stringResource(Res.string.clear_groups_name),
            modifier = Modifier.fillMaxWidth().testTag(CLEAR_GROUP_NAME_TAG),
        )
        Text(stringResource(Res.string.clear_groups_layers), style = AppTheme.typography.label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            offered.forEach { layer ->
                val selected = layer.name in draft.layers
                FilterChip(
                    label = stringResource(layer.clearLabel),
                    selected = selected,
                    onSelectedChange = {
                        val names = if (selected) draft.layers - layer.name else draft.layers + layer.name
                        onChange(draft.copy(layers = CLEARABLE_LAYERS.map { it.name }.filter { it in names }))
                    },
                    modifier = Modifier.testTag(clearGroupLayerTag(layer)),
                )
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun ClearGroupButtons(
    editing: ClearGroup?,
    isSaved: Boolean,
    onAdd: () -> Unit,
    onSave: (ClearGroup) -> Unit,
    onDelete: (ClearGroup) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        StandardButton(
            text = stringResource(Res.string.clear_groups_add),
            onClick = onAdd,
            modifier = Modifier.testTag(CLEAR_GROUP_ADD_TAG),
            hierarchy = ButtonHierarchy.Tertiary,
        )
        if (editing != null && isSaved) {
            StandardButton(
                text = stringResource(Res.string.delete_saved_string),
                onClick = { onDelete(editing) },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        Spacer(Modifier.weight(1f))
        StandardButton(
            text = stringResource(Res.string.close),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        if (editing != null) {
            StandardButton(
                text = stringResource(Res.string.clear_groups_save),
                onClick = { onSave(editing) },
                modifier = Modifier.testTag(CLEAR_GROUP_SAVE_TAG),
                enabled = editing.layers.isNotEmpty(),
            )
        }
    }
}

/** What a layer is called where an operator clears it. */
internal val Layer.clearLabel: StringResource
    get() = when (this) {
        Layer.MEDIA -> Res.string.clear_layer_media
        Layer.CAPTIONS -> Res.string.clear_layer_captions
        Layer.GRAPHICS -> Res.string.clear_layer_graphics
        Layer.PROPS -> Res.string.clear_layer_props
        Layer.ANNOUNCEMENTS -> Res.string.clear_layer_announcements
        Layer.MESSAGES -> Res.string.clear_layer_messages
        else -> Res.string.clear_layer_slide
    }

/** An id no group has. */
internal fun newClearGroupId(groups: List<ClearGroup>): String =
    generateSequence(groups.size + 1) { it + 1 }.map { "clear$it" }.first { id -> groups.none { it.id == id } }

internal const val CLEAR_GROUP_NAME_TAG = "clear_group_name"
internal const val CLEAR_GROUP_ADD_TAG = "clear_group_add"
internal const val CLEAR_GROUP_SAVE_TAG = "clear_group_save"

internal fun clearGroupButtonTag(id: String) = "clear_group_button_$id"

internal fun clearGroupEditTag(id: String) = "clear_group_edit_$id"

internal fun clearGroupLayerTag(layer: Layer) = "clear_group_layer_${layer.name}"
