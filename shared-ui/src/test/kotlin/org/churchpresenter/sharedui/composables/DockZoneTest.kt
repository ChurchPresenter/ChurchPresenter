package org.churchpresenter.sharedui.composables

import org.churchpresenter.settings.PanelLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The layout arithmetic behind [DockPanels]: where a drop lands, what a move or resize leaves. */
class DockZoneTest {

    private val abc = PanelLayout(columns = listOf(listOf("a"), listOf("b"), listOf("c")))

    @Test
    fun `the outer quarters drop beside a panel and the middle above or below it`() {
        assertEquals(DockZone.LEFT, dockZone(0.1f, 0.5f))
        assertEquals(DockZone.RIGHT, dockZone(0.9f, 0.5f))
        assertEquals(DockZone.TOP, dockZone(0.5f, 0.2f))
        assertEquals(DockZone.BOTTOM, dockZone(0.5f, 0.8f))
    }

    @Test
    fun `an empty layout gives every panel a column of its own, in order`() {
        assertEquals(abc.columns, PanelLayout().resolved(listOf("a", "b", "c")).columns)
    }

    @Test
    fun `a saved layout keeps panels not shown now and appends ones it has never seen`() {
        val saved = PanelLayout(columns = listOf(listOf("b", "gone"), listOf("a", "b")))
        val resolved = saved.resolved(listOf("a", "b", "c"))
        assertEquals(listOf(listOf("b", "gone"), listOf("a"), listOf("c")), resolved.columns)
        assertEquals(
            listOf(listOf("b"), listOf("a")),
            resolved.visibleColumns(setOf("a", "b"), floatingShown = false),
            "a panel not offered is not drawn, and an emptied column goes",
        )
    }

    @Test
    fun `a popped-out panel leaves the columns only while the docking style shows it so`() {
        val layout = abc.withFloating("b", true)
        assertEquals(listOf("b"), layout.floating)
        assertEquals(listOf(listOf("a"), listOf("c")), layout.visibleColumns(setOf("a", "b", "c"), true))
        assertEquals(abc.columns, layout.visibleColumns(setOf("a", "b", "c"), false))
        assertEquals(emptyList(), layout.withFloating("b", false).floating)
    }

    @Test
    fun `a drop on an edge makes a new column beside the target`() {
        assertEquals(listOf(listOf("c"), listOf("a"), listOf("b")), abc.moved("c", "a", DockZone.LEFT).columns)
        assertEquals(listOf(listOf("b"), listOf("a"), listOf("c")), abc.moved("a", "b", DockZone.RIGHT).columns)
    }

    @Test
    fun `a drop on a half stacks above or below the target`() {
        assertEquals(listOf(listOf("c", "a"), listOf("b")), abc.moved("c", "a", DockZone.TOP).columns)
        val stacked = abc.moved("c", "a", DockZone.BOTTOM)
        assertEquals(listOf(listOf("a", "c"), listOf("b")), stacked.columns)
        assertEquals(
            listOf(listOf("a"), listOf("b"), listOf("c")),
            stacked.moved("c", "b", DockZone.RIGHT).columns,
            "moving a stacked panel out leaves the rest of its stack",
        )
    }

    @Test
    fun `a drop on itself or on an unknown panel changes nothing`() {
        assertSame(abc, abc.moved("a", "a", DockZone.LEFT))
        assertSame(abc, abc.moved("a", "zzz", DockZone.LEFT))
        assertSame(abc, abc.moved("zzz", "a", DockZone.LEFT))
    }

    @Test
    fun `adding appends a column once and removing takes every trace of a panel`() {
        val added = PanelLayout().withAdded("BIBLE").withAdded("SONGS").withAdded("BIBLE")
        assertEquals(listOf(listOf("BIBLE"), listOf("SONGS")), added.columns)
        val busy = added.copy(
            floating = listOf("BIBLE"),
            heights = mapOf("BIBLE" to 2f),
            widths = mapOf("BIBLE" to 3f),
        )
        val removed = busy.without("BIBLE")
        assertEquals(listOf(listOf("SONGS")), removed.columns)
        assertTrue(removed.floating.isEmpty() && removed.heights.isEmpty() && removed.widths.isEmpty())
    }

    @Test
    fun `a stack handle moves height from one neighbour to the other, never below a small share`() {
        val stack = listOf("a", "b")
        val grown = PanelLayout().resizedStack(stack, "a", "b", 0.25f)
        assertEquals(1.5f, grown.heights.getValue("a"), 0.001f)
        assertEquals(0.5f, grown.heights.getValue("b"), 0.001f)
        val squeezed = PanelLayout().resizedStack(stack, "a", "b", 5f)
        assertTrue(squeezed.heights.getValue("b") > 0f, "the lower panel keeps a share")
        assertEquals(2f, squeezed.heights.values.sum(), 0.001f)
    }

    @Test
    fun `a column handle shares the width between two stretching columns`() {
        val tops = listOf("a", "b")
        val moved = PanelLayout().resizedColumns(tops, "a", "b", -0.25f)
        assertEquals(0.5f, moved.widths.getValue("a"), 0.001f)
        assertEquals(1.5f, moved.widths.getValue("b"), 0.001f)
    }

    @Test
    fun `shares already at their limits are left alone`() {
        val tight = PanelLayout(heights = mapOf("a" to 0.01f, "b" to 0.01f))
        assertEquals(tight.heights, tight.resizedStack(listOf("a", "b", "c"), "a", "b", 0.5f).heights)
    }
}
