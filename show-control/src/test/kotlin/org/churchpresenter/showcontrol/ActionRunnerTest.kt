package org.churchpresenter.showcontrol

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Running action lists: in order, with waits, macros, failures and cancelling. */
@OptIn(ExperimentalCoroutinesApi::class)
class ActionRunnerTest {

    /** Writes down every call, with the virtual time it came at. */
    private class Recorder(
        private val clock: () -> Long,
        private val macros: Map<String, List<Action>> = emptyMap(),
        private val failing: Set<Action> = emptySet(),
    ) : ShowHost {
        val calls = mutableListOf<String>()
        val errors = mutableListOf<Pair<Action, String>>()

        private fun note(call: String, action: Action? = null) {
            if (action in failing) {
                throw when (action) {
                    is Action.ObsScene -> IOException("OBS is gone")
                    is Action.Prop -> UnsupportedOperationException("no props here")
                    is Action.LowerThird -> NullPointerException("no preset")
                    else -> IllegalStateException("$call failed")
                }
            }
            calls += "$call@${clock()}"
        }

        override suspend fun goLive(action: Action.GoLive) =
            note("goLive:${action.rowId}${action.item?.id.orEmpty()}x${action.plays}", action)
        override suspend fun toPreview(action: Action.ToPreview) =
            note("preview:${action.rowId}${action.item?.id.orEmpty()}")
        override suspend fun take(layer: String) = note("take:$layer")
        override suspend fun clear(layer: String) = note("clear:$layer")
        override suspend fun clearAll() = note("clearAll")
        override suspend fun clearGroup(group: String) = note("clearGroup:$group")
        override suspend fun holdScreen(action: Action.HoldScreen) =
            note("holdScreen:${action.screen}/${action.mode}/${action.on}")
        override suspend fun message(action: Action.Message) =
            note("message:${action.text}${action.template}${action.tokens.values}${action.durationSeconds}")
        override suspend fun prop(action: Action.Prop) = note("prop:${action.prop}=${action.on}", action)
        override suspend fun lowerThird(preset: String) = note("lowerThird:$preset", Action.LowerThird(preset))
        override suspend fun timer(action: Action.Timer) =
            note("timer:${action.mode}/${action.seconds}/${action.until}")
        override suspend fun media(command: MediaCommand) = note("media:$command")
        override suspend fun obsScene(scene: String) = note("obs:$scene", Action.ObsScene(scene))
        override suspend fun atemKey(action: Action.AtemKey) =
            note("atemKey:${action.downstream}/${action.mixEffect}/${action.keyer}=${action.on}", action)
        override suspend fun atemMacro(index: Int) = note("atemMacro:$index")
        override suspend fun companion(action: Action.CompanionPress) =
            note("companion:${action.connection}/${action.placement}/${action.button}")
        var chainDepthAtNext = -1
        override suspend fun next() {
            chainDepthAtNext = currentChainDepth()
            note("next")
        }
        override suspend fun previous() = note("previous")
        override suspend fun advance(forward: Boolean) = note("advance:$forward")
        override suspend fun selectTab(tab: String) = note("tab:$tab")
        override suspend fun bibleOrder(translations: List<String>) =
            note("bibleOrder:${translations.joinToString(",")}")
        override suspend fun cycleBible(forward: Boolean) = note("bibleCycle:$forward")
        override suspend fun swapBibles() = note("bibleSwap")
        override suspend fun searchBible(query: String) = note("bibleSearch:$query")
        override suspend fun showPassage(reference: String) = note("passage:$reference")
        override suspend fun showSong(query: String) = note("song:$query")
        override suspend fun searchSongs(query: String) = note("songSearch:$query")
        override suspend fun songSection(forward: Boolean) = note("songSection:$forward")
        override suspend fun songTitle() = note("songTitle")
        override suspend fun songLanguageOrder(languages: List<Int>) = note("songLanguageOrder:$languages")
        override suspend fun cycleSongLanguage(forward: Boolean) = note("songLanguageCycle:$forward")
        override suspend fun filterSongbook(songbook: String) = note("songbook:$songbook")
        override suspend fun openPictures(folder: String) = note("pictures:$folder")
        override suspend fun showPictures(folder: String) = note("showPictures:$folder")
        override suspend fun showPicture(index: Int) = note("picture:$index")
        override suspend fun stepPicture(forward: Boolean) = note("pictureStep:$forward")
        override suspend fun playSlideshow(action: Action.PlaySlideshow) =
            note("slideshowPlay:${action.loop}/${action.interval}/${action.transitionMs}/${action.animation}")
        override suspend fun pauseSlideshow() = note("slideshowPause")
        override suspend fun toggleSlideshow() = note("slideshowToggle")
        override suspend fun openPresentation(file: String) = note("presentation:$file")
        override suspend fun showPresentation(file: String) = note("showPresentation:$file")
        override suspend fun goToSlide(index: Int) = note("slide:$index")
        override suspend fun stepSlide(forward: Boolean) = note("slideStep:$forward")
        override suspend fun playPresentation(action: Action.PlayPresentation) =
            note("deckPlay:${action.loop}/${action.interval}/${action.transitionMs}/${action.animation}")
        override suspend fun pausePresentation() = note("deckPause")
        override suspend fun togglePresentation() = note("deckToggle")
        override suspend fun presentationBlank(on: Boolean?) = note("presentationBlank:$on")
        override suspend fun clearPresentation() = note("presentationClear")
        override suspend fun awaitMediaEnd() = note("waitMedia")
        override suspend fun showNote(text: String) = note("note:$text")
        override suspend fun goToSection(label: String) = note("songGoTo:$label")
        override suspend fun songLine(forward: Boolean) = note("songLine:$forward")
        override suspend fun clearText() = note("clearText")
        override suspend fun atemCut(mixEffect: Int) = note("atemCut:$mixEffect")
        override suspend fun showWebPage(url: String) = note("web:$url")
        override suspend fun stepTab(forward: Boolean) = note("tab:$forward")
        override suspend fun stepBible(step: String) = note("bible:$step")
        override suspend fun transposeChords(steps: Int) = note("transpose:$steps")
        override suspend fun stepSongRow(forward: Boolean) = note("songRow:$forward")
        override suspend fun addToSchedule(kind: String, value: String) = note("add:$kind:$value")
        override suspend fun loadSchedule(file: String) = note("load:$file")
        override suspend fun showPictureFile(file: String) = note("picture:$file")
        override suspend fun playSound(file: String, volume: Int) = note("sound:$file:$volume")
        override suspend fun vmix(action: Action.VmixFunction) = note("vmix:${action.function}")
        override suspend fun atemAux(aux: Int, input: Int) = note("aux:$aux:$input")
        override suspend fun atemTransition(mixEffect: Int, style: String) = note("transition:$mixEffect:$style")
        override suspend fun awaitEvent(event: String) = note("event:$event")
        override suspend fun openWindow(window: String) = note("window:$window")
        override suspend fun showScene(name: String) = note("scene:$name")
        override suspend fun nextQuestion() = note("qaNext")
        override suspend fun clearQuestion() = note("qaClear")
        override suspend fun captions(on: Boolean?) = note("captions:$on")
        override suspend fun fadeVolume(percent: Int, seconds: Double) = note("fade:$percent:$seconds")
        override suspend fun switchOutputProfile(screen: String, profile: String) = note("profile:$screen:$profile")
        override suspend fun switchOutput(action: Action.SwitchOutput) = note("output:${action.kind}:${action.on}")
        override suspend fun atemAuto(mixEffect: Int) = note("atemAuto:$mixEffect")
        override suspend fun atemPreview(mixEffect: Int, input: Int) = note("atemPreview:$mixEffect:$input")
        override suspend fun obsOutput(stream: Boolean, on: Boolean?) = note("obs:$stream:$on")
        override suspend fun httpRequest(action: Action.HttpRequest) = note("http:${action.url}")
        override suspend fun sendOsc(action: Action.SendOsc) = note("osc:${action.address}")
        override suspend fun sendMidi(action: Action.SendMidi) = note("midi:${action.number}")
        override suspend fun blackout(on: Boolean?) = note("blackout:$on")
        override suspend fun releaseScreens() = note("releaseScreens")
        override suspend fun selectRow(rowId: String) = note("selectRow:$rowId")
        override suspend fun hideLowerThird() = note("lowerThirdHide")
        var live = setOf("ANY", "LYRICS")
        override fun isLive(content: String): Boolean = check(content != "BOOM") { "no such" }.let { content in live }
        override suspend fun openMedia(file: String) = note("mediaOpen:$file")
        override suspend fun showMedia(file: String) = note("mediaShow:$file")
        override suspend fun mediaVolume(percent: Int) = note("mediaVolume:$percent")
        override suspend fun mediaMute(on: Boolean?) = note("mediaMute:$on")
        override suspend fun mediaSubtitles(on: Boolean?) = note("mediaSubtitles:$on")
        override suspend fun mediaScale(mode: String) = note("mediaScale:$mode")
        override suspend fun mediaLoop(on: Boolean?) = note("mediaLoop:$on")
        override suspend fun mediaSeek(seconds: Double, relative: Boolean) = note("mediaSeek:$seconds/$relative")
        override suspend fun showAnnouncement(text: String) = note("announcement:$text")
        override suspend fun styleAnnouncement(action: Action) = note("announcementStyle:$action")
        override suspend fun resetAnnouncementTimer() = note("announcementTimerReset")
        override suspend fun awaitOperator(prompt: String) = note("waitOperator:$prompt")
        override suspend fun presentationLoop(on: Boolean?) = note("presentationLoop:$on")
        override fun macro(name: String): List<Action>? = macros[name]
        override fun reportError(action: Action, error: Throwable) {
            errors += action to error.message.orEmpty()
        }
    }

