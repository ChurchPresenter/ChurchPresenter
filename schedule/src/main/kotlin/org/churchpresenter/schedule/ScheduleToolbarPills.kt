package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.FlatIconButton
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.icons.generated.resources.ic_label
import org.churchpresenter.icons.generated.resources.ic_redo
import org.churchpresenter.icons.generated.resources.ic_remove
import org.churchpresenter.icons.generated.resources.ic_save
import org.churchpresenter.icons.generated.resources.ic_undo
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_label
import org.churchpresenter.strings.generated.resources.menu_clear_schedule
import org.churchpresenter.strings.generated.resources.open_calendar_manager
import org.churchpresenter.strings.generated.resources.planning_center_import_title
import org.churchpresenter.strings.generated.resources.schedule_density_compact
import org.churchpresenter.strings.generated.resources.schedule_density_detailed
import org.churchpresenter.strings.generated.resources.schedule_density_normal
import org.churchpresenter.strings.generated.resources.schedule_reset_progress
import org.churchpresenter.strings.generated.resources.tooltip_new_schedule
import org.churchpresenter.strings.generated.resources.tooltip_open_schedule
import org.churchpresenter.strings.generated.resources.tooltip_redo
import org.churchpresenter.strings.generated.resources.tooltip_redo_unbound
import org.churchpresenter.strings.generated.resources.tooltip_save_schedule
import org.churchpresenter.strings.generated.resources.tooltip_schedule_zoom_in
import org.churchpresenter.strings.generated.resources.tooltip_schedule_zoom_out
import org.churchpresenter.strings.generated.resources.tooltip_undo
import org.churchpresenter.strings.generated.resources.tooltip_undo_unbound
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.sunken
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

// The pills of the Schedule header's two rows -- each group of its toolbar, and the zoom pill --
// drawn by ScheduleHeader in the order TOOLBAR_GROUPS gives them.

internal fun ScheduleToolbarButton.shownIn(hiddenButtons: Set<String>) = name !in hiddenButtons

