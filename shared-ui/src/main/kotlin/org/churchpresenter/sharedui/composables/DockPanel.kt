package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.settings.PanelLayoutStyle
import kotlin.math.roundToInt

/**
 * One panel of a [DockPanels] area.
 *
 * [fill] panels stretch: a column holding one takes a share of the width the others leave, and its
 * [content] gives its own child a weight. The rest size themselves, resize handles included.
 * [onClose], when set, puts a close button on the panel's title bar. [placement] is where it goes
 * in a saved layout that has never had it.
 */
class DockPanel(
    val id: String,
    val title: String,
    val fill: Boolean = false,
    val onClose: (() -> Unit)? = null,
    val placement: DockPlacement = DockPlacement(),
    val content: @Composable RowScope.() -> Unit,
)

/**
 * Panels in columns that can be rearranged, the way OBS docks are.
 *
 * A panel is dragged by its own heading ([PanelLayoutStyle.SIMPLE]) or by a title bar that also pops
 * it out into a window of its own ([PanelLayoutStyle.DOCKING]). Dropped on another panel's left or
 * right edge it becomes a column beside it; on its top or bottom half it stacks above or below it.
 * Stacked panels share their column's height, and two stretching columns their width, through the
 * handles between them. Every change goes to [onLayoutChange], for the caller to save; a resize goes
 * when the handle is let go.
 */
@Composable
fun DockPanels(
    panels: List<DockPanel>,
    layout: PanelLayout,
    style: PanelLayoutStyle,
    onLayoutChange: (PanelLayout) -> Unit,
    modifier: Modifier = Modifier,
) {
    val byId = panels.associateBy { it.id }
    // A resize in progress, drawn before it is saved, so a drag writes the settings once.
    var resizing by remember { mutableStateOf<PanelLayout?>(null) }
    val full = (resizing ?: layout).resolved(panels.map { it.id }, panels.associate { it.id to it.placement })
    val docking = style == PanelLayoutStyle.DOCKING
    val columns = full.visibleColumns(byId.keys, floatingShown = docking)
    val current by rememberUpdatedState(full)
    val change by rememberUpdatedState(onLayoutChange)
    val drag = remember { DockDragState() }
    var rowWidth by remember { mutableIntStateOf(1) }
    val columnHeights = remember { mutableMapOf<String, Int>() }
    val commit = { resizing?.let(change); resizing = null }
    val stretching = columns.filter { col -> col.any { byId.getValue(it).fill } }.map { it.first() }

    Row(modifier.onSizeChanged { rowWidth = it.width.coerceAtLeast(1) }) {
        columns.forEachIndexed { index, col ->
            val top = col.first()
            val stretch = top in stretching
            val before = columns.getOrNull(index - 1)?.first()
            if (stretch && before != null && before in stretching) {
                key("width:$top") {
                    DragHandle(onDragEnd = commit) { delta ->
                        resizing = current.resizedColumns(stretching, before, top, delta / rowWidth)
                    }
                }
            }
            key(top) {
                DockColumn(
                    ids = col,
                    weights = col.map { full.heights[it] ?: 1f },
                    stretch = stretch,
                    modifier = (if (stretch) Modifier.weight(full.widths[top] ?: 1f) else Modifier)
                        .fillMaxHeight()
                        .onSizeChanged { columnHeights[top] = it.height.coerceAtLeast(1) },
                    panel = { id ->
                        DockedPanel(
                            panel = byId.getValue(id),
                            docking = docking,
                            drag = drag,
                            onDrop = { target, zone -> change(current.moved(id, target, zone)) },
                            onPopOut = { change(current.withFloating(id, true)) },
                        )
                    },
                    handle = { below ->
                        DragHandle(onDragEnd = commit, orientation = Orientation.Vertical) { delta ->
                            val height = columnHeights[top] ?: 1
                            resizing = current.resizedStack(col, col[below - 1], col[below], delta / height)
                        }
                    },
                )
            }
        }
    }
    if (docking) {
        for (id in full.floating.filter { it in byId }) {
            key(id) { FloatingPanel(byId.getValue(id)) { change(current.withFloating(id, false)) } }
        }
    }
}

/**
 * One column: its panels stacked, sharing the height by [weights], with a handle between each two.
 * A [stretch] column takes the width it is given; any other is as wide as its widest panel. Laid
 * out by hand because a Column could only learn that width by asking the lists inside for intrinsic
 * sizes, which they cannot give.
 */
@Composable
private fun DockColumn(
    ids: List<String>,
    weights: List<Float>,
    stretch: Boolean,
    modifier: Modifier,
    panel: @Composable (String) -> Unit,
    handle: @Composable (below: Int) -> Unit,
) {
    Layout(
        contents = listOf(
            { ids.forEach { id -> key(id) { panel(id) } } },
            { for (below in 1 until ids.size) key(ids[below]) { handle(below) } },
        ),
        modifier = modifier,
    ) { (panels, handles), constraints ->
        val bar = STACK_HANDLE.roundToPx()
        val room = (constraints.maxHeight - bar * handles.size).coerceAtLeast(0)
        val total = weights.sum().takeIf { it > 0f } ?: 1f
        var used = 0
        val placed = panels.mapIndexed { i, measurable ->
            val height = if (i == panels.lastIndex) room - used else (room * weights[i] / total).roundToInt()
            used += height
            measurable.measure(
                Constraints(
                    minWidth = if (stretch) constraints.maxWidth else 0,
                    maxWidth = constraints.maxWidth,
                    minHeight = height.coerceAtLeast(0),
                    maxHeight = height.coerceAtLeast(0),
                ),
            )
        }
        val width = if (stretch) constraints.maxWidth else placed.maxOfOrNull { it.width } ?: 0
        val bars = handles.map { it.measure(Constraints.fixed(width, bar)) }
        layout(width, constraints.maxHeight) {
            var y = 0
            placed.forEachIndexed { i, p ->
                if (i > 0) {
                    bars[i - 1].place(0, y)
                    y += bar
                }
                p.place(0, y)
                y += p.height
            }
        }
    }
}

/** A docked panel: its bounds kept for drops, dimmed while dragged, lit where a drop would land. */
@Composable
private fun DockedPanel(
    panel: DockPanel,
    docking: Boolean,
    drag: DockDragState,
    onDrop: (target: String, zone: DockZone) -> Unit,
    onPopOut: () -> Unit,
) {
    DisposableEffect(panel.id) { onDispose { drag.bounds.remove(panel.id) } }
    Box(
        modifier = Modifier
            .onGloballyPositioned { drag.bounds[panel.id] = it.boundsInRoot() }
            .alpha(if (drag.source == panel.id) DRAGGED_ALPHA else 1f),
        propagateMinConstraints = true,
    ) {
        val body = if (panel.fill) Modifier.fillMaxSize() else Modifier.fillMaxHeight()
        if (docking) {
            TitledPanel(panel, drag, onDrop, onPopOut)
        } else {
            Row(body.dockDragSource(panel.id, drag, HEADING_ZONE, onDrop)) { panel.content(this) }
        }
        drag.target?.takeIf { it.first == panel.id }?.let { (_, zone) -> DropHighlight(zone) }
    }
}

/** How much of a panel's top a drag starts from in the simple style: about its heading. */
private val HEADING_ZONE = 36.dp
private val STACK_HANDLE = 8.dp
private const val DRAGGED_ALPHA = 0.5f
