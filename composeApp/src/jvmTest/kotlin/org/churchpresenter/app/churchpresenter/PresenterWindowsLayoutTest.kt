package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.MergeTile
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.LocalSimulateMissingOutputs
import org.churchpresenter.stt.STTManager
import java.awt.GraphicsConfiguration
import java.awt.GraphicsDevice
import java.awt.Rectangle
import java.awt.geom.AffineTransform
import java.awt.image.ColorModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Which windows [PresenterWindows] opens for the displays attached, and what each one is: where it
 * sits, whether it hides the pointer, and what closing one does.
 *
 * The windows go through the `window` parameter, which here draws each window's content in place
 * and records what was asked for, so no AWT window opens; the displays are stand-ins with the
 * bounds a real monitor reports.
 */
@OptIn(ExperimentalTestApi::class)
class PresenterWindowsLayoutTest {

    private class FakeDisplay(private val area: Rectangle) : GraphicsDevice() {
        private val config = object : GraphicsConfiguration() {
            override fun getDevice(): GraphicsDevice = this@FakeDisplay
            override fun getColorModel(): ColorModel = ColorModel.getRGBdefault()
            override fun getColorModel(transparency: Int): ColorModel = ColorModel.getRGBdefault()
            override fun getDefaultTransform(): AffineTransform = AffineTransform()
            override fun getNormalizingTransform(): AffineTransform = AffineTransform()
            override fun getBounds(): Rectangle = Rectangle(area)
        }

        override fun getType(): Int = TYPE_RASTER_SCREEN
        override fun getIDstring(): String = "display-${area.x}"
        override fun getConfigurations(): Array<GraphicsConfiguration> = arrayOf(config)
        override fun getDefaultConfiguration(): GraphicsConfiguration = config
    }

    private val operator = FakeDisplay(Rectangle(0, 0, 1440, 900))
    private val audience = FakeDisplay(Rectangle(1440, 0, 1920, 1080))
    private val stage = FakeDisplay(Rectangle(3360, 0, 1280, 720))

    /** What the windows were asked for, by title, and the manager and player they drive. */
    private class Rig(
        val manager: PresenterManager,
        val media: MediaViewModel,
        val windows: Map<String, OutputWindowSpec>,
        val update: (AppSettings) -> Unit,
        /** Each simulated window's saved frame, as the app is told of it. */
        val moves: List<Pair<Int, SimulatedWindowFrame>> = emptyList(),
    )

    private fun rig(
        projection: ProjectionSettings,
        screens: Array<GraphicsDevice> = arrayOf(operator, audience, stage),
        show: Boolean = true,
        identifying: Boolean = false,
        base: AppSettings = AppSettings(),
        simulateMissing: Boolean = false,
        block: ComposeUiTest.(Rig) -> Unit,
    ) = runComposeUiTest {
        val manager = PresenterManager().apply { setShowPresenterWindow(show) }
        val media = MediaViewModel()
        val windows = mutableStateMapOf<String, OutputWindowSpec>()
        var settings by mutableStateOf(base.copy(projectionSettings = projection))
        val moves = mutableListOf<Pair<Int, SimulatedWindowFrame>>()
        // Every test but the pointer one passes the setting off; see `the hide-pointer setting`.
        val host: OutputWindowHost = { spec, content ->
            SideEffect { windows[spec.title] = spec }
            if (spec.visible) Box(Modifier.testTag(spec.title)) { content() }
        }
        setContent {
            CompositionLocalProvider(LocalSimulateMissingOutputs provides simulateMissing) {
                PresenterWindows(
                    screens = screens,
                    presenterManager = manager,
                    mediaViewModel = media,
                    appSettings = settings,
                    identifyingScreen = identifying,
                    serverUrl = "http://127.0.0.1:1",
                    qaDisplayUrl = "http://127.0.0.1:1/qa",
                    sttManager = STTManager(),
                    defaultScreenDevice = { operator },
                    window = host,
                    onSimulatedWindowMoved = { index, frame -> moves += index to frame },
                )
            }
        }
        waitForIdle()
        block(Rig(manager, media, windows, { settings = it }, moves))
    }

