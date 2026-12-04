package org.churchpresenter.profiles

import org.churchpresenter.settings.CornerPin
import org.churchpresenter.settings.MASK_MAX_POINTS
import org.churchpresenter.settings.MESH_MAX
import org.churchpresenter.settings.MeshWarp
import org.churchpresenter.settings.TileMask
import org.churchpresenter.settings.UnitPoint
import org.churchpresenter.settings.identityMesh

/** [this] with corner [index] (0 top left, then clockwise) at [to]. */
internal fun CornerPin.withCorner(index: Int, to: UnitPoint): CornerPin = when (index) {
    0 -> copy(topLeft = to)
    1 -> copy(topRight = to)
    2 -> copy(bottomRight = to)
    else -> copy(bottomLeft = to)
}

/** The mesh to edit: [this] when there is one, otherwise a fresh undistorted grid. */
internal fun MeshWarp?.orFresh(): MeshWarp = this ?: MeshWarp()

/** [this] resized to [columns] x [rows] and undistorted, within what the shader carries. */
internal fun resizedMesh(columns: Int, rows: Int): MeshWarp {
    val c = columns.coerceIn(2, MESH_MAX)
    val r = rows.coerceIn(2, MESH_MAX)
    return MeshWarp(c, r, identityMesh(c, r))
}

/** [this] with [point] added, unless the polygon is already as large as the shader allows. */
internal fun TileMask.withPoint(point: UnitPoint): TileMask =
    if (points.size >= MASK_MAX_POINTS) this else copy(points = points + point)

/** [this] with its last corner taken away. */
internal fun TileMask.withoutLastPoint(): TileMask = copy(points = points.dropLast(1))

/** [this] with corner [index] at [to]. */
internal fun TileMask.withPointAt(index: Int, to: UnitPoint): TileMask =
    copy(points = points.mapIndexed { i, p -> if (i == index) to else p })

/** [this] clamped to a range a tile can be dragged within: a little past its own edges. */
internal fun UnitPoint.clamped(): UnitPoint = UnitPoint(x.coerceIn(PAD_MIN, PAD_MAX), y.coerceIn(PAD_MIN, PAD_MAX))

private const val PAD_MIN = -0.5f
private const val PAD_MAX = 1.5f
