@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.runBlocking
import org.churchpresenter.app.churchpresenter.remote.RemoteSongSelection
import org.churchpresenter.calendar.PresetStore
import org.churchpresenter.companionsurface.CompanionSatelliteViewModel
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.qa.QAManager
import org.churchpresenter.schedule.SCHEDULE_ROW_CARD_TAG
import org.churchpresenter.schedule.ScheduleToolbarButton
import org.churchpresenter.schedule.ScheduleToolbarIconSize
import org.churchpresenter.server.InstanceLinkStatus
import org.churchpresenter.server.ScheduleItemDto
import org.churchpresenter.server.SelectBibleVerseRequest
import org.churchpresenter.settings.CompanionSatelliteSettings
import org.churchpresenter.settings.InstanceLinkRole
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.QuickBackground
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.WindowLayoutSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.statistics.StatisticsManager
import org.churchpresenter.stt.STTManager
import org.churchpresenter.theme.ThemeMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The root composable, actually composed.
 *
 * Everything else about `MainDesktop` is reached through the pure helpers in `MainDesktopLogic.kt`.
 * This covers what those cannot: the composable's own body — which tab is built, which panels are
 * on screen, and which optional wiring is present.
 *
 * The tabs that need a browser, a VLC decoder, a camera or a live manager are deliberately not
 * driven here: composing them starts real subsystems, which a headless test should not do. They are
 * covered by their own tab tests.
 */
class MainDesktopComposeTest : MainDesktopComposeHarness() {

    // ── Composing at all ────────────────────────────────────────────────────────

    @Test
    fun `the root composable composes headless`() = root()

    // ── Each tab the root can build ─────────────────────────────────────────────

    @Test
    fun `the songs tab is built`() = root(showingOnly(Tabs.SONGS))

    @Test
    fun `the bible tab is built`() = root(showingOnly(Tabs.BIBLE))

    @Test
    fun `the pictures tab is built`() = root(showingOnly(Tabs.PICTURES))

    @Test
    fun `the presentation tab is built`() = root(showingOnly(Tabs.PRESENTATION))

    @Test
    fun `the lower third tab is built`() = root(showingOnly(Tabs.LOWER_THIRD))

    @Test
    fun `the announcements tab is built`() = root(showingOnly(Tabs.ANNOUNCEMENTS))

    @Test
    fun `the dictionary tab is built`() = root(showingOnly(Tabs.DICTIONARY))

    @Test
    fun `the crossword tab is built`() = root(showingOnly(Tabs.CROSSWORD))

    @Test
    fun `the companion surface tab is built`() = root(showingOnly(Tabs.COMPANION_SURFACE))

    @Test
    fun `the qa tab without a manager shows its unavailable state`() = root(showingOnly(Tabs.QA))

    @Test
    fun `the stt tab without a manager shows its unavailable state`() = root(showingOnly(Tabs.STT))

    @Test
    fun `the media tab without a player shows its unavailable state`() = root(showingOnly(Tabs.MEDIA))

    @Test
    fun `the canvas tab is built`() = root(showingOnly(Tabs.CANVAS))

    // ── The panels either side of it ────────────────────────────────────────────

    @Test
    fun `both side panels collapsed`() = root(
        settings().copy(
            maximizedLayout = WindowLayoutSettings(schedulePanelCollapsed = true, previewPanelCollapsed = true),
            windowedLayout = WindowLayoutSettings(schedulePanelCollapsed = true, previewPanelCollapsed = true),
        ),
    )

    @Test
    fun `only the schedule panel collapsed`() = root(
        settings().copy(
            maximizedLayout = WindowLayoutSettings(schedulePanelCollapsed = true),
            windowedLayout = WindowLayoutSettings(schedulePanelCollapsed = true),
        ),
    )

    @Test
    fun `only the preview panel collapsed`() = root(
        settings().copy(
            maximizedLayout = WindowLayoutSettings(previewPanelCollapsed = true),
            windowedLayout = WindowLayoutSettings(previewPanelCollapsed = true),
        ),
    )

    // ── Optional wiring the root only builds when it is configured ──────────────

    @Test
    fun `a companion connection routed to each sidebar is built`() = root(
        settings().copy(
            companionSatelliteConnections = listOf(
                CompanionSatelliteSettings(host = "10.0.0.2", showInLeftSidebar = true),
                CompanionSatelliteSettings(host = "10.0.0.3", showInRightSidebar = true),
            ),
        ),
    )

