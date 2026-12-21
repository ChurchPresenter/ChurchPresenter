package org.churchpresenter.liveoutput

import androidx.compose.runtime.mutableStateOf
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.MergeTile
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.settings.WallFeature
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Holding an off-screen output's frames back for its tile of a video wall. */
class WallFrameDelayTest {

    private var clock = 0L
    private val sent = mutableListOf<Int>()

    private fun line(delay: () -> Int) = WallFrameDelay(delay, { clock })

    private fun WallFrameDelay.push(marker: Int) =
        submit(intArrayOf(marker), 1, 1) { argb, _, _ -> sent.add(argb[0]) }

    @AfterTest
    fun reset() {
        WallFeature.enabled = false
    }

    @Test
    fun `with no delay a frame goes straight through`() {
        val d = line { 0 }
        d.push(1)
        d.push(2)
        assertEquals(listOf(1, 2), sent)
    }

    @Test
    fun `with a delay a frame is sent once it is old enough, in order`() {
        val d = line { 100 }
        d.push(1)
        assertTrue(sent.isEmpty())
        clock = 50
        d.push(2)
        assertTrue(sent.isEmpty())
        clock = 100
        d.push(3)
        assertEquals(listOf(1), sent)
        clock = 200
        d.push(4)
        assertEquals(listOf(1, 2, 3), sent)
    }

    @Test
    fun `the delay is read again only every so often`() {
        var asks = 0
        val d = line {
            asks++
            0
        }
        repeat(5) { d.push(it) }
        assertEquals(1, asks)
        clock = WallFrameDelay.ASK_EVERY_MS
        d.push(9)
        assertEquals(2, asks)
    }

    @Test
    fun `a long delay at a high rate sends the oldest early rather than filling the heap`() {
        val d = line { 10_000 }
        repeat(WallFrameDelay.MAX_FRAMES + 3) { d.push(it) }
        assertEquals(listOf(0, 1, 2), sent)
    }

    @Test
    fun `dropping the delay lets what is held out with the next frame, then passes frames through`() {
        var delay = 100
        val d = line { delay }
        d.push(1)
        clock = WallFrameDelay.ASK_EVERY_MS
        delay = 0
        d.push(2)
        assertEquals(listOf(1, 2), sent)
        d.push(3)
        assertEquals(listOf(1, 2, 3), sent)
    }

    private fun context(delayMs: Int, devMode: Boolean): OffscreenOutputContext {
        WallFeature.enabled = devMode
        val profile = OutputProfile(
            id = "wall",
            merge = OutputMerge(
                listOf(
                    MergeTile("ndi:0", 0, 0, TileCorrection(delayMs = delayMs)),
                    MergeTile("ndi:1", 1920, 0),
                ),
            ),
        )
        val ndi = ScreenAssignment(ndiWidth = 1920, ndiHeight = 1080, activeProfileId = "wall")
        val settings = AppSettings(
            projectionSettings = ProjectionSettings(ndiOutputs = listOf(ndi, ndi), outputProfiles = listOf(profile)),
        )
        return OffscreenOutputContext(
            presenterManager = PresenterManager(showPresenterWindowInitially = false),
            appSettingsState = mutableStateOf(settings),
            screenAssignmentState = mutableStateOf(ndi),
            effectiveModeState = mutableStateOf(Presenting.NONE),
            outputIndex = 0,
            kind = OffscreenOutputKind.NDI,
        )
    }

    @Test
    fun `an output's delay comes from its tile of the wall, and only with dev mode on`() {
        assertEquals(250, WallFrameDelay.delayOf(context(250, devMode = true)))
        assertEquals(0, WallFrameDelay.delayOf(context(250, devMode = false)))
    }
}
