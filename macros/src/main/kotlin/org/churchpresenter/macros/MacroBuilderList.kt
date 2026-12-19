package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.Macro
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpOffset
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_copy
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.sharedui.composables.ContextMenu
import org.churchpresenter.sharedui.composables.ContextMenuDivider
import org.churchpresenter.sharedui.composables.ContextMenuHeader
import org.churchpresenter.sharedui.composables.ContextMenuItem
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.sharedui.models.MACRO_ACTIONS
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_copy_name
import org.churchpresenter.strings.generated.resources.macro_builder_delete
import org.churchpresenter.strings.generated.resources.macro_builder_duplicate
import org.churchpresenter.strings.generated.resources.macro_builder_list_title
import org.churchpresenter.strings.generated.resources.macro_builder_list_hint
import org.churchpresenter.strings.generated.resources.macro_builder_new
import org.churchpresenter.strings.generated.resources.macro_builder_untitled
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/** The key that runs the Run Macro key [slot] (from 1), as it reads on screen, or blank for none. */
@Composable
fun slotKeyLabel(shortcuts: ShortcutMap, slot: Int): String =
    MACRO_ACTIONS.getOrNull(slot - 1)?.let { action -> shortcuts.chordsFor(action).firstOrNull() }?.label().orEmpty()

/** Every macro, the one picked lit, and New macro under them. */
@Composable
internal fun MacroBuilderList(model: MacroBuilderModel, shortcuts: ShortcutMap, modifier: Modifier = Modifier) {
    val query = model.query.trim()
    val shown = model.drafts.withIndex().filter { query.isEmpty() || it.value.name.contains(query, ignoreCase = true) }
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing04),
        modifier = modifier.background(AppTheme.colors.surfaceContainer).padding(
            horizontal = spacing10,
            vertical = spacing12,
        ),
    ) {
        Text(
            stringResource(Res.string.macro_builder_list_title, model.drafts.size),
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(start = spacing08, bottom = spacing02),
        )
        Text(
            stringResource(Res.string.macro_builder_list_hint),
            fontSize = AppTheme.typography.overline.fontSize,
            lineHeight = 14.sp,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(start = spacing08, end = spacing08, bottom = spacing08),
        )
        ScrollingColumn(
            verticalArrangement = Arrangement.spacedBy(spacing04),
            modifier = Modifier.weight(1f),
        ) {
            // Reordering is by place in the whole list, so it is off while a search hides some.
            val movable = query.isEmpty()
            val pitch = with(LocalDensity.current) { (ROW_HEIGHT + ROW_GAP).toPx() }
            val reorder = rememberMacroReorder(pitch, model.drafts.size)
            shown.forEach { (index, macro) ->
                key(macro.id) {
                    val copyName = stringResource(Res.string.macro_builder_copy_name, macro.name.ifBlank { macro.id })
                    MacroListRow(
                        row = ListRow(
                            macro = macro,
                            position = index + 1,
                            color = macroColor(macro, index),
                            keyLabel = slotKeyLabel(shortcuts, macro.keySlot),
                            selected = macro.id == model.selectedId,
                        ),
                        actions = RowActions(
                            onPick = { model.select(macro.id) },
                            onMove = if (movable) { to -> model.move(index, to) } else null,
                            onDuplicate = { model.duplicate(macro.id, copyName) },
                            onDelete = { model.delete(macro.id) },
                        ),
                        index = index,
                        reorder = reorder.takeIf { movable },
                    )
                }
            }
        }
        StandardButton(
            text = stringResource(Res.string.macro_builder_new),
            onClick = { model.addMacro("") },
            hierarchy = ButtonHierarchy.Secondary,
            icon = painterResource(IconRes.drawable.ic_add),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** What one row of the list shows. */
private class ListRow(
    val macro: Macro,
    val position: Int,
    val color: Color,
    val keyLabel: String,
    val selected: Boolean,
)

/** What one row of the list does: picked, moved (null when it cannot move), and its right-click menu. */
private class RowActions(
    val onPick: () -> Unit,
    val onMove: ((Int) -> Unit)?,
    val onDuplicate: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * One macro in the list: its drag handle, its place, its icon, name and key. Dragged, or moved with
 * Alt+Up and Alt+Down, it goes to the place [reorder] lands it; right-clicked, it offers Duplicate
 * and Delete.
 */
@Composable
private fun MacroListRow(row: ListRow, actions: RowActions, index: Int, reorder: MacroReorder?) {
    val shape = AppTheme.shapes.s
    val macro = row.macro
    val vector = remember(macro.icon) { MacroIcons.icon(macro.icon) }
    val currentIndex by rememberUpdatedState(index)
    val currentMove by rememberUpdatedState(actions.onMove)
    var menuOpen by remember { mutableStateOf(false) }
    var menuAt by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier
                .then(if (reorder == null) Modifier else Modifier.reorderPlacement(reorder, index, shape))
                .fillMaxWidth()
                .height(ROW_HEIGHT)
                .keyboardFocusRing(shape)
                .clip(shape)
                .background(
                    when {
                        row.selected -> AppTheme.colors.successContainer
                        reorder?.from == index -> AppTheme.colors.surfaceContainerHigh
                        else -> Color.Transparent
                    },
                )
                .onPreviewKeyEvent { event -> moveKey(event, currentIndex, currentMove) }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                val at = event.changes.first().position
                                menuAt = with(density) { DpOffset(at.x.toDp(), at.y.toDp() - ROW_HEIGHT) }
                                menuOpen = true
                            }
                        }
                    }
                }
                .then(
                    if (reorder == null) {
                        Modifier
                    } else {
                        Modifier.reorderDrag(reorder, index) { _, to -> currentMove?.invoke(to) }
                    },
                )
                .rowClick(role = Role.Tab, onClick = actions.onPick)
                .padding(start = spacing04, end = spacing10),
        ) {
            MacroListRowContent(row, vector)
        }
        MacroRowMenu(row, actions, expanded = menuOpen, offset = menuAt) { menuOpen = false }
    }
}

