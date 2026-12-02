package org.churchpresenter.macros

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MacroReorderTest {

    private val pitch = 10f

    @Test
    fun `a drag lands where it was let go, and the rows it passed stand aside`() {
        val reorder = MacroReorder(pitch) { 5 }
        reorder.start(1)
        reorder.drag(24f)
        assertEquals(3, reorder.target)
        assertEquals(listOf(0f, 0f, -pitch, -pitch, 0f), (0..4).map { reorder.shift(it) })
        assertEquals(1 to 3, reorder.end())
        assertEquals(-1, reorder.from)
        assertEquals(0f, reorder.offset)
    }

    @Test
    fun `dragging up opens the gap above, and the rows below it stay`() {
        val reorder = MacroReorder(pitch) { 5 }
        reorder.start(3)
        reorder.drag(-16f)
        assertEquals(1, reorder.target)
        assertEquals(listOf(0f, pitch, pitch, 0f, 0f), (0..4).map { reorder.shift(it) })
        assertEquals(3 to 1, reorder.end())
    }

    @Test
    fun `a drag stops at either end of the list`() {
        val reorder = MacroReorder(pitch) { 3 }
        reorder.start(1)
        reorder.drag(500f)
        assertEquals(pitch, reorder.offset)
        assertEquals(2, reorder.target)
        reorder.drag(-500f)
        assertEquals(-pitch, reorder.offset)
        assertEquals(0, reorder.target)
    }

    @Test
    fun `a drag that comes back to its place moves nothing, and nothing moves before a drag`() {
        val reorder = MacroReorder(pitch) { 3 }
        assertEquals(-1, reorder.target)
        assertEquals(0f, reorder.shift(0))
        reorder.drag(20f)
        assertEquals(0f, reorder.offset)
        reorder.start(2)
        reorder.drag(-3f)
        assertNull(reorder.end())
        assertNull(reorder.end())
    }
}
