@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.presenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.ColourAdjust
import org.churchpresenter.settings.DisplayRect
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.ResolvedMerge
import org.churchpresenter.settings.TestPattern
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.TileDraw
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The composables that draw a wall: its surface, its window, its test cards and its colour table. */
class WallSurfaceTest {

    private fun wall(
        pattern: TestPattern = TestPattern.OFF,
        correction: TileCorrection = TileCorrection(rotation = 180),
    ) =
        ResolvedMerge(
            "p", MergeKind.REAL_DISPLAY, 400, 200,
            tiles = mapOf("a" to DisplayRect(0, 0, 200, 200), "b" to DisplayRect(200, 0, 200, 200)),
            desktop = DisplayRect(0, 0, 400, 200),
            draws = mapOf("a" to TileDraw(correction, true), "b" to TileDraw(correction, true)),
            testPattern = pattern, windowHost = "a",
        )

    @Test
    fun `a corrected window draws its content through the surface`() = runComposeUiTest {
        setContent {
            Box(Modifier.size(400.dp, 200.dp)) {
                MergedWindow(wall(), "a") { Box(Modifier.fillMaxSize().testTag("content")) }
            }
        }
        onNodeWithTag("content").assertIsDisplayed()
    }

    @Test
    fun `a window that is not the host draws its content as it is`() = runComposeUiTest {
        setContent {
            Box(Modifier.size(400.dp, 200.dp)) {
                MergedWindow(wall(), "b") { Box(Modifier.fillMaxSize().testTag("content")) }
                MergedWindow(null, "a") { Box(Modifier.fillMaxSize().testTag("alone")) }
            }
        }
        onNodeWithTag("content").assertIsDisplayed()
        onNodeWithTag("alone").assertIsDisplayed()
    }

    @Test
    fun `a corrected tile draws through the surface, and a plain one is clipped to its part`() = runComposeUiTest {
        setContent {
            Box(Modifier.size(400.dp, 200.dp)) {
                MergedTile(wall(), "a") { Box(Modifier.fillMaxSize().testTag("tile")) }
                MergedTile(wall(correction = TileCorrection()), "b") { Box(Modifier.fillMaxSize().testTag("plain")) }
            }
        }
        onNodeWithTag("tile").assertIsDisplayed()
        onNodeWithTag("plain").assertIsDisplayed()
    }

    @Test
    fun `every card draws on a corrected wall`() {
        TestPattern.entries.filter { it != TestPattern.OFF }.forEach { pattern ->
            runComposeUiTest {
                // The moving bar never stops animating, so its clock is stepped by hand.
                mainClock.autoAdvance = false
                setContent {
                    Box(Modifier.size(400.dp, 200.dp)) {
                        CompositionLocalProvider(LocalTransparentBlanking provides (pattern == TestPattern.GRID)) {
                            WallSurface(wall(pattern), "a", wholeDesktop = true) { Box(Modifier.testTag("content")) }
                        }
                    }
                }
                mainClock.advanceTimeByFrame()
                // Drawing is what runs the card's canvas; the moving bar is drawn again a moment on.
                onRoot().captureToImage()
                if (pattern == TestPattern.MOVING_BAR) {
                    mainClock.advanceTimeBy(1_000)
                    onRoot().captureToImage()
                }
                // The card replaced the content.
                assertEquals(0, onAllContent())
            }
        }
    }

    private fun ComposeUiTest.onAllContent(): Int =
        onAllNodesWithTagCount("content")

    private fun ComposeUiTest.onAllNodesWithTagCount(tag: String): Int =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size

    @Test
    fun `a colour table is read off the event thread, and a bad one is ignored`() = runComposeUiTest {
        val good = File.createTempFile("wall", ".cube").apply {
            deleteOnExit()
            writeText(
                buildString {
                    appendLine("LUT_3D_SIZE 2")
                    for (i in 0 until 8) appendLine("${i and 1} ${(i shr 1) and 1} ${(i shr 2) and 1}")
                },
            )
        }
        val bad = File.createTempFile("wall", ".cube").apply {
            deleteOnExit()
            writeText("nonsense")
        }
        var path by androidx.compose.runtime.mutableStateOf(good.absolutePath)
        var lut: CubeLut? = null
        setContent { lut = rememberCubeLut(path) }
        waitUntil(timeoutMillis = 5_000) { lut != null }
        assertEquals(2, lut!!.size)
        path = bad.absolutePath
        waitUntil(timeoutMillis = 5_000) { lut == null }
        path = ""
        waitForIdle()
        assertEquals(null, lut)
    }

    @Test
    fun `a wall with a colour table draws with it`() = runComposeUiTest {
        val table = File.createTempFile("wall", ".cube").apply {
            deleteOnExit()
            writeText(
                buildString {
                    appendLine("LUT_3D_SIZE 2")
                    for (i in 0 until 8) appendLine("${i and 1} ${(i shr 1) and 1} ${(i shr 2) and 1}")
                },
            )
        }
        val coloured = TileCorrection(colour = ColourAdjust(lut = table.absolutePath))
        setContent {
            Box(Modifier.size(400.dp, 200.dp)) {
                WallSurface(wall(correction = coloured), "a", wholeDesktop = true) { Box(Modifier.fillMaxSize()) }
            }
        }
        waitUntil(timeoutMillis = 5_000) { true }
        waitForIdle()
        onRoot().captureToImage()
        val lut = parseCubeLut(table.readText())
        val specs = wallSpecs(wall(correction = coloured), "a", wholeDesktop = true)
        assertEquals(2, specs.size)
        assertEquals(1, WallPassData(specs, 1f, lut.size).maskInfo.data[3].toInt())
        assertEquals(true, WallEffectHolder(specs, 400, lut).effectFor(Size(400f, 200f)) != null)
    }
}
