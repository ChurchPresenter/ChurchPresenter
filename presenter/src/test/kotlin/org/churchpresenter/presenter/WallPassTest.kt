package org.churchpresenter.presenter

import androidx.compose.ui.geometry.Size
import org.churchpresenter.settings.BlendCurve
import org.churchpresenter.settings.ColourAdjust
import org.churchpresenter.settings.CornerPin
import org.churchpresenter.settings.DisplayRect
import org.churchpresenter.settings.EdgeBlend
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.MeshWarp
import org.churchpresenter.settings.ResolvedMerge
import org.churchpresenter.settings.TestPattern
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.TileDraw
import org.churchpresenter.settings.TileMask
import org.churchpresenter.settings.UnitPoint
import org.churchpresenter.settings.identityMesh
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the wall shader is given, and what it draws from it. */
class WallPassTest {

    private fun spec(c: TileCorrection, x: Int = 0, trailing: EdgeBlend = EdgeBlend()) = WallTileSpec(
        DisplayRect(x, 0, 100, 100),
        DisplayRect(x, 0, 100, 100),
        TileDraw(c, true, trailingX = trailing),
    )

    @Test
    fun `the shader source compiles`() {
        assertNotNull(wallEffect)
    }

    @Test
    fun `a plain tile leaves every slot at its neutral value`() {
        val d = WallPassData(listOf(spec(TileCorrection())), scale = 2f)
        assertEquals(1, d.count)
        assertEquals(listOf(0f, 0f, 200f, 200f), d.dst.data.take(4))
        assertEquals(listOf(1f, 0f, 0f), d.hx.data.take(3))
        assertEquals(listOf(0f, 1f, 0f), d.hy.data.take(3))
        assertEquals(listOf(0f, 1f, 1f, 1f), d.colA.data.take(4))
        assertEquals(listOf(1f, 1f, 1f, 0f), d.colB.data.take(4))
        // A slot nobody uses is neutral too.
        assertEquals(listOf(1f, 0f, 0f), d.hx.data.drop(3 * 5).take(3))
    }

    @Test
    fun `overlaps, colour, blank and a mask are laid out in pixels`() {
        val c = TileCorrection(
            blendX = EdgeBlend(10, BlendCurve.COSINE, 2f, 0.1f),
            blendY = EdgeBlend(4),
            colour = ColourAdjust(brightness = 0.2f, gainRed = 0.5f, blackLevel = 0.05f, lut = "t.cube"),
            blank = true,
            mask = TileMask(
                listOf(UnitPoint(0f, 0f), UnitPoint(1f, 0f), UnitPoint(1f, 1f)),
                featherPx = 6,
                invert = true,
            ),
        )
        val d = WallPassData(listOf(spec(c, trailing = EdgeBlend(8))), scale = 2f, lutSize = 17)
        assertEquals(listOf(20f, 16f, 8f, 0f), d.edgePx.data.take(4))
        assertEquals(listOf(2f, 2f, 0.1f), d.edgeH.data.take(3))
        assertEquals(0.2f, d.colA.data[0])
        assertEquals(0.5f, d.colB.data[0])
        assertEquals(1f, d.meshInfo.data[3])
        assertEquals(listOf(3f, 12f, 1f, 1f), d.maskInfo.data.take(4))
        assertEquals(1f, d.maskPts.data[2])
    }

    @Test
    fun `a mesh is written five nodes to a row, whatever its width`() {
        val mesh = MeshWarp().withNode(0, 1, UnitPoint(0.1f, 0.6f))
        val d = WallPassData(listOf(spec(TileCorrection(mesh = mesh))), scale = 1f)
        assertEquals(listOf(3f, 3f, 1f), d.meshInfo.data.take(3))
        assertEquals(0.1f, d.meshNodes.data[5 * 2])
        assertEquals(0.6f, d.meshNodes.data[5 * 2 + 1])
    }

    @Test
    fun `corners that cannot be drawn fall back to a plain tile, and more tiles than fit are dropped`() {
        val bowtie = CornerPin(UnitPoint(0f, 0f), UnitPoint(1f, 1f), UnitPoint(1f, 0f), UnitPoint(0f, 1f))
        val d = WallPassData(listOf(spec(TileCorrection(corners = bowtie))), scale = 1f)
        assertEquals(listOf(1f, 0f, 0f), d.hx.data.take(3))
        assertEquals(WALL_MAX_TILES, WallPassData(List(20) { spec(TileCorrection()) }, 1f).count)
    }

    private fun render(specs: List<WallTileSpec>, w: Int, h: Int, paint: Canvas.() -> Unit): Bitmap {
        val content = Surface.makeRasterN32Premul(w, h)
        content.canvas.paint()
        val d = WallPassData(specs, 1f)
        val b = RuntimeShaderBuilder(wallEffect!!)
        b.uniform("count", d.count)
        b.uniform("lutSize", 0f)
        mapOf(
            "dst" to d.dst, "src" to d.src, "hx" to d.hx, "hy" to d.hy, "hz" to d.hz, "meshInfo" to d.meshInfo,
            "meshNodes" to d.meshNodes, "edgePx" to d.edgePx, "edgeH" to d.edgeH, "edgeV" to d.edgeV,
            "colA" to d.colA, "colB" to d.colB, "maskInfo" to d.maskInfo, "maskPts" to d.maskPts,
        ).forEach { (name, u) -> b.uniform(name, u.data) }
        b.child("content", content.makeImageSnapshot().makeShader())
        b.child("lut", Surface.makeRasterN32Premul(1, 1).makeImageSnapshot().makeShader())
        val out = Surface.makeRasterN32Premul(w, h)
        out.canvas.drawRect(Rect.makeWH(w.toFloat(), h.toFloat()), Paint().apply { shader = b.makeShader() })
        return Bitmap.makeFromImage(out.makeImageSnapshot())
    }

