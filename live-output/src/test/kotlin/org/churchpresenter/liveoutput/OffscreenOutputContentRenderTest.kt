package org.churchpresenter.liveoutput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * What a Browser Source output actually draws.
 *
 * This is the content of the `ImageComposeScene` inside [BrowserSourceVideoRenderer.start] — 209
 * lines that no test could reach while they were the lambda of a scene inside a coroutine, because
 * reaching them meant standing up the whole render loop. Extracting them into
 * [OffscreenOutputContent] makes them ordinary Compose, and this renders each of its three top-level
 * branches.
 *
 * These matter because a Browser Source is what a stream sees. The branches are mutually exclusive
 * and picked from state that changes live mid-service: hitting "identify" must cover the output with
 * its number, a stage-monitor assignment must draw the monitor rather than the congregation view,
 * and an ordinary assignment must draw the presenter for whatever is live. Getting the wrong one on
 * air is invisible to the operator, whose own screen looks right.
 *
 * The frame pump around this — `scene.render`, the dirty-rect diff, the PNG encode — stays in
 * [BrowserSourceVideoRenderer.start] and is still uncovered; its decisions are already tested
 * separately in [BrowserSourceVideoRendererTest] (`decideTick`, `computeDirtyRect`, `cropPixels`,
 * `encodeFrame`).
 */
@OptIn(ExperimentalTestApi::class)
class OffscreenOutputContentRenderTest {

    /**
     * Deliberately not 1920x1080. These assert that text reaches the semantics tree, not how it is
     * laid out, and a full-size Skia surface per test is real work: nine of them measurably loaded
     * the suite and tipped timing-sensitive tests elsewhere over. 960x540 is the same aspect ratio
     * and a quarter of the pixels.
     */
    private val screen = Modifier.size(960.dp, 540.dp)

    /**
     * An assignment pointing at a profile in [mode], folded into [settings]'s output profiles.
     *
     * The profile carries [settings]'s own `bibleSettings`/`songSettings` as its styling -- the
     * band height is a style field, not one of the content fields resolution keeps from the global
     * document, so a profile with no styling of its own would resolve to the default percent
     * regardless of what the caller configured.
     */
    private fun assignmentInMode(
        mode: String,
        settings: AppSettings = AppSettings(),
    ): Pair<ScreenAssignment, AppSettings> {
        val assignment = ScreenAssignment(activeProfileId = "under-test")
        val withProfile = settings.copy(
            projectionSettings = settings.projectionSettings.copy(
                outputProfiles = listOf(
                    OutputProfile(
                        id = "under-test",
                        displayMode = mode,
                        bibleSettings = settings.bibleSettings,
                        songSettings = settings.songSettings,
                    ),
                ),
            ),
        )
        return assignment to withProfile
    }

    private fun verse(text: String) = SelectedVerse(
        translationFileName = "",
        bibleAbbreviation = "KJV",
        bibleName = "KJV",
        bookName = "John",
        chapter = 3,
        verseNumber = 16,
        verseText = text,
    )

    /**
     * Renders [OffscreenOutputContent] the way the renderer does, with the optional collaborators the
     * scene passes as null — a Browser Source with no STT, Q&A url or server url configured is the
     * ordinary case, and the ones that need them have their own presenters tested elsewhere.
     */
    private fun render(
        mode: Presenting,
        assignment: ScreenAssignment = ScreenAssignment(),
        settings: AppSettings = AppSettings(),
        outputIndex: Int = 0,
        kind: OffscreenOutputKind = OffscreenOutputKind.BROWSER_SOURCE,
        seed: PresenterManager.() -> Unit = {},
        qaDisplayUrl: String? = null,
        serverUrl: String? = null,
        body: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        val manager = PresenterManager().apply(seed)
        setContent {
            Box(screen) {
                OffscreenOutputContent(
                    OffscreenOutputContext(
                        presenterManager = manager,
                        appSettingsState = mutableStateOf(settings),
                        screenAssignmentState = mutableStateOf(assignment),
                        effectiveModeState = mutableStateOf(mode),
                        outputIndex = outputIndex,
                        kind = kind,
                        qaDisplayUrlState = qaDisplayUrl?.let { mutableStateOf(it) },
                        serverUrlState = serverUrl?.let { mutableStateOf(it) },
                    ),
                )
            }
        }
        body()
    }

