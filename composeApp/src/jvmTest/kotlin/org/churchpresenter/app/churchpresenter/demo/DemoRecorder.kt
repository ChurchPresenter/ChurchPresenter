@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.churchpresenter.app.churchpresenter.LiveOutputCallbacks
import org.churchpresenter.app.churchpresenter.MainDesktop
import org.churchpresenter.app.churchpresenter.MainDesktopPublishers
import org.churchpresenter.app.churchpresenter.RemoteControlFlows
import org.churchpresenter.app.churchpresenter.ScheduleActions
import org.churchpresenter.app.churchpresenter.ServicePlanLink
import org.churchpresenter.app.churchpresenter.TestSingletons
import org.churchpresenter.app.churchpresenter.WebAccessState
import org.churchpresenter.app.churchpresenter.screenshot.LIBRARY
import org.churchpresenter.app.churchpresenter.screenshot.library
import org.churchpresenter.app.churchpresenter.screenshot.previewQAManager
import org.churchpresenter.app.churchpresenter.screenshot.settleLive
import org.churchpresenter.app.churchpresenter.tabs.LocalWebEngineAvailable
import org.churchpresenter.app.churchpresenter.ui.theme.themeCustomizationFrom
import org.churchpresenter.calendar.model.UpcomingLoad
import org.churchpresenter.companionsurface.CompanionSatelliteViewModel
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.liveoutput.PresenterOutputContent
import org.churchpresenter.liveoutput.PresenterTransitionEffects
import org.churchpresenter.lowerthird.render.LowerThirdOffscreenRenderer
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.statistics.StatisticsManager
import org.churchpresenter.stt.STTManager
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.LocalThemeCustomization
import org.churchpresenter.theme.ThemeMode
import org.junit.Assume.assumeTrue
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// The main window and, beside it off camera, the projector it drives — in dp.
private const val APP_W = 1600f
private const val APP_H = 1000f
private const val GAP = 48f
private const val PROJ_W = 880f
private const val PROJ_H = 495f
private const val CANVAS_W = APP_W + GAP + PROJ_W + GAP

// A dialog a tour opens (see [recordTour]'s panel), rendered beside the projector at its own size.
private const val PANEL_W = 1500f
private const val PANEL_H = 900f

/** How far the clock moves per capture while a dialog is open: far enough for a preview to show its design. */
private const val PANEL_TICK_MS = 3_000L
private const val PANEL_STEP_MS = 150
private const val PANEL_HOVER_MS = 1_500L

/** Where in a lower third's run the video holds it: past the entrance, before the exit. */
private const val LOWER_THIRD_HOLD = 0.55f
private const val STILL_FRAMES = 120
private const val STILL_FRAME_MS = 16L
private const val PANEL_SCROLL_TRIES = 12
private const val PANEL_SCROLL_PX = 200f

/** Flip to record the app in light mode instead. */
private const val DARK_MODE = true
private val THEME = if (DARK_MODE) ThemeMode.DARK else ThemeMode.LIGHT

private const val FPS = 30
private const val FRAME_MS = 1000L / FPS
private const val TAB_AREA_LEFT = 380f

/** Captured at twice the dp size, so a 2× zoom on the 1080p frame stays sharp. */
private val DENSITY = System.getenv("CP_DEMO_DENSITY")?.toFloatOrNull() ?: 2f

/** `CP_DEMO_SECONDS` stops a tour after that long — for a quick look at a tour's opening. */
private val MAX_FRAMES = System.getenv("CP_DEMO_SECONDS")?.toIntOrNull()?.let { it * FPS }

private class LengthReached : RuntimeException()

/**
 * `CP_DEMO_ONLY=a,b` re-records only those segments (see [DemoTour.segment]): the rest play through
 * unseen to reach the same state, keep the frames and voice they were last recorded with, and the
 * whole video is encoded again from every segment's folder.
 */
private val ONLY = System.getenv("CP_DEMO_ONLY")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
private const val FIRST_SEGMENT = "start"

/**
 * Records one tour as 1920×1080 PNG frames in `$CP_DEMO_OUT/<name>/`, laid out as the Tab Demo Video
 * storyboard (see [DemoStage]), from the real main window and the output it drives. Skipped unless
 * `CP_DEMO_OUT` is set, so CI never records. The finished MP4, narrated (see [DemoNarrator]), goes to
 * `<CP_DEMO_VIDEOS>/<tab>/` — `~/Downloads/ChurchPresenter Videos/<tab>/` by default — as
 * `churchpresenter-<name>-tab.mp4`.
 *
 * [tab] names the tab in the cards; [liveLabel] is what the projector scene's header says it shows;
 * [steps] is how many numbered steps the tour has, for the progress dashes.
 */
