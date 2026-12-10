package org.churchpresenter.showcontrol

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.schedule.TimerModes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** Actions as a file keeps them: by their stored names, and surviving a newer build's. */
class ActionSerializerTest {

    private val json = Json
    private val list = ListSerializer(Action.serializer())

    private val every: List<Action> = listOf(
        Action.GoLive(rowId = "row1", plays = 0),
        Action.GoLive(item = ScheduleItem.LabelItem("l", "Welcome", "#FFFFFF", "#000000")),
        Action.ToPreview(rowId = "row2"),
        Action.Take(),
        Action.Take("SLIDE"),
        Action.Clear("MESSAGES"),
        Action.ClearAll,
        Action.ClearGroup("Clear text"),
        Action.HoldScreen("2", "blank", on = true),
        Action.Message(template = "Nursery", tokens = mapOf("number" to "12"), durationSeconds = 30),
        Action.Prop("Logo", on = false),
        Action.LowerThird("Pastor"),
        Action.Timer(TimerModes.CLOCK, until = "10:30"),
        Action.Media(MediaCommand.PAUSE),
        Action.ObsScene("Wide"),
        Action.AtemKey(downstream = true, keyer = 1, on = false),
        Action.AtemMacro(3),
        Action.CompanionPress("conn1", 4, "LEFT_SIDEBAR"),
        Action.NextItem,
        Action.PreviousItem,
        Action.Advance,
        Action.Retreat,
        Action.SelectTab("SONGS"),
        Action.BibleOrder(listOf("kjv.spb", "rst.spb")),
        Action.CycleBible(forward = false),
        Action.SwapBibles,
        Action.SearchBible("love"),
        Action.ShowPassage("Psalm 23:1-6"),
        Action.ShowSong("123"),
        Action.SearchSongs("grace"),
        Action.SongSection(forward = false),
        Action.SongTitle,
        Action.SongLanguageOrder(listOf(1, 0)),
        Action.CycleSongLanguage(forward = false),
        Action.FilterSongbook("Hymns"),
        Action.OpenPictures("/pictures/Welcome"),
        Action.ShowPictures("/pictures/Welcome"),
        Action.ShowPicture(2),
        Action.StepPicture(forward = false),
        Action.PlaySlideshow(loop = true, interval = 4.0, transitionMs = 300, animation = "FADE"),
        Action.PauseSlideshow,
        Action.ToggleSlideshow,
        Action.OpenPresentation("/decks/Sermon.pptx"),
        Action.ShowPresentation("/decks/Sermon.pptx"),
        Action.GoToSlide(4),
        Action.StepSlide(forward = false),
        Action.PlayPresentation(loop = false, interval = 8.0, transitionMs = 250, animation = "SLIDE_LEFT"),
        Action.PausePresentation,
        Action.TogglePresentation,
        Action.PresentationBlank(on = true),
        Action.ClearPresentation,
        Action.WaitUntil("10:29:30"),
        Action.WaitForMediaEnd,
        Action.WaitForOperator("Pastor ready?"),
        Action.Repeat(3),
        Action.OpenMedia("/media/Welcome.mp4"),
        Action.ShowMedia("/media/Welcome.mp4"),
        Action.MediaVolume(40),
        Action.MediaMute(on = true),
        Action.MediaSubtitles(on = false),
        Action.MediaScale("FILL"),
        Action.MediaLoop(on = true),
        Action.MediaSeek(90.0),
        Action.StopOtherMacros,
        Action.RunMacroInBackground("Lights"),
        Action.OperatorNote("Pastor up"),
        Action.IfLive("NOTHING"),
        Action.GoToSection("Verse 2"),
        Action.SongLine(forward = false),
        Action.ClearText,
        Action.Blackout(on = true),
        Action.ReleaseScreens,
        Action.SelectRow("r1"),
        Action.HideLowerThird,
        Action.AtemCut(1),
        Action.AtemAuto(),
        Action.AtemPreview(0, 3010),
        Action.ObsStream(on = true),
        Action.ObsRecord(),
        Action.HttpRequest("http://localhost/go", "POST", "{}"),
        Action.SendOsc("/lights/1", "0.5"),
        Action.SendMidi(controlChange = true, channel = 2, number = 7, value = 64),
        Action.ShowWebPage("https://example.com"),
        Action.ShowScene("Intro"),
        Action.NextQuestion,
        Action.ClearQuestion,
        Action.Captions(on = false),
        Action.FadeVolume(20, 2.5),
        Action.SwitchOutputProfile("2", "Stage"),
        Action.SwitchOutput("browser", "Stream", on = true),
        Action.StepTab(forward = false),
        Action.OpenWindow("STATISTICS"),
        Action.StepBible("PREVIOUS_VERSE"),
        Action.TransposeChords(-1),
        Action.StepSongRow(forward = false),
        Action.AddToSchedule("label", "Offering"),
        Action.LoadSchedule("/x/a.cps"),
        Action.ShowPictureFile("/x/logo.png"),
        Action.WaitForEvent("live"),
        Action.PlaySound("/x/bell.wav", 80),
        Action.VmixFunction("10.0.0.2:8088", "OverlayInput1In", "3", ""),
        Action.AtemAux(2, 1000),
        Action.AtemTransition(1, "WIPE"),
        Action.ShowAnnouncement("Welcome"),
        Action.AnnouncementTextColor("#FFEE00"),
        Action.AnnouncementBackground("#80000000"),
        Action.AnnouncementPosition("Bottom Center"),
        Action.AnnouncementAlignment("Left"),
        Action.AnnouncementAnimation("FADE"),
        Action.AnnouncementLoops(3),
        Action.AnnouncementShowFor(30),
        Action.AnnouncementSpeed(8.5),
        Action.AnnouncementFont(font = "Inter", size = 60, bold = true),
        Action.ResetAnnouncementTimer,
        Action.PresentationLoop(on = true),
        Action.Wait(1.5),
        Action.RunMacro("Walk in"),
    )