    private fun TestScope.recorder(
        macros: Map<String, List<Action>> = emptyMap(),
        failing: Set<Action> = emptySet(),
    ) = Recorder({ currentTime }, macros, failing)

    @Test
    fun `every action reaches its call, in order`() = runTest {
        val host = recorder()
        ActionRunner(host, this).perform(
            listOf(
                Action.GoLive("row1", plays = 2), Action.ToPreview("row2"), Action.Take("SLIDE"),
                Action.Clear("PROPS"),
                Action.ClearAll, Action.ClearGroup("Text"), Action.HoldScreen("2", "blank", true), Action.Message("Hi"),
                Action.Prop("Logo", true),
                Action.Prop("Badge"),
                Action.LowerThird("Pastor"), Action.Timer(), Action.Media(MediaCommand.STOP), Action.ObsScene("Wide"),
                Action.AtemKey(keyer = 2), Action.AtemMacro(1), Action.CompanionPress("S", 5), Action.NextItem,
                Action.PreviousItem, Action.SelectTab("SONGS"), Action.BibleOrder(listOf("a.spb", "b.spb")),
                Action.CycleBible(forward = false), Action.SwapBibles,
                Action.SearchBible("love"), Action.ShowPassage("Psalm 23:1-6"), Action.ShowSong("123"),
                Action.SearchSongs("grace"), Action.SongSection(forward = false), Action.SongTitle,
                Action.SongLanguageOrder(listOf(1, 0)), Action.CycleSongLanguage(), Action.FilterSongbook("Hymns"),
                Action.OpenPictures("/p"), Action.ShowPictures("/p"), Action.ShowPicture(2), Action.StepPicture(),
                Action.PlaySlideshow(loop = true, interval = 4.0, transitionMs = 300, animation = "FADE"),
                Action.PauseSlideshow, Action.ToggleSlideshow, Action.OpenPresentation("/d.pptx"),
                Action.ShowPresentation("/d.pptx"), Action.GoToSlide(3), Action.StepSlide(forward = false),
                Action.PlayPresentation(interval = 8.0), Action.PausePresentation, Action.TogglePresentation,
                Action.PresentationBlank(on = true), Action.ClearPresentation, Action.PresentationLoop(on = false),
                Action.WaitForMediaEnd, Action.WaitForOperator("Ready?"), Action.OpenMedia("/v.mp4"),
                Action.ShowMedia("/v.mp4"), Action.MediaVolume(40), Action.MediaMute(),
                Action.MediaSubtitles(on = true),
                Action.MediaScale("FILL"), Action.MediaLoop(on = false), Action.MediaSeek(-10.0, relative = true),
                Action.ShowAnnouncement("Welcome"), Action.AnnouncementLoops(2), Action.ResetAnnouncementTimer,
                Action.OperatorNote("Pastor up"), Action.GoToSection("Chorus"), Action.SongLine(forward = false),
                Action.ClearText, Action.Blackout(on = true), Action.ReleaseScreens, Action.SelectRow("r1"),
                Action.HideLowerThird, Action.AtemCut(1), Action.AtemAuto(0), Action.AtemPreview(0, 2),
                Action.ObsStream(true), Action.ObsRecord(), Action.HttpRequest("http://x"), Action.SendOsc("/go"),
                Action.SendMidi(number = 60), Action.ShowWebPage("http://x"), Action.ShowScene("Intro"),
                Action.NextQuestion, Action.ClearQuestion, Action.Captions(true), Action.FadeVolume(20, 2.0),
                Action.SwitchOutputProfile("1", "Stage"), Action.SwitchOutput("ndi", on = false),
                Action.StepTab(forward = false), Action.OpenWindow("CALENDAR"), Action.StepBible("NEXT_CHAPTER"),
                Action.TransposeChords(-2), Action.StepSongRow(true), Action.AddToSchedule("web", "http://x"),
                Action.LoadSchedule("a.cps"), Action.ShowPictureFile("logo.png"), Action.PlaySound("bell.wav", 50),
                Action.VmixFunction(function = "Fade"), Action.AtemAux(1, 2), Action.AtemTransition(0, "DIP"),
                Action.WaitForEvent("clear"),
            ),
        )
        assertEquals(
            listOf(
                "goLive:row1x2", "preview:row2", "take:SLIDE", "clear:PROPS", "clearAll", "clearGroup:Text",
                "holdScreen:2/blank/true",
                "message:Hi[]null", "prop:Logo=true", "prop:Badge=null", "lowerThird:Pastor", "timer:duration/0/",
                "media:STOP", "obs:Wide", "atemKey:false/0/2=true", "atemMacro:1", "companion:S//5", "next", "previous",
                "tab:SONGS", "bibleOrder:a.spb,b.spb", "bibleCycle:false", "bibleSwap",
                "bibleSearch:love", "passage:Psalm 23:1-6", "song:123", "songSearch:grace", "songSection:false",
                "songTitle", "songLanguageOrder:[1, 0]", "songLanguageCycle:true", "songbook:Hymns",
                "pictures:/p", "showPictures:/p", "picture:2", "pictureStep:true",
                "slideshowPlay:true/4.0/300/FADE", "slideshowPause", "slideshowToggle",
                "presentation:/d.pptx", "showPresentation:/d.pptx", "slide:3", "slideStep:false",
                "deckPlay:null/8.0/null/null", "deckPause", "deckToggle", "presentationBlank:true",
                "presentationClear", "presentationLoop:false", "waitMedia", "waitOperator:Ready?",
                "mediaOpen:/v.mp4", "mediaShow:/v.mp4", "mediaVolume:40", "mediaMute:null", "mediaSubtitles:true",
                "mediaScale:FILL", "mediaLoop:false", "mediaSeek:-10.0/true", "announcement:Welcome",
                "announcementStyle:${Action.AnnouncementLoops(2)}", "announcementTimerReset", "note:Pastor up",
                "songGoTo:Chorus", "songLine:false", "clearText", "blackout:true", "releaseScreens", "selectRow:r1",
                "lowerThirdHide", "atemCut:1", "atemAuto:0", "atemPreview:0:2", "obs:true:true", "obs:false:null",
                "http:http://x", "osc:/go", "midi:60", "web:http://x", "scene:Intro", "qaNext", "qaClear",
                "captions:true", "fade:20:2.0", "profile:1:Stage", "output:ndi:false", "tab:false", "window:CALENDAR",
                "bible:NEXT_CHAPTER", "transpose:-2", "songRow:true", "add:web:http://x", "load:a.cps",
                "picture:logo.png", "sound:bell.wav:50", "vmix:Fade", "aux:1:2", "transition:0:DIP", "event:clear",
            ).map { "$it@0" },
            host.calls,
        )
    }