    @Test
    fun `identify covers the output with its own number`() = render(
        mode = Presenting.NONE,
        outputIndex = 2,
        seed = { identifyBrowserSourceOutput(2) },
    ) {
        // One-based on screen: the operator is matching this against a numbered list, not an index.
        onNodeWithText("Browser Source 3").assertExists()
    }

    @Test
    fun `identify covers an ndi output with its own number`() = render(
        mode = Presenting.NONE,
        outputIndex = 1,
        kind = OffscreenOutputKind.NDI,
        seed = { identifyNdiOutput(1) },
    ) {
        onNodeWithText("NDI Output 2").assertExists()
    }

    @Test
    fun `an identified ndi output shows its operator-given name`() = render(
        mode = Presenting.NONE,
        assignment = ScreenAssignment(ndiName = "Switcher feed"),
        outputIndex = 0,
        kind = OffscreenOutputKind.NDI,
        seed = { identifyNdiOutput(0) },
    ) {
        onNodeWithText("Switcher feed").assertExists()
        onNodeWithText("NDI Output 1").assertDoesNotExist()
    }

    @Test
    fun `identify covers an omt output with its own number, or its own name`() {
        render(
            mode = Presenting.NONE,
            outputIndex = 1,
            kind = OffscreenOutputKind.OMT,
            seed = { identifyOmtOutput(1) },
        ) {
            onNodeWithText("OMT Output 2").assertExists()
        }
        render(
            mode = Presenting.NONE,
            assignment = ScreenAssignment(omtName = "Overflow"),
            outputIndex = 0,
            kind = OffscreenOutputKind.OMT,
            seed = { identifyOmtOutput(0) },
        ) {
            onNodeWithText("Overflow").assertExists()
        }
    }

    @Test
    fun `identifying an ndi output leaves the omt output of the same index alone`() = render(
        mode = Presenting.NONE,
        outputIndex = 0,
        kind = OffscreenOutputKind.OMT,
        seed = { identifyNdiOutput(0) },
    ) {
        onNodeWithText("OMT Output 1").assertDoesNotExist()
    }

    @Test
    fun `identifying a browser source leaves the ndi output of the same index alone`() = render(
        mode = Presenting.NONE,
        outputIndex = 0,
        kind = OffscreenOutputKind.NDI,
        seed = { identifyBrowserSourceOutput(0) },
    ) {
        // Both lists are 0-based. Sharing one identify set would flash the wrong output entirely.
        onNodeWithText("NDI Output 1").assertDoesNotExist()
        onNodeWithText("Browser Source 1").assertDoesNotExist()
    }

    @Test
    fun `identify names only the output that was asked for`() = render(
        mode = Presenting.NONE,
        outputIndex = 1,
        seed = { identifyBrowserSourceOutput(0) },
    ) {
        // Identifying output 0 must not light up output 1 — otherwise every Browser Source flashes
        // the same number and the button tells the operator nothing.
        onNodeWithText("Browser Source 2").assertDoesNotExist()
        onNodeWithText("Browser Source 1").assertDoesNotExist()
    }

    @Test
    fun `identify calls a renamed output what the operator calls it`() = render(
        mode = Presenting.NONE,
        assignment = ScreenAssignment(browserSourceName = "Chords"),
        outputIndex = 2,
        seed = { identifyBrowserSourceOutput(2) },
    ) {
        // The operator is matching this against their own list of outputs, which reads "Chords"
        // once they have named it — the number they never see again would identify nothing.
        onNodeWithText("Chords").assertExists()
        onNodeWithText("Browser Source 3").assertDoesNotExist()
    }

