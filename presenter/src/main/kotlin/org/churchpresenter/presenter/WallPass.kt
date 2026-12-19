package org.churchpresenter.presenter

import org.churchpresenter.settings.CornerPin
import org.churchpresenter.settings.DisplayRect
import org.churchpresenter.settings.EdgeBlend
import org.churchpresenter.settings.MASK_MAX_POINTS
import org.churchpresenter.settings.TileDraw
import org.churchpresenter.settings.outputToPicture

/** One tile of a pass: where it draws on the surface, where its picture comes from, and how. */
internal data class WallTileSpec(val dest: DisplayRect, val source: DisplayRect, val draw: TileDraw)

/** A shader uniform array of [width] floats per slot, flat as the shader builder takes it. */
internal class UniformArray(private val width: Int, slots: Int) {
    val data = FloatArray(width * slots)

    /** Writes [values] into slot [i] from its first float. */
    fun put(i: Int, values: List<Float>) {
        values.forEachIndexed { k, v -> data[i * width + k] = v }
    }

    /** Writes the floats given into slot [i] from its first. */
    fun set(i: Int, vararg values: Float) {
        values.forEachIndexed { k, v -> data[i * width + k] = v }
    }
}

private const val ROW = 3
private const val MESH_STRIDE = 5
private const val POINT = 2

/**
 * The uniforms of [WALL_SKSL] for a set of tiles, laid out as flat arrays the shader builder takes
 * as they are. [scale] is surface pixels per picture unit: everything given in picture units
 * (rectangles, overlaps, feathers) is multiplied by it, so the shader works in pixels alone.
 */
internal class WallPassData(specs: List<WallTileSpec>, scale: Float, val lutSize: Int = 0) {
    val count = specs.size.coerceAtMost(WALL_MAX_TILES)
    val dst = UniformArray(4, WALL_MAX_TILES)
    val src = UniformArray(4, WALL_MAX_TILES)
    val hx = UniformArray(ROW, WALL_MAX_TILES)
    val hy = UniformArray(ROW, WALL_MAX_TILES)
    val hz = UniformArray(ROW, WALL_MAX_TILES)
    val meshInfo = UniformArray(4, WALL_MAX_TILES)
    val meshNodes = UniformArray(WALL_MESH_NODES * POINT, WALL_MAX_TILES)
    val edgePx = UniformArray(4, WALL_MAX_TILES)
    val edgeH = UniformArray(4, WALL_MAX_TILES)
    val edgeV = UniformArray(4, WALL_MAX_TILES)
    val colA = UniformArray(4, WALL_MAX_TILES)
    val colB = UniformArray(4, WALL_MAX_TILES)
    val maskInfo = UniformArray(4, WALL_MAX_TILES)
    val maskPts = UniformArray(WALL_MASK_POINTS * POINT, WALL_MAX_TILES)

    init {
        // Unused slots hold a plain tile, so the arrays are always fully defined.
        for (i in 0 until WALL_MAX_TILES) {
            hx.set(i, 1f, 0f, 0f)
            hy.set(i, 0f, 1f, 0f)
            hz.set(i, 0f, 0f, 1f)
            colA.set(i, 0f, 1f, 1f, 1f)
            colB.set(i, 1f, 1f, 1f, 0f)
        }
        specs.take(WALL_MAX_TILES).forEachIndexed { i, spec -> fill(i, spec, scale) }
    }

    private fun fill(i: Int, spec: WallTileSpec, scale: Float) {
        val c = spec.draw.correction
        val d = spec.dest
        val s = spec.source
        dst.set(i, d.x * scale, d.y * scale, d.width * scale, d.height * scale)
        src.set(i, s.x * scale, s.y * scale, s.width * scale, s.height * scale)
        fillGeometry(i, spec)
        fillEdges(i, spec, scale)
        val k = c.colour
        colA.set(i, k.brightness, k.contrast, k.saturation, k.gamma)
        colB.set(i, k.gainRed, k.gainGreen, k.gainBlue, k.blackLevel)
        fillMask(i, spec, scale)
    }

    private fun fillGeometry(i: Int, spec: WallTileSpec) {
        val c = spec.draw.correction
        val mesh = c.mesh?.takeIf { it.isValid && !it.isIdentity }
        val matrix = outputToPicture(if (mesh != null) c.copy(corners = CornerPin()) else c)
        if (matrix != null) {
            val rows = matrix.map { it.toFloat() }.chunked(ROW)
            hx.put(i, rows[0])
            hy.put(i, rows[1])
            hz.put(i, rows[2])
        }
        meshInfo.set(
            i,
            mesh?.columns?.toFloat() ?: 0f,
            mesh?.rows?.toFloat() ?: 0f,
            if (mesh != null) 1f else 0f,
            if (c.blank) 1f else 0f,
        )
        mesh?.nodes?.forEachIndexed { n, node ->
            val slot = (n / mesh.columns) * MESH_STRIDE + n % mesh.columns
            meshNodes.data[(i * WALL_MESH_NODES + slot) * POINT] = node.x
            meshNodes.data[(i * WALL_MESH_NODES + slot) * POINT + 1] = node.y
        }
    }

    private fun fillEdges(i: Int, spec: WallTileSpec, scale: Float) {
        val c = spec.draw.correction
        val d = spec.draw
        edgePx.set(
            i,
            c.blendX.overlapPx * scale,
            d.trailingX.overlapPx * scale,
            c.blendY.overlapPx * scale,
            d.trailingY.overlapPx * scale,
        )
        edgeParams(edgeH, i, c.blendX.takeIf { it.isActive } ?: d.trailingX)
        edgeParams(edgeV, i, c.blendY.takeIf { it.isActive } ?: d.trailingY)
    }

    private fun fillMask(i: Int, spec: WallTileSpec, scale: Float) {
        val c = spec.draw.correction
        val mask = c.mask
        val lut = if (lutSize > 0 && c.colour.lut.isNotEmpty()) 1f else 0f
        if (!mask.isActive) {
            maskInfo.set(i, 0f, 0f, 0f, lut)
            return
        }
        val pts = mask.points.take(MASK_MAX_POINTS)
        maskInfo.set(i, pts.size.toFloat(), mask.featherPx * scale, if (mask.invert) 1f else 0f, lut)
        pts.forEachIndexed { n, p ->
            maskPts.data[(i * WALL_MASK_POINTS + n) * POINT] = p.x
            maskPts.data[(i * WALL_MASK_POINTS + n) * POINT + 1] = p.y
        }
    }

    private fun edgeParams(into: UniformArray, i: Int, e: EdgeBlend) {
        into.set(i, e.curve.ordinal.toFloat(), e.gamma, e.blackLift, 0f)
    }
}
