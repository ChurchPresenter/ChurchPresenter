@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.EdgeBlend
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.MergeTile
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.WallFeature
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The video wall editor under the merge card: only in dev mode, and with every kind of output in a free layout. */
class WallMergeCardTest {

    private val wall = OutputProfile(id = "wall", name = "Sanctuary")

    private fun display() = ScreenAssignment(
        targetDisplay = 1,
        targetBoundsX = 0,
        targetBoundsY = 0,
        targetBoundsW = 1920,
        targetBoundsH = 1080,
        activeProfileId = "wall",
    )

    private fun ndi() = ScreenAssignment(ndiWidth = 1280, ndiHeight = 720, activeProfileId = "wall")

    private val tiles = listOf(
        OutputTile(OutputKind.SCREEN, 0, "Left TV", size = null, profileId = "wall"),
        OutputTile(OutputKind.NDI, 0, "Feed", size = null, profileId = "wall"),
    )

    private fun proj(p: OutputProfile) =
        ProjectionSettings(
            screenAssignments = listOf(display()),
            ndiOutputs = listOf(ndi()),
            outputProfiles = listOf(p),
        )

    @AfterTest
    fun off() {
        WallFeature.enabled = false
    }

    private fun ComposeUiTest.show(initial: OutputProfile): () -> OutputProfile {
        var profile by mutableStateOf(initial)
        setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ProfileMergeCard(
                    profile = profile,
                    proj = proj(profile),
                    tiles = tiles,
                    onMergeChange = { profile = profile.copy(merge = it) },
                    onMac = false,
                    deckLinkSize = { null },
                )
            }
        }
        waitForIdle()
        return { profile }
    }

    private fun overlapped(relaxed: Boolean) = wall.copy(
        merge = OutputMerge(
            listOf(MergeTile("screen:0"), MergeTile("ndi:0", 1920, 0)),
            relaxed = relaxed,
        ),
    )

    @Test
    fun `the wall editor is not offered outside dev mode`() = runComposeUiTest {
        WallFeature.enabled = false
        show(overlapped(relaxed = true))
        assertTrue(onAllNodesWithText("VIDEO WALL").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `in dev mode it follows the merge, and a free layout lists outputs of every kind`() = runComposeUiTest {
        WallFeature.enabled = true
        val profile = show(overlapped(relaxed = true))
        assertTrue(onAllNodesWithText("VIDEO WALL").fetchSemanticsNodes().isNotEmpty())
        assertTrue(onAllNodesWithText("Feed").fetchSemanticsNodes().isNotEmpty())
        onNodeWithText("Detect layout").performScrollTo().performClick()
        waitForIdle()
        assertEquals(listOf("screen:0", "ndi:0"), profile().merge!!.tiles.map { it.output })
        assertTrue(profile().merge!!.relaxed)
    }

    @Test
    fun `without a free layout only the outputs of one kind are offered`() {
        WallFeature.enabled = true
        val candidates = mergeCandidates(overlapped(relaxed = false), proj(overlapped(false)), tiles)
        assertEquals(1, candidates.size)
        assertEquals(2, mergeCandidates(overlapped(relaxed = true), proj(overlapped(true)), tiles).size)
        assertEquals(MergeKind.REAL_DISPLAY, candidates.single().kind)
    }

    @Test
    fun `snapping with overlap lays tiles side by side, each pulled under the one before`() {
        val merge = OutputMerge(
            listOf(
                MergeTile("ndi:0"),
                MergeTile("ndi:1", 9, 9, TileCorrection(blendX = EdgeBlend(100))),
                MergeTile("ndi:2", 9, 9),
            ),
        )
        val info = List(3) { WallTileInfo("ndi:$it", "n$it", 1920, 1080) }
        val snapped = snappedWithOverlap(merge, info)
        assertEquals(listOf(0, 1820, 3740), snapped.tiles.map { it.x })
        assertEquals(listOf(0, 0, 0), snapped.tiles.map { it.y })
        // A tile the editor knows no size for stays where it was.
        assertEquals(9, snappedWithOverlap(merge, emptyList()).tiles[1].x)
    }
}