    private fun Bitmap.at(x: Int, y: Int): List<Int> =
        getColor(x, y).let { listOf(Color.getR(it), Color.getG(it), Color.getB(it), Color.getA(it)) }

    private val halves: Canvas.() -> Unit = {
        drawRect(Rect.makeXYWH(0f, 0f, 50f, 100f), Paint().apply { color = Color.RED })
        drawRect(Rect.makeXYWH(50f, 0f, 50f, 100f), Paint().apply { color = Color.BLUE })
    }

    private fun one(c: TileCorrection, paint: Canvas.() -> Unit = halves) = render(listOf(spec(c)), 100, 100, paint)

    @Test
    fun `a quarter turn puts the picture's left edge on top`() {
        val b = one(TileCorrection(rotation = 90))
        assertEquals(listOf(255, 0, 0, 255), b.at(50, 10))
        assertEquals(listOf(0, 0, 255, 255), b.at(50, 90))
    }

    @Test
    fun `an overlap fades each tile out and the two sum to even light`() {
        val blend = EdgeBlend(10, BlendCurve.SMOOTH, 2.2f)
        val whole = DisplayRect(0, 0, 100, 100)
        val left = WallTileSpec(whole, whole, TileDraw(TileCorrection(), true, trailingX = blend))
        val right = WallTileSpec(
            DisplayRect(100, 0, 100, 100),
            DisplayRect(90, 0, 100, 100),
            TileDraw(TileCorrection(blendX = blend), true),
        )
        val b = render(listOf(left, right), 200, 100) { clear(Color.WHITE) }
        assertEquals(listOf(255, 255, 255, 255), b.at(50, 50))
        val l = b.at(95, 50)[3] / 255.0
        val r = b.at(105, 50)[3] / 255.0
        assertTrue(l < 0.9 && r < 0.9, "both faded: $l $r")
        assertEquals(1.0, Math.pow(l, 2.2) + Math.pow(r, 2.2), 0.05)
    }

    @Test
    fun `a mask, a mesh, colour and a blank each change what a tile draws`() {
        val mask = TileMask(listOf(UnitPoint(0f, 0f), UnitPoint(0.5f, 0f), UnitPoint(0.5f, 1f), UnitPoint(0f, 1f)))
        val m = one(TileCorrection(mask = mask))
        assertEquals(listOf(255, 0, 0, 255), m.at(20, 50))
        assertEquals(0, m.at(80, 50)[3])

        val nodes = identityMesh(3, 3).map { UnitPoint(it.x * 0.5f + 0.5f, it.y) }
        val shifted = MeshWarp(3, 3, nodes)
        val mesh = one(TileCorrection(mesh = shifted))
        assertEquals(listOf(0, 0, 255, 255), mesh.at(10, 50))

        val dark = one(TileCorrection(colour = ColourAdjust(brightness = -0.5f))) { clear(Color.WHITE) }
        assertEquals(128, dark.at(50, 50)[0])

        assertEquals(listOf(0, 0, 0, 255), one(TileCorrection(blank = true)).at(50, 50))
    }

    @Test
    fun `a keystone leaves the corner it pulled in black`() {
        val pin = CornerPin(UnitPoint(0.2f, 0f), UnitPoint(0.8f, 0f), UnitPoint(1f, 1f), UnitPoint(0f, 1f))
        val b = one(TileCorrection(corners = pin))
        assertEquals(listOf(0, 0, 0, 255), b.at(5, 5))
        assertEquals(listOf(255, 0, 0, 255), b.at(5, 95))
    }

    @Test
    fun `a surface draws the tiles it is given, the whole desktop for the window's host`() {
        val draw = TileDraw(TileCorrection(rotation = 90), true)
        val merge = ResolvedMerge(
            "p",
            MergeKind.REAL_DISPLAY,
            200,
            100,
            tiles = mapOf("a" to DisplayRect(0, 0, 100, 100), "b" to DisplayRect(100, 0, 100, 100)),
            desktop = DisplayRect(0, 0, 200, 100),
            draws = mapOf("a" to draw, "b" to draw),
            windowHost = "a",
        )
        assertEquals(2, wallSpecs(merge, "a", wholeDesktop = true).size)
        assertEquals(1, wallSpecs(merge, "a", wholeDesktop = false).size)
        assertEquals(1, wallSpecs(merge, "b", wholeDesktop = true).size)
        assertEquals(emptyList(), wallSpecs(merge, "zzz", wholeDesktop = false))
        assertNull(WallEffectHolder(emptyList(), 100, null).effectFor(Size(100f, 100f)))
        val whole = WallEffectHolder(wallSpecs(merge, "a", true), 200, null)
        assertNotNull(whole.effectFor(Size(200f, 100f)))
        assertEquals(TestPattern.OFF, merge.testPattern)
    }
}
