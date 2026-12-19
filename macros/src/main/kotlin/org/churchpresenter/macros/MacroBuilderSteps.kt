package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_delete
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.schedule.actionDetail
import org.churchpresenter.schedule.kind
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.macro_builder_delete_step
import org.churchpresenter.strings.generated.resources.macro_builder_drag_step
import org.churchpresenter.strings.generated.resources.macro_builder_no_steps
import org.churchpresenter.strings.generated.resources.macro_builder_step_removed
import org.churchpresenter.strings.generated.resources.macro_builder_steps
import org.churchpresenter.strings.generated.resources.macro_builder_steps_hint
import org.churchpresenter.strings.generated.resources.macro_builder_undo
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/** The macro's steps, top to bottom: picked to edit, dragged to reorder, removed with an Undo. */
@Composable
internal fun MacroBuilderSteps(model: MacroBuilderModel, rows: List<ScheduleItem>, modifier: Modifier = Modifier) {
    val macro = model.selected ?: return
    Column(verticalArrangement = Arrangement.spacedBy(spacing08), modifier = modifier) {
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.macro_builder_steps), fontSize = AppTheme.typography.subtitle.fontSize,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(Res.string.macro_builder_steps_hint),
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        ScrollingColumn(
            verticalArrangement = Arrangement.spacedBy(STEP_GAP),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            if (macro.actions.isEmpty()) {
                Text(
                    stringResource(Res.string.macro_builder_no_steps),
                    fontSize = AppTheme.typography.caption.fontSize,
                    color = AppTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing12),
                )
            }
            val pitch = with(LocalDensity.current) { (STEP_HEIGHT + STEP_GAP).toPx() }
            val reorder = rememberMacroReorder(pitch, macro.actions.size)
            macro.actions.forEachIndexed { index, action ->
                StepRow(model, index, action, rows, reorder)
            }
        }
        model.removed?.takeIf { it.macroId == macro.id }?.let { removed ->
            UndoBar(stringResource(Res.string.macro_builder_step_removed, removed.index + 1), model::undoRemove)
        }
    }
}

@Composable
private fun StepRow(
    model: MacroBuilderModel,
    index: Int,
    action: Action,
    rows: List<ScheduleItem>,
    reorder: MacroReorder,
) {
    val shape = AppTheme.shapes.m
    val selected = index == model.step
    val group = MacroActionGroup.of(action.kind)
    val title = stringResource(action.kind?.label ?: Res.string.action_unknown)
    val detail = actionDetail(action, rows)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        modifier = Modifier.reorderPlacement(reorder, index, shape).fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing10),
            modifier = Modifier
                .weight(1f)
                .height(STEP_HEIGHT)
                .keyboardFocusRing(shape)
                .clip(shape)
                .background(
                    if (selected) {
                        AppTheme.colors.primary.copy(alpha = SELECTED_ALPHA)
                    } else {
                        AppTheme.colors.surfaceContainer
                    },
                )
                .border(
                    1.dp,
                    if (selected) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                    shape,
                )
                .rowClick(role = Role.Button) { model.step = index }
                .onKeyEvent { event ->
                    val by = altArrowStep(event)
                    if (by != 0) model.moveStep(index, index + by)
                    by != 0
                }
                .padding(start = spacing10, end = spacing06),
        ) {
            val handle = stringResource(Res.string.macro_builder_drag_step, index + 1)
            Icon(
                Icons.Outlined.DragIndicator,
                contentDescription = handle,
                tint = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp).reorderDrag(reorder, index, model::moveStep),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).clip(CircleShape)
                    .background(AppTheme.colors.surfaceContainerHigh),
            ) { Text((index + 1).toString(), fontSize = AppTheme.typography.captionSmall.fontSize,
                fontWeight = FontWeight.Bold) }
            GroupBadge(group)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing02)) {
                Text(
                    title,
                    fontSize = AppTheme.typography.label.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        fontSize = AppTheme.typography.captionSmall.fontSize,
                        color = AppTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Inside the card, at its end, as the design has it.
            val delete = stringResource(Res.string.macro_builder_delete_step, index + 1, title)
            IconButton(
                icon = painterResource(IconRes.drawable.ic_delete),
                contentDescription = delete,
                onClick = { model.removeStep(index) },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Critical,
            )
        }
    }
}

/** A step's group, as a small colored tag. */
@Composable
internal fun GroupBadge(group: MacroActionGroup) {
    Text(
        stringResource(group.title),
        fontSize = AppTheme.typography.overline.fontSize,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.6.sp,
        maxLines = 1,
        color = group.color,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(min = BADGE_MIN_WIDTH).clip(AppTheme.shapes.xs)
            .background(group.badge).padding(horizontal = spacing06, vertical = spacing02),
    )
}

@Composable
private fun UndoBar(text: String, onUndo: () -> Unit) {
    val shape = AppTheme.shapes.m
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(UNDO_HEIGHT).clip(shape)
            .background(AppTheme.colors.surfaceContainerHigh)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .padding(start = spacing12, end = spacing04),
    ) {
        Text(text, fontSize = AppTheme.typography.caption.fontSize, color = AppTheme.colors.onSurface,
            modifier = Modifier.weight(1f))
        StandardButton(
            text = stringResource(Res.string.macro_builder_undo),
            onClick = onUndo,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}

private val STEP_HEIGHT = 52.dp
private val STEP_GAP = spacing06
private val UNDO_HEIGHT = 34.dp
private val BADGE_MIN_WIDTH = 74.dp
private const val SELECTED_ALPHA = 0.14f

/** -1 or 1 for Alt+Up or Alt+Down pressed, which move a step; 0 for any other key. */
private fun altArrowStep(event: KeyEvent): Int {
    if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return 0
    return when (event.key) {
        Key.DirectionUp -> -1
        Key.DirectionDown -> 1
        else -> 0
    }
}
