package org.churchpresenter.dialogs

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.selection.SwitchControl
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.churchpresenter.strings.generated.resources.props_purpose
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
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.settings.PropCorner
import org.churchpresenter.settings.PropDefinition
import org.churchpresenter.settings.PropKind
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.delete_saved_string
import org.churchpresenter.strings.generated.resources.props_add
import org.churchpresenter.strings.generated.resources.props_badge_text
import org.churchpresenter.strings.generated.resources.props_choose_picture
import org.churchpresenter.strings.generated.resources.props_corner_bottom_left
import org.churchpresenter.strings.generated.resources.props_corner_bottom_right
import org.churchpresenter.strings.generated.resources.props_corner_top_left
import org.churchpresenter.strings.generated.resources.props_corner_top_right
import org.churchpresenter.strings.generated.resources.props_countdown_to
import org.churchpresenter.strings.generated.resources.props_empty
import org.churchpresenter.strings.generated.resources.props_kind_badge
import org.churchpresenter.strings.generated.resources.props_kind_clock
import org.churchpresenter.strings.generated.resources.props_kind_countdown
import org.churchpresenter.strings.generated.resources.props_kind_image
import org.churchpresenter.strings.generated.resources.props_name
import org.churchpresenter.strings.generated.resources.props_picture
import org.churchpresenter.strings.generated.resources.props_save
import org.churchpresenter.strings.generated.resources.props_size
import org.churchpresenter.strings.generated.resources.props_title
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/**
 * Switches props on and off air, and keeps them (`docs/SHOW_CONTROL.md`, Props): a logo bug, a
 * clock, a countdown or a badge, each in a corner, staying up while the content changes under it.
 */
@Composable
@Suppress("LongParameterList")
fun PropsDialog(
    isVisible: Boolean,
    props: List<PropDefinition>,
    onPropsChange: (List<PropDefinition>) -> Unit,
    onAir: Set<String>,
    onSwitch: (id: String, on: Boolean) -> Unit,
    onChoosePicture: suspend () -> String?,
    onDismiss: () -> Unit,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
) {
    if (!isVisible) return
    val dialogState = rememberCenteredDialogState(LocalMainWindowState.current, PROPS_DIALOG_WIDTH, PROPS_DIALOG_HEIGHT)
    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = dialogState,
            title = stringResource(Res.string.props_title),
        ),
    ) {
        ProvideUiScale {
            PropsDialogContent(props, onPropsChange, onAir, onSwitch, onChoosePicture, onDismiss)
        }
    }
}

