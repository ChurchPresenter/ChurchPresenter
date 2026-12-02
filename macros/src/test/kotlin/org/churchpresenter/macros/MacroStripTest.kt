@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonObject
import org.churchpresenter.settings.Macro
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.action_wait
import org.churchpresenter.strings.generated.resources.action_wait_seconds
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.action_next
import org.churchpresenter.strings.generated.resources.macros_deck_ask
import org.churchpresenter.strings.generated.resources.macros_deck_continue
import org.churchpresenter.strings.generated.resources.macros_deck_empty
import org.churchpresenter.strings.generated.resources.macros_deck_hint
import org.churchpresenter.strings.generated.resources.macros_deck_idle
import org.churchpresenter.strings.generated.resources.macros_deck_last
import org.churchpresenter.strings.generated.resources.macros_deck_open_builder
import org.churchpresenter.strings.generated.resources.macros_deck_run
import org.churchpresenter.strings.generated.resources.macros_deck_running
import org.churchpresenter.strings.generated.resources.macros_deck_step
import org.churchpresenter.strings.generated.resources.macros_deck_stop
import org.churchpresenter.strings.generated.resources.macros_deck_waiting
import org.churchpresenter.strings.generated.resources.macros_run
import kotlin.test.Test
import kotlin.test.assertEquals

class MacroStripTest {

    private val walkIn = Macro(
        "walk",
        "Walk in",
        actions = listOf(Action.Wait(2.0), Action.NextItem, Action.Unknown(JsonObject(emptyMap()))),
        icon = "Church",
        background = "#202020",
    )
    private val sermon = Macro("sermon", "Sermon")
    private val hidden = Macro("hidden", "Hidden", showInDeck = false)

    private class Seen {
        val ran = mutableListOf<String>()
        var stopped = 0
        var confirmed = 0
        var cancelled = 0
        var continued = 0
        val builder = mutableListOf<Boolean>()
    }

