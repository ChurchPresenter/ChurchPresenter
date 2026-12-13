package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Input
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogModalityType
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.dock_back
import org.churchpresenter.strings.generated.resources.dock_close
import org.churchpresenter.strings.generated.resources.dock_move
import org.churchpresenter.strings.generated.resources.dock_pop_out
import org.jetbrains.compose.resources.stringResource
import java.awt.Cursor

/** A drag in progress across one [DockPanels] area: what is dragged and where it would land. */
internal class DockDragState {
    /** Each docked panel's bounds in the window, for finding the panel under the pointer. */
    val bounds = mutableMapOf<String, Rect>()
    var source by mutableStateOf<String?>(null)
        private set
    var target by mutableStateOf<Pair<String, DockZone>?>(null)
        private set

    fun begin(id: String, local: Offset) {
        source = id
        moveTo(local)
    }

    /** [local] is relative to the dragged panel's top-left corner, which stays put until the drop. */
    fun moveTo(local: Offset) {
        val dragged = source ?: return
        val point = (bounds[dragged]?.topLeft ?: return) + local
        target = bounds.entries.firstOrNull { (id, rect) -> id != dragged && rect.contains(point) }
            ?.let { (id, rect) ->
                id to dockZone((point.x - rect.left) / rect.width, (point.y - rect.top) / rect.height)
            }
    }

    fun end(): Pair<String, DockZone>? = target.also {
        source = null
        target = null
    }
}

/**
 * Drags the panel [id] from this element, which must sit at the panel's top-left corner. With
 * [zone] set, only a press within that much of the top starts a drag, so the rest of the panel
 * keeps its own clicks and scrolling; a press that something inside used is left alone either way.
 */
internal fun Modifier.dockDragSource(
    id: String,
    state: DockDragState,
    zone: Dp?,
    onDrop: (target: String, zone: DockZone) -> Unit,
): Modifier = pointerInput(id, state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (zone != null && down.position.y > zone.toPx()) return@awaitEachGesture
        val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            ?: return@awaitEachGesture
        state.begin(id, start.position)
        val finished = drag(start.id) { change ->
            state.moveTo(change.position)
            change.consume()
        }
        val target = state.end()
        if (finished && target != null) onDrop(target.first, target.second)
    }
}

/** Where a drop on this panel would land: its left or right edge, or its top or bottom half. */
@Composable
internal fun BoxScope.DropHighlight(zone: DockZone) {
    val tint = MaterialTheme.colorScheme.primary
    Box(modifier = Modifier.matchParentSize()) {
        val area = when (zone) {
            DockZone.LEFT -> Modifier.fillMaxHeight().fillMaxWidth(SIDE_HIGHLIGHT).align(Alignment.CenterStart)
            DockZone.RIGHT -> Modifier.fillMaxHeight().fillMaxWidth(SIDE_HIGHLIGHT).align(Alignment.CenterEnd)
            DockZone.TOP -> Modifier.fillMaxWidth().fillMaxHeight(HALF).align(Alignment.TopCenter)
            DockZone.BOTTOM -> Modifier.fillMaxWidth().fillMaxHeight(HALF).align(Alignment.BottomCenter)
        }
        Box(
            modifier = area
                .background(tint.copy(alpha = HIGHLIGHT_ALPHA), MaterialTheme.shapes.small)
                .border(2.dp, tint, MaterialTheme.shapes.small),
        )
    }
}

/**
 * A docked panel under its title bar. The bar takes the width the content settles on, so a
 * fixed-width column stays the width it was; measured after the content for that reason.
 */
@Composable
internal fun TitledPanel(
    panel: DockPanel,
    drag: DockDragState,
    onDrop: (target: String, zone: DockZone) -> Unit,
    onPopOut: () -> Unit,
) {
    Layout(
        contents = listOf(
            { DockTitleBar(panel, Modifier.dockDragSource(panel.id, drag, null, onDrop), onPopOut) },
            {
                Row(modifier = if (panel.fill) Modifier.fillMaxSize() else Modifier.fillMaxHeight()) {
                    panel.content(this)
                }
            },
        ),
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

/** The title bar: drag it to move the panel; its buttons pop the panel out and, if it can, close it. */
@Composable
private fun DockTitleBar(panel: DockPanel, dragSource: Modifier, onPopOut: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val moveLabel = stringResource(Res.string.dock_move, panel.title)
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp)
            .background(
                if (hovered) scheme.onSurface.copy(alpha = BAR_HOVER_ALPHA) else Color.Transparent,
                MaterialTheme.shapes.small,
            )
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.MOVE_CURSOR)))
            .then(dragSource)
            .semantics { contentDescription = moveLabel },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.DragIndicator,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = scheme.onSurfaceVariant.copy(alpha = if (hovered) 1f else GRIP_IDLE_ALPHA),
        )
        Text(
            text = panel.title,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 2.dp),
        )
        BarButton(Icons.AutoMirrored.Filled.OpenInNew, stringResource(Res.string.dock_pop_out, panel.title), onPopOut)
        panel.onClose?.let { close ->
            BarButton(Icons.Filled.Close, stringResource(Res.string.dock_close, panel.title), close)
        }
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(DOCK_BAR_HEIGHT)) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A popped-out panel in a window of its own; closing the window docks it back. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun FloatingPanel(panel: DockPanel, onDock: () -> Unit) {
    val state = rememberDialogState(size = DpSize(FLOATING_WIDTH, FLOATING_HEIGHT))
    // A modeless dialog owned by the window the panel came from: the system keeps it in front of
    // ChurchPresenter's windows and behind every other app's, and it hides with the app.
    DialogWindow(
        onCloseRequest = onDock,
        state = state,
        title = panel.title,
        modalityType = DialogModalityType.Modeless,
    ) {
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
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // A fixed-width panel keeps its width; the window's spare room is left beside it.
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Row(modifier = Modifier.fillMaxSize()) { panel.content(this) }
                    }
                }
            }
        }
    }
}

private val DOCK_BAR_HEIGHT = 20.dp
private val FLOATING_WIDTH = 420.dp
private val FLOATING_HEIGHT = 640.dp
private const val BAR_HOVER_ALPHA = 0.08f
private const val GRIP_IDLE_ALPHA = 0.5f
private const val HIGHLIGHT_ALPHA = 0.25f
private const val SIDE_HIGHLIGHT = 0.3f
private const val HALF = 0.5f
