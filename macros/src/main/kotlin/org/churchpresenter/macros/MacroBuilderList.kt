package org.churchpresenter.macros

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.models.MACRO_ACTIONS
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_list_title
import org.churchpresenter.strings.generated.resources.macro_builder_list_hint
import org.churchpresenter.strings.generated.resources.macro_builder_new
import org.churchpresenter.strings.generated.resources.macro_builder_untitled
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.semantic
import org.jetbrains.compose.resources.stringResource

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
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(
            horizontal = 10.dp,
            vertical = 14.dp,
        ),
    ) {
        Text(
            stringResource(Res.string.macro_builder_list_title, model.drafts.size),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, bottom = 2.dp),
        )
        Text(
            stringResource(Res.string.macro_builder_list_hint),
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        )
        ScrollingColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            // Reordering is by place in the whole list, so it is off while a search hides some.
            val movable = query.isEmpty()
            shown.forEach { (index, macro) ->
                key(macro.id) {
                    MacroListRow(
                        row = ListRow(
                            macro = macro,
                            position = index + 1,
                            color = macroColor(macro, index),
                            keyLabel = slotKeyLabel(shortcuts, macro.keySlot),
                            selected = macro.id == model.selectedId,
                        ),
                        onPick = { model.select(macro.id) },
                        onMove = if (movable) { to -> model.move(index, to) } else null,
                        index = index,
                    )
                }
            }
        }
        val newShape = RoundedCornerShape(7.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT)
                .dashedBorder(MaterialTheme.colorScheme.outline, 7.dp)
                .keyboardFocusRing(newShape)
                .clip(newShape)
                .clickable(role = Role.Button) { model.addMacro("") },
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(stringResource(Res.string.macro_builder_new), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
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

/**
 * One macro in the list: its drag handle, its place, its icon, name and key. Dragged, or moved with
 * Alt+Up and Alt+Down, [onMove] gets the place it should go to; null when it cannot move.
 */
@Composable
private fun MacroListRow(row: ListRow, onPick: () -> Unit, onMove: ((Int) -> Unit)?, index: Int) {
    val shape = RoundedCornerShape(7.dp)
    val macro = row.macro
    val vector = remember(macro.icon) { MacroIcons.icon(macro.icon) }
    var dragY by remember { mutableStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val pitch = with(LocalDensity.current) { (ROW_HEIGHT + ROW_GAP).toPx() }
    val currentIndex by rememberUpdatedState(index)
    val currentMove by rememberUpdatedState(onMove)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragY
                alpha = if (dragging) DRAG_ALPHA else 1f
            }
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(if (row.selected) MaterialTheme.semantic.successContainer else Color.Transparent)
            .onPreviewKeyEvent { event -> moveKey(event, currentIndex, currentMove) }
            .then(
                if (onMove == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(macro.id) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                val steps = (dragY / pitch).roundToInt()
                                dragging = false
                                dragY = 0f
                                if (steps != 0) currentMove?.invoke(currentIndex + steps)
                            },
                            onDragCancel = {
                                dragging = false
                                dragY = 0f
                            },
                        ) { change, amount ->
                            change.consume()
                            dragY += amount.y
                        }
                    }
                },
            )
            .clickable(role = Role.Tab, onClick = onPick)
            .padding(start = 4.dp, end = 10.dp),
    ) {
        Icon(
            Icons.Outlined.DragIndicator,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(14.dp),
        )
        Text(
            row.position.toString(),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(16.dp),
        )
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (vector != null) {
                Icon(vector, contentDescription = null, tint = row.color, modifier = Modifier.size(16.dp))
            } else {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(row.color))
            }
        }
        Text(
            macro.name.ifBlank { stringResource(Res.string.macro_builder_untitled) },
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (row.selected) {
                MaterialTheme.semantic.onSuccessContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
        )
        Text(row.keyLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
private val ROW_GAP = 4.dp
private const val DRAG_ALPHA = 0.6f