    private fun strip(
        runs: MacroDeckRuns,
        macros: List<Macro> = listOf(walkIn, sermon, hidden),
        dark: Boolean = false,
        block: ComposeUiTest.(Seen) -> Unit,
    ) = runComposeUiTest {
        val seen = Seen()
        val actions = MacroDeckActions(
            onRun = { seen.ran += it.id },
            onStop = { seen.stopped++ },
            onConfirm = { seen.confirmed++ },
            onCancelAsk = { seen.cancelled++ },
            onOpenBuilder = { seen.builder += it },
            onContinue = { seen.continued++ },
        )
        setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else MaterialTheme.colorScheme) {
                Box(Modifier.width(1200.dp)) {
                    MacroStrip(MacroDeckState(macros, runs, emptyList(), mapOf("walk" to "⌃⌥1")), actions)
                }
            }
        }
        block(seen)
    }

    @Test
    fun `idle shows a key per deck macro and runs one when pressed`() = strip(MacroDeckRuns(null, null, null)) { seen ->
        onNodeWithText(text(Res.string.macros_deck_idle)).assertExists()
        onNodeWithText(text(Res.string.macros_deck_hint)).assertExists()
        onNodeWithText("SE").assertExists()
        onNodeWithContentDescription(text(Res.string.macros_deck_run, "Hidden")).assertDoesNotExist()
        onNodeWithText(text(Res.string.macros_deck_stop)).assertDoesNotExist()
        onNodeWithContentDescription(text(Res.string.macros_deck_run, "Walk in")).performClick()
        onNodeWithContentDescription(text(Res.string.macros_deck_run, "Sermon")).performClick()
        assertEquals(listOf("walk", "sermon"), seen.ran)
        onNodeWithContentDescription(text(Res.string.macros_deck_open_builder)).performClick()
        assertEquals(listOf(false), seen.builder)
    }

    private fun ComposeUiTest.hover(description: String) {
        onNodeWithContentDescription(description).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
    }

    @Test
    fun `a key and the pen name themselves in a tooltip under the pointer`() =
        strip(MacroDeckRuns(null, null, null)) {
            hover(text(Res.string.macros_deck_run, "Walk in"))
            onNodeWithText("⌃⌥1").assertExists()
            hover(text(Res.string.macros_deck_run, "Sermon"))
            onNodeWithText("Sermon").assertExists()
            hover(text(Res.string.macros_deck_open_builder))
            onNodeWithText(text(Res.string.macros_deck_open_builder)).assertExists()
        }

    @Test
    fun `the last run is named when idle`() = strip(MacroDeckRuns(null, "Walk in", null)) {
        onNodeWithText(text(Res.string.macros_deck_last, "Walk in")).assertExists()
    }

    @Test
    fun `no deck macros says so`() = strip(MacroDeckRuns(null, null, null), macros = listOf(hidden)) {
        onNodeWithText(text(Res.string.macros_deck_empty)).assertExists()
    }

    @Test
    fun `a running macro names its step and can be stopped`() =
        strip(MacroDeckRuns(MacroRunStatus("walk", 0, 3), null, null), dark = true) { seen ->
            onNodeWithText(text(Res.string.macros_deck_running, "Walk in")).assertExists()
            onNodeWithText("${text(Res.string.action_wait)}: ${text(Res.string.action_wait_seconds, "2")}")
                .assertExists()
            onNodeWithText(text(Res.string.macros_deck_stop)).performClick()
            assertEquals(1, seen.stopped)
        }

    @Test
    fun `a note a running macro shows takes the place of its step's name`() =
        strip(MacroDeckRuns(MacroRunStatus("walk", 0, 3), null, null, note = "Pastor to the front")) {
            onNodeWithText("Pastor to the front").assertExists()
            onNodeWithText("${text(Res.string.action_wait)}: ${text(Res.string.action_wait_seconds, "2")}")
                .assertDoesNotExist()
        }

    @Test
    fun `a step with nothing to name shows only its kind`() =
        strip(MacroDeckRuns(MacroRunStatus("walk", 1, 3), null, null)) {
            onNodeWithText(text(Res.string.action_next)).assertExists()
        }

    @Test
    fun `an unknown step reads as from a newer version`() =
        strip(MacroDeckRuns(MacroRunStatus("walk", 2, 3), null, null)) {
            onNodeWithText(text(Res.string.action_unknown)).assertExists()
        }

    @Test
    fun `a step past the macro's end shows its number`() =
        strip(MacroDeckRuns(MacroRunStatus("walk", 5, 6), null, null)) {
            onNodeWithText(text(Res.string.macros_deck_step, 6, 6)).assertExists()
        }

    @Test
    fun `a run of a macro no longer listed shows idle with its step`() =
        strip(MacroDeckRuns(MacroRunStatus("gone", 0, 2), null, null)) {
            onNodeWithText(text(Res.string.macros_deck_idle)).assertExists()
            onNodeWithText(text(Res.string.macros_deck_step, 1, 2)).assertExists()
        }

    @Test
    fun `asking offers run and cancel, and no stop`() =
        strip(MacroDeckRuns(MacroRunStatus("walk", 0, 3), null, sermon)) { seen ->
            onNodeWithText(text(Res.string.macros_deck_ask, "Sermon")).assertExists()
            onNodeWithText(text(Res.string.macros_deck_stop)).assertDoesNotExist()
            onNodeWithText(text(Res.string.macros_run)).performClick()
            onNodeWithText(text(Res.string.cancel)).performClick()
            assertEquals(1, seen.confirmed)
            assertEquals(1, seen.cancelled)
        }

    @Test
    fun `a step waiting for the operator shows its prompt and continues`() =
        strip(MacroDeckRuns(null, null, null, waiting = "Pastor ready?")) { seen ->
            onNodeWithText("Pastor ready?").assertExists()
            onNodeWithText(text(Res.string.macros_deck_continue)).performClick()
            assertEquals(1, seen.continued)
        }

    @Test
    fun `a blank prompt reads as waiting for you`() = strip(MacroDeckRuns(null, null, null, waiting = "")) {
        onNodeWithText(text(Res.string.macros_deck_waiting)).assertExists()
    }

    @Test
    fun `continue does nothing by default`() {
        MacroDeckActions({}, {}, {}, {}, {}).onContinue()
    }
}