internal fun recordTour(
    name: String,
    tab: String,
    liveLabel: String,
    steps: Int,
    startTab: String? = null,
    heading: Pair<String, String> = "The " to " Tab",
    settings: (AppSettings) -> AppSettings = { it },
    statistics: StatisticsManager? = null,
    companion: CompanionSatelliteViewModel? = null,
    panel: (@Composable (AppSettings, ((AppSettings) -> AppSettings) -> Unit) -> Unit)? = null,
    /**
     * The app's theme, when a tour changes it as it plays; its Custom palette is the one the settings
     * hold, as the app builds it. The cards around the video keep their own look.
     */
    theme: State<ThemeMode>? = null,
    /**
     * Wraps the main window, the way the app's own window wraps it — Wick's spotlight around it and its
     * lamp in the corner, say. Given the settings, their writer and the window to draw inside.
     */
    /**
     * What the main window tells others, as the app wires it — a tour adds, say, the presentation
     * feed its own companion server reads. The schedule's actions are always the recorder's.
     */
    publish: (MainDesktopPublishers) -> MainDesktopPublishers = { it },
    /** What reaches the main window from outside, as the app wires it — a remote's slide changes. */
    flows: RemoteControlFlows = RemoteControlFlows(),
    appHost: (
        @Composable (AppSettings, ((AppSettings) -> AppSettings) -> Unit, @Composable () -> Unit) -> Unit
    )? = null,
    script: DemoTour.() -> Unit,
) {
    val root = System.getenv("CP_DEMO_OUT")?.let(::File)
    assumeTrue("CP_DEMO_OUT is not set", root != null)
    val out = File(root!!, name).apply {
        if (ONLY == null) deleteRecursively()
        mkdirs()
    }
    TestSingletons.latchSkikoHostOs()
    TestSingletons.latchToTestHome()
    // A previous tour's schedule autosave would open every recording on "Restore unsaved schedule?".
    File(System.getProperty("user.home"), ".churchpresenter/autosave_schedule.tmp").delete()
    // The Calendar folder defaults to the app data folder, under the home folder of whoever records:
    // pinned beside the demo library so the System page never shows a personal path.
    val calendarFolder = File(LIBRARY, "Calendar").apply { mkdirs() }
    val appSettings = settings(library().copy(calendarStorageDirectory = calendarFolder.path))
    val width = if (panel == null) CANVAS_W else CANVAS_W + PANEL_W
    runSkikoComposeUiTest(size = Size(width, APP_H) * DENSITY, density = Density(DENSITY)) {
        var actions = ScheduleActions()
        val presenter = PresenterManager()
        val media = MediaViewModel()
        var current by mutableStateOf(appSettings)
        var frozen by mutableStateOf(false)
        val changeSettings = { change: (AppSettings) -> AppSettings -> current = change(current) }
        setContent {
            PinnedFonts {
                val windowTheme = theme?.value ?: THEME
                val palette = if (theme != null) themeCustomizationFrom(current) else LocalThemeCustomization.current
                ChurchPresenterTheme(themeMode = windowTheme, customization = palette) {
                    // No browser engine starts here; the Web tab is told it has one, and is shown a page.
                    CompositionLocalProvider(
                        LocalMediaViewModel provides media,
                        LocalWebEngineAvailable provides { true },
                    ) {
                        Row(Modifier.fillMaxSize().background(Color.Black)) {
                            Box(Modifier.size(APP_W.dp, APP_H.dp)) {
                                val desktop = @Composable {
                                    MainDesktop(
                                        appSettings = current,
                                        onSettingsChange = changeSettings,
                                        presenterManager = presenter,
                                        companionSatelliteViewModel = companion
                                            ?: remember { CompanionSatelliteViewModel() },
                                        qaManager = previewQAManager(),
                                        sttManager = demoStt,
                                        theme = windowTheme,
                                        statisticsManager = statistics,
                                        live = liveCallbacks(presenter),
                                        publish = publish(
                                            MainDesktopPublishers(onScheduleActionsReady = { actions = it }),
                                        ),
                                        flows = flows,
                                        service = ServicePlanLink(upcomingServiceLoad = demoUpcomingLoad.value),
                                        web = WebAccessState(
                                            serverUrl = "http://192.168.1.42:8080",
                                            // What AppWiring does: Blank Output freezes the slide output.
                                            presentationFrozen = frozen,
                                            onFreezeToggle = {
                                                frozen = !frozen
                                                presenter.setSlideFrozen(frozen)
                                            },
                                        ),
                                    )
                                }
                                if (appHost != null) appHost(current, changeSettings, desktop) else desktop()
                            }
                            // What the app's output windows run beside the outputs: Clear fades out and clears here.
                            PresenterTransitionEffects(presenter, current)
                            Projector(presenter, current, media)
                            panel?.let {
                                Box(
                                    Modifier.padding(start = GAP.dp, top = ((APP_H - PANEL_H) / 2).dp)
                                        .size(PANEL_W.dp, PANEL_H.dp),
                                ) {
                                    // The dialog window's own surface: its background, and its text's color.
                                    Surface(color = MaterialTheme.colorScheme.surface) { it(current, changeSettings) }
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        demoSchedule(actions)
        waitForIdle()
        startTab?.let {
            onNodeWithText(it).performScrollTo().performClick()
            waitForIdle()
        }
        val narrator = DemoNarrator(root)
        val setup = TourSetup(name, tab, liveLabel, steps, hasPanel = panel != null, heading = heading) { actions }
        val tour = DemoTour(setup, this, presenter, out, changeSettings, narrator)
        // A tour that fails partway still leaves what it recorded, voice and all, as a "-failed" video
        // to look at; the failure is thrown again once that is written.
        // LengthReached is not a failure: CP_DEMO_SECONDS cut the tour short, or CP_DEMO_ONLY's last
        // segment is done.
        val failure = runCatching { tour.script() }.exceptionOrNull()?.takeUnless { it is LengthReached }
        tour.finishSegment()
        // One folder per tab, so each video sits with its own thumbnail and script.
        val videos = File(
            System.getenv("CP_DEMO_VIDEOS")?.let(::File)
                ?: File(System.getenv("HOME"), "Downloads/ChurchPresenter Videos"),
            if (heading.second == " Tab") tab else heading.first + tab + heading.second,
        )
        val suffix = videoSuffix(failure)
        narrator.encodeSegments(out, FPS, File(videos, "churchpresenter-$name-tab$suffix.mp4"), tour.recorded)
        failure?.let { throw it }
    }
}

/**
 * The caption feed the main window and the projector share, so what a tour feeds in (see the STT
 * tour) reaches both; one per run, where each used to make its own on every recomposition.
 */
internal val demoStt = STTManager()

/** A short service — half a panel — so what a tour adds to it stands out. */
private fun demoSchedule(actions: ScheduleActions) {
    actions.addMedia(File(LIBRARY, "Media/Welcome Loop.mp4").absolutePath, "Welcome Loop", "video", "")
    actions.addSong(320, "Come Thou Fount Of Every Blessing", "Hymnal", "song-320")
    actions.addSong(12, "Amazing Grace", "Hymnal", "song-12")
    actions.addPresentation(File(LIBRARY, "Decks/Sermon.pdf").absolutePath, "Sermon", 6, "pdf")
    actions.addPicture(File(LIBRARY, "Gallery").absolutePath, "Gallery", 12, null)
    actions.addAnnouncement(
        ScheduleItem.AnnouncementItem(id = "ann-1", text = "Fellowship lunch in the hall after the service"),
    )
}

private fun liveCallbacks(presenter: PresenterManager) = LiveOutputCallbacks(
    presenting = { presenter.setPresentingMode(it) },
    onVerseSelected = { presenter.setSelectedVerses(it) },
    onSongItemSelected = {
        presenter.setLyricSection(it)
        presenter.setDisplayedLyricSection(it)
    },
    onAllSectionsChanged = { presenter.setAllLyricSections(it) },
    onSectionIndexChanged = { presenter.setSongDisplaySectionIndex(it) },
    onLineIndexChanged = { presenter.setSongDisplayLineIndex(it) },
)

/** The first output, exactly as its window draws it — cropped out of each capture by [DemoTour]. */
@Composable
private fun Projector(presenter: PresenterManager, appSettings: AppSettings, media: MediaViewModel) {
    val mode by presenter.slideContent
    Box(
        Modifier.padding(start = GAP.dp, top = ((APP_H - PROJ_H) / 2).dp)
            .size(PROJ_W.dp, PROJ_H.dp)
            .background(Color.Black),
    ) {
        // Captions are an overlay, up over whatever else is live, so they are drawn on top of it.
        val shown = listOf(mode) + if (Presenting.STT in presenter.overlays.value && mode != Presenting.STT) {
            listOf(Presenting.STT)
        } else {
            emptyList()
        }
        shown.forEach { layer ->
            PresenterOutputContent(
                screenAssignment = appSettings.projectionSettings.getAssignment(0),
                effectiveMode = layer,
                screenNumber = 1,
                presenterManager = presenter,
                appSettings = appSettings,
                mediaViewModel = media,
                sttManager = demoStt,
                serverUrl = "",
                qaDisplayUrl = "",
                identifyingScreen = false,
                lottieComposition = null,
                clearAnnouncementOnFinish = {},
            )
        }
    }
}

/** A control on screen: how to drive it, and where it is drawn. */
internal class Target(val node: SemanticsNodeInteraction, val bounds: Rect)

/** What names a tour: its file names, the tab it shows, the projector scene's label, its step count. */
internal class TourSetup(
    val name: String,
    val tab: String,
    val liveLabel: String,
    val steps: Int,
    val hasPanel: Boolean = false,
    val heading: Pair<String, String> = "The " to " Tab",
    val schedule: () -> ScheduleActions = { ScheduleActions() },
)

internal class DemoTour(
    setup: TourSetup,
    val ui: ComposeUiTest,
    private val presenter: PresenterManager,
    private val out: File,
    private val changeSettings: ((AppSettings) -> AppSettings) -> Unit,
    private val narrator: DemoNarrator,
) {
    /** What the app's schedule offers, for what a tour adds through a dialog drawn in the panel. */
    val schedule = setup.schedule

    private val name = setup.name
    private val tab = setup.tab
    private val hasPanel = setup.hasPanel
    private val d = DENSITY
    private val appW = APP_W * d
    private val appH = APP_H * d
    private val stage = DemoStage(appW, appH, setup.heading)
    private var frame = 0
    private var stepNumber = 0

    // The segment being played: its frames go to its own folder, or nowhere when CP_DEMO_ONLY skips it.
    private var segmentName = FIRST_SEGMENT
    private var segmentStart = 0
    private var segmentFrame = 0
    private val order = mutableListOf(FIRST_SEGMENT)

    /** The segments this run drew, rather than played through unseen. */
    val recorded: Set<String> get() = order.filter { ONLY == null || it in ONLY }.toSet()
    private var recording = ONLY == null || FIRST_SEGMENT in ONLY
    private var segmentDir = segmentFolder(FIRST_SEGMENT)

    // Closed once: a run that stops at a segment's start has already closed the one before it, and
    // closing it again would overwrite its voice cues with none.
    private var segmentOpen = true

    /** The open dialog's pop-ups are dropdowns, drawn where they open, not alerts centered over it. */
    var menusInPlace = false

    /** The open panel's own size in dp — each dialog is drawn top-left in the panel area at its size. */
    private var panelSize = Size(PANEL_W, PANEL_H)

    private val scene: Scene = capture().let { (app, projector, panel) ->
        Scene(app, projector, Camera.full(appW, appH)).apply {
            this.panel = panel
            header = setup.tab to setup.liveLabel
            steps = setup.steps
            cursor = Pt(appW * 0.55f, appH * 0.6f)
        }
    }

    // ── Finding controls (main window only, never the projector) ──────────

    fun find(matcher: SemanticsMatcher, where: (Rect) -> Boolean = { true }): Target {
        val nodes = ui.onAllNodes(matcher)
        val hit = nodes.fetchSemanticsNodes(atLeastOneRootRequired = false).withIndex()
            .firstOrNull { inApp(it.value) && where(it.value.boundsInWindow) }
            ?: error("nothing on screen matches $matcher")
        return Target(nodes[hit.index], hit.value.boundsInWindow)
    }

    fun dp(value: Float) = value * d

    /** [text] inside the open menu or dropdown — a compose root of its own, listed after the window. */
    fun menuItem(text: String): Target = popupItem(hasText(text))

    /** [matcher] inside the open menu — the last compose root — where the video draws it ([popupShift]). */
    fun popupItem(matcher: SemanticsMatcher): Target {
        val nodes = ui.onAllNodes(matcher)
        val hit = nodes.fetchSemanticsNodes().withIndex().last()
        val layer = ui.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().last()
        return Target(nodes[hit.index], hit.value.boundsInWindow.translate(-popupShift(layer), 0f))
    }

    /**
     * How far left a main-window menu is drawn: one that opens past the window's right edge is moved
     * back inside, as a real window keeps it. Under test the window runs on past the app, into the
     * projector's gap, so the menu is never pushed in by itself.
     */
    private fun popupShift(layer: SemanticsNode): Float {
        if (panelOpen) return 0f
        // The layer spans the whole window; the menu is the card drawn on it.
        val card = cardBounds(layer, appW) ?: return 0f
        return if (card.left < appW && card.right > appW) minOf(card.right - appW, card.left) else 0f
    }

    /** Every match, top to bottom. */
    fun findAll(matcher: SemanticsMatcher, where: (Rect) -> Boolean = { true }): List<Target> {
        val nodes = ui.onAllNodes(matcher)
        return nodes.fetchSemanticsNodes(atLeastOneRootRequired = false).withIndex()
            .filter { inApp(it.value) && where(it.value.boundsInWindow) }
            .sortedBy { it.value.boundsInWindow.top }
            .map { Target(nodes[it.index], it.value.boundsInWindow) }
    }

    fun settle() = ui.settleLive(presenter)

    /**
     * Rests the mouse on [target], as the drawn cursor does, so what shows only under the pointer (a
     * schedule row's buttons) is there in the picture.
     */
    private fun hover(target: Target) {
        if (target.bounds.left >= appW) return
        runCatching { ui.onAllNodes(isRoot())[0].performMouseInput { moveTo(target.bounds.center) } }
        ui.mainClock.advanceTimeBy(HOVER_FADE_MS)
        ui.waitForIdle()
        refresh(0.2)
    }

    /** Rests the mouse on [target] in the panel and holds it there past the tooltip's delay. */
    fun panelHover(target: Target, holdMs: Long = PANEL_HOVER_MS) {
        runCatching { ui.onAllNodes(isRoot())[0].performMouseInput { moveTo(target.bounds.center) } }
        ui.mainClock.advanceTimeBy(holdMs)
        ui.waitForIdle()
        refresh(0.2)
    }

    /** What a live web page puts on the outputs, without a browser: [title] and a picture of it. */
    fun showWebPage(title: String, page: BufferedImage) {
        presenter.setPresentingMode(Presenting.WEBSITE)
        presenter.setWebPageTitle(title)
        presenter.setWebSnapshot(page.toComposeImageBitmap())
        ui.waitForIdle()
    }

    /** Takes the last tooltip down, before what it pointed at changes under it. */
    fun clearNote() {
        scene.focus = null
    }

    /** A tablet's drawing page on the outputs, as `RemoteDrawingShow` puts each one up. */
    fun showDrawing(page: BufferedImage, paper: Color) {
        if (presenter.slideContent.value != Presenting.DRAWING) presenter.setPresentingMode(Presenting.DRAWING)
        presenter.showDrawingFrame(page.toComposeImageBitmap(), paper)
        ui.waitForIdle()
    }

    /** The tablet ended its drawing: the outputs clear, as for Clear Display. */
    fun endDrawing() {
        presenter.requestClearDisplay()
        ui.waitForIdle()
        ui.settleLive(presenter)
    }

    /** True once the selected verses lead with [text] — what Go Live would show first. */
    fun selectionLeads(text: String) =
        presenter.selectedVerses.value.firstOrNull()?.verseText?.contains(text) == true

    /** Changes the app's settings off camera, as the Settings window would, and fades to the result. */
    fun changeSettings(change: (AppSettings) -> AppSettings, settled: () -> Boolean = { true }) {
        changeSettings.invoke(change)
        waitFor("the settings change took effect", condition = settled)
        refresh(0.4)
    }

    /** True when [text] is on screen anywhere, the projector included. */
    fun showing(text: String) = ui.onAllNodes(hasText(text, substring = true))
        .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    /** A click that is not part of the lesson: no pointer, no callout. */
    fun quietClick(target: Target) {
        scene.focus = null
        target.node.performClick()
        ui.waitForIdle()
        refresh(0.2)
    }

    fun text(text: String, inTabArea: Boolean = true) =
        find(hasText(text, substring = true)) { !inTabArea || it.left > TAB_AREA_LEFT * d }

    fun tab(label: String) = find(hasText(label)) { it.top < 60f * d }

    /** The tab's search box: the topmost text field right of the schedule. */
    fun searchField(): Target {
        val nodes = ui.onAllNodes(hasSetTextAction())
        val hit = nodes.fetchSemanticsNodes().withIndex()
            .filter { inApp(it.value) && it.value.boundsInWindow.left > TAB_AREA_LEFT * d }
            .minBy { it.value.boundsInWindow.top }
        return Target(nodes[hit.index], hit.value.boundsInWindow)
    }

    /** The tab's own Go Live: the rightmost enabled one, once whatever it would show has loaded. */
    fun goLiveButton(): Target {
        val live = hasContentDescription("Go Live") and isEnabled()
        waitFor("the tab's Go Live button is enabled") { hasNode(live) { it.left > TAB_AREA_LEFT * d } }
        val nodes = ui.onAllNodes(live)
        val hit = nodes.fetchSemanticsNodes().withIndex().filter { inApp(it.value) }
            .maxBy { it.value.boundsInWindow.left }
        return Target(nodes[hit.index], hit.value.boundsInWindow)
    }

    fun hasNode(matcher: SemanticsMatcher, where: (Rect) -> Boolean = { true }) =
        ui.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false)
            .any { inApp(it) && where(it.boundsInWindow) }

    fun waitFor(what: String, timeoutMs: Long = 15_000L, condition: () -> Boolean) {
        ui.waitUntil(what, timeoutMs) {
            Snapshot.sendApplyNotifications()
            condition()
        }
        ui.waitForIdle()
    }

    private fun inApp(node: SemanticsNode) = node.boundsInWindow.left < APP_W * d

    // ── The storyboard's scenes ───────────────────────────────────────────

    /**
     * 01 Intro, then 02 Establish: the title card, then the whole window with its caption. Without
     * [establish] the card is all, for a tour that never uses the main window.
     */
    fun intro(subtitle: String, establish: Boolean = true) {
        val start = frame
        val talk = narrate("The $tab tab", subtitle)
        repeat(frames(4.0)) { age -> write(stage.intro(tab, subtitle, age)) }
        if (!establish) {
            val card = frames(4.0)
            repeat(frames(maxOf(0.0, talk + 0.35 - 4.0))) { age -> write(stage.intro(tab, subtitle, card + age)) }
            return
        }
        scene.camera = Camera.full(appW, appH).let { full ->
            val c = full.dst.center
            val hw = full.dst.width * 0.47f
            val hh = full.dst.height * 0.47f
            full.copy(dst = Rect(c.x - hw, c.y - hh, c.x + hw, c.y + hh))
        }
        scene.caption = "The main window — schedule, tabs, live preview"
        scene.captionAge = 0
        camTo(Camera.full(appW, appH), 0.6)
        hold(2.4)
        padTo(start, talk)
        scene.caption = null
    }

    /** 06 Outro: the tab's own title again, held for YouTube's end-screen cards. */
    fun outro() {
        val talk = narrate("That's the $tab tab", "")
        repeat(frames(maxOf(4.0, talk + 2.0))) { age -> write(stage.outro(tab, age)) }
    }

    /**
     * One numbered step (04 Feature step): the camera moves in on [target], its outline and tooltip
     * appear, the pointer glides over and clicks, and the frame crossfades to what the click did. A
     * [live] step plays in the projector scene (05) instead, and sends what it did to the screen.
     */
    fun step(
        heading: String,
        sub: String,
        target: Target,
        double: Boolean = false,
        rightButton: Boolean = false,
        keycap: String? = null,
        live: Boolean = false,
        numbered: Boolean = true,
        zoom: Float = 1.5f,
        deferPad: Boolean = false,
        aim: Pt = target.bounds.center.let { Pt(it.x, it.y) },
        action: () -> Unit = {
            if (double) target.node.performTouchInput { doubleClick() } else target.node.performClick()
        },
    ) {
        // No tooltip shows a number; a numbered step only moves the progress dashes on.
        if (numbered) ++stepNumber
        scene.step = stepNumber
        val start = frame
        val talk = narrate(heading, sub)
        hover(target)
        scene.focus = null
        scene.caption = null
        camTo(if (live) Camera.projector(appW, appH) else Camera.zoom(target.bounds, zoom, appW, appH))
        scene.focus = Focus(target.bounds, null, if (numbered) heading else tabTitle(heading), sub, compact = live)
        scene.focusAge = 0
        scene.keycap = keycap
        scene.pointerTag = when {
            rightButton -> "Right-click"
            double -> "Double-click"
            else -> null
        }
        glide(aim)
        hold(0.4)
        click()
        if (double) click()
        action()
        // The drawn pointer is the one the viewer follows; the real one leaves, so no tooltip lingers.
        runCatching { ui.onAllNodes(isRoot())[0].performMouseInput { exit() } }
        ui.waitForIdle()
        // A click can scroll its list; the outline follows the control rather than where it was.
        val moved = runCatching { target.node.fetchSemanticsNode().boundsInWindow }.getOrNull()
        // Only a scroll (same column, same size): a control whose label changed now names another one.
        val focus = scene.focus
        if (moved != null && focus != null && sameColumn(moved, target.bounds)) {
            scene.focus = Focus(moved, focus.step, focus.title, focus.body, focus.compact)
        }
        refresh(0.3, live)
        hold(0.35)
        scene.keycap = null
        scene.pointerTag = null
        if (deferPad) spoken = start to talk else padTo(start, talk)
    }

    private fun sameColumn(a: Rect, b: Rect) = abs(a.left - b.left) < 2f && abs(a.width - b.width) < 2f

    /** 03 Tab select: a 2× zoom on the tab bar; clicked again off camera until it really is open. */
    fun openTab(label: String, sub: String) {
        val target = tab(label)
        step("Open the $label tab", sub, target, numbered = false, zoom = 2f) {
            repeat(5) {
                if (hasNode(hasText(label) and isSelected()) { it.top < 60f * d }) return@step
                target.node.performClick()
                ui.waitForIdle()
            }
        }
    }

    /** A right-click on [target]: opens its menu. */
    fun rightClick(heading: String, sub: String, target: Target) =
        step(heading, sub, target, rightButton = true) {
            target.node.performMouseInput { rightClick() }
        }

    /** A click with Shift held. */
    fun shiftClick(heading: String, sub: String, target: Target) =
        step(heading, sub, target, keycap = "Shift") {
            target.node.performKeyInput { keyDown(Key.ShiftLeft) }
            target.node.performClick()
            target.node.performKeyInput { keyUp(Key.ShiftLeft) }
        }

    /** A step that presses [key] — drawn as a keycap beside [area] — and fades to what it did. */
    fun press(
        heading: String,
        sub: String,
        area: Target,
        key: Key,
        label: String,
        live: Boolean = false,
        after: () -> Unit = {},
    ) {
        ++stepNumber
        scene.step = stepNumber
        val start = frame
        val talk = narrate(heading, sub)
        scene.focus = null
        camTo(Camera.zoom(area.bounds, 1.5f, appW, appH))
        scene.focus = Focus(area.bounds, null, heading, sub, compact = false)
        scene.focusAge = 0
        scene.keycap = label
        hold(1.4)
        ui.onAllNodes(isRoot())[0].performKeyInput { pressKey(key) }
        ui.waitForIdle()
        after()
        if (live) awaitProjectorChange()
        refresh(0.3)
        hold(0.6)
        scene.keycap = null
        padTo(start, talk)
    }

    /** A step that clicks into [field] and types [text] a letter at a time, then optionally Enter. */
    fun type(heading: String, sub: String, field: Target, text: String, enter: Boolean = false) {
        step(heading, sub, field, deferPad = true, aim = Pt(field.bounds.left + 120f * d, field.bounds.center.y))
        for (i in 1..text.length) {
            fieldAt(field.bounds).performTextReplacement(text.take(i))
            ui.waitForIdle()
            capture().let { (app, projector) ->
                scene.app = app
                scene.projector = projector
            }
            hold(if (text.length > 20) 0.05 else 0.1)
        }
        hold(0.5)
        spoken?.let { (start, talk) -> padTo(start, talk) }
        spoken = null
        if (enter) {
            scene.keycap = "Enter ⏎"
            hold(0.7)
            fieldAt(field.bounds).performKeyInput { pressKey(Key.Enter) }
            ui.waitForIdle()
            scene.keycap = null
            refresh(0.3)
        }
    }

    /** The text field drawn where [bounds] is: found afresh, since a field can be rebuilt as it is typed in. */
    private fun fieldAt(bounds: Rect): SemanticsNodeInteraction {
        val nodes = ui.onAllNodes(hasSetTextAction())
        val hit = nodes.fetchSemanticsNodes().withIndex()
            .firstOrNull { it.value.boundsInWindow.contains(bounds.center) } ?: error("no text field at $bounds")
        return nodes[hit.index]
    }

    /** Scrolls [target] into view off camera, so the next step can point at it. */
    fun reveal(target: () -> Target): Target {
        scene.focus = null
        target().node.performScrollTo()
        ui.waitForIdle()
        refresh(0.25)
        return target()
    }

    /** Scrolls the list that shows [visible] until [wanted] is in it, off camera. */
    fun scrollList(visible: String, wanted: SemanticsMatcher, where: (Rect) -> Boolean = { true }): Target {
        scene.focus = null
        val lists = ui.onAllNodes(hasScrollAction() and hasAnyDescendant(hasText(visible)))
        val narrowest = lists.fetchSemanticsNodes().withIndex().filter { inApp(it.value) }
            .minBy { it.value.boundsInWindow.width }
        lists[narrowest.index].performScrollToNode(wanted)
        ui.waitForIdle()
        refresh(0.25)
        return find(wanted, where)
    }

    fun goLive(target: Target = goLiveButton(), sub: String = "Sends it to the projector") =
        step("Click Go Live", sub, target, live = true) {
            target.node.performClick()
            ui.waitForIdle()
            ui.settleLive(presenter)
            holdLowerThirdOnScreen()
        }

    /**
     * A designed lower third animates out at its end, so its last frame (where the screenshot suites
     * hold it) is empty; the video holds it part way through instead, with the banner fully in.
     */
    private fun holdLowerThirdOnScreen() {
        if (presenter.slideContent.value != Presenting.LOWER_THIRD) return
        val count = presenter.lottieFrameCount.value ?: return
        val shown = (count * LOWER_THIRD_HOLD).toInt()
        presenter.setLottieCurrentFrameIndex(shown)
        ui.waitForIdle()
        if (!blank(capture().second)) return
        // The projector's own frames, rendered at its size, can lag far behind; a still of the banner,
        // rendered here the way the output screenshots do, stands in on the projector until it clears.
        projectorStill = lowerThirdStill(presenter.lottieJsonContent.value)
    }

    /** Shown on the projector instead of its capture while set — a lower third's still frame. */
    private var projectorStill: BufferedImage? = null

    private fun lowerThirdStill(json: String): BufferedImage? = runCatching {
        val w = (PROJ_W * d).toInt()
        val h = (PROJ_H * d).toInt()
        val argb = runBlocking {
            LowerThirdOffscreenRenderer(w, h).withSession(json, initialProgress = LOWER_THIRD_HOLD) { renderFrame ->
                var pixels = renderFrame(LOWER_THIRD_HOLD)
                var pumped = 1
                while (pixels.none { (it ushr 24) and 0xFF > 8 } && pumped++ < STILL_FRAMES) {
                    delay(STILL_FRAME_MS)
                    pixels = renderFrame(LOWER_THIRD_HOLD)
                }
                pixels.copyOf()
            }
        }
        BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply {
            val g = createGraphics()
            g.color = java.awt.Color.BLACK
            g.fillRect(0, 0, w, h)
            g.drawImage(
                BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, w, h, argb, 0, w) },
                0,
                0,
                null,
            )
            g.dispose()
        }
    }.getOrNull()

    /** 05: the operator and the projector side by side, a caption saying what the audience sees. */
    fun showLive(heading: String = "It's live!", sub: String) {
        val talk = narrate(heading, sub)
        scene.focus = null
        camTo(Camera.projector(appW, appH))
        // The first live moment, unannotated, for the video's thumbnail.
        File(out, "thumb-app.png").takeUnless { it.exists() }?.let {
            ImageIO.write(scene.app, "png", it)
            ImageIO.write(scene.projector, "png", File(out, "thumb-projector.png"))
        }
        scene.caption = sub
        scene.captionAge = 0
        hold(maxOf(2.2, talk + 0.4))
        scene.caption = null
    }

    /**
     * One spoken line that names several controls: the pointer and the outline move to each of [stops]
     * in turn, each held for its share of the line, so whatever is being said is what is pointed at.
     */
    fun tour(vararg stops: Triple<String, String, Target>, click: Boolean = false) {
        val start = frame
        val (heading, sub, _) = stops.first()
        val talk = narrate(heading, sub)
        val share = maxOf(1.6, (talk + 0.3) / stops.size)
        stops.forEach { (title, body, target) ->
            val begun = frame
            if (click) {
                // Each stop opened as it is named, so the viewer sees what it is.
                target.node.performClick()
                ui.waitForIdle()
                refresh(0.3)
            }
            scene.focus = null
            camTo(Camera.zoom(target.bounds, 1.5f, appW, appH))
            scene.focus = Focus(target.bounds, null, title, body, compact = false)
            scene.focusAge = 0
            glide(Pt(target.bounds.right - 20f * d, target.bounds.center.y))
            val left = share - (frame - begun) / FPS.toDouble()
            if (left > 0) hold(left)
        }
        padTo(start, talk)
    }

    /**
     * A spoken line with nothing on screen to point at: the view stays where it is, nothing is
     * outlined, and only the caption changes.
     */
    fun caption(heading: String, sub: String) {
        val start = frame
        val talk = narrate(heading, sub)
        scene.focus = null
        // With a window open the app behind it stays put; zooming it out would only stir the backdrop.
        if (!panelOpen) camTo(Camera.full(appW, appH))
        scene.caption = "$heading — $sub"
        scene.captionAge = 0
        hold(maxOf(2.0, talk + 0.3))
        padTo(start, talk)
        scene.caption = null
    }

    /**
     * A tooltip on [target] while [body] runs, its line spoken over whatever [body] does -- live text
     * arriving, say -- and held until the line is done. [body] moves time on with [pause].
     */
    fun noteWhile(heading: String, sub: String, target: Target, body: DemoTour.() -> Unit) {
        val start = frame
        val talk = narrate(heading, sub)
        scene.focus = null
        camTo(Camera.zoom(target.bounds, 1.5f, appW, appH))
        scene.focus = Focus(target.bounds, null, heading, sub, compact = false)
        scene.focusAge = 0
        body()
        padTo(start, talk)
    }

    /**
     * A caption while [body] runs, as [noteWhile]: over the whole window, or with [projector] on the
     * projector, large, for what [body] puts on air.
     */
    fun captionWhile(heading: String, sub: String, projector: Boolean = false, body: DemoTour.() -> Unit) {
        val start = frame
        val talk = narrate(heading, sub)
        scene.focus = null
        if (projector) camTo(Camera.projector(appW, appH)) else if (!panelOpen) camTo(Camera.full(appW, appH))
        scene.caption = "$heading — $sub"
        scene.captionAge = 0
        body()
        padTo(start, talk)
        scene.caption = null
    }

    /** A tooltip with no click, on [target]. */
    fun note(heading: String, sub: String, target: Target, seconds: Double = 2.4) {
        val start = frame
        val talk = narrate(heading, sub)
        hover(target)
        scene.focus = null
        camTo(Camera.zoom(target.bounds, 1.5f, appW, appH))
        scene.focus = Focus(target.bounds, null, heading, sub, compact = false)
        scene.focusAge = 0
        glide(Pt(target.bounds.right - 20f * d, target.bounds.center.y))
        hold(maxOf(0.5, seconds - 1.2))
        padTo(start, talk)
    }

    // ── A dialog, as a floating window ────────────────────────────────────

    /** A control inside the tour's panel (the dialog rendered beside the projector). */
    fun panelItem(matcher: SemanticsMatcher): Target = panelItems(matcher).firstOrNull() ?: error(
        "nothing in the panel matches $matcher; it shows: " + ui.onAllNodes(hasText("", substring = true))
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .filter { it.boundsInWindow.left >= CANVAS_W * d }
            .joinToString(" | ") { node ->
                val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("")
                "$text@${node.boundsInWindow.top.toInt()}"
            },
    )

    /** Every control in the panel matching [matcher], top to bottom. */
    fun panelItems(matcher: SemanticsMatcher): List<Target> {
        val nodes = ui.onAllNodes(matcher)
        return nodes.fetchSemanticsNodes().withIndex()
            .filter { it.value.boundsInWindow.left >= CANVAS_W * d }
            .sortedBy { it.value.boundsInWindow.top }
            .map { Target(nodes[it.index], it.value.boundsInWindow) }
    }

    /** Scrolls the panel until [target] is in view, off camera, and returns it where it now is. */
    fun panelReveal(matcher: SemanticsMatcher): Target {
        scene.focus = null
        // Below the dialog's fold a control is not in the tree at all, so the dialog is scrolled to it.
        repeat(PANEL_SCROLL_TRIES) {
            if (panelItems(matcher).isNotEmpty()) return@repeat
            panelItems(hasScrollAction()).firstOrNull()?.node
                ?.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, PANEL_SCROLL_PX * d) }
            ui.waitForIdle()
        }
        runCatching { panelItem(matcher).node.performScrollTo() }
        ui.waitForIdle()
        refresh(0.25)
        return panelItem(matcher)
    }

    /**
     * Holds a dialog's looping preview on one frame: under test an endless animation never advances,
     * so a tap [fraction] of the way along its timeline (right of [play], up to [end]) pauses it there
     * and it draws that frame directly.
     */
    fun panelScrub(play: Target, end: Target, fraction: Float) {
        val x = play.bounds.right + (end.bounds.left - play.bounds.right) * fraction
        ui.onAllNodes(isRoot())[0].performTouchInput { click(Offset(x, play.bounds.center.y)) }
        ui.waitForIdle()
        refresh(0.2)
    }

    /** A tooltip on a field in the open panel, which is then filled with [text]. */
    fun panelEdit(heading: String, sub: String, target: Target, text: String) {
        val start = frame
        val talk = narrate(heading, sub)
        scene.focus = Focus(panelToFrame(target.bounds), null, heading, sub, compact = false, onFrame = true)
        scene.focusAge = 0
        hold(1.0)
        target.node.performTextReplacement(text)
        ui.waitForIdle()
        giveKeyboardBack()
        refresh(0.3)
        hold(0.4)
        padTo(start, talk)
    }

    /**
     * A click or keystroke in the panel takes the keyboard from the main window, which says so in a
     * red bar across it -- a recording's artifact, since the panel stands in for a separate window.
     * The bar is pressed, as it asks, without moving the callout.
     */
    fun giveKeyboardBack() {
        val bar = hasText("Keyboard focus lost", substring = true)
        if (!hasNode(bar)) return
        runCatching { find(bar).node.performClick() }
        ui.waitForIdle()
    }

    /** Opens the panel as a window titled [title], [width]×[height] dp, sliding in over the dimmed app. */
    fun openPanel(title: String, width: Float, height: Float) {
        panelSize = Size(width, height)
        panelOpen = true
        scene.focus = null
        scene.panelTitle = title
        refresh(0.1)
        savedCursor = scene.cursor
        scene.cursor = null
        val n = frames(0.45)
        for (i in 1..n) {
            scene.panelShown = ease(i / n.toFloat())
            emit()
        }
    }

    fun closePanel() {
        panelOpen = false
        scene.focus = null
        val n = frames(0.35)
        for (i in n - 1 downTo 0) {
            scene.panelShown = ease(i / n.toFloat())
            emit()
        }
        scene.cursor = savedCursor
        // A click inside the dialog took the keyboard from the tab; the banner it raises is not the lesson.
        if (hasNode(hasText("Keyboard focus lost", substring = true))) {
            quietClick(find(hasText("Keyboard focus lost", substring = true)))
        }
    }

    /** A tooltip on a control in the open panel; with [click], the control is pressed too. */
    fun panelNote(heading: String, sub: String, target: Target, click: Boolean = false, numbered: Boolean = false) {
        // No tooltip shows a number; a numbered one only moves the progress dashes on.
        if (numbered) ++stepNumber
        scene.step = stepNumber
        val start = frame
        val talk = narrate(heading, sub)
        scene.focus = Focus(panelToFrame(target.bounds), null, heading, sub, compact = false, onFrame = true)
        scene.focusAge = 0
        hold(1.2)
        if (click) {
            target.node.performClick()
            ui.waitForIdle()
            giveKeyboardBack()
            refresh(0.3)
        }
        hold(0.4)
        padTo(start, talk)
    }

    /**
     * Lets an open dialog catch up: a generator parses its preview off the UI thread (real time) and
     * then animates it (the test clock), so both are given time — this is a recording, not a test.
     */
    private fun settlePanel() {
        repeat(PANEL_TICK_MS.toInt() / PANEL_STEP_MS) {
            Thread.sleep(PANEL_STEP_MS.toLong())
            ui.mainClock.advanceTimeBy(PANEL_STEP_MS.toLong())
            ui.waitForIdle()
        }
    }

    private var savedCursor: Pt? = null
    private var panelOpen = false

    private fun panelToFrame(r: Rect): Rect {
        val content = panelContent(panelSize.width * d, panelSize.height * d)
        val k = content.width / (panelSize.width * d)
        val top = (APP_H - PANEL_H) / 2 * d
        return Rect(
            content.left + (r.left - CANVAS_W * d) * k,
            content.top + (r.top - top) * k,
            content.left + (r.right - CANVAS_W * d) * k,
            content.top + (r.bottom - top) * k,
        )
    }

    /**
     * [seconds] of the window as it moves: the clock is stepped one video frame at a time and every
     * frame captured, so an animation (Wick's lamp, a spinner) plays in the video rather than standing
     * still. The clock is handed back as it was.
     */
    fun film(seconds: Double) {
        val auto = ui.mainClock.autoAdvance
        ui.mainClock.autoAdvance = false
        try {
            repeat(frames(seconds)) {
                ui.mainClock.advanceTimeBy(FRAME_MS)
                val (app, projector, panel) = capture()
                scene.app = app
                scene.projector = projector
                scene.panel = panel
                emit()
            }
        } finally {
            ui.mainClock.autoAdvance = auto
        }
    }

    fun pause(seconds: Double) {
        refresh(0.2)
        hold(seconds)
    }

    // ── Segments ──────────────────────────────────────────────────────────

    /**
     * Starts the segment [name]: what follows, up to the next one, is recorded on its own and can be
     * re-recorded alone with `CP_DEMO_ONLY`. Ends the run once every segment asked for is done.
     */
    fun segment(name: String) {
        finishSegment()
        if (ONLY != null && ONLY.all { it in order }) throw LengthReached()
        segmentName = name
        order += name
        recording = ONLY == null || name in ONLY
        segmentStart = frame
        segmentFrame = 0
        segmentDir = segmentFolder(name)
        segmentOpen = true
    }

    /** Writes the segment's voice cues beside its frames, and the order of every segment so far. */
    fun finishSegment() {
        if (!segmentOpen) return
        segmentOpen = false
        val cues = narrator.drainCues()
        val spoken = spokenLines.toList().also { spokenLines.clear() }
        if (!recording) return
        val lines = cues.joinToString("") { (at, wav) -> "${at - segmentStart}\t${wav.path}\n" }
        File(segmentDir, "cues.txt").writeText(lines)
        // Which script line starts where, for a dub in another language to be laid against.
        val keys = spoken.joinToString("") { (at, key) -> "${at - segmentStart}\t$key\n" }
        File(segmentDir, "lines.txt").writeText(keys)
        // A CP_DEMO_ONLY run stops early: its order is a prefix of the whole one, which it keeps.
        val list = File(out, "segments.txt")
        val known = if (list.isFile) list.readLines().filter { it.isNotBlank() } else emptyList()
        if (ONLY == null || known.take(order.size) != order) list.writeText(order.joinToString("\n"))
    }

    private fun segmentFolder(name: String) = File(out, "seg-$name").apply {
        if (recording) {
            deleteRecursively()
            mkdirs()
        }
    }

    // ── Narration ─────────────────────────────────────────────────────────

    /** The spoken script, `key = line`, from `demo-narration/<tour>.txt` in the test resources. */
    private val script: Map<String, String> = javaClass.getResource("/demo-narration/$name.txt")?.readText()
        ?.lines().orEmpty()
        .filter { it.isNotBlank() && !it.startsWith("#") && "=" in it }
        .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }

    /** What the narrator says over the next step, in place of reading its callout. */
    private var nextLine: String? = null
    private var nextKey: String? = null

    /** Each script line spoken in this segment, by the frame it starts on: what a dub is laid against. */
    private val spokenLines = mutableListOf<Pair<Int, String>>()

    /** A typing step's line, padded once the typing is done rather than before it starts. */
    private var spoken: Pair<Int, Double>? = null

    /** Says the script's [key] line over the next step — full sentences, where the callout is a few words. */
    fun say(key: String) {
        nextLine = script[key] ?: error("demo-narration/$name.txt has no line \"$key\"")
        nextKey = key
    }

    /** Says the line queued by [say], or the callout itself; returns its length in seconds. */
    private fun narrate(heading: String, sub: String): Double {
        nextLine?.let {
            nextLine = null
            nextKey?.let { key -> spokenLines += frame to key }
            nextKey = null
            return narrator.say(it, frame)
        }
        val sentence = heading.trim().let { if (it.last() in ".!?…") it else "$it." }
        return narrator.say(if (sub.isBlank()) sentence else "$sentence $sub", frame)
    }

    /** Holds until the line that started at [start] has been said, with a breath after. */
    private fun padTo(start: Int, talk: Double) {
        val missing = ((talk + 0.35) * FPS).toInt() - (frame - start)
        if (missing > 0) hold(missing / FPS.toDouble())
    }

    // ── Timeline ──────────────────────────────────────────────────────────

    private fun frames(seconds: Double) = (seconds * FPS).toInt().coerceAtLeast(1)

    private fun hold(seconds: Double) {
        repeat(frames(seconds)) { emit() }
    }

    /** Moves the camera (800ms, eased) unless it is already there. */
    private fun camTo(to: Camera, seconds: Double = 0.8) {
        val from = scene.camera
        if (from.near(to)) {
            scene.camera = to
            return
        }
        val n = frames(seconds)
        for (i in 1..n) {
            scene.camera = from.lerp(to, ease(i / n.toFloat()))
            emit()
        }
    }

    /** The pointer's glide: a gentle curve, eased, 600ms. */
    private fun glide(to: Pt, seconds: Double = 0.6) {
        val from = scene.cursor ?: to
        val len = hypot(to.x - from.x, to.y - from.y)
        if (len < 2f) return
        val bend = Pt((from.x + to.x) / 2 + (to.y - from.y) * 0.12f, (from.y + to.y) / 2 - (to.x - from.x) * 0.12f)
        val n = frames(seconds)
        for (i in 1..n) {
            val t = ease(i / n.toFloat())
            val u = 1 - t
            scene.cursor = Pt(
                u * u * from.x + 2 * u * t * bend.x + t * t * to.x,
                u * u * from.y + 2 * u * t * bend.y + t * t * to.y,
            )
            emit()
        }
    }

    /** A click: the pointer dips to 0.9 and a 40px ring ripples out. */
    private fun click() {
        val n = frames(0.4)
        for (i in 0 until n) {
            scene.pressed = i < n / 3
            scene.ripple = i / n.toFloat()
            emit()
        }
        scene.pressed = false
        scene.ripple = null
    }

    /** Takes a fresh capture and crossfades to it; a [live] change also draws the arrow and pulses LIVE. */
    private fun refresh(seconds: Double, live: Boolean = false) {
        if (live) awaitProjectorChange()
        // A dialog's own animations (a generator's preview) only move when the clock does.
        if (panelOpen) settlePanel()
        val (app, projector, panel) = capture()
        scene.panel = panel
        scene.appBefore = scene.app
        scene.app = app
        scene.projectorBefore = scene.projector
        scene.projector = projector
        if (live) {
            scene.live = true
            scene.liveAge = 0
            scene.arrow = 0f
        }
        val n = maxOf(frames(seconds), if (live) frames(0.4) else 0)
        val fade = frames(if (live) 0.3 else seconds)
        for (i in 1..n) {
            scene.appFade = ease(minOf(1f, i / fade.toFloat()))
            scene.projectorFade = scene.appFade
            if (live) scene.arrow = minOf(1f, i / frames(0.4).toFloat())
            emit()
        }
        scene.appBefore = null
        scene.projectorBefore = null
        scene.appFade = 1f
        scene.projectorFade = 1f
    }

    private fun emit() {
        if (recording) write(stage.render(scene))
        scene.focusAge++
        scene.captionAge++
        scene.liveAge++
    }

    private fun write(img: BufferedImage) {
        if (MAX_FRAMES != null && frame >= MAX_FRAMES) throw LengthReached()
        ImageIO.write(img, "png", File(segmentDir, "f%05d.png".format(segmentFrame++)))
        frame++
    }

    /**
     * Waits (up to 3s) for the projector to show something new: a picture or slide is decoded off the
     * UI thread, so the frame after Go Live can still be the old one. Nothing changing is not a failure.
     */
    private fun awaitProjectorChange() {
        val before = scene.projector
        runCatching {
            ui.waitUntil("the projector shows the new content", 3_000L) {
                Snapshot.sendApplyNotifications()
                capture().second.let { !sameImage(it, before) && !blank(it) }
            }
        }
        ui.waitForIdle()
    }

    /** Nearly all black: a picture still decoding, not a picture. */
    private fun blank(img: BufferedImage): Boolean {
        var lit = 0
        var seen = 0
        val step = maxOf(1, img.width / 80)
        for (y in 0 until img.height step step) for (x in 0 until img.width step step) {
            val rgb = img.getRGB(x, y)
            if (((rgb shr 16) and 0xFF) + ((rgb shr 8) and 0xFF) + (rgb and 0xFF) > 120) lit++
            seen++
        }
        return lit * 200 < seen
    }

    private fun sameImage(a: BufferedImage, b: BufferedImage): Boolean {
        if (a.width != b.width || a.height != b.height) return false
        val step = maxOf(1, a.width / 64)
        for (y in 0 until a.height step step) for (x in 0 until a.width step step) {
            if (a.getRGB(x, y) != b.getRGB(x, y)) return false
        }
        return true
    }

    /** The app's window and the projector's picture, cut from one capture of both (and any open popup). */
    private fun capture(): Triple<BufferedImage, BufferedImage, BufferedImage?> {
        // Hold-live is a deliberate operator choice; a stray modifier key in the harness must not leave it on.
        if (presenter.bibleHold.value) {
            presenter.setBibleHold(false)
            ui.waitForIdle()
        }
        val roots = ui.onAllNodes(isRoot())
        val nodes = roots.fetchSemanticsNodes()
        val base = roots[0].captureToImage().toAwtImage()
        val img = BufferedImage(base.width, base.height, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.drawImage(base, 0, 0, null)
        val panelArea = panelArea()
        val unmerged = ui.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        for (i in 1 until nodes.size) {
            val at = nodes[i].boundsInWindow
            // A pop-up layer spans the whole window, backdrop and all; only the card on it is drawn —
            // a dropdown where it opened, an alert over the dialog that raised it.
            val layerWide = panelOpen && at.width > panelArea.width * 1.2f
            // The unmerged tree: a clickable backdrop merges the card under it out of the merged one.
            val card = if (layerWide) cardBounds(unmerged.getOrElse(i) { nodes[i] }, panelArea.width) else null
            if (card != null) {
                val shift = if (menusInPlace) Pt(at.left, at.top) else dialogPopupOrigin(at, panelArea)
                val layer = roots[i].captureToImage().toAwtImage()
                val x0 = (card.left - at.left).toInt().coerceIn(0, layer.width - 1)
                val y0 = (card.top - at.top).toInt().coerceIn(0, layer.height - 1)
                val w = card.width.toInt().coerceAtMost(layer.width - x0)
                val cut = layer.getSubimage(x0, y0, w, card.height.toInt().coerceAtMost(layer.height - y0))
                g.drawImage(cut, (shift.x + x0).toInt(), (shift.y + y0).toInt(), null)
                continue
            }
            // A pop-up the open dialog raised (an alert is centered on the whole window) is drawn
            // over that dialog instead, where the viewer is looking.
            val to = if (relocated(at, panelArea)) {
                dialogPopupOrigin(at, panelArea)
            } else {
                Pt(at.left - popupShift(unmerged.getOrElse(i) { nodes[i] }), at.top)
            }
            g.drawImage(roots[i].captureToImage().toAwtImage(), to.x.toInt(), to.y.toInt(), null)
        }
        g.dispose()
        val app = img.getSubimage(0, 0, appW.toInt(), appH.toInt())
        val projector = img.getSubimage(
            ((APP_W + GAP) * d).toInt(),
            ((APP_H - PROJ_H) / 2 * d).toInt(),
            (PROJ_W * d).toInt(),
            (PROJ_H * d).toInt(),
        )
        val panel = if (!hasPanel) {
            null
        } else {
            img.getSubimage(
                (CANVAS_W * d).toInt(),
                ((APP_H - PANEL_H) / 2 * d).toInt(),
                (panelSize.width * d).toInt(),
                (panelSize.height * d).toInt(),
            )
        }
        if (presenter.slideContent.value != Presenting.LOWER_THIRD) projectorStill = null
        return Triple(app, projectorStill ?: projector, panel)
    }

    /** Where the open dialog sits in the window, in pixels. */
    private fun panelArea() = Rect(
        CANVAS_W * d,
        (APP_H - PANEL_H) / 2 * d,
        CANVAS_W * d + panelSize.width * d,
        (APP_H - PANEL_H) / 2 * d + panelSize.height * d,
    )

    /** An alert the dialog raised: centered on the whole window, so not already inside the dialog. */
    private fun relocated(popup: Rect, dialog: Rect) = panelOpen && popup.center.x > appW &&
        !(popup.left >= dialog.left - 1f && popup.right <= dialog.right + 1f)

    /** A pop-up of [size] drawn centered over the open dialog. */
    private fun dialogPopupOrigin(popup: Rect, dialog: Rect) =
        Pt(dialog.center.x - popup.width / 2, dialog.center.y - popup.height / 2)

    /** A control inside a pop-up the open dialog raised, where it is drawn (over the dialog). */
    fun dialogPopupItem(
        matcher: SemanticsMatcher,
        topmost: Boolean = false,
        below: Float = Float.NEGATIVE_INFINITY,
    ): Target {
        val roots = ui.onAllNodes(isRoot()).fetchSemanticsNodes().drop(1)
        val nodes = ui.onAllNodes(matcher)
        val all = nodes.fetchSemanticsNodes().withIndex().filter { it.value.boundsInWindow.top > below }
        // Topmost for a tab, whose label the open tab's own content can repeat further down; [below]
        // keeps the match under a control of the sheet, away from the window behind it.
        val hit = if (topmost) all.minBy { it.value.boundsInWindow.top } else all.last()
        val b = hit.value.boundsInWindow
        val popup = roots.firstOrNull { it.boundsInWindow.contains(b.center) }?.boundsInWindow
            ?: return Target(nodes[hit.index], b)
        if (!relocated(popup, panelArea())) return Target(nodes[hit.index], b)
        val origin = dialogPopupOrigin(popup, panelArea())
        val dx = origin.x - popup.left
        val dy = origin.y - popup.top
        return Target(nodes[hit.index], Rect(b.left + dx, b.top + dy, b.right + dx, b.bottom + dy))
    }

    /** The tab-select tooltip is titled with the tab's own name, as in the storyboard. */
    private fun tabTitle(heading: String) = heading.removePrefix("Open the ").removeSuffix(" tab")
}

internal data class Pt(val x: Float, val y: Float)

/** The union of what a pop-up layer shows narrower than [maxWidth]: its card, without the backdrop. */
private fun cardBounds(layer: SemanticsNode, maxWidth: Float): Rect? {
    var card: Rect? = null
    fun walk(n: SemanticsNode) {
        val b = n.boundsInWindow
        if (b.width !in 1f..maxWidth) {
            n.children.forEach(::walk)
            return
        }
        card = card?.let {
            Rect(min(it.left, b.left), min(it.top, b.top), max(it.right, b.right), max(it.bottom, b.bottom))
        } ?: b
    }
    layer.children.forEach(::walk)
    return card
}

private const val HOVER_FADE_MS = 400L

/** The calendar's next automatic load, as a tour wants the Schedule tab to announce it; none by default. */
internal val demoUpcomingLoad = androidx.compose.runtime.mutableStateOf<UpcomingLoad?>(null)

/** What a video's name ends in: a tour that failed, or one cut short as a preview. */
private fun videoSuffix(failure: Throwable?): String = when {
    failure != null -> "-failed"
    MAX_FRAMES == null -> ""
    else -> "-preview"
}
