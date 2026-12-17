package org.churchpresenter.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When a wall tile draws the plain way: each correction that departs from "do nothing" says so. */
class TileCorrectionIdentityTest {

    private val plain = TileCorrection()

    @Test
    fun `a tile with nothing set is plain`() {
        assertTrue(plain.isIdentity)
    }

    @Test
    fun `a full turn is still plain and a quarter turn is not`() {
        assertTrue(plain.copy(rotation = 360).isIdentity)
        assertFalse(plain.copy(rotation = 90).isIdentity)
    }

    @Test
    fun `each correction on its own makes the tile corrected`() {
        val corrected = listOf(
            plain.copy(flipX = true),
            plain.copy(flipY = true),
            plain.copy(bezelX = 4),
            plain.copy(bezelY = 4),
            plain.copy(blendX = EdgeBlend(overlapPx = 100)),
            plain.copy(blendY = EdgeBlend(overlapPx = 100)),
            plain.copy(corners = CornerPin(topLeft = UnitPoint(0.1f, 0f))),
            plain.copy(
                mesh = MeshWarp().let { it.withNode(1, 1, UnitPoint(0.6f, 0.6f)) },
            ),
            plain.copy(mask = TileMask(points = listOf(UnitPoint(0f, 0f), UnitPoint(1f, 0f), UnitPoint(1f, 1f)))),
            plain.copy(colour = ColourAdjust(brightness = 0.1f)),
            plain.copy(blank = true),
        )
        corrected.forEachIndexed { i, tile -> assertFalse(tile.isIdentity, "correction #$i should show") }
    }

    @Test
    fun `an untouched mesh, a mask too small to draw and a lut-free colour leave the tile plain`() {
        assertTrue(plain.copy(mesh = MeshWarp()).isIdentity)
        assertTrue(plain.copy(mask = TileMask(points = listOf(UnitPoint(0f, 0f), UnitPoint(1f, 1f)))).isIdentity)
        assertTrue(plain.copy(colour = ColourAdjust(lut = "")).isIdentity)
        assertFalse(plain.copy(colour = ColourAdjust(lut = "look.cube")).isIdentity)
    }

    @Test
    fun `a mesh is valid within its size limits and the right number of nodes`() {
        assertTrue(MeshWarp().isValid)
        assertFalse(MeshWarp(columns = 1, rows = 3, nodes = identityMesh(1, 3)).isValid)
        assertFalse(MeshWarp(columns = MESH_MAX + 1, rows = 3, nodes = identityMesh(MESH_MAX + 1, 3)).isValid)
        assertFalse(MeshWarp(columns = 3, rows = 3, nodes = identityMesh(3, 3).drop(1)).isValid)
    }

    @Test
    fun `a mesh with a node moved is not the identity, and one with the wrong node count is not either`() {
        assertTrue(MeshWarp().isIdentity)
        assertFalse(MeshWarp().withNode(0, 0, UnitPoint(0.2f, 0.2f)).isIdentity)
        assertFalse(MeshWarp(columns = 3, rows = 3, nodes = emptyList()).isIdentity)
        assertEquals(UnitPoint(0.5f, 0.5f), MeshWarp().node(1, 1))
    }
}
