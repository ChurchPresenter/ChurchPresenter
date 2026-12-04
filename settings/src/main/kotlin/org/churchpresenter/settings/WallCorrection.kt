package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * What a video wall or projector array needs on top of a plain merge: how each tile is turned, where
 * its neighbours overlap, how its picture is warped, masked and colour matched.
 *
 * Everything here defaults to "do nothing", so a merge saved before this existed loads and draws
 * exactly as it did. See [TileCorrection.isIdentity].
 */

/** How a blend ramp falls from full to nothing across an overlap. */
enum class BlendCurve { LINEAR, SMOOTH, COSINE }

/**
 * The blend across the overlap this tile has with its left or top neighbour: [overlapPx] picture
 * pixels wide, shaped by [curve], then [gamma] (the projector's, 2.2 for most) so the two ramps add
 * back to even light, and [blackLift] -- the 0..1 grey a dark projector leaves in the overlap, taken
 * off the ramp so a black background does not show a bright band.
 */
@Serializable
data class EdgeBlend(
    val overlapPx: Int = 0,
    val curve: BlendCurve = BlendCurve.SMOOTH,
    val gamma: Float = DEFAULT_BLEND_GAMMA,
    val blackLift: Float = 0f,
) {
    val isActive: Boolean get() = overlapPx > 0
}

const val DEFAULT_BLEND_GAMMA = 2.2f

/** A point in a tile's own space, 0..1 across and down it. */
@Serializable
data class UnitPoint(val x: Float, val y: Float)

/**
 * A tile's corners as drawn, in the order top-left, top-right, bottom-right, bottom-left, each as
 * where on the output the matching corner of the tile's picture lands. Dragging them is keystone.
 */
@Serializable
data class CornerPin(
    val topLeft: UnitPoint = UnitPoint(0f, 0f),
    val topRight: UnitPoint = UnitPoint(1f, 0f),
    val bottomRight: UnitPoint = UnitPoint(1f, 1f),
    val bottomLeft: UnitPoint = UnitPoint(0f, 1f),
) {
    val isIdentity: Boolean get() = this == CornerPin()

    /** The four corners in drawing order. */
    fun points(): List<UnitPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)
}

/**
 * A grid of [columns] x [rows] nodes over a tile. A node holds the place in the tile's picture the
 * output draws at that spot of the grid, in row-major order from the top left, so dragging a node
 * pulls the picture that sits there. Between nodes the picture is interpolated.
 */
@Serializable
data class MeshWarp(
    val columns: Int = MESH_DEFAULT,
    val rows: Int = MESH_DEFAULT,
    val nodes: List<UnitPoint> = identityMesh(MESH_DEFAULT, MESH_DEFAULT),
) {
    /** True when every node sits where an undistorted grid would put it. */
    val isIdentity: Boolean
        get() = columns >= 2 && rows >= 2 && nodes.size == columns * rows &&
            nodes.indices.all { i -> nodes[i].isNear(identityNode(i % columns, i / columns, columns, rows)) }

    /** True when the grid is well formed: at least 2 x 2, no larger than [MESH_MAX], all nodes present. */
    val isValid: Boolean
        get() = columns in 2..MESH_MAX && rows in 2..MESH_MAX && nodes.size == columns * rows

    /** The node at [column], [row]. */
    fun node(column: Int, row: Int): UnitPoint = nodes[row * columns + column]

    /** [this] with the node at [column], [row] moved to [to]. */
    fun withNode(column: Int, row: Int, to: UnitPoint): MeshWarp =
        copy(nodes = nodes.mapIndexed { i, n -> if (i == row * columns + column) to else n })
}

const val MESH_DEFAULT = 3
const val MESH_MAX = 5
private const val NEAR = 0.0005f

private fun UnitPoint.isNear(other: UnitPoint) = abs(x - other.x) < NEAR && abs(y - other.y) < NEAR

