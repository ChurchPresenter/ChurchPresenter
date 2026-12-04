package org.churchpresenter.settings

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

/**
 * The geometry of a corrected wall, apart from any drawing: where each tile's picture comes from,
 * how its edges fade into its neighbours', and the matrix that undoes a keystone and a turn.
 * Everything here is plain arithmetic so the shader and the editor read the same answers.
 */

/** The ramp's weight at [t], 0 at the outer end of an overlap and 1 at the inner end. */
fun blendRamp(t: Float, curve: BlendCurve): Float {
    val a = t.coerceIn(0f, 1f)
    return when (curve) {
        BlendCurve.LINEAR -> a
        BlendCurve.SMOOTH -> a * a * (SMOOTH_A - SMOOTH_B * a)
        BlendCurve.COSINE -> ((1.0 - cos(PI * a)) / 2.0).toFloat()
    }
}

/**
 * How much of a tile's own light shows at [t] across an overlap (0 at the tile's outer edge, 1 at the
 * inner end), already corrected by the projector's [EdgeBlend.gamma] so the two tiles sum to one
 * even light, and lifted by [EdgeBlend.blackLift].
 */
fun blendWeight(t: Float, blend: EdgeBlend): Float {
    val ramp = blendRamp(t, blend.curve)
    return ramp.toDouble().pow(1.0 / blend.gamma.coerceAtLeast(MIN_GAMMA)).toFloat()
}

private const val MIN_GAMMA = 0.1f
private const val SMOOTH_A = 3f
private const val SMOOTH_B = 2f

/** One tile as the layout reads it: its key, kind, nominal rectangle and correction. */
data class LayoutTile(
    val output: String,
    val kind: MergeKind,
    val nominal: DisplayRect,
    val correction: TileCorrection,
)

/** What laying out a wall's tiles gives: the picture's size, and for each tile where it comes from. */
data class PictureLayout(
    val width: Int,
    val height: Int,
    /** Each tile's rectangle of the picture, by output key. */
    val sources: Map<String, DisplayRect>,
    /** Overlap with the tile after it, right then below, by output key. */
    val trailing: Map<String, Pair<EdgeBlend, EdgeBlend>>,
)

/** Which tile is the closest one to the left of [i], touching or overlapping it, or null. */
private fun leftNeighbour(tiles: List<LayoutTile>, i: Int): Int? {
    val me = tiles[i].nominal
    return tiles.indices.filter { j ->
        val o = tiles[j].nominal
        j != i && o.x < me.x && o.right >= me.x && minOf(o.bottom, me.bottom) > maxOf(o.y, me.y)
    }.maxByOrNull { tiles[it].nominal.x }
}

/** Which tile is the closest one above [i], touching or overlapping it, or null. */
private fun topNeighbour(tiles: List<LayoutTile>, i: Int): Int? {
    val me = tiles[i].nominal
    return tiles.indices.filter { j ->
        val o = tiles[j].nominal
        j != i && o.y < me.y && o.bottom >= me.y && minOf(o.right, me.right) > maxOf(o.x, me.x)
    }.maxByOrNull { tiles[it].nominal.y }
}

/** Whether [rotation] turns a tile a quarter or three quarters, which swaps its width and height. */
fun TileCorrection.turnsSideways(): Boolean = (rotation / QUARTER) % 2 != 0

internal const val QUARTER = 90

/**
 * Lays [tiles] out as one picture. A real display cannot overlap another on the desktop, so its
 * overlap and bezel are taken out of the picture instead: each tile is pulled left and up by its
 * neighbours' overlaps (and pushed back by their bezels), which makes the picture smaller than the
 * desktop by the overlaps. A tile of any other kind is placed where the editor put it, so its
 * overlap is already in the placement. A tile turned a quarter takes a sideways rectangle.
 */
fun layoutPicture(tiles: List<LayoutTile>): PictureLayout {
    val shiftX = IntArray(tiles.size)
    val shiftY = IntArray(tiles.size)
    tiles.indices.sortedBy { tiles[it].nominal.x }.forEach { i ->
        val left = leftNeighbour(tiles, i)
        if (tiles[i].kind == MergeKind.REAL_DISPLAY && left != null) {
            val c = tiles[i].correction
            shiftX[i] = shiftX[left] + c.blendX.overlapPx - c.bezelX
        }
    }
    tiles.indices.sortedBy { tiles[it].nominal.y }.forEach { i ->
        val top = topNeighbour(tiles, i)
        if (tiles[i].kind == MergeKind.REAL_DISPLAY && top != null) {
            val c = tiles[i].correction
            shiftY[i] = shiftY[top] + c.blendY.overlapPx - c.bezelY
        }
    }
    val placed = tiles.mapIndexed { i, t ->
        val n = t.nominal
        val sideways = t.correction.turnsSideways()
        val w = if (sideways) n.height else n.width
        val h = if (sideways) n.width else n.height
        DisplayRect(n.x - shiftX[i], n.y - shiftY[i], w, h)
    }
    val union = unionOf(placed)
    val sources = tiles.indices.associate { tiles[it].output to placed[it].shifted(-union.x, -union.y) }
    val trailing = tiles.indices.associate { i ->
        val rightBlend = tiles.indices.filter { leftNeighbour(tiles, it) == i }
            .map { tiles[it].correction.blendX }.maxByOrNull { it.overlapPx } ?: EdgeBlend()
        val bottomBlend = tiles.indices.filter { topNeighbour(tiles, it) == i }
            .map { tiles[it].correction.blendY }.maxByOrNull { it.overlapPx } ?: EdgeBlend()
        tiles[i].output to (rightBlend to bottomBlend)
    }
    return PictureLayout(union.width, union.height, sources, trailing)
}

/** [this] moved by [dx], [dy]. */
fun DisplayRect.shifted(dx: Int, dy: Int): DisplayRect = copy(x = x + dx, y = y + dy)
