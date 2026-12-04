package org.churchpresenter.presenter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Reading a `.cube` colour table. */
class CubeLutTest {

    private fun table(size: Int, body: String = "") = buildString {
        appendLine("# made by hand")
        appendLine("TITLE \"t\"")
        appendLine("DOMAIN_MIN 0 0 0")
        appendLine("LUT_3D_SIZE $size")
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            appendLine("${r / (size - 1f)} ${g / (size - 1f)} ${b / (size - 1f)}")
        }
        append(body)
    }

    @Test
    fun `a 2 cube is read in red-fastest order`() {
        val t = parseCubeTable(table(2))
        assertEquals(2, t.size)
        assertEquals(24, t.rgb.size)
        assertEquals(1f, t.rgb[3])
        // The last entry is red 1, green 1, blue 1.
        assertEquals(1f, t.rgb[(1 * 4 + 1 * 2 + 1) * 3])
    }

    @Test
    fun `a table becomes an image of its blue slices side by side`() {
        val lut = parseCubeLut(table(3))
        assertEquals(3, lut.size)
        assertEquals(9, lut.image.width)
        assertEquals(3, lut.image.height)
    }

    @Test
    fun `a 1D table, a missing size and a short table are refused`() {
        assertFailsWith<IllegalStateException> { parseCubeTable("LUT_1D_SIZE 4\n0 0 0\n") }
        assertFailsWith<IllegalArgumentException> { parseCubeTable("0 0 0\n") }
        assertFailsWith<IllegalArgumentException> { parseCubeTable("LUT_3D_SIZE 2\n0 0 0\n") }
        assertFailsWith<IllegalArgumentException> { parseCubeTable("LUT_3D_SIZE 1\n0 0 0\n") }
    }
}
