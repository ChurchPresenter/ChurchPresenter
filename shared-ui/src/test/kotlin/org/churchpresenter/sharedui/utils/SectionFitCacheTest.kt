package org.churchpresenter.sharedui.utils

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** A fitted size is remembered for the same section, style and room, and for nothing else. */
class SectionFitCacheTest {

    private val table = SectionFitLines(emptyList(), emptyList(), indicator = -1)
    private val style = TextStyle()

    private fun key(width: Int = 800, softWrap: Boolean = false) = SectionFitCache.Key(
        table = table,
        baseStyle = style,
        availableWidth = width,
        effectiveHeight = 600,
        probe = IntSize(10, 10),
        softWrap = softWrap,
    )

    @AfterTest
    fun empty() = SectionFitCache.clear()

    @Test
    fun `a size put for a key comes back for an equal key`() {
        SectionFitCache.put(key(), 42)

        assertEquals(42, SectionFitCache.get(key()))
    }

    @Test
    fun `another width or wrapping is another entry`() {
        SectionFitCache.put(key(), 42)

        assertNull(SectionFitCache.get(key(width = 640)))
        assertNull(SectionFitCache.get(key(softWrap = true)))
    }

    @Test
    fun `a key reads back what it was built from`() {
        val k = key(width = 700)

        assertEquals(table, k.table)
        assertEquals(style, k.baseStyle)
        assertEquals(700, k.availableWidth)
        assertEquals(600, k.effectiveHeight)
        assertEquals(IntSize(10, 10), k.probe)
        assertEquals(false, k.softWrap)
    }

    @Test
    fun `two tables with the same content are equal, and any difference tells them apart`() {
        fun table(line: String = "a", unit: Int = 0, indicator: Int = -1) =
            SectionFitLines(listOf(AnnotatedString(line)), listOf(intArrayOf(unit)), indicator)

        assertEquals(table(), table())
        assertEquals(table().hashCode(), table().hashCode())
        assertNotEquals(table(), table(line = "b"))
        assertNotEquals(table(), table(unit = 1))
        assertNotEquals(table(), table(indicator = 0))
        assertNotEquals<Any>(table(), "a")
    }

    @Test
    fun `clearing forgets every size`() {
        SectionFitCache.put(key(), 42)

        SectionFitCache.clear()

        assertNull(SectionFitCache.get(key()))
    }
}
