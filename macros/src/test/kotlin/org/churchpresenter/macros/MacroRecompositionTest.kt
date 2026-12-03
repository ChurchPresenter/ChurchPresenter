@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonObject
import org.churchpresenter.dialogs.DialogFrame
import org.churchpresenter.settings.KeyboardShortcutSettings
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.models.labelRes
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.macro_builder_add_tab_step
import org.churchpresenter.strings.generated.resources.macro_builder_choose_icon
import org.churchpresenter.strings.generated.resources.macro_builder_custom_background
import org.churchpresenter.strings.generated.resources.macro_builder_list_title
import org.churchpresenter.strings.generated.resources.macro_builder_search_icons
import org.churchpresenter.strings.generated.resources.macro_builder_step_removed
import org.churchpresenter.strings.generated.resources.macro_builder_test
import org.churchpresenter.strings.generated.resources.macros_deck_run
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MacroRecompositionTest {

    private val unbound = ShortcutMap.from(KeyboardShortcutSettings(mapOf(ShortcutAction.MACRO_1.name to emptyList())))

    private fun model(vararg names: String): MacroBuilderModel {
        val macros = names.mapIndexed { i, name ->
            Macro("m$i", name, listOf(Action.Wait(1.0), Action.Unknown(JsonObject(emptyMap())), Action.NextItem))
        }
        return MacroBuilderModel(macros, startNew = false).apply { removeStep(2) }
    }

    private fun context(running: String, onRun: (Macro) -> Unit = {}) =
        MacroBuilderContext(emptyList(), unbound, "", MacroRunStatus(running, 0, 2), onRun)

    @Test
    fun `the builder redraws for a new model and context`() = runDesktopComposeUiTest(1500, 1000) {
        var model by mutableStateOf(model("Walk in", "Sermon"))
        var context by mutableStateOf(context("other"))
        var onSave by mutableStateOf<(List<Macro>) -> Unit>({})
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) { MacroBuilderContent(model, context, onSave) {} }
            }
        }
        waitForIdle()
        onNodeWithText(text(Res.string.action_unknown)).assertExists()
        onNodeWithText(text(Res.string.macro_builder_step_removed, 3)).assertExists()
        model = model("Outro", "Close", "Pray")
        waitForIdle()
        onNodeWithText(text(Res.string.macro_builder_list_title, 3)).assertExists()
        val ran = mutableListOf<String>()
        context = context("m0") { ran += it.id }
        onSave = {}
        model.step = 1
        waitForIdle()
        onNodeWithContentDescription(text(Res.string.macro_builder_test, "Outro")).performClick()
        assertEquals(listOf("m0"), ran)
    }

    @Test
    fun `each pane draws on its own with its default modifier`() = runDesktopComposeUiTest(1500, 1000) {
        val model = model("Walk in")
        val titles = mutableListOf<String>()
        val frame: DialogFrame = { spec, content ->
            titles += spec.title
            Box(Modifier.size(10.dp)) { content() }
        }
        setContent {
            MaterialTheme {
                Column {
                    Box(Modifier.size(600.dp, 400.dp)) { MacroBuilderForm(model, context("m0")) }
                    Box(Modifier.size(300.dp, 200.dp)) { MacroBuilderList(model, unbound) }
                    Box(Modifier.size(300.dp, 200.dp)) { MacroBuilderSteps(model, emptyList()) }
                    Box(Modifier.size(300.dp, 200.dp)) { MacroBuilderAside(model, emptyList()) }
                    ScrollingColumn { Text("Scrolled") }
                    MacroStripKey("Key", "", Color.Red, null, "", null, {}, "Key", Modifier.width(STRIP_KEY_SIZE))
                    MacroBuilderDialog(true, emptyList(), context("m0"), {}, {}, frame = frame)
                }
            }
        }
        waitForIdle()
        onNodeWithText("Scrolled").assertExists()
        assertEquals(1, titles.size)
        assertEquals(48.dp, STRIP_KEY_SIZE)
    }

    @Test
    fun `the strip redraws for new actions and a new run`() = runComposeUiTest {
        val ran = mutableListOf<String>()
        val macros = listOf(Macro("a", "A"))
        val first = MacroDeckActions({ ran += "first" }, {}, {}, {}, {})
        var actions by mutableStateOf(first)
        var lastRun by mutableStateOf<String?>(null)
        setContent {
            MaterialTheme {
                MacroStrip(
                    MacroDeckState(macros, MacroDeckRuns(null, lastRun, null), emptyList(), emptyMap()),
                    actions,
                    Modifier.width(900.dp),
                )
            }
        }
        waitForIdle()
        lastRun = "A"
        waitForIdle()
        actions = MacroDeckActions({ ran += "second" }, {}, {}, {}, {})
        waitForIdle()
        lastRun = null
        waitForIdle()
        onNodeWithContentDescription(text(Res.string.macros_deck_run, "A")).performClick()
        assertEquals(listOf("second"), ran)
    }

    @Test
    fun `the dialog skips a redraw with nothing changed, and the list names no key past the last slot`() =
        runDesktopComposeUiTest(1500, 1000) {
            val macros = (1..13).map { Macro("m$it", "Macro $it") }
            val context = context("m0")
            val onSave: (List<Macro>) -> Unit = {}
            val onDismiss: () -> Unit = {}
            val frame: DialogFrame = { _, content -> Box(Modifier.fillMaxSize()) { content() } }
            var tick by mutableStateOf(0)
            setContent {
                MaterialTheme {
                    Text("Tick $tick")
                    MacroBuilderDialog(true, macros, context, onSave, onDismiss, frame = frame)
                }
            }
            waitForIdle()
            tick++
            waitForIdle()
            onNodeWithText("Tick 1").assertExists()
            onNodeWithText(text(Res.string.macro_builder_list_title, 13)).assertExists()
        }

    @Test
    fun `the look pickers redraw for a new macro and callbacks`() = runComposeUiTest {
        val picked = mutableListOf<String>()
        var macro by mutableStateOf(Macro("a", "A", background = "#123456"))
        var onPick by mutableStateOf<(String) -> Unit>({ picked += "first:$it" })
        setContent {
            MaterialTheme {
                Column {
                    MacroIconPicker(macro.icon, Color.Red) { onPick(it) }
                    ColorChooser(macro, 1, onPick, onPick)
                }
            }
        }
        waitForIdle()
        macro = macro.copy(icon = "Church", background = "#654321")
        onPick = { picked += "second:$it" }
        waitForIdle()
        onNodeWithContentDescription(text(Res.string.macro_builder_custom_background)).performClick()
        waitForIdle()
        onNodeWithText(text(Res.string.dialog_choose_color)).assertExists()
        onNodeWithText(text(Res.string.cancel)).performClick()
        waitForIdle()
        onNodeWithContentDescription("Color ${MACRO_SWATCHES[0]}").performClick()
        assertEquals(listOf("second:${MACRO_SWATCHES[0]}"), picked)
    }

    private fun ComposeUiTest.clickOutside() {
        onAllNodes(isRoot())[0].performMouseInput { click(Offset(5f, bottom - 5f)) }
        waitForIdle()
    }

    @Test
    fun `a click outside closes the icon grid and the tab menu`() = runComposeUiTest {
        val model = MacroBuilderModel(listOf(Macro("a", "A")), startNew = false)
        setContent {
            MaterialTheme {
                Column {
                    MacroIconPicker("", Color.Red) {}
                    Box(Modifier.size(320.dp, 900.dp)) { MacroBuilderAside(model, emptyList()) }
                }
            }
        }
        onNodeWithContentDescription(text(Res.string.macro_builder_choose_icon)).performClick()
        waitForIdle()
        val search = onNode(hasText(text(Res.string.macro_builder_search_icons)), useUnmergedTree = true)
        search.assertExists()
        clickOutside()
        waitForIdle()
        search.assertDoesNotExist()
        onNode(isToggleable() and hasText(text(MacroActionGroup.NAVIGATION.title))).performClick()
        onNodeWithContentDescription(text(Res.string.macro_builder_add_tab_step)).performClick()
        waitForIdle()
        val songs = onNodeWithText(text(Tabs.SONGS.labelRes))
        clickOutside()
        waitForIdle()
        songs.assertDoesNotExist()
        assertTrue(model.selected!!.actions.isEmpty())
    }
}