    @Test
    fun `a live verse reaches the screen`() = render(
        mode = Presenting.BIBLE,
        seed = { setDisplayedVerses(listOf(verse("For God so loved the world"))) },
    ) {
        onNodeWithText("For God so loved the world", substring = true)
            .assertExists("the verse is the whole point of the output")
    }

    @Test
    fun `a live lyric section reaches the screen`() = render(
        mode = Presenting.LYRICS,
        seed = { setDisplayedLyricSection(LyricSection(type = "verse", lines = listOf("Amazing grace how sweet"))) },
    ) {
        onNodeWithText("Amazing grace how sweet", substring = true).assertExists()
    }

    /**
     * Told apart by the *next* verse, not by the current one.
     *
     * Both branches show what is live — the platform needs the same words the room is reading — so
     * asserting on the current verse cannot distinguish them (my first attempt did, and it failed
     * for that reason). Only the stage monitor looks ahead.
     */
    @Test
    fun `a stage-monitor assignment looks ahead, the congregation view does not`() {
        val seed: PresenterManager.() -> Unit = {
            setDisplayedVerses(listOf(verse("For God so loved the world")))
            setNextVerses(listOf(verse("That whosoever believeth in him")))
        }

        render(mode = Presenting.BIBLE, seed = seed) {
            onNodeWithText("For God so loved the world", substring = true).assertExists()
            // The congregation must never be shown the verse that is coming.
            onNodeWithText("That whosoever believeth in him", substring = true).assertDoesNotExist()
        }

        val (stageAssignment, stageSettings) = assignmentInMode(Constants.DISPLAY_MODE_STAGE_MONITOR)
        render(
            mode = Presenting.BIBLE,
            assignment = stageAssignment,
            settings = stageSettings,
            seed = seed,
        ) {
            onNodeWithText("That whosoever believeth in him", substring = true)
                .assertExists("looking ahead is what the platform needs the monitor for")
        }
    }

    @Test
    fun `nothing live leaves the output blank rather than showing stale content`() = render(
        mode = Presenting.NONE,
        seed = { setDisplayedVerses(listOf(verse("For God so loved the world"))) },
    ) {
        // A Browser Source sits in a live scene; a verse left up after it was cleared is on air.
        onNodeWithText("For God so loved the world", substring = true).assertDoesNotExist()
    }

    // ── The rest of the mode dispatch ───────────────────────────────────────────
    //
    // One test per branch of the `when (mode)` inside [OffscreenOutputContent]. These were
    // unreachable before the extraction for the same reason as everything above, and each is a
    // thing that can end up on a live stream. The device-backed modes (MEDIA, PICTURES,
    // PRESENTATION, CANVAS, WEBSITE) are deliberately left out: they need VLC, a decoded image, a
    // rasterised deck or a browser, which is the unreachable part this split was never going to fix.

    @Test
    fun `an announcement reaches the screen`() = render(
        mode = Presenting.ANNOUNCEMENTS,
        seed = { setDisplayedAnnouncementText("Fellowship lunch after the service") },
    ) {
        onNodeWithText("Fellowship lunch after the service", substring = true).assertExists()
    }

    @Test
    fun `a question reaches the screen`() = render(
        mode = Presenting.QA,
        seed = {
            setDisplayedQuestion(
                Question(id = "q1", text = "How do we know the canon is settled?", timestamp = 0L),
            )
        },
    ) {
        onNodeWithText("How do we know the canon is settled?", substring = true).assertExists()
    }

    @Test
    fun `with no tunnel the QR code points at the server`() = render(
        mode = Presenting.QA,
        serverUrl = "http://10.0.0.5:8080",
        seed = {
            setDisplayedQuestion(Question(id = "q1", text = "Is this question shown?", timestamp = 0L))
            setShowQRCodeOnDisplay(true)
        },
    ) {
        onNodeWithContentDescription("QR Code").assertExists()
    }