/** Where an undistorted [columns] x [rows] grid puts the node at [column], [row]. */
fun identityNode(column: Int, row: Int, columns: Int, rows: Int): UnitPoint =
    UnitPoint(column / (columns - 1).coerceAtLeast(1).toFloat(), row / (rows - 1).coerceAtLeast(1).toFloat())

/** A [columns] x [rows] grid with nothing moved. */
fun identityMesh(columns: Int, rows: Int): List<UnitPoint> =
    List(columns * rows) { identityNode(it % columns, it / columns, columns, rows) }

/** The most a mask polygon may have: it is a shader uniform. */
const val MASK_MAX_POINTS = 8

/**
 * A region of a tile to hide: the polygon of [points] (3 to [MASK_MAX_POINTS], 0..1 across the tile),
 * with the edge softened by [featherPx] picture pixels. With [invert], everything outside it hides.
 */
@Serializable
data class TileMask(
    val points: List<UnitPoint> = emptyList(),
    val featherPx: Int = 0,
    val invert: Boolean = false,
) {
    val isActive: Boolean get() = points.size in 3..MASK_MAX_POINTS
}

/**
 * Colour matching for one tile. Applied in this order: [blackLevel] lifted off, [gain] per channel,
 * [brightness] added, [contrast] around mid grey, [saturation], then [gamma].
 * [lut] names a `.cube` file whose own correction runs last; see `ColourLut`.
 */
@Serializable
data class ColourAdjust(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val gamma: Float = 1f,
    val gainRed: Float = 1f,
    val gainGreen: Float = 1f,
    val gainBlue: Float = 1f,
    val blackLevel: Float = 0f,
    val lut: String = "",
) {
    val isIdentity: Boolean get() = copy(lut = "") == ColourAdjust() && lut.isEmpty()
}

/**
 * One tile of a wall, apart from where it sits: the correction its output draws with.
 * [rotation] is a quarter-turn count in degrees (0, 90, 180, 270) and [flipX], [flipY] mirror it.
 * [bezelX] and [bezelY] are picture pixels hidden behind the tile's left and top bezel, so a picture
 * runs on across the gap as if the bezel were a window frame. [blendX] and [blendY] are the overlaps
 * with the tile on its left and above it. [delayMs] holds the tile's frames back to line it up with a
 * slower output. [blank] draws the tile black without disturbing the rest.
 */
@Serializable
data class TileCorrection(
    val rotation: Int = 0,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val bezelX: Int = 0,
    val bezelY: Int = 0,
    val blendX: EdgeBlend = EdgeBlend(),
    val blendY: EdgeBlend = EdgeBlend(),
    val corners: CornerPin = CornerPin(),
    val mesh: MeshWarp? = null,
    val mask: TileMask = TileMask(),
    val colour: ColourAdjust = ColourAdjust(),
    val delayMs: Int = 0,
    val blank: Boolean = false,
) {
    /** Whether anything here changes how the tile draws: false means the plain tile path is used. */
    val isIdentity: Boolean
        get() = rotation % FULL_TURN == 0 && !flipX && !flipY && bezelX == 0 && bezelY == 0 &&
            !blendX.isActive && !blendY.isActive && corners.isIdentity && (mesh?.isIdentity ?: true) &&
            !mask.isActive && colour.isIdentity && !blank
}

private const val FULL_TURN = 360

/** The test card a wall shows in place of its content while it is being lined up. */
enum class TestPattern { OFF, GRID, COLOUR_BARS, TILE_NUMBERS, GRADIENT, PIXEL_RULER, MOVING_BAR, WHITE, GREY, BLACK }

/**
 * Whether the wall features -- corrections, free layouts, test cards -- are switched on. They are
 * built but not approved, so they follow dev mode (`shouldShowDeveloperMenu`); the app sets this from
 * it. Off, a merge resolves exactly as it did before they existed, whatever a saved merge holds.
 */
object WallFeature {
    @Volatile
    var enabled: Boolean = false
}
