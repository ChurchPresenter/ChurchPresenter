package org.churchpresenter.settings

import kotlin.math.abs

/**
 * The matrices behind a corrected tile: the homography a keystone makes, its inverse, and the turn
 * and flips composed with it, as plain arithmetic so the shader and the editor read the same answers.
 */

/** A 3x3 matrix, row-major, as nine doubles. */
typealias Mat3 = DoubleArray

private fun identity3(): Mat3 = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

private fun mul(a: Mat3, b: Mat3): Mat3 = DoubleArray(MAT_SIZE) { k ->
    val r = k / MAT_DIM
    val c = k % MAT_DIM
    (0 until MAT_DIM).sumOf { a[r * MAT_DIM + it] * b[it * MAT_DIM + c] }
}

private const val MAT_DIM = 3
private const val MAT_SIZE = 9
private const val EPS = 1e-12

/** The inverse of [m], or null when it has none. */
fun invert3(m: Mat3): Mat3? {
    val a = m[0]
    val b = m[1]
    val c = m[2]
    val d = m[3]
    val e = m[4]
    val f = m[5]
    val g = m[6]
    val h = m[7]
    val i = m[8]
    val det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
    if (abs(det) < EPS) return null
    return doubleArrayOf(
        (e * i - f * h) / det, (c * h - b * i) / det, (b * f - c * e) / det,
        (f * g - d * i) / det, (a * i - c * g) / det, (c * d - a * f) / det,
        (d * h - e * g) / det, (b * g - a * h) / det, (a * e - b * d) / det,
    )
}

/**
 * The homography taking the unit square's corners (0,0) (1,0) (1,1) (0,1) to the four [CornerPin]
 * points, or null when they do not make a quadrilateral that can be drawn (a collapsed or crossed one).
 */
fun unitSquareToQuad(pin: CornerPin): Mat3? {
    val (x0, y0) = pin.topLeft.let { it.x.toDouble() to it.y.toDouble() }
    val (x1, y1) = pin.topRight.let { it.x.toDouble() to it.y.toDouble() }
    val (x2, y2) = pin.bottomRight.let { it.x.toDouble() to it.y.toDouble() }
    val (x3, y3) = pin.bottomLeft.let { it.x.toDouble() to it.y.toDouble() }
    val dx3 = x0 - x1 + x2 - x3
    val dy3 = y0 - y1 + y2 - y3
    val g: Double
    val h: Double
    if (abs(dx3) < EPS && abs(dy3) < EPS) {
        g = 0.0
        h = 0.0
    } else {
        val dx1 = x1 - x2
        val dx2 = x3 - x2
        val dy1 = y1 - y2
        val dy2 = y3 - y2
        val den = dx1 * dy2 - dx2 * dy1
        if (abs(den) < EPS) return null
        g = (dx3 * dy2 - dx2 * dy3) / den
        h = (dx1 * dy3 - dx3 * dy1) / den
    }
    val m = doubleArrayOf(
        x1 - x0 + g * x1, x3 - x0 + h * x3, x0,
        y1 - y0 + g * y1, y3 - y0 + h * y3, y0,
        g, h, 1.0,
    )
    return m.takeIf { isConvex(pin) }
}

/** Whether the four corners make a convex quadrilateral in drawing order -- one a picture can be drawn into. */
fun isConvex(pin: CornerPin): Boolean {
    val p = pin.points()
    var sign = 0
    for (k in p.indices) {
        val a = p[k]
        val b = p[(k + 1) % p.size]
        val c = p[(k + 2) % p.size]
        val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
        val s = if (cross > 0f) 1 else if (cross < 0f) -1 else 0
        if (s != 0) {
            if (sign == 0) sign = s else if (sign != s) return false
        }
    }
    return sign != 0
}

/** The turn and flips of [c] as a matrix over a tile's own 0..1 square: output position to picture position. */
private fun turnMatrix(c: TileCorrection): Mat3 {
    var m = identity3()
    if (c.flipX) m = mul(doubleArrayOf(-1.0, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0), m)
    if (c.flipY) m = mul(doubleArrayOf(1.0, 0.0, 0.0, 0.0, -1.0, 1.0, 0.0, 0.0, 1.0), m)
    val steps = ((c.rotation / QUARTER) % 4 + 4) % 4
    // (u, v) -> the picture position it shows: 90 is (v, 1-u), 180 is (1-u, 1-v), 270 is (1-v, u).
    val turn = when (steps) {
        1 -> doubleArrayOf(0.0, 1.0, 0.0, -1.0, 0.0, 1.0, 0.0, 0.0, 1.0)
        2 -> doubleArrayOf(-1.0, 0.0, 1.0, 0.0, -1.0, 1.0, 0.0, 0.0, 1.0)
        3 -> doubleArrayOf(0.0, -1.0, 1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0)
        else -> identity3()
    }
    return mul(turn, m)
}

/**
 * What the shader needs to find the picture for a spot on a tile: the matrix taking the spot's
 * position on the output (0..1 across the tile) to the position in the tile's rectangle of the picture
 * (0..1 again). It undoes the keystone, then applies the turn and flips. Null when the corners cannot
 * be drawn, in which case the caller draws the tile without the keystone.
 */
fun outputToPicture(c: TileCorrection): Mat3? {
    val quad = if (c.corners.isIdentity) identity3() else unitSquareToQuad(c.corners)?.let(::invert3) ?: return null
    return mul(turnMatrix(c), quad)
}

/** Where a node of the mesh would sit if [mesh] were interpolated at [u], [v]; used by the editor preview. */
fun MeshWarp.sample(u: Float, v: Float): UnitPoint {
    val fx = (u.coerceIn(0f, 1f)) * (columns - 1)
    val fy = (v.coerceIn(0f, 1f)) * (rows - 1)
    val cx = fx.toInt().coerceAtMost(columns - 2)
    val cy = fy.toInt().coerceAtMost(rows - 2)
    val tx = fx - cx
    val ty = fy - cy
    val a = node(cx, cy)
    val b = node(cx + 1, cy)
    val c = node(cx, cy + 1)
    val d = node(cx + 1, cy + 1)
    fun mix(p: Float, q: Float, t: Float) = p + (q - p) * t
    return UnitPoint(
        mix(mix(a.x, b.x, tx), mix(c.x, d.x, tx), ty),
        mix(mix(a.y, b.y, tx), mix(c.y, d.y, tx), ty),
    )
}