    @Test
    fun `flow is the runner's, so a host is never handed it`() = runTest {
        val host = recorder()
        val flow = listOf(Action.Wait(1.0), Action.RunMacro("m"), Action.Unknown(JsonObject(emptyMap())))
        flow.forEach { host.dispatch(it) }
        assertEquals(emptyList(), host.calls)
    }

    @Test
    fun `wait until holds the list until that time of day, and runs on at once past it`() = runTest {
        val host = recorder()
        val runner = ActionRunner(host, this, clock = { LocalTime.of(10, 0) })
        runner.run(listOf(Action.WaitUntil("10:00:05"), Action.ClearAll, Action.WaitUntil("9:00"), Action.NextItem))
        advanceUntilIdle()
        assertEquals(listOf("clearAll@5000", "next@5000"), host.calls)
    }

    @Test
    fun `a time that is not one is reported, and the list runs on`() = runTest {
        val host = recorder()
        ActionRunner(host, this).run(listOf(Action.WaitUntil("noon-ish"), Action.ClearAll))
        advanceUntilIdle()
        assertEquals(listOf("clearAll@0"), host.calls)
        assertEquals(Action.WaitUntil("noon-ish"), host.errors.single().first)
    }

    @Test
    fun `repeat runs the steps after it that many times, telling each step by its place`() = runTest {
        val host = recorder()
        val steps = mutableListOf<Int>()
        ActionRunner(host, this).run(
            listOf(Action.ClearAll, Action.Repeat(3), Action.NextItem, Action.Wait(1.0)),
            onStep = { steps += it },
        )
        advanceUntilIdle()
        assertEquals(listOf("clearAll@0", "next@0", "next@1000", "next@2000"), host.calls)
        assertEquals(listOf(0, 1, 2, 3, 2, 3, 2, 3), steps)
    }