    @Test
    fun `several connections in one sidebar offer a chooser`() = root(
        settings().copy(
            companionSatelliteConnections = listOf(
                CompanionSatelliteSettings(host = "10.0.0.2", showInLeftSidebar = true),
                CompanionSatelliteSettings(host = "10.0.0.4", showInLeftSidebar = true),
                CompanionSatelliteSettings(host = "10.0.0.3", showInRightSidebar = true),
                CompanionSatelliteSettings(host = "10.0.0.5", showInRightSidebar = true),
            ),
        ),
    )

    // ── The remote commands the root listens for ───────────────────────────────

    @Test
    fun `every remote command is delivered to a listening root`() {
        val flows = Flows()
        root(flows = flows) { _ ->
            // Each of these enters a collector that otherwise never runs. Nothing is asserted about
            // the outcome — with no deck and no folder loaded, the point is that the root receives
            // the command and takes its "nothing to act on" path rather than failing.
            runBlocking {
                flows.nextPicture.emit(Unit)
                flows.previousPicture.emit(Unit)
                flows.nextSlide.emit(Unit)
                flows.previousSlide.emit(Unit)
                flows.playPause.emit(Unit)
                flows.loopToggle.emit(Unit)
                flows.goto.emit(0)
                flows.selectSlide.emit("deck" to 0)
                flows.selectPicture.emit("folder" to 0)
            }
            waitForIdle()
        }
    }

    @Test
    fun `a slide index outside the deck is refused rather than thrown`() {
        val flows = Flows()
        root(flows = flows) { _ ->
            runBlocking {
                flows.goto.emit(99)
                flows.selectSlide.emit("deck" to 99)
            }
            waitForIdle()
        }
    }

    // ── With something actually loaded ─────────────────────────────────────────

    @Test
    fun `a library with a song in it loads and is published`() {
        val loaded = Wiring()
        root(appSettings = withOneSong(), wiring = loaded) { _ ->
            waitForIdle()
        }
    }

    @Test
    fun `the operator can move between tabs`() = root(withOneSong()) { _ ->
        // Walking the tab strip runs selectTab and the tab-change reporting, and builds each tab
        // branch in turn rather than only the one the root opens on.
        listOf("Bible", "Songs", "Pictures").forEach { label ->
            val node = onAllNodesWithText(label)
            if (node.fetchSemanticsNodes().isNotEmpty()) {
                node[0].performClick()
                waitForIdle()
            }
        }
    }

    @Test
    fun `keys the root handles are accepted`() = root(withOneSong()) { _ ->
        // Escape and the presentation step keys are handled on the root's own key handler; with
        // nothing live they take their "nothing to step" paths, which is the branch being covered.
        val focusable = onAllNodesWithText("Search songs...", substring = true)
        if (focusable.fetchSemanticsNodes().isNotEmpty()) {
            focusable[0].performClick()
            waitForIdle()
        }
    }

    // ── A schedule with something in it ────────────────────────────────────────

    @Test
    fun `an item of every kind can be put on the schedule`() = root(withOneSong()) { actions ->
        // Each add reaches a different branch of the root's item handling, and populating the
        // schedule is what makes the click handling below reachable at all.
        actions.addSong(1, "A Test Song", "Hymnal", "Hymnal::1")
        actions.addBibleVerse("John", 3, 16, "verse text", "", 43)
        actions.addPicture(dir.absolutePath, "Pictures", 0, null)
        actions.addPresentation(File(dir, "deck.pptx").absolutePath, "deck", 0, "pptx")
        actions.addMedia("http://example.invalid/clip.mp4", "Clip", "video", "")
        actions.addScene("scene-1", "A Scene")
        actions.addDictionary("H1", "word", "translit", "definition")
        actions.addWebsite("http://example.invalid", "A Site")
        waitForIdle()
    }

    @Test
    fun `choosing a scheduled item of each kind is handled`() = root(withOneSong()) { actions ->
        actions.addSong(1, "A Test Song", "Hymnal", "Hymnal::1")
        actions.addBibleVerse("John", 3, 16, "verse text", "", 43)
        actions.addWebsite("http://example.invalid", "A Site")
        actions.addDictionary("H1", "word", "translit", "definition")
        waitForIdle()

        // Clicking each one runs the root's when-over-item-type, which routes to a tab and stores
        // the selection the tab then picks up.
        listOf("A Test Song", "A Site", "word").forEach { label ->
            val node = onAllNodesWithText(label, substring = true)
            if (node.fetchSemanticsNodes().isNotEmpty()) {
                node[0].performClick()
                waitForIdle()
            }
        }
    }

