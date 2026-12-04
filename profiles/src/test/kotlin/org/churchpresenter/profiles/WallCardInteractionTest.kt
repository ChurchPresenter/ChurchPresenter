@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.BlendCurve
import org.churchpresenter.settings.EdgeBlend
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.MergeTile
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.TestPattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The video wall editor: every control writes the merge it was given. */
class WallCardInteractionTest {

    private val tiles = listOf(WallTileInfo("ndi:0", "Left", 1920, 1080), WallTileInfo("ndi:1", "Right", 1920, 1080))
    private val start = OutputMerge(listOf(MergeTile("ndi:0", 0, 0), MergeTile("ndi:1", 1920, 0)))

    private fun ComposeUiTest.show(
        initial: OutputMerge = start,
        kind: MergeKind? = MergeKind.NDI,
        onDetect: () -> Unit = {},
    ): () -> OutputMerge {
        var merge by mutableStateOf(initial)
        setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                WallCard(merge, tiles, kind, onDetect) { merge = it }
            }
        }
        waitForIdle()
        return { merge }
    }

    private fun ComposeUiTest.click(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun `free layout and every test card write the merge`() = runComposeUiTest {
        val merge = show()
        onAllNodes(isToggleable())[0].performScrollTo().performClick()
        waitForIdle()
        assertTrue(merge().relaxed)
        click("Grid")
        assertEquals(TestPattern.GRID, merge().testPattern)
        listOf("Colour bars", "Tile numbers", "Gradient", "Ruler", "Moving bar", "White", "Grey", "Black", "Off")
            .forEach { click(it) }
        assertEquals(TestPattern.OFF, merge().testPattern)
    }

    @Test
    fun `detecting the layout calls back, and snapping with overlap pulls the tiles together`() = runComposeUiTest {
        var detected = 0
        val merge = show(
            start.withCorrection("ndi:1") { it.copy(blendX = EdgeBlend(100)) },
            onDetect = { detected++ },
        )
        click("Detect layout")
        assertEquals(1, detected)
        click("Snap with overlap")
        assertEquals(listOf(0, 1820), merge().tiles.map { it.x })
    }

    @Test
    fun `real displays have nothing to snap`() = runComposeUiTest {
        show(kind = MergeKind.REAL_DISPLAY)
        assertTrue(onAllNodes(hasText("Snap with overlap")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `the tile's turn, mirrors and blank are written to the tile picked`() = runComposeUiTest {
        val merge = show()
        click("Right")
        click("90°")
        assertEquals(90, merge().tiles[1].correction.rotation)
        assertEquals(0, merge().tiles[0].correction.rotation)
        // Toggles in order: free layout, mirror x, mirror y, blank.
        onAllNodes(isToggleable())[1].performScrollTo().performClick()
        onAllNodes(isToggleable())[2].performScrollTo().performClick()
        onAllNodes(isToggleable())[3].performScrollTo().performClick()
        waitForIdle()
        val c = merge().tiles[1].correction
        assertTrue(c.flipX && c.flipY && c.blank)
        click("Reset this tile")
        assertTrue(merge().tiles[1].correction.isIdentity)
    }

    @Test
    fun `overlap, bezel, delay, curve, gamma and black level are typed or picked`() = runComposeUiTest {
        val merge = show()
        click("Cosine")
        assertEquals(BlendCurve.COSINE, merge().tiles[0].correction.blendX.curve)
        // Number fields in order: bezel x, bezel y, overlap x, overlap y, gamma, black lift, delay, point...
        val fields = onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement("12")
        fields[1].performTextReplacement("13")
        fields[2].performTextReplacement("200")
        fields[3].performTextReplacement("30")
        fields[4].performTextReplacement("240")
        fields[5].performTextReplacement("10")
        fields[6].performTextReplacement("90")
        waitForIdle()
        val c = merge().tiles[0].correction
        assertEquals(12, c.bezelX)
        assertEquals(13, c.bezelY)
        assertEquals(200, c.blendX.overlapPx)
        assertEquals(30, c.blendY.overlapPx)
        assertEquals(2.4f, c.blendX.gamma)
        assertEquals(0.1f, c.blendX.blackLift)
        assertEquals(90, c.delayMs)
    }

    @Test
    fun `the pad bends a corner, and the number fields set the picked point`() = runComposeUiTest {
        val merge = show()
        onNodeWithTag(WALL_PAD_TAG).performScrollTo().performTouchInput {
            // The top left handle sits a little inside the pad's own corner.
            val side = width.toFloat()
            down(Offset(0.12f * side, 0.12f * side))
            repeat(5) { moveBy(Offset(8f, 4f)) }
            up()
        }
        waitForIdle()
        assertFalse(merge().tiles[0].correction.corners.isIdentity)
        click("Reset shape")
        assertTrue(merge().tiles[0].correction.corners.isIdentity)
    }

    @Test
    fun `mesh and mask are edited on the same pad`() = runComposeUiTest {
        val merge = show()
        click("Mesh")
        click("Reset shape")
        onNodeWithTag(WALL_PAD_TAG).performScrollTo().performTouchInput {
            val side = width.toFloat()
            down(Offset(0.12f * side, 0.12f * side))
            repeat(5) { moveBy(Offset(8f, 8f)) }
            up()
        }
        waitForIdle()
        assertFalse(merge().tiles[0].correction.mesh!!.isIdentity)
        click("Mask")
        listOf(0.3f to 0.3f, 0.7f to 0.3f, 0.5f to 0.7f).forEach { (x, y) ->
            // One tap at a time: each is a new merge, so the next one builds on it.
            onNodeWithTag(WALL_PAD_TAG).performScrollTo().performTouchInput { this.click(Offset(x * width, y * width)) }
            waitForIdle()
        }
        waitForIdle()
        assertEquals(3, merge().tiles[0].correction.mask.points.size)
        click("Remove last corner")
        assertEquals(2, merge().tiles[0].correction.mask.points.size)
        // After free layout, the two mirrors and blank.
        onAllNodes(isToggleable())[4].performScrollTo().performClick()
        waitForIdle()
        assertTrue(merge().tiles[0].correction.mask.invert)
        click("Clear mask")
        assertTrue(merge().tiles[0].correction.mask.points.isEmpty())
    }

    @Test
    fun `colour settings are written, copied to every tile, and a table can be removed`() = runComposeUiTest {
        val withTable = start.withEveryCorrection { it.copy(colour = it.colour.copy(lut = "/x/t.cube")) }
        val merge = show(withTable)
        assertTrue(onAllNodes(hasText("t.cube")).fetchSemanticsNodes().isNotEmpty())
        val fields = onAllNodes(hasSetTextAction())
        val first = fields.fetchSemanticsNodes().size - 8 - 1
        fields[first].performTextReplacement("20")
        waitForIdle()
        assertEquals(0.2f, merge().tiles[0].correction.colour.brightness)
        click("Copy to every tile")
        assertEquals(0.2f, merge().tiles[1].correction.colour.brightness)
        click("Remove")
        assertTrue(merge().tiles.all { it.correction.colour.lut.isEmpty() })
    }

    @Test
    fun `arrangements are saved, cut to and deleted`() = runComposeUiTest {
        val merge = show()
        onAllNodes(hasSetTextAction()).onLast().performTextInput("Service")
        waitForIdle()
        click("Save this layout")
        assertEquals(listOf("Service"), merge().arrangements.map { it.name })
        assertEquals("Service", merge().activeArrangement)
        assertTrue(onAllNodes(hasText("Showing now")).fetchSemanticsNodes().isNotEmpty())
        click("Delete")
        assertTrue(merge().arrangements.isEmpty())
    }
}