    @Test
    fun `an endless repeat goes on until stopped, and one with nothing to wait on runs once`() = runTest {
        val host = recorder()
        val runner = ActionRunner(host, this)
        runner.run(listOf(Action.Repeat(0), Action.NextItem, Action.WaitUntil("23:59:59")), key = "loop")
        runner.run(listOf(Action.Repeat(0), Action.ClearAll), key = "spin")
        runner.run(listOf(Action.ClearAll, Action.Repeat(5)), key = "empty")
        runCurrent()
        assertEquals(listOf("next@0", "clearAll@0", "clearAll@0"), host.calls)
        assertEquals(Action.Repeat(0), host.errors.single().first, "the one with no wait is reported")
        runner.cancel("loop")
        advanceUntilIdle()
        assertFalse(runner.isRunning("loop"))
    }

    @Test
    fun `a host's own waits reach it, as calls`() = runTest {
        val host = recorder()
        ActionRunner(host, this).run(listOf(Action.WaitForMediaEnd, Action.WaitForOperator("Ready?")))
        advanceUntilIdle()
        assertEquals(listOf("waitMedia@0", "waitOperator:Ready?@0"), host.calls)
    }

    @Test
    fun `a wait holds the rest of its list, and an unknown action is passed over`() = runTest {
        val host = recorder()
        val unknown = Action.Unknown(JsonObject(emptyMap()))
        ActionRunner(host, this).run(
            listOf(Action.ClearAll, Action.Wait(1.5), unknown, Action.NextItem, Action.Wait(-1.0)),
        )
        advanceUntilIdle()
        assertEquals(listOf("clearAll@0", "next@1500"), host.calls)
    }

