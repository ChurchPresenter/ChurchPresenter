package org.churchpresenter.app.churchpresenter.remote

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.churchpresenter.bibletab.BibleStep
import org.churchpresenter.controlin.OutMessage
import org.churchpresenter.controlin.TriggerKinds
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.liveoutput.ScreenHold
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.ActionRunner
import org.churchpresenter.songs.SongCommand
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppShowHostMoreStepsTest {

    private val pm = PresenterManager(showPresenterWindowInitially = false).apply { setScreenCount(2) }
    private val dir: File = Files.createTempDirectory("cp-show-more-steps").toFile()
    private val done = mutableListOf<Any>()
    private var settingsOpen = false

    private val songA = ScheduleItem.SongItem("a", 1, "First", "Hymns", "Hymns::1")
    private val songB = ScheduleItem.SongItem("b", 2, "Second", "Hymns", "Hymns::2")
    private val label = ScheduleItem.LabelItem("l", "Welcome", "", "")
    private var currentRow: String? = "a"

    private var settings = AppSettings(
        projectionSettings = ProjectionSettings(
            screenAssignments = List(2) { ScreenAssignment(activeProfileId = "p1") },
            outputProfiles = listOf(OutputProfile("p1", "Main"), OutputProfile("p2", "Stage")),
            ndiOutputs = listOf(
                ScreenAssignment(ndiName = "Cam"),
                ScreenAssignment(ndiName = "Stage", ndiEnabled = false),
            ),
            omtOutputs = listOf(ScreenAssignment(omtName = "Feed")),
            browserSourceOutputs = listOf(ScreenAssignment(browserSourceName = "Web", browserSourceEnabled = false)),
        ),
    )

    private val outlets = ShowOutlets(
        rows = { listOf(label, songA, songB) },
        currentRowId = { currentRow },
        goLive = { item, _ -> done += "live:${item.id}" },
        selectTab = { done += it },
        changeSettings = { change -> !settingsOpen && true.also { settings = change(settings) } },
        songCommand = { done += it },
        slideCommand = { done += it },
        mediaChange = { done += it },
        showNote = { done += "note:$it" },
        selectRow = { id -> (id == "a").also { done += "row:$id" } },
        tabs = { listOf(Tabs.BIBLE, Tabs.SONGS, Tabs.MEDIA) },
        currentTab = { Tabs.SONGS },
        openWindow = { (it == "CALENDAR").also { found -> if (found) done += "window:$it" } },
        live = LiveSteps(
            webPage = { done += "web:$it" },
            scene = { (it == "Intro").also { found -> if (found) done += "scene:$it" } },
            nextQuestion = { true.also { done += "qaNext" } },
            clearQuestion = { done += "qaClear" },
            captions = { done += "captions" },
        ),
        mediaVolume = { 50 },
        obsOutput = { stream, on -> done += "obs:$stream:$on" },
        controlOut = { message -> (message.kind != TriggerKinds.MIDI_CC).also { done += message } },
        http = { request ->
            done += "http:${request.method} ${request.url}"
            if ("fail" in request.url) 500 else 200
        },
        more = MoreSteps(
            bibleStep = { done += it },
            transpose = { steps -> (steps != 0).also { done += "transpose:$steps" } },
            addToSchedule = { kind, value -> (value != "missing").also { done += "add:$kind:$value" } },
            loadSchedule = { path -> true.also { done += "load:${path.fileName}" } },
            playSound = { file, volume -> done += "sound:${file.name}:$volume" },
            awaitEvent = { done += "event:$it" },
        ),
    )

    private val host = AppShowHost(pm, { settings }, outlets)

    init {
        File(dir, "a.cps").writeText("schedule")
        File(dir, "logo.png").writeText("png")
        File(dir, "bell.wav").writeText("wav")
    }

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun run(vararg actions: Action) = runBlocking { ActionRunner(host, this).perform(actions.toList()) }

    private val errors = mutableListOf<String>()

    private fun refused(action: Action, with: ShowOutlets = outlets): String {
        errors.clear()
        val reporting = AppShowHost(pm, { settings }, with.copy(log = { errors += it }))
        runBlocking { ActionRunner(reporting, this).perform(listOf(action)) }
        val error = errors.single()
        // An action with fields is named with them in brackets; one without, by its name alone.
        return if ("): " in error) error.substringAfter("): ") else error.substringAfter(": ")
    }

    @Test
    fun `song, note and row steps reach the app, and what is not there is refused`() {
        run(Action.OperatorNote("Hi"), Action.GoToSection(" Chorus "), Action.SongLine(false), Action.SelectRow("a"))
        assertEquals(listOf("note:Hi", SongCommand.GoTo("Chorus"), SongCommand.Line(false), "row:a"), done)
        assertEquals("No section named", refused(Action.GoToSection(" ")))
        assertEquals("No schedule row x", refused(Action.SelectRow("x")))
    }

    @Test
    fun `blackout turns every screen black and back, and release lets every hold go`() {
        run(Action.Blackout())
        assertEquals(mapOf(0 to ScreenHold.BLANK, 1 to ScreenHold.BLANK), pm.screenHolds.value)
        run(Action.Blackout())
        assertEquals(emptyMap(), pm.screenHolds.value)
        run(Action.Blackout(true), Action.ReleaseScreens)
        assertEquals(emptyMap(), pm.screenHolds.value)
        run(Action.Blackout(false), Action.ClearText, Action.HideLowerThird)
        assertEquals(emptyMap(), pm.screenHolds.value)
    }

    @Test
    fun `what is live is read by name, and a name that is nothing is refused`() {
        assertFalse(host.isLive("ANY"))
        assertTrue(host.isLive(" nothing "))
        assertFalse(host.isLive("bible"))
        assertFailsWith<IllegalArgumentException> { host.isLive("ODD") }
    }

    @Test
    fun `tabs step round, a window opens by name, and web, scene, Q and A and captions go live`() {
        run(
            Action.StepTab(true), Action.StepTab(false), Action.OpenWindow("CALENDAR"), Action.ShowWebPage(" u "),
            Action.ShowScene(" Intro "), Action.NextQuestion, Action.ClearQuestion, Action.Captions(),
            Action.Captions(false),
        )
        assertEquals(
            listOf<Any>(
                Tabs.MEDIA,
                Tabs.BIBLE,
                "window:CALENDAR",
                "web:u",
                "scene:Intro",
                "qaNext",
                "qaClear",
                "captions",
            ),
            done,
        )
        assertEquals("No tabs to move between", refused(Action.StepTab(), outlets.copy(tabs = { emptyList() })))
        assertEquals("No window called ODD", refused(Action.OpenWindow("ODD")))
        assertEquals("No web address", refused(Action.ShowWebPage(" ")))
        assertEquals("No scene called Gone", refused(Action.ShowScene("Gone")))
        assertEquals("No approved question to show", refused(Action.NextQuestion, ShowOutlets()))
        done.clear()
        run(Action.StepTab(true))
        assertEquals(listOf<Any>(Tabs.MEDIA), done)
        done.clear()
        val noTab = AppShowHost(pm, { settings }, outlets.copy(currentTab = { null }))
        runBlocking { ActionRunner(noTab, this).perform(listOf(Action.StepTab(true))) }
        assertEquals(listOf<Any>(Tabs.BIBLE), done, "with no tab open the first is taken")
    }

    @Test
    fun `a fade with no time sets the level at once`() {
        run(Action.FadeVolume(150, 0.0))
        assertEquals(listOf<Any>(MediaChange.Volume(100)), done)
    }

    @Test
    fun `a fade steps the level there and ends on it`() = runBlocking {
        val levels = mutableListOf<Int>()
        fadeBetween(0, 10, 0.05) { levels += it }
        assertEquals(10, levels.last())
        assertTrue(levels.zipWithNext().all { (a, b) -> a <= b })
        levels.clear()
        fadeBetween(40, 40, 3.0) { levels += it }
        assertEquals(listOf(40), levels)
    }

    @Test
    fun `an output takes a profile by name, on one screen or all`() {
        assertEquals(listOf("p1", "p2"), settings.withOutputProfile("2", "stage")?.screens())
        assertEquals(listOf("p2", "p2"), settings.withOutputProfile(" ALL ", "Stage")?.screens())
        assertNull(settings.withOutputProfile("3", "Stage"))
        assertNull(settings.withOutputProfile("x", "Stage"))
        assertNull(settings.withOutputProfile("1", "Nope"))
        run(Action.SwitchOutputProfile("1", "Stage"))
        assertEquals(listOf("p2", "p1"), settings.screens())
        assertEquals("No screen 9 or no profile called Main", refused(Action.SwitchOutputProfile("9", "Main")))
        settingsOpen = true
        assertTrue(refused(Action.SwitchOutputProfile("1", "Main")).startsWith("Settings are open"))
    }

    @Test
    fun `outputs are switched by kind and name, a toggle of several turning them all on`() {
        val ndi = settings.withOutputSwitched(Action.SwitchOutput("ndi", "", null))!!.projectionSettings.ndiOutputs
        assertEquals(listOf(true, true), ndi.map { it.ndiEnabled })
        val cam = settings.withOutputSwitched(Action.SwitchOutput("NDI", "cam", false))!!.projectionSettings.ndiOutputs
        assertEquals(listOf(false, false), cam.map { it.ndiEnabled })
        val omt = settings.withOutputSwitched(Action.SwitchOutput("omt", "Feed", null))!!.projectionSettings.omtOutputs
        assertEquals(listOf(false), omt.map { it.omtEnabled })
        val web = settings.withOutputSwitched(Action.SwitchOutput("browser", "Web", true))!!.projectionSettings
        assertEquals(listOf(true), web.browserSourceOutputs.map { it.browserSourceEnabled })
        assertNull(settings.withOutputSwitched(Action.SwitchOutput("ndi", "Nope")))
        assertNull(settings.withOutputSwitched(Action.SwitchOutput("sdi", "")))
        run(Action.SwitchOutput("omt", "", false))
        assertEquals(listOf(false), settings.projectionSettings.omtOutputs.map { it.omtEnabled })
        assertEquals("No ndi output called Nope", refused(Action.SwitchOutput("ndi", "Nope")))
        settingsOpen = true
        assertTrue(refused(Action.SwitchOutput("ndi", "")).startsWith("Settings are open"))
    }

    @Test
    fun `OBS, HTTP, OSC, MIDI and vMix go out, and a bad one is refused`() {
        run(
            Action.ObsStream(true),
            Action.ObsRecord(),
            Action.HttpRequest("http://x/go", "POST"),
            Action.SendOsc("/go", "1"),
            Action.SendMidi(number = 60),
            Action.VmixFunction("10.0.0.2:8088/", "OverlayInput1In", "3", ""),
        )
        assertEquals(
            listOf<Any>(
                "obs:true:true",
                "obs:false:null",
                "http:POST http://x/go",
                OutMessage(kind = TriggerKinds.OSC, address = "/go", argument = "1"),
                OutMessage(kind = TriggerKinds.MIDI_NOTE, channel = 1, number = 60, value = 127),
                "http:GET http://10.0.0.2:8088/api/?Function=OverlayInput1In&Input=3",
            ),
            done,
        )
        assertEquals("No address for the HTTP request", refused(Action.HttpRequest(" ")))
        assertEquals("GET http://fail answered 500", refused(Action.HttpRequest("http://fail")))
        assertEquals("An OSC address starts with /: go", refused(Action.SendOsc("go")))
        assertEquals("The OSC output is not open", refused(Action.SendOsc("/go"), outlets.copy(controlOut = { false })))
        assertEquals("The MIDI output is not open", refused(Action.SendMidi(controlChange = true)))
        assertEquals("No vMix function", refused(Action.VmixFunction(function = " ")))
        assertEquals("vMix answered 500 to Cut", refused(Action.VmixFunction(host = "fail")))
        assertEquals("No ATEM transition called odd", refused(Action.AtemTransition(style = "odd")))
    }

    @Test
    fun `Bible, song row, schedule, picture, sound and event steps reach the app`() {
        val cps = File(dir, "a.cps").path
        val logo = File(dir, "logo.png")
        val bell = File(dir, "bell.wav").path
        run(
            Action.StepBible("next_chapter"),
            Action.TransposeChords(2),
            Action.StepSongRow(true),
            Action.AddToSchedule(" Song ", " 12 "),
            Action.LoadSchedule(cps),
            Action.ShowPictureFile(logo.path),
            Action.PlaySound(bell, 150),
            Action.WaitForEvent(" ROW "),
        )
        assertEquals(
            listOf<Any>(
                BibleStep.NEXT_CHAPTER,
                "transpose:2",
                "live:b",
                "add:song:12",
                "load:a.cps",
                SlideCommand.ShowFolder(dir.path, "logo.png"),
                "sound:bell.wav:100",
                "event:row",
            ),
            done,
        )
        assertEquals("No Bible step sideways", refused(Action.StepBible("sideways")))
        assertEquals("No Browser Source output shows chords to transpose", refused(Action.TransposeChords(0)))
        assertEquals("Nothing to add", refused(Action.AddToSchedule("song", " ")))
        assertEquals("Could not add song missing", refused(Action.AddToSchedule("song", "missing")))
        assertEquals("No schedule file /none.cps", refused(Action.LoadSchedule("/none.cps")))
        assertEquals("Could not open $cps", refused(Action.LoadSchedule(cps), outlets.copy(more = MoreSteps())))
        assertEquals("No picture /none.png", refused(Action.ShowPictureFile("/none.png")))
        assertEquals("No sound file /none.wav", refused(Action.PlaySound("/none.wav")))
        assertEquals("No event called soon", refused(Action.WaitForEvent("soon")))
    }

    @Test
    fun `a song row step finds the next or previous song, passing over other rows`() {
        currentRow = "b"
        run(Action.StepSongRow(false))
        currentRow = null
        run(Action.StepSongRow(true))
        assertEquals(listOf<Any>("live:a", "live:a"), done)
        currentRow = "b"
        assertEquals("No next song in the schedule", refused(Action.StepSongRow(true)))
        currentRow = "a"
        assertEquals("No previous song in the schedule", refused(Action.StepSongRow(false)))
    }

    @Test
    fun `a network address is media of its own, a path is not`() {
        val stream = networkMediaAt(" rtsp://cam/live ")
        assertEquals("rtsp://cam/live", stream?.mediaUrl)
        assertEquals("live", stream?.mediaTitle)
        assertEquals(Constants.MEDIA_TYPE_URL, stream?.mediaType)
        assertEquals("https://x/", networkMediaAt("https://x/")?.mediaTitle)
        assertNull(networkMediaAt("/videos/a.mp4"))
        assertNull(networkMediaAt("ftp://x/a.mp4"))
    }

    @Test
    fun `vMix calls, ATEM styles and sound volumes read as the devices take them`() {
        assertEquals(
            "http://localhost:8088/api/?Function=SetText&Value=Hello+there",
            vmixUrl(Action.VmixFunction(" ", "SetText", " ", "Hello there")),
        )
        assertEquals("https://v/api/?Function=Cut", vmixUrl(Action.VmixFunction("https://v", "Cut")))
        assertEquals(listOf(0, 1, 2, 3, 4), listOf("mix", "DIP", "Wipe", "dve", "sting").map(::atemTransitionStyle))
        assertNull(atemTransitionStyle("cut"))
        assertEquals(0f, gainDb(100))
        assertEquals(0f, gainDb(250))
        assertEquals(Float.NEGATIVE_INFINITY, gainDb(0))
        assertEquals(-6.02f, gainDb(50), 0.01f)
    }

    @Test
    fun `an HTTP step carries its method, and a JSON body says so`() {
        val post = httpRequestOf(Action.HttpRequest(" http://x/a ", "post", "{\"a\":1}"))
        assertEquals("POST", post.method())
        assertEquals("application/json", post.headers().firstValue("Content-Type").orElse(""))
        assertTrue(post.bodyPublisher().get().contentLength() > 0)
        val get = httpRequestOf(Action.HttpRequest("http://x/a", " ", "ignored"))
        assertEquals("GET", get.method())
        assertEquals(0, get.bodyPublisher().get().contentLength())
        val text = httpRequestOf(Action.HttpRequest("http://x/a", "PUT", "plain"))
        assertFalse(text.headers().firstValue("Content-Type").isPresent)
        val list = httpRequestOf(Action.HttpRequest("http://x/a", "PUT", " [1, 2]"))
        assertEquals("application/json", list.headers().firstValue("Content-Type").orElse(""))
        val empty = httpRequestOf(Action.HttpRequest("http://x/a", "DELETE", ""))
        assertEquals("DELETE", empty.method())
        assertEquals(0, empty.bodyPublisher().get().contentLength())
    }

    @Test
    fun `an HTTP step answers with the status the server gave`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/go") { exchange ->
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        server.start()
        try {
            val status = runBlocking { sendHttp(Action.HttpRequest("http://127.0.0.1:${server.address.port}/go")) }
            assertEquals(204, status)
        } finally {
            server.stop(0)
        }
    }

    private fun AppSettings.screens() = projectionSettings.screenAssignments.map { it.activeProfileId }
}
