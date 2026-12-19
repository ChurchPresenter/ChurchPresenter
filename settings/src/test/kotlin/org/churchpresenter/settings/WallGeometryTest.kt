package org.churchpresenter.settings

import kotlin.math.abs
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The arithmetic behind a corrected wall: blend ramps, picture layout, keystone and turn matrices. */
class WallGeometryTest {

    private fun near(a: Float, b: Float, eps: Float = 0.001f) = assertTrue(abs(a - b) < eps, "$a != $b")

    private fun tile(
        key: String,
        x: Int,
        y: Int = 0,
        c: TileCorrection = TileCorrection(),
        kind: MergeKind = MergeKind.REAL_DISPLAY,
    ) =
        LayoutTile(key, kind, DisplayRect(x, y, 100, 50), c)

    @Test
    fun `every ramp runs from nothing to everything and the two sides of an overlap sum to one`() {
        BlendCurve.entries.forEach { curve ->
            near(0f, blendRamp(0f, curve))
            near(1f, blendRamp(1f, curve))
            near(1f, blendRamp(0.3f, curve) + blendRamp(0.7f, curve))
            near(0f, blendRamp(-5f, curve))
            near(1f, blendRamp(5f, curve))
        }
    }

    @Test
    fun `a gamma corrected blend puts the light of both tiles back to one`() {
        val blend = EdgeBlend(overlapPx = 10, curve = BlendCurve.SMOOTH, gamma = 2.2f)
        listOf(0.1f, 0.4f, 0.5f, 0.9f).forEach { t ->
            val here = blendWeight(t, blend).toDouble().pow(2.2)
            val there = blendWeight(1f - t, blend).toDouble().pow(2.2)
            val light = here + there
            near(1f, light.toFloat())
        }
    }

    @Test
    fun `an overlap is active only with width, and a plain tile does nothing`() {
        assertFalse(EdgeBlend().isActive)
        assertTrue(EdgeBlend(overlapPx = 1).isActive)
        assertTrue(TileCorrection().isIdentity)
        assertFalse(TileCorrection(blank = true).isIdentity)
        assertFalse(TileCorrection(rotation = 90).isIdentity)
        assertTrue(TileCorrection(rotation = 360).isIdentity)
    }

    @Test
    fun `real displays are pulled together by their overlaps and the picture shrinks by them`() {
        val layout = layoutPicture(
            listOf(tile("a", 0), tile("b", 100, c = TileCorrection(blendX = EdgeBlend(overlapPx = 20)))),
        )
        assertEquals(180, layout.width)
        assertEquals(DisplayRect(0, 0, 100, 50), layout.sources["a"])
        assertEquals(DisplayRect(80, 0, 100, 50), layout.sources["b"])
        assertEquals(20, layout.trailing["a"]!!.first.overlapPx)
        assertFalse(layout.trailing["b"]!!.first.isActive)
    }

    @Test
    fun `a bezel hides picture behind the frame and widens the picture`() {
        val layout = layoutPicture(listOf(tile("a", 0), tile("b", 100, c = TileCorrection(bezelX = 10))))
        assertEquals(210, layout.width)
        assertEquals(110, layout.sources["b"]!!.x)
    }

    @Test
    fun `overlaps above a tile work the same way`() {
        val layout = layoutPicture(
            listOf(
                tile("a", 0),
                tile("b", 0, y = 50, c = TileCorrection(blendY = EdgeBlend(overlapPx = 10, curve = BlendCurve.LINEAR))),
            ),
        )
        assertEquals(90, layout.height)
        assertEquals(40, layout.sources["b"]!!.y)
        assertEquals(10, layout.trailing["a"]!!.second.overlapPx)
    }

    @Test
    fun `tiles of other kinds sit where they were placed, and a tile turned a quarter takes a sideways rectangle`() {
        val layout = layoutPicture(
            listOf(
                tile("a", 0, kind = MergeKind.NDI),
                tile(
                    "b",
                    90,
                    kind = MergeKind.NDI,
                    c = TileCorrection(blendX = EdgeBlend(overlapPx = 10), rotation = 90),
                ),
            ),
        )
        assertEquals(90, layout.sources["b"]!!.x)
        assertEquals(DisplayRect(90, 0, 50, 100), layout.sources["b"])
        assertTrue(TileCorrection(rotation = 270).turnsSideways())
        assertFalse(TileCorrection(rotation = 180).turnsSideways())
    }

