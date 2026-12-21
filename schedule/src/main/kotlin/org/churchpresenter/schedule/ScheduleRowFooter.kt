package org.churchpresenter.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.hosanna.composables.button.FlatIconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.sharedui.composables.tabMovesFocus
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.schedule_note_placeholder
import org.churchpresenter.strings.generated.resources.tooltip_note
import org.churchpresenter.strings.generated.resources.tooltip_note_clear
import org.churchpresenter.strings.generated.resources.tooltip_note_done
import org.churchpresenter.strings.generated.resources.tooltip_row_actions
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing36
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * What sits under a row's title: the chip listing its cue actions, then its note -- closed as a
 * chip, or open in its editor.
 */
@Composable
internal fun ColumnScope.ScheduleRowFooter(
    note: RowNote,
    onNoteText: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onNoteExpanded: (Boolean) -> Unit,
    actions: List<Action>,
    rows: List<ScheduleItem>,
    onEditActions: () -> Unit,
) {
    if (actions.isNotEmpty()) {
        ScheduleRowActionsChip(actions, rows, onEdit = onEditActions)
    }
    if (note.text.isNotEmpty() && !note.expanded) {
        ScheduleRowNoteChip(note = note.text, onEdit = { onNoteExpanded(true) })
    }
    AnimatedVisibility(visible = note.expanded) {
        ScheduleRowNoteEditor(
            noteText = note.typing,
            onNoteTextChange = onNoteText,
            onCommit = onNoteChanged,
            onClose = { onNoteExpanded(false) },
        )
    }
}

/** What the row does when it goes live, in one line under its title; the pencil opens the editor. */
@Composable
private fun ScheduleRowActionsChip(actions: List<Action>, rows: List<ScheduleItem>, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SCHEDULE_ROW_ACTIONS_CHIP_TAG)
            .padding(start = spacing36, end = spacing08, bottom = spacing06)
            .background(AppTheme.colors.primaryContainer.copy(alpha = 0.35f), AppTheme.shapes.chip)
            .padding(start = spacing06, end = spacing02, top = spacing02, bottom = spacing02),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            rememberVectorPainter(Icons.Outlined.Bolt),
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = AppTheme.colors.onPrimaryContainer,
        )
        Text(
            text = actions.map { actionSummary(it, rows) }.joinToString("  ·  "),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = spacing06),
        )
        ScheduleRowActionButton(
            painter = painterResource(IconRes.drawable.ic_edit),
            text = stringResource(Res.string.tooltip_row_actions),
            onClick = onEdit,
        )
    }
}

internal const val SCHEDULE_ROW_ACTIONS_BUTTON_TAG = "schedule_row_actions_button"
internal const val SCHEDULE_ROW_ACTIONS_CHIP_TAG = "schedule_row_actions_chip"

/** A note that is written but not being edited: the text, and a pencil to open it. */
@Composable
private fun ScheduleRowNoteChip(note: String, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing36, end = spacing08, bottom = spacing06)
            .background(AppTheme.colors.tertiaryContainer.copy(alpha = 0.35f), AppTheme.shapes.chip)
            .padding(start = spacing08, end = spacing02, top = spacing04, bottom = spacing04),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = note,
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onTertiaryContainer,
            modifier = Modifier.weight(1f).padding(top = spacing02, bottom = spacing02),
        )
        ScheduleRowActionButton(
            painter = painterResource(IconRes.drawable.ic_edit),
            text = stringResource(Res.string.tooltip_note),
            onClick = onEdit,
        )
    }
}

/**
 * The note being edited.
 *
 * [onCommit] is the row's `onNoteChanged`, and is called as the text changes rather than on close:
 * a note half-typed when the app goes down is still a note somebody wrote.
 */
@Composable
private fun ScheduleRowNoteEditor(
    noteText: String,
    onNoteTextChange: (String) -> Unit,
    onCommit: (String) -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = spacing36, end = spacing08, bottom = spacing06),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = noteText,
            onValueChange = onNoteTextChange,
            modifier = Modifier.tabMovesFocus().weight(1f),
            placeholder = stringResource(Res.string.schedule_note_placeholder),
            multiline = true,
            compact = true,
        )
        val doneName = stringResource(Res.string.tooltip_note_done)
        Tooltip(text = doneName) {
            FlatIconButton(
                icon = painterResource(IconRes.drawable.ic_check),
                contentDescription = doneName,
                onClick = {
                    onCommit(noteText)
                    onClose()
                },
                size = FlatIconButtonSize.Row,
                tone = IconTone.Accent,
            )
        }
        val clearName = stringResource(Res.string.tooltip_note_clear)
        Tooltip(text = clearName, modifier = Modifier.padding(end = spacing04)) {
            FlatIconButton(
                icon = painterResource(IconRes.drawable.ic_close),
                contentDescription = clearName,
                onClick = {
                    onNoteTextChange("")
                    onCommit("")
                },
                size = FlatIconButtonSize.Row,
                tone = IconTone.Critical,
            )
        }
    }
}
