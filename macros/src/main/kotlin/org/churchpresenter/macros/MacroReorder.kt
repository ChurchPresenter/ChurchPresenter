package org.churchpresenter.macros

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * A drag that reorders a list of rows [pitch] pixels apart. The rows between the dragged one and
 * where it would land slide aside to open the gap it drops into, and the drag stops at either end.
 */
internal class MacroReorder(private val pitch: Float, private val count: () -> Int) {
    var from by mutableIntStateOf(-1)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    val target: Int
        get() = if (from < 0) -1 else (from + (offset / pitch).roundToInt()).coerceIn(0, count() - 1)

    fun start(index: Int) {
        from = index
        offset = 0f
    }

    fun drag(by: Float) {
        if (from < 0) return
        offset = (offset + by).coerceIn(-from * pitch, (count() - 1 - from) * pitch)
    }

    /** Ends the drag: the place it started and the place it lands, or null when it did not move. */
    fun end(): Pair<Int, Int>? {
        val move = (from to target).takeIf { from >= 0 && target != from }
        from = -1
        offset = 0f
        return move
    }

    /** How far the row at [index] stands off its place while another row is dragged past it. */
    fun shift(index: Int): Float {
        val to = target
        return when {
            from < 0 || index == from -> 0f
            from < to && index in from + 1..to -> -pitch
            from > to && index in to until from -> pitch
            else -> 0f
        }
    }
}

@Composable
internal fun rememberMacroReorder(pitch: Float, count: Int): MacroReorder {
    val currentCount by rememberUpdatedState(count)
    return remember(pitch) { MacroReorder(pitch) { currentCount } }
}

/** Lays the row at [index] where [reorder] puts it: lifted with a shadow while dragged, slid aside while passed. */
@Composable
internal fun Modifier.reorderPlacement(reorder: MacroReorder, index: Int, shape: Shape): Modifier {
    val dragging = reorder.from == index
    // Snapped once the drop lands: the list has reordered by then, so the rows are already in place.
    val shift by animateFloatAsState(reorder.shift(index), if (reorder.from < 0) snap() else spring())
    val lift = LIFT
    return zIndex(if (dragging) 1f else 0f).graphicsLayer {
        translationY = if (dragging) reorder.offset else shift
        shadowElevation = if (dragging) lift.toPx() else 0f
        this.shape = shape
        clip = false
    }
}

/** Drags the row at [index] through [reorder], handing [onMove] where it started and where it landed. */
@Composable
internal fun Modifier.reorderDrag(reorder: MacroReorder, index: Int, onMove: (Int, Int) -> Unit): Modifier {
    val currentMove by rememberUpdatedState(onMove)
    return pointerInput(reorder, index) {
        detectDragGestures(
            onDragStart = { reorder.start(index) },
            onDragEnd = { reorder.end()?.let { (from, to) -> currentMove(from, to) } },
            onDragCancel = { reorder.end() },
        ) { change, amount ->
            change.consume()
            reorder.drag(amount.y)
        }
    }
}

private val LIFT: Dp = 8.dp
