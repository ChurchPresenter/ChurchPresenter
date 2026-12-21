package org.churchpresenter.app.churchpresenter.presenter

import org.churchpresenter.app.churchpresenter.asDisplayRect
import org.churchpresenter.app.churchpresenter.mergedWindowBounds
import org.churchpresenter.app.churchpresenter.screenWindowRect
import org.churchpresenter.settings.DisplayRect
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.ResolvedMerge
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.TileDraw
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where each output's tile of a merged picture comes from (#721). */
class MergeTileTest {
    private val wall = ResolvedMerge(
        profileId = "wall",
        kind = MergeKind.DEV_WINDOW,
        width = 3840,
        height = 1080,
        tiles = linkedMapOf(
            "screen:0" to DisplayRect(0, 0, 1920, 1080),
            "screen:1" to DisplayRect(1920, 0, 1920, 1080),
        ),
    )

    @Test
    fun `merged real displays open one window across the picture while every display is attached`() {
        val displays = wall.copy(
            kind = MergeKind.REAL_DISPLAY,
            desktop = DisplayRect(1920, 0, 3840, 1080),
        )
        val left = DisplayRect(1920, 0, 1920, 1080)
        val right = DisplayRect(3840, 0, 1920, 1080)
        val primary = DisplayRect(0, 0, 1920, 1080)

        assertEquals(DisplayRect(1920, 0, 3840, 1080), mergedWindowBounds(displays, listOf(primary, left, right)))
        assertNull(mergedWindowBounds(displays, listOf(primary, left)), "half a wall stays shut")
        assertNull(mergedWindowBounds(wall, listOf(left, right)), "a tiled merge has no one window")
    }

    @Test
    fun `AWT bounds convert to the settings rectangle`() {
        assertEquals(DisplayRect(1920, 0, 1920, 1080), Rectangle(1920, 0, 1920, 1080).asDisplayRect())
    }

    @Test
    fun `a screen output opens on its own display, or across the merge when it is the first of one`() {
        val own = DisplayRect(1920, 0, 1920, 1080)
        val displays = wall.copy(kind = MergeKind.REAL_DISPLAY, desktop = DisplayRect(0, 0, 3840, 1080))
        val attached = listOf(DisplayRect(0, 0, 1920, 1080), own)

        assertEquals(own, screenWindowRect(null, "screen:0", attached) { own })
        assertEquals(DisplayRect(0, 0, 3840, 1080), screenWindowRect(displays, "screen:0", attached) { own })
        assertNull(screenWindowRect(displays, "screen:1", attached) { own }, "its window is the first one's")
    }

    @Test
    fun `a wall's window covers only its real displays, from where they draw and not where their picture comes from`() {
        val draw = TileDraw(TileCorrection(), real = true)
        val overlapped = ResolvedMerge(
            "p", MergeKind.REAL_DISPLAY, 3640, 1080,
            tiles = mapOf(
                "screen:0" to DisplayRect(0, 0, 1920, 1080),
                "screen:1" to DisplayRect(1720, 0, 1920, 1080),
                "ndi:0" to DisplayRect(3640, 0, 1280, 720),
            ),
            desktop = DisplayRect(1920, 0, 3840, 1080),
            dests = mapOf(
                "screen:0" to DisplayRect(0, 0, 1920, 1080),
                "screen:1" to DisplayRect(1920, 0, 1920, 1080),
                "ndi:0" to DisplayRect(0, 0, 1280, 720),
            ),
            draws = mapOf(
                "screen:0" to draw,
                "screen:1" to draw,
                "ndi:0" to TileDraw(TileCorrection(), real = false),
            ),
            windowHost = "screen:0",
        )
        val left = DisplayRect(1920, 0, 1920, 1080)
        val right = DisplayRect(3840, 0, 1920, 1080)

        assertEquals(DisplayRect(1920, 0, 3840, 1080), mergedWindowBounds(overlapped, listOf(left, right)))
        assertNull(mergedWindowBounds(overlapped, listOf(left)), "a missing real display shuts the wall")
        val opened = screenWindowRect(overlapped, "screen:0", listOf(left, right)) { null }
        assertEquals(DisplayRect(1920, 0, 3840, 1080), opened)
        assertNull(screenWindowRect(overlapped, "screen:1", listOf(left, right)) { null })
    }
}
