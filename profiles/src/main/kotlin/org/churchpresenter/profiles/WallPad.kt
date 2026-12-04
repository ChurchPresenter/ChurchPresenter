package org.churchpresenter.profiles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.UnitPoint

/** The pad's drawing, for a test to drag its handles. */
internal const val WALL_PAD_TAG = "wall-pad"

private val PAD_WIDTH = 260.dp
private val HANDLE_RADIUS = 7.dp
private val GRAB_RADIUS = 18.dp
private const val INSET = 0.12f

/**
 * A square standing for one tile, with a round handle at each of [points] to drag. [grid] draws the
 * lines of a mesh joining them in rows of that width; [polygon] closes them into a shape instead.
 * A tap on empty space calls [onAdd], when given -- how a mask gets another corner.
 *
 * The tile is drawn inset so handles dragged a little outside it stay on the pad. Every handle can
 * also be set by number in the rows beside it, so nothing here is reachable by the pointer alone.
 */
@Composable
internal fun WallPad(
    points: List<UnitPoint>,
    description: String,
    onMove: (index: Int, to: UnitPoint) -> Unit,
    modifier: Modifier = Modifier,
    grid: Int? = null,
    polygon: Boolean = false,
    onAdd: ((UnitPoint) -> Unit)? = null,
) {
    val latest by rememberUpdatedState(points)
    // The gesture below outlives a recomposition, so it reads the newest callbacks, not the first ones.
    val move by rememberUpdatedState(onMove)
    val add by rememberUpdatedState(onAdd)
    val line = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.outline
    Canvas(
        modifier
            .widthIn(max = PAD_WIDTH)
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag(WALL_PAD_TAG)
            .semantics { contentDescription = description }
            .pointerInput(onAdd != null) {
                // The handle is picked where the pointer went down, not where it had moved to by the
                // time the drag was recognised: a quick drag would otherwise leave a small handle behind.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val index = nearest(latest, down.position, size.width.toFloat(), GRAB_RADIUS.toPx())
                    if (index != null) {
                        down.consume()
                        drag(down.id) { change ->
                            change.consume()
                            move(index, fromPad(change.position, size.width.toFloat()).clamped())
                        }
                    } else if (add != null && waitForUpOrCancellation() != null) {
                        add?.invoke(fromPad(down.position, size.width.toFloat()))
                    }
                }
            },
    ) {
        val side = size.width
        val inner = side * (1 - 2 * INSET)
        drawRect(faint, Offset(INSET * side, INSET * side), Size(inner, inner), style = Stroke(1.dp.toPx()))
        drawShape(points, grid, polygon, line)
        points.forEach { drawCircle(line, HANDLE_RADIUS.toPx(), toPad(it, side)) }
    }
}

/** The lines of a mesh whose nodes are [points], [columns] to a row. */
private fun DrawScope.drawGrid(points: List<UnitPoint>, columns: Int, color: Color) {
    val side = size.width
    val width = 2.dp.toPx()
    val rows = points.size / columns
    for (r in 0 until rows) {
        for (c in 0 until columns) {
            val here = toPad(points[r * columns + c], side)
            if (c + 1 < columns) drawLine(color, here, toPad(points[r * columns + c + 1], side), width)
            if (r + 1 < rows) drawLine(color, here, toPad(points[(r + 1) * columns + c], side), width)
        }
    }
}

private fun DrawScope.drawShape(points: List<UnitPoint>, grid: Int?, polygon: Boolean, color: Color) {
    val side = size.width
    val stroke = Stroke(2.dp.toPx())
    if (grid != null && grid > 0) {
        drawGrid(points, grid, color)
    } else if (points.size >= 2) {
        val path = Path().apply {
            moveTo(toPad(points[0], side).x, toPad(points[0], side).y)
            points.drop(1).forEach { lineTo(toPad(it, side).x, toPad(it, side).y) }
            if (polygon || points.size == 4) close()
        }
        drawPath(path, color, style = stroke)
    }
}

/** Where a tile-space point sits on a pad [side] pixels across. */
internal fun toPad(p: UnitPoint, side: Float): Offset =
    Offset((INSET + p.x * (1 - 2 * INSET)) * side, (INSET + p.y * (1 - 2 * INSET)) * side)

/** The tile-space point under [at] on a pad [side] pixels across. */
internal fun fromPad(at: Offset, side: Float): UnitPoint =
    UnitPoint(((at.x / side) - INSET) / (1 - 2 * INSET), ((at.y / side) - INSET) / (1 - 2 * INSET))

/** The index of the handle within [reach] of [at], the closest one, or null. */
internal fun nearest(points: List<UnitPoint>, at: Offset, side: Float, reach: Float): Int? =
    points.indices
        .map { it to (toPad(points[it], side) - at).getDistance() }
        .filter { it.second <= reach }
        .minByOrNull { it.second }?.first