    @Test
    fun `each audience display gets a borderless window over its whole area`() =
        rig(ProjectionSettings(hideCursorOnOutputs = false)) { rig ->
            val first = rig.windows.getValue("Presenter View 1")
            val second = rig.windows.getValue("Presenter View 2")
            assertEquals(1440.dp, first.state.position.x)
            assertEquals(1920.dp, first.state.size.width)
            assertEquals(3360.dp, second.state.position.x)
            assertTrue(first.undecorated && !first.resizable && first.alwaysOnTop)
            assertEquals(false, first.hideCursor)
        }

    @Test
    fun `closing an output window hides every output`() = rig(ProjectionSettings(hideCursorOnOutputs = false)) { rig ->
        rig.windows.getValue("Presenter View 1").onClose()
        waitForIdle()
        assertFalse(rig.manager.showPresenterWindow.value)
        assertFalse(rig.windows.getValue("Presenter View 1").visible)
    }

    @Test
    fun `the hide-pointer setting reaches every output window`() =
        // Hidden windows: a blank pointer is an AWT cursor, which a headless test cannot build.
        rig(ProjectionSettings(hideCursorOnOutputs = true), show = false) { rig ->
            assertEquals(true, rig.windows.getValue("Presenter View 1").hideCursor)
        }

    @Test
    fun `an output with no display chosen opens no window`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(ScreenAssignment(targetDisplay = Constants.KEY_TARGET_NONE)),
            ),
        ) { rig ->
            assertNull(rig.windows["Presenter View 1"])
            assertTrue("Presenter View 2" in rig.windows)
        }

    @Test
    fun `a display marked unused is skipped, and the next output takes the one left`() =
        rig(ProjectionSettings(hideCursorOnOutputs = false)) { rig ->
            rig.update(
                AppSettings(
                    projectionSettings = ProjectionSettings(
                        hideCursorOnOutputs = false,
                        unusedScreens = listOf(Rectangle(1440, 0, 1920, 1080).asDisplayRect().key),
                    ),
                ),
            )
            waitForIdle()
            assertEquals(3360.dp, rig.windows.getValue("Presenter View 1").state.position.x)
        }

    @Test
    fun `an output saved against a display's bounds finds it wherever it is listed`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(
                        targetBoundsX = 3360,
                        targetBoundsY = 0,
                        targetBoundsW = 1280,
                        targetBoundsH = 720,
                    ),
                ),
            ),
        ) { rig ->
            assertEquals(3360.dp, rig.windows.getValue("Presenter View 1").state.position.x)
        }

    @Test
    fun `a key on another display opens its own window there`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(ScreenAssignment(targetDisplay = 1, keyTargetDisplay = 2)),
            ),
        ) { rig ->
            val key = rig.windows.getValue("Key Output 1")
            assertEquals(3360.dp, key.state.position.x)
            assertEquals(false, key.hideCursor)
            onNodeWithTag("Key Output 1").assertExists()
            key.onClose()
            waitForIdle()
            assertFalse(rig.manager.showPresenterWindow.value, "closing the key closes the outputs too")
        }

    @Test
    fun `a key aimed at a display that is not attached opens nothing`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(ScreenAssignment(targetDisplay = 1, keyTargetDisplay = 7)),
            ),
        ) { rig ->
            assertNull(rig.windows["Key Output 1"])
        }

    @Test
    fun `a key aimed at an unused display opens nothing`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(ScreenAssignment(targetDisplay = 1, keyTargetDisplay = 2)),
                unusedScreens = listOf(Rectangle(3360, 0, 1280, 720).asDisplayRect().key),
            ),
        ) { rig ->
            assertNull(rig.windows["Key Output 1"])
        }

    @Test
    fun `an output on a DeckLink card keeps its key on a display`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(
                        targetDisplay = 0,
                        targetType = Constants.TARGET_TYPE_DECKLINK,
                        keyTargetDisplay = 2,
                    ),
                ),
            ),
        ) { rig ->
            assertNull(rig.windows["Presenter View 1"], "the fill goes to the card, not a window")
            assertTrue(rig.windows.getValue("Key Output 1").visible, "the card's key shows on its display")
        }

    @Test
    fun `a key on a DeckLink card opens no window of its own`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(
                        targetDisplay = 1,
                        keyTargetDisplay = 0,
                        keyTargetType = Constants.TARGET_TYPE_DECKLINK,
                    ),
                ),
            ),
        ) { rig ->
            assertTrue("Presenter View 1" in rig.windows)
            assertNull(rig.windows["Key Output 1"])
        }

    @Test
    fun `with no audience display a dev build opens ordinary windows on the operator's screen`() =
        rig(ProjectionSettings(devWindowCount = 2, hideCursorOnOutputs = false), screens = arrayOf(operator)) { rig ->
            val first = rig.windows.getValue("Presenter View 1")
            assertTrue("Presenter View 2" in rig.windows)
            assertTrue(!first.undecorated && first.resizable)
            assertNull(first.hideCursor, "the dev window leaves the pointer alone")
            first.onClose()
            waitForIdle()
            assertFalse(rig.manager.showPresenterWindow.value)
        }

    @Test
    fun `a missing output is simulated beside a real one and saves where it is moved to`() =
        rig(
            ProjectionSettings(devWindowCount = 2, hideCursorOnOutputs = false),
            screens = arrayOf(operator, audience),
            simulateMissing = true,
        ) { rig ->
            val simulated = rig.windows.getValue("Presenter View 2")
            assertTrue(!simulated.undecorated && simulated.resizable)
            simulated.state.position = WindowPosition(300.dp, 200.dp)
            mainClock.advanceTimeBy(SIMULATED_SAVE_WAIT_MS)
            waitForIdle()
            val (index, frame) = rig.moves.last()
            assertEquals(1, index)
            assertEquals(300 to 200, frame.x to frame.y)
        }

    @Test
    fun `a simulated window reopens where it was left`() =
        rig(
            ProjectionSettings(
                devWindowCount = 1,
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(simulatedWindowX = 120, simulatedWindowY = 80),
                ),
            ),
            screens = arrayOf(operator),
            simulateMissing = true,
        ) { rig ->
            assertEquals(WindowPosition(120.dp, 80.dp), rig.windows.getValue("Presenter View 1").state.position)
        }

    @Test
    fun `merged dev windows each show their tile and the identify number over it`() =
        rig(
            ProjectionSettings(
                devWindowCount = 2,
                hideCursorOnOutputs = false,
                outputProfiles = listOf(
                    OutputProfile(
                        id = "wall",
                        merge = OutputMerge(listOf(MergeTile("screen:0", 0, 0), MergeTile("screen:1", 1920, 0))),
                    ),
                ),
                screenAssignments = listOf(
                    ScreenAssignment(activeProfileId = "wall"),
                    ScreenAssignment(activeProfileId = "wall"),
                ),
            ),
            screens = arrayOf(operator),
            identifying = true,
        ) { rig ->
            assertTrue("Presenter View 1" in rig.windows && "Presenter View 2" in rig.windows)
            onNodeWithText("Screen 1").assertExists()
            onNodeWithText("Screen 2").assertExists()
        }

    @Test
    fun `preview mode turns on the preview bus`() =
        rig(ProjectionSettings(hideCursorOnOutputs = false, previewModeEnabled = true)) { rig ->
            assertTrue(rig.manager.previewBus.enabled.value)
            assertTrue("Presenter View 1" in rig.windows)
        }

    @Test
    fun `an output pinned to a display marked unused opens no window`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(ScreenAssignment(targetDisplay = 1)),
                unusedScreens = listOf(Rectangle(1440, 0, 1920, 1080).asDisplayRect().key),
            ),
        ) { rig ->
            assertNull(rig.windows["Presenter View 1"])
        }

    @Test
    fun `a hidden DeckLink output opens no key window`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(
                        targetDisplay = 0,
                        targetType = Constants.TARGET_TYPE_DECKLINK,
                        keyTargetDisplay = 2,
                    ),
                ),
            ),
            show = false,
        ) { rig ->
            assertNull(rig.windows["Key Output 1"])
        }

    @Test
    fun `a DeckLink output with no device and a key on a card opens nothing`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(
                        targetDisplay = -1,
                        targetType = Constants.TARGET_TYPE_DECKLINK,
                        keyTargetDisplay = 0,
                        keyTargetType = Constants.TARGET_TYPE_DECKLINK,
                    ),
                ),
            ),
        ) { rig ->
            assertNull(rig.windows["Presenter View 1"])
            assertNull(rig.windows["Key Output 1"])
        }

    @Test
    fun `a hidden screen output with a key on a card keeps its window hidden`() =
        rig(
            ProjectionSettings(
                hideCursorOnOutputs = false,
                screenAssignments = listOf(
                    ScreenAssignment(
                        targetDisplay = 1,
                        keyTargetDisplay = 0,
                        keyTargetType = Constants.TARGET_TYPE_DECKLINK,
                    ),
                ),
            ),
            show = false,
        ) { rig ->
            assertFalse(rig.windows.getValue("Presenter View 1").visible)
            assertNull(rig.windows["Key Output 1"])
        }

    /** The key window's fade from a verse to a song, on a profile whose crossfade is [crossfade]. */
    private fun keyFromVerseToSong(crossfade: Boolean, midway: ComposeUiTest.() -> Unit) = rig(
        ProjectionSettings(
            hideCursorOnOutputs = false,
            outputProfiles = listOf(
                OutputProfile(id = "main", bibleSettings = BibleSettings(crossfade = crossfade)),
            ),
            screenAssignments = listOf(
                ScreenAssignment(targetDisplay = 1, keyTargetDisplay = 2, activeProfileId = "main"),
            ),
        ),
    ) { rig ->
        rig.manager.setSelectedVerses(listOf(SelectedVerse(bookName = "John", chapter = 3, verseText = VERSE)))
        rig.manager.setLyricSection(LyricSection(title = "Hymn", lines = listOf(LYRIC)))
        rig.manager.setPresentingMode(Presenting.BIBLE)
        waitForIdle()
        onKey(VERSE).assertExists()
        mainClock.autoAdvance = false
        rig.manager.setPresentingMode(Presenting.LYRICS)
        mainClock.advanceTimeBy(CROSSFADE_MIDWAY_MS)
        midway()
        mainClock.autoAdvance = true
        waitForIdle()
        onKey(VERSE).assertDoesNotExist()
        onKey(LYRIC).assertExists()
    }

    private fun ComposeUiTest.onKey(text: String) =
        onNode(hasText(text, substring = true) and hasAnyAncestor(hasTestTag("Key Output 1")), useUnmergedTree = true)

    @Test
    fun `the key window crossfades from a verse to a song when its profile does`() =
        keyFromVerseToSong(crossfade = true) {
            onKey(VERSE).assertExists()
            onKey(LYRIC).assertExists()
        }

    @Test
    fun `the key window cuts from a verse to a song when its profile does not crossfade`() =
        keyFromVerseToSong(crossfade = false) {
            onKey(VERSE).assertDoesNotExist()
            onKey(LYRIC).assertExists()
        }

    @Test
    fun `a lower third set on the manager plays to the end through the outputs' drivers`() =
        rig(ProjectionSettings(hideCursorOnOutputs = false)) { rig ->
            rig.manager.setLottieContent(
                json = """{"v":"5.7.4","fr":60,"ip":0,"op":6,"w":100,"h":100,"layers":[]}""",
                pauseAtFrame = false,
                pauseFrame = -1f,
                pauseDurationMs = 0L,
                presetName = "band",
            )
            rig.manager.setPresentingMode(Presenting.LOWER_THIRD)
            waitUntil("the clip finished") { rig.manager.clearDisplayRequested.value }
            assertEquals(1f, rig.manager.lottieProgress.value)
        }
}

private const val SIMULATED_SAVE_WAIT_MS = 600L
private const val CROSSFADE_MIDWAY_MS = 200L
private const val VERSE = "For God so loved the world"
private const val LYRIC = "Amazing grace"
