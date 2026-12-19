package org.churchpresenter.settings

import kotlinx.serialization.json.Json
import org.churchpresenter.settings.utils.Constants
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A merge with video wall corrections: gated by dev mode, free layouts, picture layout, remote commands. */
class WallMergeTest {

    private val profile = OutputProfile(id = "wall", name = "Sanctuary")

    @BeforeTest
    fun on() {
        WallFeature.enabled = true
    }

    @AfterTest
    fun off() {
        WallFeature.enabled = false
    }

    private fun display(x: Int, y: Int = 0) = ScreenAssignment(
        targetDisplay = 1,
        targetBoundsX = x,
        targetBoundsY = y,
        targetBoundsW = 1920,
        targetBoundsH = 1080,
        activeProfileId = "wall",
    )

    private fun ndi(follows: String = "wall") =
        ScreenAssignment(ndiWidth = 1280, ndiHeight = 720, activeProfileId = follows)

    private fun proj(
        p: OutputProfile,
        screens: List<ScreenAssignment> = emptyList(),
        ndis: List<ScreenAssignment> = emptyList(),
    ) =
        ProjectionSettings(screenAssignments = screens, ndiOutputs = ndis, outputProfiles = listOf(p))

    private val overlapped = OutputMerge(
        tiles = listOf(
            MergeTile("screen:0"),
            MergeTile("screen:1", correction = TileCorrection(blendX = EdgeBlend(overlapPx = 200))),
        ),
    )

    @Test
    fun `overlapping projectors make a smaller picture than the desktop and each tile draws its share`() {
        val wall = profile.copy(merge = overlapped)
        val (merge, problem) = proj(wall, screens = listOf(display(0), display(1920))).resolveMerge(wall)

        assertNull(problem)
        merge!!
        assertEquals(3640 to 1080, merge.width to merge.height)
        assertEquals(DisplayRect(1720, 0, 1920, 1080), merge.tiles["screen:1"])
        assertEquals(DisplayRect(1920, 0, 1920, 1080), merge.dests["screen:1"])
        assertEquals(DisplayRect(0, 0, 3840, 1080), merge.desktop)
        assertEquals(200, merge.draws["screen:0"]!!.trailingX.overlapPx)
        assertEquals("screen:0", merge.windowHost)
        assertEquals(listOf("screen:0", "screen:1"), merge.desktopMembers)
        assertTrue(merge.corrected)
    }

    @Test
    fun `with dev mode off a saved correction, free layout and test card do nothing`() {
        WallFeature.enabled = false
        val wall = profile.copy(merge = overlapped.copy(testPattern = TestPattern.GRID))
        val (merge, _) = proj(wall, screens = listOf(display(0), display(1920))).resolveMerge(wall)

        merge!!
        assertEquals(3840 to 1080, merge.width to merge.height)
        assertFalse(merge.corrected)
        assertEquals(TestPattern.OFF, merge.testPattern)
    }

    @Test
    fun `a plain merge is not corrected`() {
        val wall = profile.copy(merge = OutputMerge(listOf(MergeTile("screen:0"), MergeTile("screen:1"))))
        val (merge, _) = proj(wall, screens = listOf(display(0), display(1920))).resolveMerge(wall)
        assertFalse(merge!!.corrected)
        assertTrue(merge.copy(testPattern = TestPattern.GRID).corrected)
        assertEquals(emptyList(), merge.copy(desktop = null).desktopMembers)
    }