/** A macro's right-click menu, as the Songs and Bible tabs draw theirs: the macro named, Duplicate, and Delete. */
@Composable
private fun MacroRowMenu(
    row: ListRow,
    actions: RowActions,
    expanded: Boolean,
    offset: DpOffset,
    onDismiss: () -> Unit,
) {
    ContextMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
        header = {
            ContextMenuHeader(
                badge = row.position.toString(),
                title = row.macro.name.ifBlank { stringResource(Res.string.macro_builder_untitled) },
                subtitle = row.keyLabel,
                accent = row.color,
            )
        },
    ) {
        ContextMenuItem(
            label = stringResource(Res.string.macro_builder_duplicate),
            icon = painterResource(IconRes.drawable.ic_copy),
            accent = AppTheme.colors.primary,
            onClick = {
                onDismiss()
                actions.onDuplicate()
            },
        )
        ContextMenuDivider()
        ContextMenuItem(
            label = stringResource(Res.string.macro_builder_delete),
            icon = painterResource(IconRes.drawable.ic_delete),
            accent = AppTheme.colors.error,
            danger = true,
            onClick = {
                onDismiss()
                actions.onDelete()
            },
        )
    }
}

@Composable
private fun RowScope.MacroListRowContent(row: ListRow, vector: ImageVector?) {
    val macro = row.macro
    Icon(
        Icons.Outlined.DragIndicator,
        contentDescription = null,
        tint = AppTheme.colors.outline,
        modifier = Modifier.size(14.dp),
    )
    Text(
        row.position.toString(),
        fontSize = AppTheme.typography.overline.fontSize,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.End,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = Modifier.width(16.dp),
    )
    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
        if (vector != null) {
            Icon(vector, contentDescription = null, tint = row.color, modifier = Modifier.size(16.dp))
        } else {
            Box(Modifier.size(10.dp).clip(AppTheme.shapes.xs).background(row.color))
        }
    }
    Text(
        macro.name.ifBlank { stringResource(Res.string.macro_builder_untitled) },
        fontSize = AppTheme.typography.caption.fontSize,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = if (row.selected) {
            AppTheme.colors.onSuccessContainer
        } else {
            AppTheme.colors.onSurface
        },
        modifier = Modifier.weight(1f),
    )
    Text(row.keyLabel, fontSize = AppTheme.typography.overline.fontSize, color = AppTheme.colors.onSurfaceVariant)
}

/** Alt+Up and Alt+Down move the row at [index] a place; true when the key was one of them. */
private fun moveKey(event: KeyEvent, index: Int, onMove: ((Int) -> Unit)?): Boolean {
    if (onMove == null || event.type != KeyEventType.KeyDown || !event.isAltPressed) return false
    val to = when (event.key) {
        Key.DirectionUp -> index - 1
        Key.DirectionDown -> index + 1
        else -> return false
    }
    onMove(to)
    return true
}

private val ROW_HEIGHT = 34.dp
private val ROW_GAP = spacing04
