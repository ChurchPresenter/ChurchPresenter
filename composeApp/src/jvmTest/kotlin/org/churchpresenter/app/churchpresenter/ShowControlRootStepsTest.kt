package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.window.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.churchpresenter.app.churchpresenter.remote.MediaChange
import org.churchpresenter.bibletab.BibleStep
import org.churchpresenter.core.models.scene.Scene
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.showcontrol.Action
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executor
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShowControlRootStepsTest {

    private val queued = ArrayDeque<Runnable>()
    private val scope = CoroutineScope(SupervisorJob() + Executor { queued.addLast(it) }.asCoroutineDispatcher())
    private val root = AppRootState(
        object : ApplicationScope {
            override fun exitApplication() = Unit
        },
        scope,
        secondaryDisplays = { emptyList() },
    )
    private val dir: File = Files.createTempDirectory("cp-show-root-steps").toFile()
    private val done = mutableListOf<String>()
    private val host by lazy { root.appShowHost() }

    init {
        root.scheduleActions = ScheduleActions(
            selectItem = { done += "select:$it" },
            addWebsite = { url, _ -> done += "web:$url" },
            addLabel = { text, _, _ -> done += "label:$text" },
            addFiles = { files -> emptyList<String>().also { done += "files:${files.size}" } },
            openScheduleFile = { path -> true.also { done += "open:${path.fileName}" } },
        )
        root.currentScheduleItems = listOf(ScheduleItem.AnnouncementItem("r1", "Welcome"))
    }

    @AfterTest
    fun tearDown() {
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun settle() {
        Snapshot.sendApplyNotifications()
        while (queued.isNotEmpty()) queued.removeFirst().run()
    }

    @Test
    fun `search, open and send actions reach what carries them out`(): Unit = runBlocking {
        val pictures = File(dir, "pictures").apply { mkdirs() }
        File(pictures, "one.png").writeText("x")
        val deck = File(dir, "deck.pdf").apply { writeText("x") }
        val clip = File(dir, "clip.mp4").apply { writeText("x") }

        host.searchBible(" John ")
        host.showPassage(" John 3:16 ")
        assertFailsWith<IllegalArgumentException> { host.showSong("No such song") }
        host.openPictures(pictures.path)
        host.openPresentation(deck.path)
        host.openMedia(clip.path)
        host.clearPresentation()
        assertFailsWith<IllegalArgumentException> { host.sendOsc(Action.SendOsc("/go")) }
        assertFailsWith<IllegalArgumentException> { host.sendMidi(Action.SendMidi()) }
    }

    @Test
    fun `a note shows in the strip, a row is selected and a window opened by name`() = runBlocking {
        host.showNote("Pastor up")
        assertEquals("Pastor up", root.macroNote)
        host.selectRow("r1")
        assertEquals(listOf("select:r1"), done)
        assertFailsWith<IllegalArgumentException> { host.selectRow("gone") }
        listOf("SETTINGS", "SONG_LIBRARY", "CALENDAR", "STATISTICS", "SHORTCUTS").forEach { host.openWindow(it) }
        assertTrue(root.showOptionsDialog && root.showSongLibraryWindow && root.showCalendarWindow)
        assertTrue(root.showStatisticsDialog && root.showKeyboardShortcutsDialog)
        assertFailsWith<IllegalArgumentException> { host.openWindow("ODD") }
        assertFalse(root.openMacroWindow("odd"))
    }

    @Test
    fun `a tab step moves from the open tab to its neighbour`() = runBlocking {
        root.helperCurrentTab = Tabs.SONGS
        val next = async(start = CoroutineStart.UNDISPATCHED) { root.helperSelectTabFlow.first() }
        host.stepTab(forward = true)
        assertTrue(next.await() != Tabs.SONGS)
    }

    @Test
    fun `web, scene, question and captions steps put each live, as the tabs do`() = runBlocking {
        host.showWebPage("https://example.com")
        assertEquals("https://example.com", root.presenterManager.websiteUrl.value)
        root.scenesForInstanceLink = listOf(Scene(name = "Intro"))
        host.showScene("intro")
        assertFailsWith<IllegalArgumentException> { host.showScene("Outro") }
        val question = checkNotNull(root.qaManager.addQuestion("Why?"))
        root.qaManager.approveQuestion(question.id)
        host.nextQuestion()
        assertEquals(question.id, root.presenterManager.displayedQuestion.value?.id)
        assertFailsWith<IllegalArgumentException> { host.nextQuestion() }
        host.clearQuestion()
        assertNull(root.presenterManager.displayedQuestion.value)
        host.captions(on = true)
        host.captions(on = false)
    }

    @Test
    fun `Bible, transpose, schedule and event steps reach the root`() = runBlocking {
        host.stepBible("NEXT_VERSE")
        assertEquals(BibleStep.NEXT_VERSE, root.bibleSteps.tryReceive().getOrNull())
        assertFailsWith<IllegalArgumentException> { host.transposeChords(1) }
        root.appSettings = root.appSettings.copy(
            projectionSettings = root.appSettings.projectionSettings.copy(
                browserSourceOutputs = listOf(ScreenAssignment(browserSourceName = "Stage")),
            ),
        )
        host.transposeChords(1)
        host.addToSchedule("web", "https://x")
        host.addToSchedule("label", "Offering")
        val clip = File(dir, "intro.mp4").apply { writeText("") }
        host.addToSchedule("file", clip.path)
        assertFailsWith<IllegalArgumentException> { host.addToSchedule("song", "Nothing like it") }
        assertFailsWith<IllegalArgumentException> { host.addToSchedule("hymn", "1") }
        val cps = File(dir, "a.cps").apply { writeText("x") }
        host.loadSchedule(cps.path)
        assertEquals(listOf("web:https://x", "label:Offering", "files:1", "open:a.cps"), done)
    }

    @Test
    fun `wait for event returns once the schedule moves, something goes live or it is cleared`() = runBlocking {
        val row = async(start = CoroutineStart.UNDISPATCHED) { host.awaitEvent("row") }
        root.lastLiveRowId = "r1"
        Snapshot.sendApplyNotifications()
        row.await()
        val cleared = async(start = CoroutineStart.UNDISPATCHED) { host.awaitEvent("clear") }
        yield()
        cleared.await()
        val live = async(start = CoroutineStart.UNDISPATCHED) { host.awaitEvent("live") }
        root.presenterManager.setPresentingMode(Presenting.ANNOUNCEMENTS)
        Snapshot.sendApplyNotifications()
        live.await()
    }

    @Test
    fun `media changes reach the Media tab's player as its own controls make them`() {
        listOf(
            MediaChange.Volume(40), MediaChange.Mute(true), MediaChange.Mute(null), MediaChange.Mute(true),
            MediaChange.Subtitles(true), MediaChange.Subtitles(false), MediaChange.Subtitles(null),
            MediaChange.Loop(null), MediaChange.Loop(false), MediaChange.Seek(10.0, false),
            MediaChange.Seek(5.0, true), MediaChange.Seek(-5.0, true),
        ).forEach(root::changeMedia)
        assertEquals(0.4f, root.mediaViewModel.volume, 0.001f)
        assertFalse(root.mediaViewModel.isLooping)
        runBlocking { host.fadeVolume(10, 0.0) }
        assertEquals(0.1f, root.mediaViewModel.volume, 0.001f)
    }

    @Test
    fun `a step waiting for the operator runs on at Continue, and a second wait takes its place`() = runBlocking {
        val first = async(start = CoroutineStart.UNDISPATCHED) { runCatching { root.awaitOperator("One") } }
        val second = async(start = CoroutineStart.UNDISPATCHED) { root.awaitOperator("Two") }
        assertTrue(first.await().isFailure, "the first wait is replaced")
        assertEquals("Two", root.macroWaitingFor)
        root.continueMacro()
        second.await()
        assertNull(root.macroWaitingFor)
        root.continueMacro()
    }

    @Test
    fun `the presentation is blanked only while it is live, brought back any time, and OSC needs its port`() =
        runBlocking {
            assertFailsWith<IllegalArgumentException> { host.presentationBlank(true) }
            host.presentationBlank(false)
            host.obsOutput(stream = true, on = true)
            assertFailsWith<IllegalArgumentException> { host.sendOsc(Action.SendOsc("/go")) }
            assertFailsWith<IllegalArgumentException> { host.sendMidi(Action.SendMidi()) }
            Unit
        }

    @Test
    fun `the strip's hooks ask, confirm, stop and open the builder`() {
        val hooks = root.macroHooks()
        val asks = Macro("m1", "Ask me", listOf(Action.ClearAll), askBeforeRun = true)
        root.runMacro(asks)
        assertEquals(asks, hooks.asking())
        hooks.onCancelAsk()
        assertNull(hooks.asking())
        root.runMacro(asks)
        hooks.onConfirm()
        hooks.onConfirm()
        assertEquals("m1", hooks.running()?.macroId)
        hooks.onStop()
        settle()
        assertEquals("Ask me", hooks.lastRun())
        val once = Macro("m2", "Once", listOf(Action.Wait(60.0)), runOnce = true)
        root.runMacro(once)
        root.runMacro(once)
        assertTrue(root.showRunner.isRunning("macro:m2"))
        hooks.onOpenBuilder(true)
        assertTrue(root.showMacroBuilder && root.macroBuilderStartsNew)
        assertNull(hooks.waiting())
        assertNull(hooks.note())
        hooks.onContinue()
    }
}
