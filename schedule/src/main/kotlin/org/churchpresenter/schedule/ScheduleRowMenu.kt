package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondary
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.icons.generated.resources.ic_more_vert
import org.churchpresenter.icons.generated.resources.ic_note
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.sharedui.composables.ContextMenu
import org.churchpresenter.sharedui.composables.ContextMenuDivider
import org.churchpresenter.sharedui.composables.ContextMenuHeader
import org.churchpresenter.sharedui.composables.ContextMenuItem
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.edit_label
import org.churchpresenter.strings.generated.resources.schedule_row_mark_not_done
import org.churchpresenter.strings.generated.resources.schedule_row_more
import org.churchpresenter.strings.generated.resources.tooltip_go_live
import org.churchpresenter.strings.generated.resources.tooltip_move_down
import org.churchpresenter.strings.generated.resources.tooltip_move_up
import org.churchpresenter.strings.generated.resources.tooltip_note
import org.churchpresenter.strings.generated.resources.tooltip_remove
import org.churchpresenter.strings.generated.resources.tooltip_row_actions
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** Where a row's menu was opened from, and so where it hangs. */
internal sealed interface RowMenuAnchor {
    /** The row's own menu button. */
    data object MoreButton : RowMenuAnchor

    /** A right-click, [at] that point of the row. */
    data class Pointer(val at: IntOffset) : RowMenuAnchor
}

/** What a row's menu can do to it. [onMarkNotDone] is null unless the row is done. */
internal data class RowMenuActions(
    val onPresent: () -> Unit,
    val onEditLabel: () -> Unit,
    val onMoveUp: () -> Unit,
    val onMoveDown: () -> Unit,
    val onToggleNote: () -> Unit,
    val onEditActions: () -> Unit,
    val onMarkNotDone: (() -> Unit)?,
    val onRemove: () -> Unit,
)

/**
 * A right-click on this opens the row's menu. The press and its release are consumed on the way down,
 * so neither selects the row, puts it live on a second click, nor reaches a button under the pointer.
 */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.rowContextClick(onContextClick: (IntOffset) -> Unit): Modifier = composed {
    val report by rememberUpdatedState(onContextClick)
    pointerInput(Unit) {
        awaitPointerEventScope {
            var held = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.type == PointerEventType.Press && event.button?.isSecondary == true
                if (pressed) {
                    held = true
                    val at = event.changes.first().position
                    report(IntOffset(at.x.toInt(), at.y.toInt()))
                }
                if (held) event.changes.forEach { it.consume() }
                if (event.type == PointerEventType.Release) held = false
            }
        }
    }
}

/** Whether one row's menu is open, and from where. */
internal class RowMenuState {
    var anchor by mutableStateOf<RowMenuAnchor?>(null)

    /** The title line's height, which a right-click lower down the card is measured past. */
    var titleRowHeight by mutableStateOf(0)

    fun openAt(at: IntOffset) {
        anchor = RowMenuAnchor.Pointer(at)
    }

    /** [openAt] for a point measured from the top of what is under the title line. */
    fun openBelowTitle(at: IntOffset) = openAt(IntOffset(at.x, at.y + titleRowHeight))

    fun openFromButton() {
        anchor = RowMenuAnchor.MoreButton
    }

    fun close() {
        anchor = null
    }
}

/** The row's menu hung at the right-click point, while that is what opened it. */
@Composable
internal fun ScheduleRowPointerMenu(item: ScheduleItem, menu: RowMenuState, actions: RowMenuActions) {
    val at = (menu.anchor as? RowMenuAnchor.Pointer)?.at ?: return
    Box(modifier = Modifier.offset { at }.size(0.dp)) { ScheduleRowMenu(item, actions, menu::close) }
}

/** The ⋮ that opens the row menu, under Play and menu. */
internal const val SCHEDULE_ROW_MORE_BUTTON_TAG = "schedule_row_more"

/** The Play and menu button, with the menu hung from it. */
internal fun rowMoreButton(
    item: ScheduleItem,
    menu: RowMenuState,
    actions: RowMenuActions,
): @Composable () -> Unit = {
    Box {
        ScheduleRowActionButton(
            painter = painterResource(IconRes.drawable.ic_more_vert),
            text = stringResource(Res.string.schedule_row_more),
            onClick = menu::openFromButton,
            modifier = Modifier.testTag(SCHEDULE_ROW_MORE_BUTTON_TAG),
            size = rowActionSize(item is ScheduleItem.LabelItem),
        )
        if (menu.anchor == RowMenuAnchor.MoreButton) ScheduleRowMenu(item, actions, menu::close)
    }
}

/** Everything a row's buttons do, listed under the row's name. */
@Composable
internal fun ScheduleRowMenu(item: ScheduleItem, actions: RowMenuActions, onDismiss: () -> Unit) {
    val isSection = item is ScheduleItem.LabelItem
    val accent = AppTheme.colors.primary
    fun pick(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    ContextMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        header = {
            ContextMenuHeader(
                badge = (item as? ScheduleItem.SongItem)?.songNumber?.takeIf { it > 0 }?.toString().orEmpty(),
                title = if (item is ScheduleItem.SongItem) item.title else item.displayText,
                subtitle = if (isSection) "" else stringResource(scheduleItemKindLabel(item)),
                accent = accent,
            )
        },
    ) {
        if (isSection) {
            ContextMenuItem(
                label = stringResource(Res.string.edit_label),
                icon = painterResource(IconRes.drawable.ic_edit),
                accent = accent,
                onClick = pick(actions.onEditLabel),
            )
        } else {
            ContextMenuItem(
                label = stringResource(Res.string.tooltip_go_live),
                icon = painterResource(IconRes.drawable.ic_play),
                accent = accent,
                onClick = pick(actions.onPresent),
                emphasized = true,
            )
        }
        ContextMenuItem(
            label = stringResource(Res.string.tooltip_move_up),
            icon = painterResource(IconRes.drawable.ic_arrow_up),
            accent = accent,
            onClick = pick(actions.onMoveUp),
        )
        ContextMenuItem(
            label = stringResource(Res.string.tooltip_move_down),
            icon = painterResource(IconRes.drawable.ic_arrow_down),
            accent = accent,
            onClick = pick(actions.onMoveDown),
        )
        ContextMenuItem(
            label = stringResource(Res.string.tooltip_note),
            icon = painterResource(IconRes.drawable.ic_note),
            accent = accent,
            onClick = pick(actions.onToggleNote),
        )
        if (!isSection && LocalShowControlEnabled.current) {
            ContextMenuItem(
                label = stringResource(Res.string.tooltip_row_actions),
                icon = rememberVectorPainter(Icons.Outlined.Bolt),
                accent = accent,
                onClick = pick(actions.onEditActions),
            )
        }
        actions.onMarkNotDone?.let { markNotDone ->
            ContextMenuItem(
                label = stringResource(Res.string.schedule_row_mark_not_done),
                icon = rememberVectorPainter(Icons.Default.RestartAlt),
                accent = accent,
                onClick = pick(markNotDone),
            )
        }
        ContextMenuDivider()
        ContextMenuItem(
            label = stringResource(Res.string.tooltip_remove),
            icon = painterResource(IconRes.drawable.ic_close),
            accent = accent,
            onClick = pick(actions.onRemove),
            danger = true,
        )
    }
}

/** Whether [event] is a press that may lift a row. A right-press opens the row menu instead. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun startsRowDrag(event: PointerEvent, requireShift: Boolean): Boolean =
    event.type == PointerEventType.Press &&
        event.button?.isSecondary != true &&
        (!requireShift || event.keyboardModifiers.isShiftPressed)