    @Test
    fun `a macro runs in place, and nests no deeper than the limit`() = runTest {
        val macros = mapOf(
            "walk in" to listOf(Action.ObsScene("Wide"), Action.RunMacro("lights")),
            "lights" to listOf(Action.AtemMacro(0)),
            "forever" to listOf(Action.NextItem, Action.RunMacro("forever")),
        )
        val host = recorder(macros)
        val runner = ActionRunner(host, this)
        runner.perform(listOf(Action.RunMacro("walk in"), Action.ClearAll))
        assertEquals(listOf("obs:Wide@0", "atemMacro:0@0", "clearAll@0"), host.calls)
        host.calls.clear()
        runner.perform(listOf(Action.RunMacro("forever")))
        assertEquals(ActionRunner.MAX_MACRO_DEPTH, host.calls.size, "one call per macro level")
        val refused: Pair<Action, String> = Action.RunMacro("forever") to "Macros nested deeper than 8"
        assertEquals(listOf(refused), host.errors)
    }

    @Test
    fun `a missing macro or a failing action is reported, and the list runs on`() = runTest {
        val failingKey = Action.AtemKey(keyer = 9)
        val host = recorder(failing = setOf(Action.ObsScene("Gone"), failingKey, Action.ClearGroup("x")))
        ActionRunner(host, this).perform(
            listOf(Action.RunMacro("nope"), Action.ObsScene("Gone"), failingKey, Action.NextItem),
        )
        assertEquals(listOf("next@0"), host.calls)
        assertEquals(
            listOf<Pair<Action, String>>(
                Action.RunMacro("nope") to "No macro called nope",
                Action.ObsScene("Gone") to "OBS is gone",
                failingKey to "atemKey:false/0/9=true failed",
            ),
            host.errors,
        )
    }

