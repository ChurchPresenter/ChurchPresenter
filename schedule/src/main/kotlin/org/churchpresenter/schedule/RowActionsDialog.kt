package org.churchpresenter.schedule

import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.row_actions_add
import org.churchpresenter.strings.generated.resources.row_actions_empty
import org.churchpresenter.strings.generated.resources.row_actions_for
import org.churchpresenter.strings.generated.resources.row_actions_hint
import org.churchpresenter.strings.generated.resources.row_actions_save
import org.churchpresenter.strings.generated.resources.row_actions_title
import org.churchpresenter.strings.generated.resources.tooltip_move_down
import org.churchpresenter.strings.generated.resources.tooltip_move_up
import org.churchpresenter.strings.generated.resources.tooltip_remove
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing24

/**
 * Edits what a schedule row does when it goes live (`docs/SHOW_CONTROL.md`, Cue actions): a list of
 * show-control actions, run in order. Nothing is kept until Save.
 */
@Composable
internal fun RowActionsDialog(
    row: ScheduleItem,
    actions: List<Action>,
    rows: List<ScheduleItem>,
    onSave: (List<Action>) -> Unit,
    onDismiss: () -> Unit,
) {
    val dialogState = rememberCenteredDialogState(LocalMainWindowState.current, ROW_ACTIONS_WIDTH, ROW_ACTIONS_HEIGHT)
    val title = stringResource(Res.string.row_actions_title)
    OwnedDialogWindow(onCloseRequest = onDismiss, state = dialogState, title = title) {
        ProvideUiScale {
            RowActionsDialogContent(row, actions, rows, LocalActionChoices.current, onSave, onDismiss)
        }
    }
}

/** The dialog's body, apart from its window so it can be drawn headless. */
@Composable
internal fun RowActionsDialogContent(
    row: ScheduleItem,
    actions: List<Action>,
    rows: List<ScheduleItem>,
    choices: ActionChoices,
    onSave: (List<Action>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(row.id, actions) { mutableStateOf(actions) }
    LaunchedEffect(Unit) { choices.onOpen() }
    Panel(modifier = Modifier.fillMaxWidth(), color = AppTheme.colors.surface) {
        Column(modifier = Modifier.padding(spacing24)) {
            Text(
                stringResource(Res.string.row_actions_for, row.displayText),
                style = AppTheme.typography.headline,
            )
            Spacer(Modifier.padding(top = spacing04))
            Text(
                stringResource(Res.string.row_actions_hint),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(Modifier.padding(top = spacing12))
            HorizontalDivider()
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = spacing12),
                verticalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                ActionCards(draft, choices, rows) { draft = it }
            }
            HorizontalDivider()
            Spacer(Modifier.padding(top = spacing12))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                AddActionButton { kind -> draft = draft + newAction(kind, choices, rows) }
                Spacer(Modifier.weight(1f))
                StandardButton(
                    text = stringResource(Res.string.close),
                    onClick = onDismiss,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
                StandardButton(
                    text = stringResource(Res.string.row_actions_save),
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    modifier = Modifier.testTag(ROW_ACTIONS_SAVE_TAG),
                )
            }
        }
    }
}

/**
 * The cards of an action list, one per action, each editable, movable and removable -- what the
 * cue-action dialog and the macro editor both show. [onChange] gets the whole list each time.
 */
@Composable
internal fun ActionCards(
    actions: List<Action>,
    choices: ActionChoices,
    rows: List<ScheduleItem>,
    onChange: (List<Action>) -> Unit,
) {
    if (actions.isEmpty()) {
        Text(stringResource(Res.string.row_actions_empty), style = AppTheme.typography.body)
    }
    actions.forEachIndexed { index, action ->
        RowActionCard(
            index = index,
            action = action,
            last = index == actions.lastIndex,
            choices = choices,
            rows = rows,
            onChange = { changed -> onChange(actions.toMutableList().also { it[index] = changed }) },
            onMove = { by -> onChange(actions.moved(index, index + by)) },
            onRemove = { onChange(actions.filterIndexed { i, _ -> i != index }) },
        )
    }
}