/** The zoom pill: `-`, the density's name, `+`. */
@Composable
internal fun ScheduleZoomPill(
    density: ScheduleDensity,
    canZoomOut: Boolean,
    canZoomIn: Boolean,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
) {
    Row(
        modifier = Modifier
            .sunken(AppTheme.shapes.card, elevationPalette())
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZoomButton(
            painterResource(IconRes.drawable.ic_remove),
            stringResource(Res.string.tooltip_schedule_zoom_out),
            onZoomOut,
            canZoomOut,
        )
        val compactName = stringResource(Res.string.schedule_density_compact)
        val normalName = stringResource(Res.string.schedule_density_normal)
        val detailedName = stringResource(Res.string.schedule_density_detailed)

        val densityName = when (density) {
            ScheduleDensity.EXTRA_COMPACT, ScheduleDensity.COMPACT -> compactName
            ScheduleDensity.NORMAL -> normalName
            ScheduleDensity.DETAILED, ScheduleDensity.EXTRA_DETAILED -> detailedName
        }
        Box(
            modifier = Modifier.padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            // The three names are laid out invisibly so the pill keeps one width whichever is shown.
            listOf(compactName, normalName, detailedName).forEach { name ->
                Text(
                    text = name,
                    style = AppTheme.typography.captionSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alpha(0f).clearAndSetSemantics {},
                )
            }
            Text(
                text = densityName,
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        ZoomButton(
            painterResource(IconRes.drawable.ic_add),
            stringResource(Res.string.tooltip_schedule_zoom_in),
            onZoomIn,
            canZoomIn,
        )
    }
}

/** New, Open, Save and Clear — the first group of the toolbar pill. */
@Composable
internal fun ScheduleFileButtons(
    hiddenButtons: Set<String>,
    size: ScheduleToolbarIconSize,
    onNewSchedule: () -> Unit,
    onOpenSchedule: () -> Unit,
    onSaveSchedule: () -> Unit,
    onClearSchedule: () -> Unit,
    canClear: Boolean = true,
) {
    if (ScheduleToolbarButton.NEW.shownIn(hiddenButtons)) {
        ToolbarButton(
            painterResource(IconRes.drawable.ic_add),
            stringResource(Res.string.tooltip_new_schedule),
            onNewSchedule,
            size = size,
            modifier = Modifier.guideTarget(GuideTargets.SCHEDULE_NEW),
        )
    }
    if (ScheduleToolbarButton.OPEN.shownIn(hiddenButtons)) {
        ToolbarButton(
            painterResource(IconRes.drawable.ic_folder),
            stringResource(Res.string.tooltip_open_schedule),
            onOpenSchedule,
            size = size,
            modifier = Modifier.guideTarget(GuideTargets.SCHEDULE_OPEN),
        )
    }
    if (ScheduleToolbarButton.SAVE.shownIn(hiddenButtons)) {
        ToolbarButton(
            painterResource(IconRes.drawable.ic_save),
            stringResource(Res.string.tooltip_save_schedule),
            onSaveSchedule,
            size = size,
            modifier = Modifier.guideTarget(GuideTargets.SCHEDULE_SAVE),
        )
    }
    if (ScheduleToolbarButton.CLEAR.shownIn(hiddenButtons)) {
        ToolbarButton(
            painter = painterResource(IconRes.drawable.ic_delete),
            text = stringResource(Res.string.menu_clear_schedule),
            onClick = onClearSchedule,
            enabled = canClear,
            tone = IconTone.Critical,
            size = size,
        )
    }
}

/** Undo and Redo, with the bound shortcut in the tooltip when there is one. */
@Composable
internal fun ScheduleHistoryButtons(
    hiddenButtons: Set<String>,
    size: ScheduleToolbarIconSize,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val shortcuts = LocalShortcuts.current
        val undoKeys = shortcuts.label(ShortcutAction.UNDO)
        val redoKeys = shortcuts.label(ShortcutAction.REDO)
        if (ScheduleToolbarButton.UNDO.shownIn(hiddenButtons)) {
            ToolbarButton(
                painter = painterResource(IconRes.drawable.ic_undo),
                text = if (undoKeys.isEmpty()) {
                    stringResource(Res.string.tooltip_undo_unbound)
                } else {
                    stringResource(Res.string.tooltip_undo, undoKeys)
                },
                onClick = onUndo,
                modifier = Modifier.testTag(ScheduleToolbarTags.UNDO),
                enabled = canUndo,
                size = size,
            )
        }
        if (ScheduleToolbarButton.REDO.shownIn(hiddenButtons)) {
            ToolbarButton(
                painter = painterResource(IconRes.drawable.ic_redo),
                text = if (redoKeys.isEmpty()) {
                    stringResource(Res.string.tooltip_redo_unbound)
                } else {
                    stringResource(Res.string.tooltip_redo, redoKeys)
                },
                onClick = onRedo,
                modifier = Modifier.testTag(ScheduleToolbarTags.REDO),
                enabled = canRedo,
                size = size,
            )
        }
    }
}

/**
 * Add Label, the Planning Center import, the Calendar Manager and Reset progress — the last group
 * of the pill. Reset progress is greyed rather than hidden while [canResetProgress] is false, so
 * the toolbar does not jump when the first row is done.
 */
@Composable
internal fun SchedulePlanningButtons(
    hiddenButtons: Set<String>,
    size: ScheduleToolbarIconSize,
    onAddLabel: () -> Unit,
    onImportPlanningCenter: () -> Unit,
    onOpenCalendar: () -> Unit,
    canResetProgress: Boolean = false,
    onResetProgress: () -> Unit = {},
) {
    if (ScheduleToolbarButton.ADD_LABEL.shownIn(hiddenButtons)) {
        ToolbarButton(
            painterResource(IconRes.drawable.ic_label),
            stringResource(Res.string.add_label),
            onAddLabel,
            size = size,
        )
    }
    if (ScheduleToolbarButton.PLANNING_CENTER.shownIn(hiddenButtons)) {
        ToolbarButton(
            painter = rememberVectorPainter(Icons.Default.CloudDownload),
            text = stringResource(Res.string.planning_center_import_title),
            onClick = onImportPlanningCenter,
            size = size,
            modifier = Modifier.guideTarget(GuideTargets.PLANNING_CENTER_IMPORT),
        )
    }
    if (ScheduleToolbarButton.CALENDAR.shownIn(hiddenButtons)) {
        ToolbarButton(
            painter = rememberVectorPainter(Icons.Default.CalendarMonth),
            text = stringResource(Res.string.open_calendar_manager),
            onClick = onOpenCalendar,
            size = size,
        )
    }
    if (ScheduleToolbarButton.RESET_PROGRESS.shownIn(hiddenButtons)) {
        ToolbarButton(
            painter = rememberVectorPainter(Icons.Default.RestartAlt),
            text = stringResource(Res.string.schedule_reset_progress),
            onClick = onResetProgress,
            modifier = Modifier.testTag(ScheduleToolbarTags.RESET_PROGRESS),
            enabled = canResetProgress,
            size = size,
        )
    }
}

/** One toolbar icon at the toolbar's size: flat in its strip, lit on hover, dimmed when disabled. */
@Composable
private fun ToolbarButton(
    painter: Painter,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: ScheduleToolbarIconSize = ScheduleToolbarIconSize.SMALL,
    tone: IconTone = IconTone.Quiet,
) {
    val flat = when (size) {
        ScheduleToolbarIconSize.SMALL -> FlatIconButtonSize.Compact
        ScheduleToolbarIconSize.MEDIUM -> FlatIconButtonSize.Row
        ScheduleToolbarIconSize.LARGE -> FlatIconButtonSize.Toolbar
    }
    Tooltip(text = text) {
        FlatIconButton(
            icon = painter,
            contentDescription = text,
            onClick = onClick,
            // The kit's largest flat key is a step under Large's, so Large keeps its own side.
            modifier = modifier.size(size.buttonSize),
            size = flat,
            tone = tone,
            enabled = enabled,
        )
    }
}

/** The zoom pill's `-` and `+`: small raised keys in the sunken pill. */
@Composable
private fun ZoomButton(painter: Painter, text: String, onClick: () -> Unit, enabled: Boolean) {
    Tooltip(text = text) {
        IconButton(
            icon = painter,
            contentDescription = text,
            onClick = onClick,
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Primary,
            intent = ButtonIntent.Subtle,
            enabled = enabled,
        )
    }
}