    @Test
    fun `every action survives the file`() {
        val written = json.encodeToString(list, every)
        assertEquals(every, json.decodeFromString(list, written))
    }

    @Test
    fun `each is stored by its own name, which never changes`() {
        val types = json.parseToJsonElement(json.encodeToString(list, every)).jsonArray
            .map { it.jsonObject.getValue("type").jsonPrimitive.content }.toSet()
        val pinned = setOf(
            "set", "preview", "take", "clear", "clearAll", "clearGroup", "holdScreen", "message", "prop", "lowerThird",
            "timer", "media", "obsScene", "atemKey", "atemMacro", "companion", "next", "advance", "retreat",
            "previous", "wait", "macro",
            "tab", "bibleOrder", "bibleCycle", "bibleSwap", "bibleSearch", "passage",
            "song", "songSearch", "songSection", "songTitle", "songLanguageOrder", "songLanguageCycle", "songbook",
            "pictures", "showPictures", "picture", "pictureStep", "slideshowPlay", "slideshowPause", "slideshowToggle",
            "presentation", "showPresentation", "slide", "slideStep", "deckPlay", "deckPause", "deckToggle",
            "presentationBlank", "presentationClear", "presentationLoop", "waitUntil", "waitMedia", "waitOperator",
            "repeat", "mediaOpen", "mediaShow", "mediaVolume", "mediaMute", "mediaSubtitles", "mediaScale",
            "mediaLoop", "mediaSeek", "stopOthers", "macroBackground", "note", "ifLive", "songGoTo",
            "songLine", "clearText", "blackout", "releaseScreens", "selectRow", "lowerThirdHide",
            "atemCut", "atemAuto", "atemPreview",
            "obsStream", "obsRecord", "http", "oscSend", "midiSend", "web", "scene", "qaNext", "qaClear", "captions",
            "mediaFade", "outputProfile", "outputSwitch", "tabStep", "openWindow", "bibleStep", "transpose",
            "songRow", "scheduleAdd", "scheduleLoad", "pictureFile", "waitEvent", "sound",
            "vmix", "atemAux", "atemTransition", "announcement",
            "announcementColor", "announcementBackground",
            "announcementPosition", "announcementAlign", "announcementAnimation", "announcementLoops",
            "announcementShowFor", "announcementSpeed", "announcementFont", "announcementTimerReset",
        )
        assertEquals(pinned, types)
        assertEquals(pinned, ActionSerializer.typeNames)
        assertEquals(
            """{"type":"media","command":"pause"}""",
            json.encodeToString(Action.serializer(), Action.Media(MediaCommand.PAUSE)),
        )
    }

    @Test
    fun `an action from a newer build is kept as written`() {
        val written = """[{"type":"hologram","colour":"blue"},{"type":"clearAll"}]"""
        val read = json.decodeFromString(list, written)
        assertEquals(
            Action.Unknown(JsonObject(mapOf("type" to JsonPrimitive("hologram"), "colour" to JsonPrimitive("blue")))),
            read.first(),
        )
        assertEquals(written, json.encodeToString(list, read))
    }

    @Test
    fun `a type that is not a name is unknown, kept as written, and the list around it still reads`() {
        val written = """[{"type":{"name":"set"}},{"type":["x"]},{"scene":"Wide"},{"type":"clearAll"}]"""
        val read = json.decodeFromString(list, written)
        assertEquals(3, read.count { it is Action.Unknown })
        assertEquals(Action.ClearAll, read.last())
        assertEquals(written, json.encodeToString(list, read))
    }

    @Test
    fun `a field it does not have is ignored, and one it cannot read keeps it unknown`() {
        val extra = """{"type":"obsScene","scene":"Wide","fade":3}"""
        assertEquals(Action.ObsScene("Wide"), json.decodeFromString(Action.serializer(), extra))
        assertIs<Action.Unknown>(json.decodeFromString(Action.serializer(), """{"type":"obsScene"}"""))
        assertIs<Action.Unknown>(json.decodeFromString(Action.serializer(), """{"type":"media","command":"rewind"}"""))
        assertIs<Action.Unknown>(json.decodeFromString(Action.serializer(), """{"scene":"Wide"}"""))
    }

    @Test
    fun `an action is an object`() {
        assertFailsWith<SerializationException> { json.decodeFromString(Action.serializer(), "\"clearAll\"") }
    }
}
