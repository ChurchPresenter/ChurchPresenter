package org.churchpresenter.profiles

import androidx.compose.ui.geometry.Offset
import org.churchpresenter.settings.CornerPin
import org.churchpresenter.settings.MASK_MAX_POINTS
import org.churchpresenter.settings.MergeArrangement
import org.churchpresenter.settings.MergeTile
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.TileMask
import org.churchpresenter.settings.UnitPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The edits the wall editor makes to a merge, and the pad's arithmetic. */
class WallEditsTest {

    private val merge = OutputMerge(listOf(MergeTile("ndi:0", 0, 0), MergeTile("ndi:1", 1920, 0)))

    @Test
    fun `a correction is edited for one tile or for all of them`() {
        val one = merge.withCorrection("ndi:1") { it.copy(rotation = 90) }
        assertEquals(listOf(0, 90), one.tiles.map { it.correction.rotation })
        val all = merge.withEveryCorrection { it.copy(blank = true) }
        assertTrue(all.tiles.all { it.correction.blank })
    }

    @Test
    fun `a layout is saved under its name, replacing one of that name, and a blank name saves nothing`() {
        assertSame(merge, merge.savedAs("  "))
        val saved = merge.savedAs(" Service ")
        assertEquals(listOf("Service"), saved.arrangements.map { it.name })
        assertEquals("Service", saved.activeArrangement)
        val again = saved.copy(tiles = emptyList()).savedAs("Service")
        assertEquals(1, again.arrangements.size)
        assertEquals(emptyList(), again.arrangements.single().tiles)
    }

    @Test
    fun `cutting to an arrangement writes the outgoing layout back first`() {
        val concert = MergeArrangement("Concert", listOf(MergeTile("ndi:0", 5, 5)))
        val live = merge.savedAs("Service").copy(arrangements = merge.savedAs("Service").arrangements + concert)
        val moved = live.copy(tiles = live.tiles.map { it.copy(y = 77) })

        val cut = moved.cutTo("Concert")
        assertEquals(concert.tiles, cut.tiles)
        assertEquals("Concert", cut.activeArrangement)
        assertEquals(77, cut.arrangements.first { it.name == "Service" }.tiles.first().y)
        assertSame(moved, moved.cutTo("nothing"))
    }

    @Test
    fun `an arrangement is deleted without touching the live tiles`() {
        val saved = merge.savedAs("Service")
        val gone = saved.withoutArrangement("Service")
        assertEquals(emptyList(), gone.arrangements)
        assertNull(gone.activeArrangement)
        assertEquals(merge.tiles, gone.tiles)
        assertEquals("Service", saved.withoutArrangement("Other").activeArrangement)
    }

    @Test
    fun `each corner of a pin is set by its index`() {
        var pin = CornerPin()
        listOf(0, 1, 2, 3).forEach { pin = pin.withCorner(it, UnitPoint(0.5f + it, 0f)) }
        assertEquals(listOf(0.5f, 1.5f, 2.5f, 3.5f), pin.points().map { it.x })
    }

    @Test
    fun `a mesh is fresh, then resized and undistorted within what the shader carries`() {
        assertEquals(3, (null as org.churchpresenter.settings.MeshWarp?).orFresh().columns)
        val big = resizedMesh(9, 1)
        assertEquals(5, big.columns)
        assertEquals(2, big.rows)
        assertTrue(big.isIdentity)
    }

    @Test
    fun `a mask grows to the shader's limit, moves a corner and loses its last`() {
        var mask = TileMask()
        repeat(MASK_MAX_POINTS + 2) { mask = mask.withPoint(UnitPoint(it / 10f, 0f)) }
        assertEquals(MASK_MAX_POINTS, mask.points.size)
        assertEquals(UnitPoint(9f, 9f), mask.withPointAt(2, UnitPoint(9f, 9f)).points[2])
        assertEquals(MASK_MAX_POINTS - 1, mask.withoutLastPoint().points.size)
        assertEquals(UnitPoint(-0.5f, 1.5f), UnitPoint(-4f, 9f).clamped())
    }

    @Test
    fun `the pad maps a point to the screen and back, and finds the handle under a touch`() {
        val side = 200f
        val p = UnitPoint(0.25f, 0.75f)
        val back = fromPad(toPad(p, side), side)
        assertEquals(p.x, back.x, 1e-4f)
        assertEquals(p.y, back.y, 1e-4f)
        val points = listOf(UnitPoint(0f, 0f), UnitPoint(1f, 1f))
        assertEquals(1, nearest(points, toPad(points[1], side) + Offset(3f, 3f), side, 18f))
        assertNull(nearest(points, Offset(100f, 100f), side, 18f))
    }
}