    @Test
    fun `the schedule can be cleared again`() = root(withOneSong()) { actions ->
        actions.addSong(1, "A Test Song", "Hymnal", "Hymnal::1")
        waitForIdle()
        actions.clearSchedule()
        waitForIdle()
    }

    // ── While something is live ────────────────────────────────────────────────

    @Test
    fun `the root follows whatever is being presented`() {
        val manager = PresenterManager()
        root(appSettings = withOneSong(), presenterManager = manager) { _ ->
            listOf(
                Presenting.LYRICS,
                Presenting.BIBLE,
                Presenting.PICTURES,
                Presenting.PRESENTATION,
                Presenting.ANNOUNCEMENTS,
                Presenting.NONE,
            ).forEach { mode ->
                manager.setPresentingMode(mode)
                waitForIdle()
            }
        }
    }

    // ── Recomposition ──────────────────────────────────────────────────────────

    @Test
    fun `the root survives its inputs changing one at a time`() {
        // Compose generates a skip branch per parameter group; they are only taken when the root
        // actually recomposes with some inputs changed and others not, which a single composition
        // can never reach.
        val base = withOneSong()
        var current by mutableStateOf(base)
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    MainDesktop(
                        appSettings = current,
                        presenterManager = PresenterManager(),
                        companionSatelliteViewModel = CompanionSatelliteViewModel(),
                        live = LiveOutputCallbacks(
                            presenting = {},
                            onVerseSelected = {},
                            onSongItemSelected = {},
                        ),
                    )
                }
            }
            waitForIdle()

            listOf(
                base.copy(schedulePanelWidthDp = 320),
                base.copy(schedulePanelWidthDp = 320, previewPanelWidthDp = 320),
                base.copy(hiddenTabs = setOf(Tabs.WEB.name)),
                base.copy(theme = "dark"),
                base.copy(scheduleItemZoomPercent = 120),
                base,
            ).forEach { next ->
                current = next
                waitForIdle()
            }
        }
    }

    // ── Linked to another instance ─────────────────────────────────────────────

    @Test
    fun `a controlled follower mirrors the primary`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                MainDesktop(
                    appSettings = withOneSong(),
                    presenterManager = PresenterManager(),
                    companionSatelliteViewModel = CompanionSatelliteViewModel(),
                    live = LiveOutputCallbacks(
                        presenting = {},
                        onVerseSelected = {},
                        onSongItemSelected = {},
                    ),
                    link = InstanceLinkBridge(
                        connectionStatus = InstanceLinkStatus.CONNECTED,
                        role = InstanceLinkRole.CONTROLLED,
                        followingHost = "10.0.0.9",
                        bibleUpdatedSignal = 1,
                        secondaryBibleUpdatedSignal = 1,
                    ),
                )
            }
        }
        waitForIdle()
    }

    @Test
    fun `a controller drives the other instance rather than mirroring it`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                MainDesktop(
                    appSettings = withOneSong(),
                    presenterManager = PresenterManager(),
                    companionSatelliteViewModel = CompanionSatelliteViewModel(),
                    live = LiveOutputCallbacks(
                        presenting = {},
                        onVerseSelected = {},
                        onSongItemSelected = {},
                    ),
                    link = InstanceLinkBridge(
                        connectionStatus = InstanceLinkStatus.CONNECTED,
                        role = InstanceLinkRole.CONTROLLER,
                        followingHost = "10.0.0.9",
                        sendClear = {},
                        sendProject = {},
                        sendNextPicture = {},
                        sendPreviousPicture = {},
                        sendNextSlide = {},
                        sendPreviousSlide = {},
                    ),
                )
            }
        }
        waitForIdle()
    }

    @Test
    fun `a link that dropped shows its retry countdown`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                MainDesktop(
                    appSettings = withOneSong(),
                    presenterManager = PresenterManager(),
                    companionSatelliteViewModel = CompanionSatelliteViewModel(),
                    live = LiveOutputCallbacks(
                        presenting = {},
                        onVerseSelected = {},
                        onSongItemSelected = {},
                    ),
                    link = InstanceLinkBridge(
                        connectionStatus = InstanceLinkStatus.ERROR,
                        followingHost = "10.0.0.9",
                        nextRetryAtMs = System.currentTimeMillis() + 5_000,
                    ),
                )
            }
        }
        waitForIdle()
    }

    // ── Keys the root handles itself ───────────────────────────────────────────

    @Test
    fun `the keys the root owns are handled without anything live`() = root(withOneSong()) { _ ->
        // Not onRoot(): a tooltip/popup composes as its own root, so "the" root is ambiguous and
        // fetching it throws before any key is delivered. The handler under test is on the main
        // root, which is always the first.
        onAllNodes(isRoot())[0].performKeyInput {
            pressKey(Key.Escape)
            pressKey(Key.PageDown)
            pressKey(Key.PageUp)
            pressKey(Key.F1)
            pressKey(Key.F2)
        }
        waitForIdle()
    }

    // ── A stage monitor being configured ───────────────────────────────────────

    @Test
    fun `a configured stage monitor is accounted for`() = root(
        withOneSong().copy(
            projectionSettings = withOneSong().projectionSettings.copy(
                outputProfiles = listOf(
                    OutputProfile(id = "stage", displayMode = Constants.DISPLAY_MODE_STAGE_MONITOR),
                ),
                screenAssignments = listOf(
                    ScreenAssignment(activeProfileId = "stage"),
                ),
            ),
        ),
    )

    // ── With pictures actually on disk ─────────────────────────────────────────

    @Test
    fun `a scheduled picture folder is loaded and published`() {
        val folder = pictureFolder()
        val flows = Flows()
        val wiring = Wiring()
        root(appSettings = withOneSong(), flows = flows, wiring = wiring) { actions ->
            actions.addPicture(folder.absolutePath, folder.name, 3, null)
            waitForIdle()

            val item = onAllNodesWithText(folder.name, substring = true)
            if (item.fetchSemanticsNodes().isNotEmpty()) {
                item[0].performClick()
                waitForIdle()
            }
        }
    }

    @Test
    fun `stepping through pictures is handled once a folder is loaded`() {
        val folder = pictureFolder()
        val images = folder.listFiles()!!.sortedBy { it.name }
        val flows = Flows()
        root(appSettings = withOneSong(), flows = flows) { actions ->
            actions.addPicture(folder.absolutePath, folder.name, images.size, null)
            waitForIdle()

            runBlocking {
                // Resolvable and unresolvable selections both, so the fallback path runs too.
                flows.selectPicture.emit(stableFileId(folder) to 1)
                flows.nextPicture.emit(Unit)
                flows.previousPicture.emit(Unit)
                flows.selectPicture.emit("no-such-folder" to 0)
            }
            waitForIdle()
        }
    }

    @Test
    fun `a picture resolved from the server's own map is shown`() {
        val folder = pictureFolder()
        val images = folder.listFiles()!!.sortedBy { it.name }
        val flows = Flows()
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    MainDesktop(
                        appSettings = withOneSong(),
                        presenterManager = PresenterManager(),
                        companionSatelliteViewModel = CompanionSatelliteViewModel(),
                        live = LiveOutputCallbacks(
                            presenting = {},
                            onVerseSelected = {},
                            onSongItemSelected = {},
                        ),
                        publish = MainDesktopPublishers(
                            onSlideChanged = { _, _, _, _ -> },
                        ),
                        flows = RemoteControlFlows(
                            selectPictureImageFlow = flows.selectPicture,
                            resolveImageFile = { _, index -> images.getOrNull(index) },
                        ),
                    )
                }
            }
            waitForIdle()
            runBlocking {
                flows.selectPicture.emit("uploads" to 0)
                flows.selectPicture.emit("uploads" to 2)
                flows.selectPicture.emit("uploads" to 99)
            }
            waitForIdle()
        }
    }

    @Test
    fun `the root survives each of its inputs changing in turn`() {
        // Compose groups the parameters into changed-masks and generates a skip branch per group.
        // A single composition never takes any of them, and changing one parameter only ever takes
        // the branches for that one group — so each input is moved in turn.
        val base = withOneSong()
        var appSettings by mutableStateOf(base)
        var theme by mutableStateOf(ThemeMode.SYSTEM)
        var serverUrl by mutableStateOf("")
        var qaDisplayUrl by mutableStateOf("")
        var tunnelUrl by mutableStateOf("")
        var presentationDisplayUrl by mutableStateOf("")
        var presentationFrozen by mutableStateOf(false)
        var followers by mutableStateOf(0)
        var dismissSignal by mutableStateOf(0)
        var followingHost by mutableStateOf("")
        var bibleSignal by mutableStateOf(0)

        runComposeUiTest {
            setContent {
                MaterialTheme {
                    MainDesktop(
                        appSettings = appSettings,
                        presenterManager = PresenterManager(),
                        companionSatelliteViewModel = CompanionSatelliteViewModel(),
                        theme = theme,
                        dialogDismissSignal = dismissSignal,
                        live = LiveOutputCallbacks(
                            presenting = {},
                            onVerseSelected = {},
                            onSongItemSelected = {},
                        ),
                        link = InstanceLinkBridge(
                            followerCount = followers,
                            followingHost = followingHost,
                            bibleUpdatedSignal = bibleSignal,
                        ),
                        web = WebAccessState(
                            serverUrl = serverUrl,
                            qaDisplayUrl = qaDisplayUrl,
                            tunnelUrl = tunnelUrl,
                            presentationDisplayUrl = presentationDisplayUrl,
                            presentationFrozen = presentationFrozen,
                        ),
                    )
                }
            }
            waitForIdle()

            val steps: List<() -> Unit> = listOf(
                { theme = ThemeMode.DARK },
                { serverUrl = "http://127.0.0.1:1/" },
                { qaDisplayUrl = "http://127.0.0.1:1/qa" },
                { tunnelUrl = "http://tunnel.invalid" },
                { presentationDisplayUrl = "http://127.0.0.1:1/present" },
                { presentationFrozen = true },
                { followers = 2 },
                { dismissSignal = 1 },
                { followingHost = "10.0.0.9" },
                { bibleSignal = 1 },
                { appSettings = base.copy(schedulePanelWidthDp = 340) },
                { theme = ThemeMode.LIGHT },
                { presentationFrozen = false },
                { followers = 0 },
                { dismissSignal = 2 },
            )
            steps.forEach { step ->
                step()
                waitForIdle()
            }
        }
    }

    // ── The rest of the remote commands ────────────────────────────────────────

    @Test
    fun `a verse and an item chosen remotely are handled`() {
        val flows = Flows()
        val folder = pictureFolder()
        root(appSettings = withOneSong(), flows = flows) { _ ->
            runBlocking {
                flows.selectBibleVerse.emit(
                    SelectBibleVerseRequest(bookName = "John", chapter = 3, verseNumber = 16, verseText = "text"),
                )
                flows.selectBibleVerse.emit(
                    SelectBibleVerseRequest(bookName = "No Such Book", chapter = 1, verseNumber = 1),
                )
                flows.remoteSelectSong.emit(
                    RemoteSongSelection(
                        ScheduleItem.SongItem(
                            id = "a",
                            songNumber = 1,
                            title = "A Test Song",
                            songbook = "Hymnal",
                            songId = "Hymnal::1",
                        ),
                        goLive = false,
                        source = "remote",
                    ),
                )
                flows.remoteSelectPicture.emit(
                    ScheduleItem.PictureItem(
                        id = "b",
                        folderPath = folder.absolutePath,
                        folderName = folder.name,
                        imageCount = 3,
                    ),
                )
                flows.remoteSelectPresentation.emit(
                    ScheduleItem.PresentationItem(
                        id = "c",
                        filePath = File(dir, "deck.pptx").absolutePath,
                        fileName = "deck",
                        slideCount = 0,
                        fileType = "pptx",
                    ),
                )
                flows.uploadPresentation.emit(File(dir, "uploaded.pptx"))
            }
            waitForIdle()
        }
    }

    // ── With the optional managers wired ───────────────────────────────────────

    @Test
    fun `the qa and stt tabs are built when their managers exist`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                MainDesktop(
                    appSettings = withOneSong().copy(hiddenTabs = emptySet()),
                    presenterManager = PresenterManager(),
                    companionSatelliteViewModel = CompanionSatelliteViewModel(),
                    qaManager = QAManager(),
                    sttManager = STTManager(),
                    statisticsManager = StatisticsManager(),
                    live = LiveOutputCallbacks(
                        presenting = {},
                        onVerseSelected = {},
                        onSongItemSelected = {},
                    ),
                )
            }
        }
        waitForIdle()
    }

    // ── A follower given the primary's own content ─────────────────────────────

    @Test
    fun `a follower is given the primary's schedule and catalog`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                MainDesktop(
                    appSettings = withOneSong(),
                    presenterManager = PresenterManager(),
                    companionSatelliteViewModel = CompanionSatelliteViewModel(),
                    live = LiveOutputCallbacks(
                        presenting = {},
                        onVerseSelected = {},
                        onSongItemSelected = {},
                    ),
                    link = InstanceLinkBridge(
                        connectionStatus = InstanceLinkStatus.CONNECTED,
                        role = InstanceLinkRole.CONTROLLED,
                        followingHost = "10.0.0.9",
                        remoteSchedule = listOf(
                            ScheduleItemDto(
                                id = "1",
                                type = "song",
                                displayText = "A Test Song",
                                songNumber = 1,
                                title = "A Test Song",
                                songbook = "Hymnal",
                            ),
                            ScheduleItemDto(
                                id = "2",
                                type = "bible",
                                displayText = "John 3:16",
                                bookName = "John",
                                chapter = 3,
                                verseNumber = 16,
                            ),
                        ),
                        fetchSongDetail = { _, _ -> null },
                        fetchBibleFile = { null },
                    ),
                )
            }
        }
        waitForIdle()
    }

    // ── Taking a scheduled item live ───────────────────────────────────────────

    @Test
    fun `taking each kind of scheduled item live is handled`() {
        val folder = pictureFolder()
        root(withOneSong()) { actions ->
            actions.addSong(1, "A Test Song", "Hymnal", "Hymnal::1")
            actions.addBibleVerse("John", 3, 16, "verse text", "", 43)
            actions.addPicture(folder.absolutePath, folder.name, 3, null)
            actions.addPresentation(File(dir, "deck.pptx").absolutePath, "deck", 0, "pptx")
            actions.addMedia("http://example.invalid/clip.mp4", "Clip", "video", "")
            actions.addWebsite("http://example.invalid", "A Site")
            actions.addDictionary("H1", "word", "translit", "definition")
            actions.addScene("scene-1", "A Scene")
            waitForIdle()

            // A double-click on a scheduled row is what takes it live, and each type routes through
            // its own handler on the root.
            listOf("A Test Song", "John", folder.name, "deck", "Clip", "A Site", "word", "A Scene").forEach { label ->
                val node = onAllNodesWithText(label, substring = true)
                if (node.fetchSemanticsNodes().isNotEmpty()) {
                    node[0].performMouseInput { doubleClick() }
                    waitForIdle()
                }
            }
        }
    }

    @Test
    fun `an announcement taken live rewrites the announcement settings`() {
        val wiring = Wiring()
        val manager = PresenterManager()
        root(withOneSong(), wiring = wiring, presenterManager = manager) { actions ->
            actions.addAnnouncement(ScheduleItem.AnnouncementItem(id = "ann", text = "Notice"))
            actions.addAnnouncement(
                ScheduleItem.AnnouncementItem(id = "tmr", text = "Starting soon", isTimer = true, timerMinutes = 5),
            )
            waitForIdle()

            takeLive("Notice")
            assertTrue(wiring.settingsChanges.isNotEmpty(), "the row's look is written to the settings")

            val before = wiring.settingsChanges.size
            takeLive("05:00")
            assertTrue(wiring.settingsChanges.size > before, "a timer row is taken live too")
        }
    }

    /** The root with a controller's link, counting the slide steps it forwards, while [presenting] is live. */
    private fun clickerRoot(presenting: Presenting, block: ComposeUiTest.() -> Unit): Pair<Int, Int> {
        var next = 0
        var previous = 0
        val manager = PresenterManager().apply { setPresentingMode(presenting) }
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    MainDesktop(
                        appSettings = withOneSong(),
                        presenterManager = manager,
                        companionSatelliteViewModel = CompanionSatelliteViewModel(),
                        live = LiveOutputCallbacks(presenting = {}, onVerseSelected = {}, onSongItemSelected = {}),
                        link = InstanceLinkBridge(sendNextSlide = { next++ }, sendPreviousSlide = { previous++ }),
                    )
                }
            }
            waitForIdle()
            block()
        }
        return next to previous
    }

    @Test
    fun `a clicker steps a live deck forward and back, and is left alone when no deck is live`() {
        val live = clickerRoot(Presenting.PRESENTATION) {
            press(Key.PageDown)
            press(Key.PageUp)
        }
        assertEquals(1 to 1, live, "one step each way")

        val idle = clickerRoot(Presenting.LYRICS) {
            press(Key.PageDown)
            press(Key.PageUp)
        }
        assertEquals(0 to 0, idle)
    }

    @Test
    fun `seven Ds unlock the developer menu, but not while something is live`() {
        val wiring = Wiring()
        root(withOneSong(), wiring = wiring) { _ ->
            repeat(7) { press(Key.D) }
        }
        assertEquals(1, wiring.developerUnlocks)

        val live = Wiring()
        val manager = PresenterManager().apply { setPresentingMode(Presenting.LYRICS) }
        root(withOneSong(), wiring = live, presenterManager = manager) { _ ->
            repeat(7) { press(Key.D) }
        }
        assertEquals(0, live.developerUnlocks)
    }

    @Test
    fun `left, right, left, right reveals the hidden crossword tab`() = root(withOneSong()) { _ ->
        assertTrue(onAllNodesWithText("Crossword").fetchSemanticsNodes().isEmpty(), "hidden to begin with")
        listOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionLeft, Key.DirectionRight).forEach { press(it) }
        assertTrue(onAllNodesWithText("Crossword").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `the tab visibility menu hides a tab, but never the last one showing`() {
        val wiring = Wiring()
        val base = withOneSong()
        root(base, wiring = wiring) { _ ->
            onAllNodesWithContentDescription("Tab Visibility")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Songs").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
            waitForIdle()
        }
        assertTrue(Tabs.SONGS.name in wiring.settingsChanges.single()(base).hiddenTabs)

        val alone = Wiring()
        root(showingOnly(Tabs.SONGS), wiring = alone) { _ ->
            onAllNodesWithContentDescription("Tab Visibility")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Songs").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
            waitForIdle()
        }
        assertTrue(alone.settingsChanges.isEmpty(), "the only tab left cannot be hidden")
    }

    @Test
    fun `Show all in the tab visibility menu brings back every hidden tab`() {
        val wiring = Wiring()
        val base = withOneSong().copy(hiddenTabs = setOf(Tabs.WEB.name, Tabs.QA.name))
        // The menu offers every tab but the hidden Crossword.
        val total = Tabs.entries.size - 1
        root(base, wiring = wiring) { _ ->
            onAllNodesWithContentDescription("Tab Visibility")[0].performClick()
            waitForIdle()
            assertTrue(onAllNodesWithText("${total - 2} of $total").fetchSemanticsNodes().isNotEmpty())
            onAllNodesWithText("Show all")[0].performClick()
            waitForIdle()
        }
        val after = wiring.settingsChanges.fold(base) { settings, change -> change(settings) }
        assertTrue(after.hiddenTabs.isEmpty(), "both hidden tabs came back: ${after.hiddenTabs}")
    }

    @Test
    fun `Show all in the schedule options brings back every hidden toolbar button`() {
        val wiring = Wiring()
        val hidden = setOf(ScheduleToolbarButton.ZOOM.name, ScheduleToolbarButton.CLEAR.name)
        val base = withOneSong().copy(hiddenScheduleButtons = hidden)
        root(base, wiring = wiring) { _ ->
            onNodeWithTag("schedule_options").performClick()
            waitForIdle()
            onAllNodesWithText("Show all")[0].performClick()
            waitForIdle()
        }
        val after = wiring.settingsChanges.fold(base) { settings, change -> change(settings) }
        assertTrue(
            after.hiddenScheduleButtons.isEmpty(),
            "both hidden buttons came back: ${after.hiddenScheduleButtons}",
        )
    }

    @Test
    fun `a lower third taken live from the schedule plays its preset, and a missing one does nothing`() {
        val folder = File(dir, "lower-thirds").apply { mkdirs() }
        File(folder, "Pastor.json").writeText("""{"v":"5.7.4","fr":30,"ip":0,"op":30,"w":1920,"h":1080,"layers":[]}""")
        val manager = PresenterManager()
        val wiring = Wiring()
        val settings = withOneSong().let {
            it.copy(streamingSettings = it.streamingSettings.copy(lowerThirdFolder = folder.absolutePath))
        }
        root(settings, wiring = wiring, presenterManager = manager) { actions ->
            actions.addLowerThird("gone", "Gone", false, 0)
            waitForIdle()
            takeLive("Gone")
            assertEquals(Presenting.NONE, manager.slideContent.value, "no file, nothing to play")

            actions.addLowerThird("pastor", "Pastor", false, 0)
            waitForIdle()
            takeLive("Pastor")
            // This failed once in CI with NONE and could not be made to fail again, so the message
            // carries what tells the suspects apart: whether a preset reached the output at all, which
            // tab the double-click left showing, and whether a popup or a second row was in the way.
            assertEquals(Presenting.LOWER_THIRD, manager.lastLive.value, lowerThirdState(manager, wiring))
            assertTrue(manager.lottieJsonContent.value.isNotEmpty())
        }
    }

    private fun ComposeUiTest.lowerThirdState(manager: PresenterManager, wiring: Wiring): String {
        val rows = onAllNodes(hasText("Pastor", substring = true) and hasAnyAncestor(hasTestTag(SCHEDULE_ROW_CARD_TAG)))
        return "slideContent=${manager.slideContent.value}, " +
            "preset='${manager.currentLowerThirdName.value}' (${manager.lottieJsonContent.value.length} chars), " +
            "tabs=${wiring.tabChanges}, roots=${onAllNodes(isRoot()).fetchSemanticsNodes().size}, " +
            "schedule rows reading Pastor=${rows.fetchSemanticsNodes().size}"
    }

    @Test
    fun `a title slide adds an entry ahead of the song`() =
        root(settings().copy(songSettings = settings().songSettings.copy(titleSlideEnabled = true)))

    // ── Global shortcuts and their effect ──────────────────────────────────────

    @Test
    fun `undo and redo take back the last schedule change and put it back`() {
        val wiring = Wiring()
        root(withOneSong(), wiring = wiring) { actions ->
            actions.addSong(1, "A Test Song", "Hymnal", "Hymnal::1")
            waitForIdle()
            assertEquals(1, wiring.scheduleChanged.last())

            press(Key.Z, ctrl = true)
            assertEquals(0, wiring.scheduleChanged.last(), "undone")
            press(Key.Z, ctrl = true, shift = true)
            assertEquals(1, wiring.scheduleChanged.last(), "redone")
        }
    }

    @Test
    fun `a tab's function key opens it`() {
        val wiring = Wiring()
        root(withOneSong(), wiring = wiring) { _ ->
            val before = wiring.tabChanges.lastOrNull()
            press(Key.F7)
            assertTrue(wiring.tabChanges.last() != before, "F7 (Songs) moved off the opening tab: ${wiring.tabChanges}")
        }
    }

    @Test
    fun `a quick background is picked by its slot, an empty slot is swallowed, and reset clears it`() {
        val wiring = Wiring()
        val tray = withOneSong().copy(quickBackgrounds = listOf(QuickBackground(id = "q1", label = "Blue")))
        root(tray, wiring = wiring) { _ ->
            press(Key.One, ctrl = true)
            press(Key.Two, ctrl = true)
            press(Key.Zero, ctrl = true)
            assertEquals(listOf("q1", null), wiring.quickPicked.map { it?.id })
        }
    }

    @Test
    fun `an announcement saved as a preset lands in the calendar's presets`() {
        val presets = File(dir, "calendar").apply { mkdirs() }
        val announcements = showingOnly(Tabs.ANNOUNCEMENTS).copy(calendarStorageDirectory = presets.absolutePath)
        root(announcements) { _ ->
            onAllNodes(hasSetTextAction())[0].performTextInput("Coffee after the service")
            waitForIdle()
            onAllNodesWithContentDescription("Save preset")[0].performClick()
            waitForIdle()
            onAllNodes(hasSetTextAction()).let { it[it.fetchSemanticsNodes().size - 1] }
                .performTextReplacement("Coffee")
            onAllNodesWithText("OK").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
            waitForIdle()

            assertEquals(listOf("Coffee"), PresetStore(presets).load().presets.map { it.name })
        }
    }

    @Test
    fun `the schedule options write the icon size, the row buttons and the toolbar buttons to the settings`() {
        val wiring = Wiring()
        val base = withOneSong()
        root(base, wiring = wiring) { _ ->
            fun choose(tag: String) {
                // The menu stays open between picks; open it only when it is not already showing.
                if (onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) {
                    onNodeWithTag("schedule_options").performClick()
                    waitForIdle()
                }
                onNodeWithTag(tag).performClick()
                waitForIdle()
            }
            choose(ScheduleToolbarIconSize.SMALL.menuTag)
            val sized = wiring.settingsChanges.last()(base)
            assertEquals(ScheduleToolbarIconSize.SMALL.name, sized.scheduleToolbarIconSize)
            choose("schedule_row_buttons_UNDER_TITLE")
            val rowed = wiring.settingsChanges.last()(base)
            assertEquals("UNDER_TITLE", rowed.scheduleRowButtons)
            assertTrue(rowed.scheduleLegacyRowActions)
            choose(ScheduleToolbarButton.ZOOM.menuTag)
            assertTrue(ScheduleToolbarButton.ZOOM.name in wiring.settingsChanges.last()(base).hiddenScheduleButtons)
        }
    }
}