    @Test
    fun `a run under a key replaces the one still going under it`() = runTest {
        val host = recorder()
        val runner = ActionRunner(host, this)
        runner.run(listOf(Action.Wait(1.0), Action.ObsScene("Old")), key = "row1")
        runCurrent()
        assertTrue(runner.isRunning("row1"))
        runner.run(listOf(Action.Wait(1.0), Action.ObsScene("New")), key = "row1")
        advanceUntilIdle()
        assertEquals(listOf("obs:New@1000"), host.calls)
        assertFalse(runner.isRunning("row1"))
    }

    @Test
    fun `a run can be stopped on its own or with every other`() = runTest {
        val host = recorder()
        val runner = ActionRunner(host, this)
        runner.run(listOf(Action.Wait(1.0), Action.ObsScene("A")), key = "a")
        runner.run(listOf(Action.Wait(1.0), Action.ObsScene("B")), key = "b")
        runner.run(listOf(Action.Wait(1.0), Action.ObsScene("C")), key = "c")
        runner.run(listOf(Action.Wait(1.0), Action.ObsScene("D")))
        advanceTimeBy(500)
        runner.cancel("a")
        runner.cancel("nothing")
        runner.cancelAll()
        advanceUntilIdle()
        assertEquals(listOf("obs:D@1000"), host.calls)
        assertFalse(runner.isRunning("b"))
    }

    @Test
    fun `a failure of any type is reported and passed over, and the scope it runs in lives on`() = runTest {
        val prop = Action.Prop("logo")
        val host = recorder(failing = setOf(prop, Action.LowerThird("gone")))
        val runner = ActionRunner(host, this)

        runner.run(listOf(prop, Action.LowerThird("gone"), Action.NextItem), key = "row")
        advanceUntilIdle()
        runner.run(listOf(Action.PreviousItem))
        advanceUntilIdle()

        assertEquals(listOf("next@0", "previous@0"), host.calls)
        assertEquals(listOf<Action>(prop, Action.LowerThird("gone")), host.errors.map { it.first })
    }

    @Test
    fun `advance and retreat step the host forward and back`() = runTest {
        val host = recorder()
        ActionRunner(host, this).perform(listOf(Action.Advance, Action.Retreat))
        assertEquals(listOf("advance:true@0", "advance:false@0"), host.calls)
    }

    @Test
    fun `a run carries its chain depth to the host, and a run outside one is at depth 0`() = runTest {
        val host = recorder()
        val runner = ActionRunner(host, this)

        runner.run(listOf(Action.NextItem), key = "row", chainDepth = 3)
        advanceUntilIdle()
        assertEquals(3, host.chainDepthAtNext)

        runner.perform(listOf(Action.NextItem))
        assertEquals(0, host.chainDepthAtNext)
    }

    @Test
    fun `if live runs the next step only when the condition holds, and one that cannot be read holds`() = runTest {
        val host = recorder()
        ActionRunner(host, this).run(
            listOf(
                Action.IfLive("LYRICS"),
                Action.NextItem,
                Action.IfLive("BIBLE"),
                Action.PreviousItem,
                Action.IfLive("LYRICS", live = false),
                Action.PreviousItem,
                Action.IfLive("BOOM"),
                Action.ClearAll,
            ),
        )
        advanceUntilIdle()
        assertEquals(listOf("next@0", "clearAll@0"), host.calls)
        assertEquals(Action.IfLive("BOOM"), host.errors.single().first)
    }

    @Test
    fun `a macro run in the background does not hold the list up`() = runTest {
        val host = recorder(mapOf("m" to listOf(Action.Wait(10.0), Action.NextItem)))
        ActionRunner(host, this).run(listOf(Action.RunMacroInBackground("m"), Action.ClearAll))
        advanceUntilIdle()
        assertEquals(listOf("clearAll@0", "next@10000"), host.calls)
    }

    @Test
    fun `stop other macros stops every other keyed run and runs on`() = runTest {
        val host = recorder()
        val runner = ActionRunner(host, this)
        runner.run(listOf(Action.Wait(5.0), Action.NextItem), key = "a")
        runner.run(listOf(Action.StopOtherMacros, Action.ClearAll, Action.Wait(1.0), Action.PreviousItem), key = "b")
        advanceUntilIdle()
        assertEquals(listOf("clearAll@0", "previous@1000"), host.calls)
        assertFalse(runner.isRunning("a"))
    }
}