    @Test
    fun `a browser source draws the chords in the key its musician moved them to`() {
        val (stage, settings) = assignmentInMode(Constants.DISPLAY_MODE_STAGE_MONITOR)
        render(
            mode = Presenting.LYRICS,
            assignment = stage,
            settings = settings,
            seed = {
                setBrowserSourceTranspose(0, 2)
                setDisplayedLyricSection(
                    LyricSection(
                        type = "verse",
                        lines = listOf("Amazing grace"),
                        chordLines = listOf("[G]Amazing grace"),
                    ),
                )
            },
        ) {
            onNodeWithText("Key A", substring = true).assertExists()
        }
    }

    @Test
    fun `with the QR code on, the question gives way to it`() = render(
        mode = Presenting.QA,
        qaDisplayUrl = "https://abc.trycloudflare.com",
        seed = {
            setDisplayedQuestion(Question(id = "q1", text = "Is this question shown?", timestamp = 0L))
            setShowQRCodeOnDisplay(true)
        },
    ) {
        onNodeWithContentDescription("QR Code").assertExists()
        onNodeWithText("Is this question shown?").assertDoesNotExist()
    }

    @Test
    fun `a website is drawn from the live browser's snapshot, and nothing before there is one`() {
        render(mode = Presenting.WEBSITE) {
            onAllNodes(hasTestTag(WEB_SNAPSHOT_TAG)).assertCountEquals(0)
        }
        render(mode = Presenting.WEBSITE, seed = { setWebSnapshot(ImageBitmap(4, 4)) }) {
            onAllNodes(hasTestTag(WEB_SNAPSHOT_TAG)).assertCountEquals(1)
        }
    }