/**
 * An action list, edited in place: its cards, then an Add action menu under them. [rows] are the
 * schedule rows a go-live or next/previous action can name; the pickers' choices come from
 * [LocalActionChoices].
 */
@Composable
fun ActionListEditor(
    actions: List<Action>,
    rows: List<ScheduleItem>,
    onChange: (List<Action>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val choices = LocalActionChoices.current
    LaunchedEffect(Unit) { choices.onOpen() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing08)) {
        ActionCards(actions, choices, rows, onChange)
        AddActionButton { kind -> onChange(actions + newAction(kind, choices, rows)) }
    }
}

/** One action in the list: its number and kind, its fields, and the buttons that move or remove it. */
@Composable
private fun RowActionCard(
    index: Int,
    action: Action,
    last: Boolean,
    choices: ActionChoices,
    rows: List<ScheduleItem>,
    onChange: (Action) -> Unit,
    onMove: (by: Int) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(rowActionCardTag(index))
            .background(AppTheme.colors.surfaceVariant.copy(alpha = 0.5f), AppTheme.shapes.control)
            .padding(start = spacing12, end = spacing04, top = spacing06, bottom = spacing10),
        verticalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${index + 1}.  " + stringResource(action.kind?.label ?: Res.string.action_unknown),
                style = AppTheme.typography.subtitle,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            CardButton(IconRes.drawable.ic_arrow_up, Res.string.tooltip_move_up, enabled = index > 0) { onMove(-1) }
            CardButton(IconRes.drawable.ic_arrow_down, Res.string.tooltip_move_down, enabled = !last) { onMove(1) }
            CardButton(IconRes.drawable.ic_close, Res.string.tooltip_remove, error = true, onClick = onRemove)
        }
        RowActionFields(action, choices, rows, onChange)
    }
}

@Composable
private fun CardButton(
    icon: DrawableResource,
    tooltip: StringResource,
    enabled: Boolean = true,
    error: Boolean = false,
    onClick: () -> Unit,
) {
    val name = stringResource(tooltip)
    Tooltip(text = name) {
        IconButton(
            icon = painterResource(icon),
            contentDescription = name,
            onClick = onClick,
            size = IconButtonSize.Small,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = if (error) ButtonIntent.Critical else ButtonIntent.Neutral,
            enabled = enabled,
        )
    }
}

/** Add action, and the menu of every kind it can add. */
@Composable
private fun AddActionButton(onAdd: (ActionKind) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        StandardButton(
            text = stringResource(Res.string.row_actions_add),
            onClick = { open = true },
            hierarchy = ButtonHierarchy.Secondary,
            modifier = Modifier.testTag(ROW_ACTIONS_ADD_TAG),
        )
        Menu(
            expanded = open,
            onDismiss = { open = false },
        ) {
            val devMode = LocalShowControlDevMode.current
            ActionKind.entries.filter { devMode || !it.devOnly }.forEach { kind ->
                MenuItem(
                    label = stringResource(kind.label),
                    onClick = {
                        open = false
                        onAdd(kind)
                    },
                    modifier = Modifier.testTag(addActionKindTag(kind)),
                )
            }
        }
    }
}

/** [this] with the entry at [from] moved to [to], or unchanged when [to] is off either end. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (to !in indices) return this
    return toMutableList().also { it.add(to, it.removeAt(from)) }
}

internal const val ROW_ACTIONS_SAVE_TAG = "row_actions_save"
internal const val ROW_ACTIONS_ADD_TAG = "row_actions_add"

internal fun rowActionCardTag(index: Int) = "row_action_card_$index"

internal fun addActionKindTag(kind: ActionKind) = "row_action_add_${kind.name}"

private val ROW_ACTIONS_WIDTH = 620.dp
private val ROW_ACTIONS_HEIGHT = 560.dp