/** The dialog's body, apart from its window so it can be drawn headless. */
@Composable
@Suppress("LongParameterList")
internal fun PropsDialogContent(
    props: List<PropDefinition>,
    onPropsChange: (List<PropDefinition>) -> Unit,
    onAir: Set<String>,
    onSwitch: (id: String, on: Boolean) -> Unit,
    onChoosePicture: suspend () -> String?,
    onDismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf<PropDefinition?>(null) }
    Panel(modifier = Modifier.fillMaxWidth(), color = AppTheme.colors.surface) {
        Column {
            LiveToolDialogHeader(
                tool = LiveTool.PROPS,
                painter = rememberVectorPainter(Icons.Outlined.Layers),
                title = stringResource(Res.string.props_title),
                purpose = stringResource(Res.string.props_purpose),
                onClose = onDismiss,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = LIVE_TOOL_BODY_PADDING, vertical = spacing16),
                verticalArrangement = Arrangement.spacedBy(spacing06),
            ) {
                if (props.isEmpty() && editing == null) {
                    Text(
                        stringResource(Res.string.props_empty),
                        style = AppTheme.typography.body,
                        color = AppTheme.colors.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().liveToolPanel().padding(spacing12),
                    )
                }
                props.forEach { prop ->
                    PropRow(prop, prop.id in onAir, editing?.id == prop.id, { onSwitch(prop.id, it) }) {
                        editing = prop
                    }
                }
                editing?.let { draft ->
                    Spacer(Modifier.height(8.dp))
                    PropEditor(draft, onChange = { editing = it }, onChoosePicture = onChoosePicture)
                }
            }
            LiveToolDialogFooter {
                PropButtons(
                    editing = editing,
                    isSaved = editing?.let { draft -> props.any { it.id == draft.id } } == true,
                    onAdd = { editing = PropDefinition(id = newPropId(props), name = "") },
                    onSave = { draft ->
                        val saved = draft.copy(name = draft.name.ifBlank { draft.kind.name.lowercase() })
                        onPropsChange(props.filterNot { it.id == saved.id } + saved)
                        editing = null
                    },
                    onDelete = { draft ->
                        if (draft.id in onAir) onSwitch(draft.id, false)
                        onPropsChange(props.filterNot { it.id == draft.id })
                        editing = null
                    },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

/**
 * One prop, as a panel: its chip -- red while it is up -- its name and where it sits, which open
 * it for editing, and its on-air switch.
 */
@Composable
private fun PropRow(
    prop: PropDefinition,
    on: Boolean,
    editing: Boolean,
    onSwitch: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val shape = AppTheme.shapes.m
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
        modifier = Modifier
            .fillMaxWidth()
            .height(PROP_ROW_HEIGHT)
            .liveToolPanel()
            .then(if (editing) Modifier.border(1.5.dp, AppTheme.colors.primary, shape) else Modifier)
            .padding(start = spacing10, end = spacing06),
    ) {
        LiveToolChip(LiveTool.PROPS, rememberVectorPainter(Icons.Outlined.Layers), onAir = on)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .rowClick(onClick = onEdit)
                .testTag(propEditTag(prop.id)),
        ) {
            Text(
                prop.name,
                fontSize = AppTheme.typography.body.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(prop.kind.label) + " · " + stringResource(prop.corner.label),
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
        SwitchControl(checked = on, onCheckedChange = onSwitch, modifier = Modifier.testTag(propSwitchTag(prop.id)))
    }
}

/** The fields of the prop being added or edited. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PropEditor(
    draft: PropDefinition,
    onChange: (PropDefinition) -> Unit,
    onChoosePicture: suspend () -> String?,
) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(spacing10)) {
        TextField(
            value = draft.name,
            onValueChange = { onChange(draft.copy(name = it)) },
            label = stringResource(Res.string.props_name),
            modifier = Modifier.fillMaxWidth().testTag(PROP_NAME_TAG),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            PropKind.entries.forEach { kind ->
                FilterChip(
                    label = stringResource(kind.label),
                    selected = draft.kind == kind,
                    onSelectedChange = { onChange(draft.copy(kind = kind)) },
                    modifier = Modifier.testTag(propKindTag(kind)),
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            PropCorner.entries.forEach { corner ->
                FilterChip(
                    label = stringResource(corner.label),
                    selected = draft.corner == corner,
                    onSelectedChange = { onChange(draft.copy(corner = corner)) },
                    modifier = Modifier.testTag(propCornerTag(corner)),
                )
            }
        }
        TextField(
            value = draft.sizePercent.toString(),
            onValueChange = { typed ->
                typed.filter(Char::isDigit).take(2).toIntOrNull()?.let { onChange(draft.copy(sizePercent = it)) }
            },
            label = stringResource(Res.string.props_size),
            modifier = Modifier.width(SIZE_FIELD_WIDTH).testTag(PROP_SIZE_TAG),
        )
        when (draft.kind) {
            PropKind.IMAGE -> Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = draft.imagePath,
                    onValueChange = { onChange(draft.copy(imagePath = it)) },
                    label = stringResource(Res.string.props_picture),
                    modifier = Modifier.weight(1f).testTag(PROP_PICTURE_TAG),
                )
                Spacer(Modifier.width(8.dp))
                StandardButton(
                    text = stringResource(Res.string.props_choose_picture),
                    onClick = {
                        scope.launch { onChoosePicture()?.let { onChange(draft.copy(imagePath = it)) } }
                    },
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            PropKind.BADGE -> TextField(
                value = draft.text,
                onValueChange = { onChange(draft.copy(text = it)) },
                label = stringResource(Res.string.props_badge_text),
                modifier = Modifier.width(TEXT_FIELD_WIDTH).testTag(PROP_TEXT_TAG),
            )
            PropKind.COUNTDOWN -> TextField(
                value = draft.countdownTo,
                onValueChange = { onChange(draft.copy(countdownTo = it.take(TIME_CHARS))) },
                label = stringResource(Res.string.props_countdown_to),
                modifier = Modifier.width(TEXT_FIELD_WIDTH).testTag(PROP_COUNTDOWN_TAG),
            )
            PropKind.CLOCK -> Unit
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun RowScope.PropButtons(
    editing: PropDefinition?,
    isSaved: Boolean,
    onAdd: () -> Unit,
    onSave: (PropDefinition) -> Unit,
    onDelete: (PropDefinition) -> Unit,
    onDismiss: () -> Unit,
) {
    StandardButton(
        text = stringResource(Res.string.props_add),
        onClick = onAdd,
        modifier = Modifier.testTag(PROP_ADD_TAG),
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
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
    if (editing != null) {
        StandardButton(
            text = stringResource(Res.string.props_save),
            onClick = { onSave(editing) },
            modifier = Modifier.testTag(PROP_SAVE_TAG),
        )
    }
}

private val PropKind.label: StringResource
    get() = when (this) {
        PropKind.IMAGE -> Res.string.props_kind_image
        PropKind.CLOCK -> Res.string.props_kind_clock
        PropKind.COUNTDOWN -> Res.string.props_kind_countdown
        PropKind.BADGE -> Res.string.props_kind_badge
    }

private val PropCorner.label: StringResource
    get() = when (this) {
        PropCorner.TOP_LEFT -> Res.string.props_corner_top_left
        PropCorner.TOP_RIGHT -> Res.string.props_corner_top_right
        PropCorner.BOTTOM_LEFT -> Res.string.props_corner_bottom_left
        PropCorner.BOTTOM_RIGHT -> Res.string.props_corner_bottom_right
    }

/** An id no prop has. */
internal fun newPropId(props: List<PropDefinition>): String =
    generateSequence(props.size + 1) { it + 1 }.map { "prop$it" }.first { id -> props.none { it.id == id } }

internal const val PROP_NAME_TAG = "prop_name"
internal const val PROP_SIZE_TAG = "prop_size"
internal const val PROP_PICTURE_TAG = "prop_picture"
internal const val PROP_TEXT_TAG = "prop_text"
internal const val PROP_COUNTDOWN_TAG = "prop_countdown"
internal const val PROP_ADD_TAG = "prop_add"
internal const val PROP_SAVE_TAG = "prop_save"

internal fun propSwitchTag(id: String) = "prop_switch_$id"

internal fun propEditTag(id: String) = "prop_edit_$id"

internal fun propKindTag(kind: PropKind) = "prop_kind_${kind.name}"

internal fun propCornerTag(corner: PropCorner) = "prop_corner_${corner.name}"

private val SIZE_FIELD_WIDTH = 200.dp
private val TEXT_FIELD_WIDTH = 260.dp
private const val TIME_CHARS = 5
private val PROP_ROW_HEIGHT = 44.dp
