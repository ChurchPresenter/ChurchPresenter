@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.showcontrol.Action
import kotlin.test.Test
import kotlin.test.assertEquals

class RowActionMoreStepFieldsTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")

    private val choices = ActionChoices(scenes = listOf("Intro", "Worship"), profiles = listOf("Main", "Stage"))

    private class Seen {
        var saved: List<Action>? = null
    }

    private fun editor(actions: List<Action>, block: ComposeUiTest.(Seen) -> Unit) = runComposeUiTest {
        val seen = Seen()
        setContent {
            CompositionLocalProvider(LocalShowControlDevMode provides false) {
                MaterialTheme {
                    Box(Modifier.size(900.dp, 2000.dp)) {
                        RowActionsDialogContent(song, actions, listOf(song), choices, { seen.saved = it }, {})
                    }
                }
            }
        }
        block(seen)
    }

    private fun ComposeUiTest.save(seen: Seen): List<Action> {
        onNodeWithTag(ROW_ACTIONS_SAVE_TAG).performClick()
        waitForIdle()
        return checkNotNull(seen.saved)
    }

    private fun ComposeUiTest.pick(field: String, option: String) {
        onNodeWithTag(rowActionFieldTag(field)).performScrollTo().performClick()
        waitForIdle()
        onAllNodes(hasText(option)).onLast().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.flip(field: String = "Switch") {
        onNodeWithTag(rowActionFieldTag(field)).performScrollTo().performMouseInput { click(center) }
        waitForIdle()
    }

    private fun ComposeUiTest.type(field: String, text: String) {
        onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(rowActionFieldTag(field))))
            .performTextReplacement(text)
        waitForIdle()
    }

    @Test
    fun `flow, song, display and schedule steps take what is typed and picked`() = editor(
        listOf(
            Action.RunMacroInBackground(""),
            Action.OperatorNote(),
            Action.IfLive(),
            Action.GoToSection(),
            Action.Blackout(),
            Action.SelectRow(""),
        ),
    ) { seen ->
        type("Macro name", "Lights")
        type("Note", "Pastor up")
        pick("When", "Songs")
        pick("", "is not live")
        type("Section", "Bridge")
        flip()
        pick("Row", song.displayText)
        assertEquals(
            listOf(
                Action.RunMacroInBackground("Lights"),
                Action.OperatorNote("Pastor up"),
                Action.IfLive("LYRICS", false),
                Action.GoToSection("Bridge"),
                Action.Blackout(true),
                Action.SelectRow("s1"),
            ),
            save(seen),
        )
    }

    @Test
    fun `ATEM, OBS, HTTP, OSC and MIDI steps keep their numbers in range`() = editor(
        listOf(Action.AtemPreview(), Action.ObsStream(), Action.HttpRequest(), Action.SendOsc(), Action.SendMidi()),
    ) { seen ->
        onNodeWithTag(rowActionFieldTag("Body (optional)")).assertDoesNotExist()
        type("M/E", "2")
        type("Input (1 = Camera 1)", "3010")
        flip()
        pick("Method", "POST")
        type("Address (URL)", "http://x/go")
        type("Body (optional)", "{}")
        type("OSC address", "/go")
        type("Argument (optional)", "1")
        pick("Message", "Control change")
        type("Channel", "20")
        type("Number", "7")
        type("Value", "300")
        assertEquals(
            listOf(
                Action.AtemPreview(1, 3010),
                Action.ObsStream(true),
                Action.HttpRequest("http://x/go", "POST", "{}"),
                Action.SendOsc("/go", "1"),
                Action.SendMidi(controlChange = true, channel = 16, number = 7, value = 127),
            ),
            save(seen),
        )
    }

    @Test
    fun `a MIDI value within range is taken as typed`() = editor(listOf(Action.SendMidi())) { seen ->
        type("Value", "100")
        assertEquals(100, (save(seen).single() as Action.SendMidi).value)
    }

    @Test
    fun `a cut, an auto and a recording take their M-E and switch`() {
        editor(listOf(Action.AtemCut(), Action.ObsRecord(true))) { seen ->
            type("M/E", "2")
            flip()
            assertEquals(listOf(Action.AtemCut(1), Action.ObsRecord(false)), save(seen))
        }
        editor(listOf(Action.AtemAuto())) { seen ->
            type("M/E", "3")
            assertEquals(listOf(Action.AtemAuto(2)), save(seen))
        }
    }

    @Test
    fun `window, web, scene, captions, fade and profile steps take what is picked`() = editor(
        listOf(
            Action.OpenWindow(),
            Action.ShowWebPage(),
            Action.ShowScene("Intro"),
            Action.Captions(true),
            Action.FadeVolume(),
            Action.SwitchOutputProfile(),
        ),
    ) { seen ->
        pick("Window", "Calendar")
        type("Web address", "https://example.com")
        pick("Scene", "Worship")
        flip()
        type("Volume to (0–100)", "150")
        type("Over (seconds)", "2.5")
        type("Screen (number or all)", "2")
        pick("Profile", "Stage")
        assertEquals(
            listOf(
                Action.OpenWindow("CALENDAR"),
                Action.ShowWebPage("https://example.com"),
                Action.ShowScene("Worship"),
                Action.Captions(false),
                Action.FadeVolume(100, 2.5),
                Action.SwitchOutputProfile("2", "Stage"),
            ),
            save(seen),
        )
    }

    @Test
    fun `an output switch takes its kind, name and state`() = editor(listOf(Action.SwitchOutput())) { seen ->
        pick("Output", "OMT")
        type("Name (blank = all)", "Stream")
        flip()
        assertEquals(listOf(Action.SwitchOutput("omt", "Stream", true)), save(seen))
    }

    @Test
    fun `schedule, picture, event, sound, vMix and ATEM routing steps take what is typed`() = editor(
        listOf(
            Action.TransposeChords(), Action.AddToSchedule(), Action.LoadSchedule("/a.cps"),
            Action.ShowPictureFile("/logo.png"), Action.WaitForEvent(), Action.PlaySound("/b.wav"),
            Action.VmixFunction(),
            Action.AtemAux(), Action.AtemTransition(),
        ),
    ) { seen ->
        type("Semitones (negative goes down)", "-3")
        type("Song number or title", "12")
        onNodeWithText("/a.cps").assertExists()
        onNodeWithText("/logo.png").assertExists()
        pick("Until", "Something goes live")
        onNodeWithText("/b.wav").assertExists()
        type("Volume (0–100)", "40")
        type("vMix address", "10.0.0.2:8088")
        type("Function", "Fade")
        type("Input (optional)", "2")
        type("Value (optional)", "500")
        type("Aux", "2")
        type("Input (1 = Camera 1)", "5")
        type("M/E", "2")
        pick("Transition", "Wipe")
        assertEquals(
            listOf(
                Action.TransposeChords(-3), Action.AddToSchedule("song", "12"), Action.LoadSchedule("/a.cps"),
                Action.ShowPictureFile("/logo.png"), Action.WaitForEvent("live"), Action.PlaySound("/b.wav", 40),
                Action.VmixFunction("10.0.0.2:8088", "Fade", "2", "500"), Action.AtemAux(1, 5),
                Action.AtemTransition(1, "WIPE"),
            ),
            save(seen),
        )
    }

    @Test
    fun `an add step asks for what its kind names, starting blank on each`() =
        editor(listOf(Action.AddToSchedule("song", "12"))) { seen ->
            pick("Add", "Label")
            type("Label text", "Offering")
            assertEquals(listOf(Action.AddToSchedule("label", "Offering")), save(seen))
            pick("Add", "Web page")
            type("Web address", "https://x")
            assertEquals(listOf(Action.AddToSchedule("web", "https://x")), save(seen))
            pick("Add", "File")
            onNodeWithText("Browse...").assertExists()
            onNodeWithTag(rowActionFieldTag("File or folder")).assertExists()
            assertEquals(listOf(Action.AddToSchedule("file", "")), save(seen), "a file is only chosen with Browse")
        }

    @Test
    fun `each newer step names what it sets on its chip`() {
        var shown = emptyList<String>()
        val actions = listOf(
            Action.RunMacroInBackground("Lights"), Action.OperatorNote("Hi"), Action.IfLive("LYRICS"),
            Action.IfLive("ANY", live = false), Action.IfLive("ODD"), Action.GoToSection("Chorus"), Action.Blackout(),
            Action.SelectRow("s1"), Action.SelectRow("gone"), Action.AtemPreview(0, 3010), Action.ObsStream(true),
            Action.ObsRecord(), Action.HttpRequest("http://x", "POST"), Action.SendOsc("/go", "1"),
            Action.SendMidi(number = 60), Action.OpenWindow("CALENDAR"), Action.OpenWindow("ODD"),
            Action.ShowWebPage("https://x"), Action.ShowScene("Intro"), Action.Captions(false),
            Action.FadeVolume(20, 2.0), Action.SwitchOutputProfile("2", "Stage"),
            Action.SwitchOutput("browser", "", true), Action.SwitchOutput("xyz", "Cam"), Action.TransposeChords(2),
            Action.TransposeChords(-1), Action.AddToSchedule("file", "/a/b.mp4"), Action.AddToSchedule("song", "12"),
            Action.LoadSchedule("/s/a.cps"), Action.ShowPictureFile("/p/logo.png"), Action.WaitForEvent("live"),
            Action.WaitForEvent("odd"), Action.PlaySound("/s/bell.wav"),
            Action.VmixFunction(function = "Fade", input = "2"),
            Action.AtemAux(1, 5), Action.AtemTransition(style = "DIP"), Action.ClearText,
        )
        runComposeUiTest {
            setContent { shown = actions.map { actionDetail(it, listOf(song)) } }
            waitForIdle()
        }
        assertEquals(
            listOf(
                "Lights", "Hi", "Songs is live", "Anything is not live", "ODD is live", "Chorus", "Toggle",
                song.displayText, "", "3010", "On", "Toggle", "POST http://x", "/go 1", "60", "Calendar", "ODD",
                "https://x", "Intro", "Off", "20% · 2s", "2 · Stage", "Browser Source · On", "xyz · Cam · Toggle", "+2",
                "-1", "b.mp4", "12", "a.cps", "logo.png", "Something goes live", "odd", "bell.wav", "Fade 2", "2 · 5",
                "Dip", "",
            ),
            shown,
        )
    }

    @Test
    fun `what is not a number is not taken, and keeps the step as it was`() = editor(
        listOf(
            Action.TransposeChords(),
            Action.PlaySound(),
            Action.AtemAux(),
            Action.FadeVolume(),
            Action.SendMidi(),
        ),
    ) { seen ->
        type("Semitones (negative goes down)", "up")
        type("Volume (0–100)", "loud")
        type("Input (1 = Camera 1)", "cam")
        type("Volume to (0–100)", "x")
        type("Over (seconds)", "soon")
        type("Channel", "ch")
        assertEquals(
            listOf(
                Action.TransposeChords(),
                Action.PlaySound(),
                Action.AtemAux(),
                Action.FadeVolume(),
                Action.SendMidi(),
            ),
            save(seen),
        )
    }
}