    @Test
    fun `a live lower third draws its animation, not whatever text was up before`() = render(
        mode = Presenting.LOWER_THIRD,
        seed = {
            setDisplayedAnnouncementText("Left over from before")
            val json = """{"v":"5.7.4","fr":30,"ip":0,"op":30,"w":1920,"h":1080,"layers":[]}"""
            setLottieContent(json, pauseAtFrame = false, pauseFrame = -1f, pauseDurationMs = 0L, presetName = "band")
        },
    ) {
        waitForIdle()
        onNodeWithText("Left over from before", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a dictionary entry reaches the screen`() = render(
        mode = Presenting.DICTIONARY,
        seed = {
            setDisplayedDictionaryEntry(
                StrongsEntry(
                    number = "H430",
                    word = "\u02BC\u0115l\u00F4h\u00EEym",
                    transliteration = "elohim",
                    pronunciation = "el-o-heem'",
                    definition = "gods in the ordinary sense; the supreme God",
                    kjvUsage = "God (2346x)",
                ),
            )
        },
    ) {
        onNodeWithText("elohim", substring = true).assertExists()
    }

    // ── The band height, on the outputs that had no control for it ──────────────────────────────
    //
    // A Browser Source and an NDI sender draw the lower third through this composable and the same
    // presenters a screen window uses, so the band height reaches them the moment a presenter reads
    // it. That was already true of the projection-wide value it replaced — what was never true is
    // that anyone could change it: the only control lived on the Screen Assignment card, so an
    // operator sending a lower third over NDI could see the band on air and find nothing in settings
    // that moved it. Now that the number belongs to the Bible and Song tabs, these pin the half that
    // has to keep working — that both virtual outputs still honour it, each from its own content's
    // settings.
    //
    // 10% against 40%, and text that fills the band, because the band is a *ceiling*: it is
    // bottom-aligned, so content that already fits sits on its floor and draws identically however
    // deep the band is. Only content the band has to squeeze reports the band's own height back.

    private val longVerse =
        "For God so loved the world, that he gave his only begotten Son, that whosoever " +
            "believeth in him should not perish, but have everlasting life."

    private val sixLines = List(6) { "Amazing grace how sweet the sound that saved a wretch like me" }

    /** Where the verse block starts on [kind]'s output, with [percent] configured for the Bible. */
    private fun bibleTextTop(kind: OffscreenOutputKind, percent: Int): Float {
        var top = 0f
        val (assignment, settings) = assignmentInMode(
            Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL,
            AppSettings(bibleSettings = BibleSettings(lowerThirdHeightPercent = percent)),
        )
        render(
            mode = Presenting.BIBLE,
            assignment = assignment,
            settings = settings,
            kind = kind,
            seed = { setDisplayedVerses(listOf(verse("$longVerse $longVerse $longVerse"))) },
        ) {
            top = onAllNodesWithText("For God so loved", substring = true)
                .fetchSemanticsNodes().first().boundsInRoot.top
        }
        return top
    }

    /** The same for lyrics, whose lower third defaults to one line at a time — so verse mode. */
    private fun songTextTop(kind: OffscreenOutputKind, percent: Int, biblePercent: Int = 33): Float {
        var top = 0f
        val (assignment, settings) = assignmentInMode(
            Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL,
            AppSettings(
                bibleSettings = BibleSettings(lowerThirdHeightPercent = biblePercent),
                songSettings = SongSettings(
                    lowerThirdHeightPercent = percent,
                    lowerThirdDisplayMode = Constants.SONG_DISPLAY_MODE_VERSE,
                ),
            ),
        )
        render(
            mode = Presenting.LYRICS,
            assignment = assignment,
            settings = settings,
            kind = kind,
            seed = { setDisplayedLyricSection(LyricSection(type = "verse", lines = sixLines)) },
        ) {
            top = onAllNodesWithText(sixLines.first(), substring = true)
                .fetchSemanticsNodes().first().boundsInRoot.top
        }
        return top
    }

    @Test
    fun `a browser source honours the bible band height`() {
        val shallow = bibleTextTop(OffscreenOutputKind.BROWSER_SOURCE, percent = 10)
        val deep = bibleTextTop(OffscreenOutputKind.BROWSER_SOURCE, percent = 40)

        assertTrue(deep < shallow, "a deeper band starts higher up the frame, got $deep against $shallow")
    }

    @Test
    fun `an ndi output honours the bible band height`() {
        val shallow = bibleTextTop(OffscreenOutputKind.NDI, percent = 10)
        val deep = bibleTextTop(OffscreenOutputKind.NDI, percent = 40)

        assertTrue(deep < shallow, "a deeper band starts higher up the frame, got $deep against $shallow")
    }

    @Test
    fun `a browser source honours the song band height`() {
        val shallow = songTextTop(OffscreenOutputKind.BROWSER_SOURCE, percent = 10)
        val deep = songTextTop(OffscreenOutputKind.BROWSER_SOURCE, percent = 40)

        assertTrue(deep < shallow, "a deeper band starts higher up the frame, got $deep against $shallow")
    }

    @Test
    fun `an ndi output honours the song band height`() {
        val shallow = songTextTop(OffscreenOutputKind.NDI, percent = 10)
        val deep = songTextTop(OffscreenOutputKind.NDI, percent = 40)

        assertTrue(deep < shallow, "a deeper band starts higher up the frame, got $deep against $shallow")
    }

    @Test
    fun `lyrics follow the song band height whatever the bible's is set to`() {
        // The two used to be one number. A song output has to read songSettings even when the Bible
        // is set to the opposite, or splitting them is a setting that writes nowhere.
        val shallow = songTextTop(OffscreenOutputKind.NDI, percent = 10, biblePercent = 40)
        val deep = songTextTop(OffscreenOutputKind.NDI, percent = 40, biblePercent = 10)

        assertTrue(deep < shallow, "the song band has to win on a song output, got $deep against $shallow")
    }

    @Test
    fun `every other kind of content composes on an off-screen output with nothing live`() {
        listOf(
            Presenting.PICTURES,
            Presenting.PRESENTATION,
            Presenting.MEDIA,
            Presenting.CANVAS,
            Presenting.STT,
            Presenting.DICTIONARY,
        ).forEach { mode ->
            render(mode = mode) {
                waitForIdle()
                assertTrue(onAllNodes(hasTestTag(WEB_SNAPSHOT_TAG)).fetchSemanticsNodes().isEmpty(), "$mode")
            }
        }
    }
}
