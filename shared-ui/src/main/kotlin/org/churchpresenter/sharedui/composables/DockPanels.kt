package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.dock_back
import org.churchpresenter.strings.generated.resources.dock_move
import org.churchpresenter.strings.generated.resources.dock_pop_out
import org.jetbrains.compose.resources.stringResource
import java.awt.Cursor

/**
 * One column of a [DockPanels] row.
 *
 * [fill] takes the room the fixed-width panels leave; its [content] gives its own child a weight.
 * The others size themselves, resize handles included.
 */
class DockPanel(
    val id: String,
    val title: String,
    val fill: Boolean = false,
    val content: @Composable RowScope.() -> Unit,
)

/** Where each panel is: [order] left to right, and the ones in a window of their own. */
data class DockLayout(val order: List<String> = emptyList(), val floating: Set<String> = emptySet())

/**
 * [panels] in [layout]'s order, any it does not name yet appended in theirs, so a panel added in a
 * later version still shows up in a saved layout.
 */
fun resolveDockOrder(panels: List<String>, saved: List<String>): List<String> =
    saved.filter { it in panels }.distinct() + panels.filter { it !in saved }

/** [order] with [id] moved one place towards [step] (-1 left, +1 right); unchanged at an edge. */
fun moveDockPanel(order: List<String>, id: String, step: Int): List<String> {
    val from = order.indexOf(id)
    val to = from + step
    if (from < 0 || to !in order.indices) return order
    return order.toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * Columns that can be rearranged and pulled out, the way OBS docks are.
 *
 * Each panel gets a slim title bar: dragging it sideways moves the panel past its neighbours, and
 * its pop-out button moves the panel into a window of its own. Closing that window,
 * or pressing its dock button, puts it back where it was. Every change goes to [onLayoutChange], for
 * the caller to save.
 */
@Composable
fun RowScope.DockPanels(
    panels: List<DockPanel>,
    layout: DockLayout,
    onLayoutChange: (DockLayout) -> Unit,
) {
    val byId = panels.associateBy { it.id }
    val order = resolveDockOrder(panels.map { it.id }, layout.order)
    val docked = order.filter { it !in layout.floating }
    val currentLayout by rememberUpdatedState(layout.copy(order = order))
    val change by rememberUpdatedState(onLayoutChange)

    for (id in docked) {
        val panel = byId.getValue(id)
        key(id) {
            DockedPanel(
                panel = panel,
                onMove = { step ->
                    val moved = moveDockPanel(currentLayout.order.filter { it !in currentLayout.floating }, id, step)
                    // The floating panels keep their slots, so docking one back returns it home.
                    change(currentLayout.copy(order = mergeDockedOrder(currentLayout.order, moved)))
                },
                onPopOut = { change(currentLayout.copy(floating = currentLayout.floating + id)) },
            )
        }
    }
    for (id in order.filter { it in layout.floating }) {
        val panel = byId.getValue(id)
        key(id) {
            FloatingPanel(panel) { change(currentLayout.copy(floating = currentLayout.floating - id)) }
        }
    }
}

/** [full] with its docked entries put in [dockedOrder]'s order, floating ones left in their slots. */
internal fun mergeDockedOrder(full: List<String>, dockedOrder: List<String>): List<String> {
    val next = dockedOrder.iterator()
    return full.map { if (it in dockedOrder) next.next() else it }
}

@Composable
private fun RowScope.DockedPanel(panel: DockPanel, onMove: (Int) -> Unit, onPopOut: () -> Unit) {
    // The bar takes the width the panel's content settles on, so a fixed-width column stays the
    // width it was; measured after the content for that reason, which a Column cannot do without
    // asking the lists inside for intrinsic sizes they do not have.
    Layout(
        contents = listOf(
            { DockTitleBar(panel.title, onMove, onPopOut) },
            {
                Row(modifier = if (panel.fill) Modifier.fillMaxSize() else Modifier.fillMaxHeight()) {
                    panel.content(this)
                }
            },
        ),
        modifier = (if (panel.fill) Modifier.weight(1f) else Modifier).fillMaxHeight(),
    ) { (bar, content), constraints ->
        val barHeight = DOCK_BAR_HEIGHT.roundToPx()
        val body = content.first().measure(
            constraints.copy(
                minHeight = (constraints.minHeight - barHeight).coerceAtLeast(0),
                maxHeight = (constraints.maxHeight - barHeight).coerceAtLeast(0),
            ),
        )
        val strip = bar.first().measure(Constraints.fixed(body.width, barHeight))
        layout(body.width, body.height + barHeight) {
            strip.place(0, 0)
            body.place(0, barHeight)
        }
    }
}

/** The panel's title bar: drag it sideways to move the panel, or pop the panel out. */
@Composable
private fun DockTitleBar(title: String, onMove: (Int) -> Unit, onPopOut: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val stepPx = with(LocalDensity.current) { DOCK_MOVE_STEP.toPx() }
    var travelled by remember { mutableFloatStateOf(0f) }
    val moveLabel = stringResource(Res.string.dock_move, title)
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp)
            .background(
                if (hovered || dragging) scheme.onSurface.copy(alpha = BAR_HOVER_ALPHA) else Color.Transparent,
                MaterialTheme.shapes.small,
            )
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.MOVE_CURSOR)))
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    travelled += delta
                    // One place per step dragged, so a long drag walks past several panels.
                    while (travelled > stepPx) { onMove(1); travelled -= stepPx }
                    while (travelled < -stepPx) { onMove(-1); travelled += stepPx }
                },
                onDragStarted = { travelled = 0f; dragging = true },
                onDragStopped = { dragging = false },
            )
            .semantics { contentDescription = moveLabel },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.DragIndicator,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = scheme.onSurfaceVariant.copy(alpha = if (hovered || dragging) 1f else GRIP_IDLE_ALPHA),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 2.dp),
        )
        IconButton(onClick = onPopOut, modifier = Modifier.size(DOCK_BAR_HEIGHT)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(Res.string.dock_pop_out, title),
                modifier = Modifier.size(12.dp),
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FloatingPanel(panel: DockPanel, onDock: () -> Unit) {
    val state = rememberWindowState(size = DpSize(FLOATING_WIDTH, FLOATING_HEIGHT))
    Window(onCloseRequest = onDock, state = state, title = panel.title) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDock, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Input,
                            contentDescription = stringResource(Res.string.dock_back),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = stringResource(Res.string.dock_back),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 2.dp, end = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    // A fixed-width panel keeps its width; the window's spare room is left beside it.
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Row(modifier = Modifier.fillMaxSize()) { panel.content(this) }
                    }
                }
            }
        }
    }
}

private val DOCK_MOVE_STEP = 80.dp
private val DOCK_BAR_HEIGHT = 20.dp
private const val BAR_HOVER_ALPHA = 0.08f
private const val GRIP_IDLE_ALPHA = 0.5f
private val FLOATING_WIDTH = 420.dp
private val FLOATING_HEIGHT = 640.dp