    @Test
    fun `inverting a matrix gives the identity back, and a flat one has no inverse`() {
        val m = doubleArrayOf(2.0, 0.0, 1.0, 0.0, 4.0, 2.0, 0.0, 0.0, 1.0)
        val inv = invert3(m)!!
        assertEquals(0.5, inv[0], 1e-9)
        assertEquals(-0.5, inv[2], 1e-9)
        assertNull(invert3(DoubleArray(9)))
    }

    @Test
    fun `a keystone matrix takes the unit square to the corners and a plain pin changes nothing`() {
        val pin = CornerPin(UnitPoint(0.1f, 0f), UnitPoint(0.9f, 0f), UnitPoint(1f, 1f), UnitPoint(0f, 1f))
        val m = unitSquareToQuad(pin)!!
        val w = m[6] * 1 + m[7] * 0 + m[8]
        assertEquals(0.9, (m[0] * 1 + m[1] * 0 + m[2]) / w, 1e-6)
        assertTrue(CornerPin().isIdentity)
        assertFalse(pin.isIdentity)
        assertNotNull(unitSquareToQuad(CornerPin()))
    }

    @Test
    fun `corners that cross or collapse cannot be drawn`() {
        val bowtie = CornerPin(UnitPoint(0f, 0f), UnitPoint(1f, 1f), UnitPoint(1f, 0f), UnitPoint(0f, 1f))
        assertFalse(isConvex(bowtie))
        assertNull(unitSquareToQuad(bowtie))
        val flat = CornerPin(UnitPoint(0f, 0f), UnitPoint(0f, 0f), UnitPoint(0f, 0f), UnitPoint(0f, 0f))
        assertFalse(isConvex(flat))
        assertNull(outputToPicture(TileCorrection(corners = bowtie)))
    }

    @Test
    fun `a quarter turn maps the output's top to the picture's left`() {
        val m = outputToPicture(TileCorrection(rotation = 90))!!
        // Output (0.5, 0.1) shows picture (0.1, 0.5): rotated clockwise, the picture's left edge is on top.
        val x = m[0] * 0.5 + m[1] * 0.1 + m[2]
        val y = m[3] * 0.5 + m[4] * 0.1 + m[5]
        assertEquals(0.1, x, 1e-9)
        assertEquals(0.5, y, 1e-9)
    }

    @Test
    fun `every turn and flip has a matrix`() {
        listOf(0, 90, 180, 270, -90).forEach { r ->
            assertNotNull(outputToPicture(TileCorrection(rotation = r, flipX = true, flipY = true)))
        }
        val flip = outputToPicture(TileCorrection(flipX = true))!!
        assertEquals(1.0, flip[0] * 0 + flip[2], 1e-9)
    }

    @Test
    fun `a mesh is the identity until a node moves, and interpolates between nodes`() {
        val mesh = MeshWarp()
        assertTrue(mesh.isIdentity)
        assertTrue(mesh.isValid)
        val moved = mesh.withNode(1, 1, UnitPoint(0.6f, 0.5f))
        assertFalse(moved.isIdentity)
        assertEquals(UnitPoint(0.6f, 0.5f), moved.node(1, 1))
        near(0.6f, moved.sample(0.5f, 0.5f).x)
        near(0.25f, moved.sample(0.25f, 0f).x)
        near(1f, moved.sample(2f, 2f).x)
        assertFalse(MeshWarp(columns = 1).isValid)
        assertFalse(MeshWarp(columns = 3, rows = 3, nodes = emptyList()).isIdentity)
    }

    @Test
    fun `colour with a table is not the identity, and a mask needs three corners`() {
        assertTrue(ColourAdjust().isIdentity)
        assertFalse(ColourAdjust(lut = "x.cube").isIdentity)
        assertFalse(ColourAdjust(brightness = 0.1f).isIdentity)
        assertFalse(TileMask(listOf(UnitPoint(0f, 0f), UnitPoint(1f, 0f))).isActive)
        assertTrue(TileMask(listOf(UnitPoint(0f, 0f), UnitPoint(1f, 0f), UnitPoint(1f, 1f))).isActive)
        assertEquals(4, identityMesh(2, 2).size)
    }
}