    @Test
    fun `a free layout takes displays with a gap, and mixed kinds`() {
        val two = listOf(MergeTile("screen:0"), MergeTile("screen:1"))
        val gap = profile.copy(merge = OutputMerge(two, relaxed = true))
        assertNull(proj(gap, screens = listOf(display(0), display(2000))).resolveMerge(gap).second)
        val strict = gap.copy(merge = gap.merge!!.copy(relaxed = false))
        val broken = proj(strict, screens = listOf(display(0), display(2000))).resolveMerge(strict)
        assertEquals(MergeProblem.NOT_A_RECTANGLE, broken.second)

        val both = listOf(MergeTile("screen:0"), MergeTile("ndi:0", 1920, 0))
        val mixed = profile.copy(merge = OutputMerge(both, relaxed = true))
        val (merge, problem) = proj(mixed, screens = listOf(display(0)), ndis = listOf(ndi())).resolveMerge(mixed)
        assertNull(problem)
        merge!!
        assertEquals(3200 to 1080, merge.width to merge.height)
        assertEquals("screen:0", merge.windowHost)
        assertEquals(DisplayRect(0, 0, 1280, 720), merge.dests["ndi:0"])
        assertEquals(listOf("screen:0"), merge.desktopMembers)
        val unrelaxed = mixed.copy(merge = mixed.merge!!.copy(relaxed = false))
        val refused = proj(unrelaxed, screens = listOf(display(0)), ndis = listOf(ndi())).resolveMerge(unrelaxed)
        assertEquals(MergeProblem.MIXED_KINDS, refused.second)
    }

    @Test
    fun `a test card is never saved`() {
        val json = Json
        val merge = overlapped.copy(testPattern = TestPattern.GRID, relaxed = true)
        val back = json.decodeFromString(OutputMerge.serializer(), json.encodeToString(OutputMerge.serializer(), merge))
        assertEquals(TestPattern.OFF, back.testPattern)
        assertTrue(back.relaxed)
        assertEquals(200, back.tiles[1].correction.blendX.overlapPx)
    }

    @Test
    fun `a merge saved before the wall features loads as it was`() {
        val old = Json { ignoreUnknownKeys = true }
            .decodeFromString(OutputMerge.serializer(), """{"tiles":[{"output":"ndi:0","x":5,"y":6}]}""")
        assertEquals(MergeTile("ndi:0", 5, 6), old.tiles.single())
        assertTrue(old.tiles.single().correction.isIdentity)
    }

    @Test
    fun `a remote command sets a test card, cuts to an arrangement and blanks a tile`() {
        val service = MergeArrangement("Service", listOf(MergeTile("ndi:0", 0, 0)))
        val merge = OutputMerge(
            tiles = listOf(MergeTile("ndi:0", 9, 9), MergeTile("ndi:1", 1280, 0)),
            arrangements = listOf(service, MergeArrangement("Concert", listOf(MergeTile("ndi:1", 0, 0)))),
            activeArrangement = "Concert",
        )
        val p = proj(profile.copy(merge = merge))

        val grid = p.withWallCommand(WallCommand(testPattern = "grid"))
        assertEquals(TestPattern.GRID, grid.outputProfiles.single().merge!!.testPattern)

        val cut = p.withWallCommand(WallCommand(arrangement = "service")).outputProfiles.single().merge!!
        assertEquals(service.tiles, cut.tiles)
        assertEquals("Service", cut.activeArrangement)
        // The layout cut away from is written back to its own arrangement.
        assertEquals(merge.tiles, cut.arrangements.first { it.name == "Concert" }.tiles)

        val blank = p.withWallCommand(WallCommand(tile = 2, blank = true)).outputProfiles.single().merge!!
        assertTrue(blank.tiles[1].correction.blank)
        assertFalse(blank.tiles[0].correction.blank)
    }

    @Test
    fun `a command naming nothing known changes nothing`() {
        val merge = OutputMerge(tiles = listOf(MergeTile("ndi:0")))
        val p = proj(profile.copy(merge = merge), ndis = listOf(ndi()))
        val out = p.withWallCommand(WallCommand(testPattern = "nope", arrangement = "none", tile = 9, blank = true))
        assertEquals(merge, out.outputProfiles.single().merge)
        assertEquals(profile, proj(profile).withWallCommand(WallCommand(testPattern = "GRID")).outputProfiles.single())
        val app = AppSettings(projectionSettings = p).withWallCommand(WallCommand(testPattern = "GRID"))
        assertEquals(TestPattern.GRID, app.projectionSettings.outputProfiles.single().merge!!.testPattern)
        assertEquals("/api/wall", Constants.ENDPOINT_WALL)
    }
}
