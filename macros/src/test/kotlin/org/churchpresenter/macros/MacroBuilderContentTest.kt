@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import org.churchpresenter.strings.generated.resources.macro_builder_untitled
import org.churchpresenter.strings.generated.resources.macro_builder_drag_step
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.dialogs.DialogFrame
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.apply
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.macro_builder_copy_link
import org.churchpresenter.strings.generated.resources.macro_builder_delete
import org.churchpresenter.strings.generated.resources.macro_builder_duplicate
import org.churchpresenter.strings.generated.resources.macro_builder_empty
import org.churchpresenter.strings.generated.resources.macro_builder_list_title
import org.churchpresenter.strings.generated.resources.macro_builder_new
import org.churchpresenter.strings.generated.resources.macro_builder_option_ask
import org.churchpresenter.strings.generated.resources.macro_builder_option_deck
import org.churchpresenter.strings.generated.resources.macro_builder_option_once
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_button_hint
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_companion
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_companion_hint
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_schedule
import org.churchpresenter.strings.generated.resources.macro_builder_run_from_schedule_hint
import org.churchpresenter.strings.generated.resources.macro_builder_summary
import org.churchpresenter.strings.generated.resources.macro_builder_test
import org.churchpresenter.strings.generated.resources.macro_builder_title
import org.churchpresenter.strings.generated.resources.ok
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MacroBuilderContentTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")
    private val walkIn = Macro("walk", "Walk in", actions = listOf(Action.Wait(2.6), Action.NextItem), icon = "Church")
    private val sermon = Macro("sermon", "Sermon")
    private val outro = Macro("outro", "Outro")

    private class Seen {
        val saved = mutableListOf<List<Macro>>()
        var dismissed = 0
        val ran = mutableListOf<String>()
    }

    private fun context(seen: Seen, serverUrl: String = "", running: MacroRunStatus? = null) =
        MacroBuilderContext(listOf(song), ShortcutMap.DEFAULT, serverUrl, running) { seen.ran += it.id }

    private fun builder(
        macros: List<Macro> = listOf(walkIn, sermon, outro),
        serverUrl: String = "",
        running: MacroRunStatus? = null,
        block: ComposeUiTest.(MacroBuilderModel, Seen) -> Unit,
    ) = runDesktopComposeUiTest(BUILDER_WIDTH, BUILDER_HEIGHT) {
        val seen = Seen()
        val model = MacroBuilderModel(macros, startNew = false)
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    MacroBuilderContent(
                        model,
                        context(seen, serverUrl, running),
                        onSave = { seen.saved += it },
                        onDismiss = { seen.dismissed++ },
                    )
                }
            }
        }
        block(model, seen)
    }

    private fun ComposeUiTest.listRow(name: String): SemanticsNodeInteraction =
        onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    @Test
    fun `the dialog opens its window with the builder, and nothing while hidden`() = runComposeUiTest {
        val titles = mutableListOf<String>()
        val frame: DialogFrame = { spec, content ->
            titles += spec.title
            Box(Modifier.size(1400.dp, 1000.dp)) { content() }
        }
        val saved = mutableListOf<List<Macro>>()
        var visible by mutableStateOf(false)
        var main by mutableStateOf<WindowState?>(null)
        setContent {
            CompositionLocalProvider(LocalMainWindowState provides main) {
                MaterialTheme {
                    MacroBuilderDialog(
                        visible,
                        listOf(sermon),
                        context(Seen()),
                        onSave = { saved += it },
                        onDismiss = {},
                        startNew = true,
                        frame = frame,
                    )
                }
            }
        }
        waitForIdle()
        assertTrue(titles.isEmpty())
        visible = true
        waitForIdle()
        assertEquals(text(Res.string.macro_builder_title), titles.last())
        onNodeWithText(text(Res.string.macro_builder_list_title, 2)).assertExists()
        visible = false
        waitForIdle()
        main = WindowState(size = DpSize(1300.dp, 900.dp))
        visible = true
        waitForIdle()
        onNodeWithText(text(Res.string.apply)).performClick()
        assertEquals(listOf("Sermon", "macro2"), saved.single().map { it.name })
    }

    @Test
    fun `apply saves, OK saves and closes, cancel closes`() = builder { _, seen ->
        onNodeWithText(text(Res.string.apply)).performClick()
        assertEquals(listOf("walk", "sermon", "outro"), seen.saved.single().map { it.id })
        assertEquals(0, seen.dismissed)
        onNodeWithText(text(Res.string.ok)).performClick()
        assertEquals(2, seen.saved.size)
        assertEquals(1, seen.dismissed)
        onNodeWithText(text(Res.string.cancel)).performClick()
        assertEquals(2, seen.dismissed)
    }

    @Test
    fun `a macro's right-click menu deletes it`() = builder(macros = listOf(sermon)) { model, _ ->
        listRow("Sermon").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText(text(Res.string.macro_builder_delete)).performClick()
        waitForIdle()
        assertTrue(model.drafts.isEmpty())
        onNodeWithText(text(Res.string.macro_builder_empty)).assertExists()
    }

    @Test
    fun `the list picks a macro and adds a new one`() = builder { model, _ ->
        listRow("Sermon").performClick()
        assertEquals("sermon", model.selectedId)
        onAllNodesWithText(text(Res.string.macro_builder_new))[0].performClick()
        waitForIdle()
        assertEquals(4, model.drafts.size)
        assertEquals("macro4", model.selectedId)
        onNodeWithText(text(Res.string.macro_builder_list_title, 4)).assertExists()
    }

    @Test
    fun `searching filters the list`() = builder { model, _ ->
        onAllNodes(hasSetTextAction())[0].performTextReplacement("ser")
        waitForIdle()
        assertEquals("ser", model.query)
        listRow("Sermon").assertExists()
        listRow("Outro").assertDoesNotExist()
        listRow("Sermon").requestFocus().performKeyInput {
            withKeyDown(Key.AltLeft) { pressKey(Key.DirectionUp) }
        }
        assertEquals(listOf("walk", "sermon", "outro"), model.drafts.map { it.id })
    }

    @Test
    fun `alt and the arrows move a macro, other keys do nothing`() = builder { model, _ ->
        listRow("Sermon").requestFocus().performKeyInput {
            withKeyDown(Key.AltLeft) { pressKey(Key.DirectionUp) }
        }
        waitForIdle()
        assertEquals(listOf("sermon", "walk", "outro"), model.drafts.map { it.id })
        listRow("Sermon").requestFocus().performKeyInput {
            withKeyDown(Key.AltLeft) { pressKey(Key.DirectionDown) }
            withKeyDown(Key.AltLeft) { pressKey(Key.A) }
            pressKey(Key.DirectionDown)
        }
        waitForIdle()
        assertEquals(listOf("walk", "sermon", "outro"), model.drafts.map { it.id })
        assertEquals(listOf(1, 2, 3), model.drafts.map { it.keySlot })
    }

    @Test
    fun `dragging a macro moves it, and a short drag does not`() = builder { model, _ ->
        listRow("Walk in").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 12f)) }
            up()
        }
        waitForIdle()
        assertEquals(listOf("sermon", "outro", "walk"), model.drafts.map { it.id })
        listRow("Outro").performTouchInput {
            down(center)
            moveBy(Offset(0f, 25f))
            up()
        }
        waitForIdle()
        assertEquals(listOf("sermon", "outro", "walk"), model.drafts.map { it.id })
    }

    @Test
    fun `the name field renames the macro`() = builder { model, _ ->
        onAllNodes(hasSetTextAction())[1].performTextReplacement("Welcome")
        waitForIdle()
        assertEquals("Welcome", model.selected?.name)
        listRow("Welcome").assertExists()
    }

    @Test
    fun `the preview key runs the macro to test it`() = builder { _, seen ->
        onNodeWithContentDescription(text(Res.string.macro_builder_test, "Walk in")).performClick()
        assertEquals(listOf("walk"), seen.ran)
    }

    @Test
    fun `an untitled macro's preview is named new macro, and shows its run`() = builder(
        macros = listOf(Macro("blank", "")),
        running = MacroRunStatus("blank", 0, 1),
    ) { _, seen ->
        onNodeWithContentDescription(text(Res.string.macro_builder_test, text(Res.string.macro_builder_new)))
            .performClick()
        assertEquals(listOf("blank"), seen.ran)
    }

    @Test
    fun `run from shows a hint for each place`() = builder { _, _ ->
        onNodeWithText(text(Res.string.macro_builder_summary, 2, 3)).assertExists()
        onNodeWithText(text(Res.string.macro_builder_run_from_button_hint)).assertExists()
        onNodeWithText(text(Res.string.macro_builder_run_from_schedule)).performClick()
        onNodeWithText(text(Res.string.macro_builder_run_from_schedule_hint)).assertExists()
        onNodeWithText(text(Res.string.macro_builder_run_from_companion)).performClick()
        onNodeWithText(text(Res.string.macro_builder_run_from_companion_hint, "http://<server>", "Walk%20in"))
            .assertExists()
    }

    @Test
    fun `the companion hint names an untitled macro by its id on the server given`() = builder(
        macros = listOf(Macro("blank", "")),
        serverUrl = "http://10.0.0.2:8080",
    ) { _, _ ->
        onNodeWithText(text(Res.string.macro_builder_run_from_companion)).performClick()
        onNodeWithText(text(Res.string.macro_builder_run_from_companion_hint, "http://10.0.0.2:8080", "blank"))
            .assertExists()
    }

    @Test
    fun `dragging a macro down the list drops it where it is let go, and a step moves the same way`() =
        builder { model, _ ->
            val rowPitch = with(density) { 38.dp.toPx() }
            listRow("Walk in").performTouchInput {
                down(center)
                repeat(DRAG_STEPS) { moveBy(Offset(0f, rowPitch * 6 / DRAG_STEPS)) }
                up()
            }
            waitForIdle()
            assertEquals(listOf("sermon", "outro", "walk"), model.drafts.map { it.id })
            model.select("walk")
            waitForIdle()
            val stepPitch = with(density) { 58.dp.toPx() }
            val handle = text(Res.string.macro_builder_drag_step, 1)
            onNodeWithContentDescription(handle, useUnmergedTree = true).performTouchInput {
                down(center)
                repeat(DRAG_STEPS) { moveBy(Offset(0f, stepPitch * 1.5f / DRAG_STEPS)) }
                up()
            }
            waitForIdle()
            assertEquals(listOf<Action>(Action.NextItem, Action.Wait(2.6)), model.selected?.actions)
        }

    @Test
    fun `an untitled macro's right-click menu calls it untitled`() =
        builder(macros = listOf(Macro("blank", ""))) { _, _ ->
            val untitled = text(Res.string.macro_builder_untitled)
            val before = onAllNodesWithText(untitled).fetchSemanticsNodes().size
            listRow(untitled).performMouseInput { rightClick() }
            waitForIdle()
            assertEquals(before + 1, onAllNodesWithText(untitled).fetchSemanticsNodes().size, "the menu's header")
        }

    @Test
    fun `while a search narrows the list, a macro cannot be dragged out of place`() = builder { model, _ ->
        model.query = "a"
        waitForIdle()
        val rowPitch = with(density) { 38.dp.toPx() }
        listRow("Walk in").performTouchInput {
            down(center)
            repeat(DRAG_STEPS) { moveBy(Offset(0f, rowPitch * 3 / DRAG_STEPS)) }
            up()
        }
        waitForIdle()
        assertEquals(listOf("walk", "sermon", "outro"), model.drafts.map { it.id })
    }

    @Test
    fun `a macro's right-click menu names it and duplicates it`() = builder(macros = listOf(sermon)) { model, _ ->
        listRow("Sermon").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText(text(Res.string.macro_builder_duplicate)).performClick()
        waitForIdle()
        assertEquals(listOf("Sermon", "Sermon (copy)"), model.drafts.map { it.name })
        assertEquals("Sermon (copy)", model.selected?.name)
        onNodeWithText(text(Res.string.macro_builder_duplicate)).assertDoesNotExist()
    }

    @Test
    fun `the companion link can be copied once the server is on`() {
        builder { _, _ ->
            onNodeWithText(text(Res.string.macro_builder_run_from_companion)).performClick()
            onNodeWithText(text(Res.string.macro_builder_copy_link)).assertDoesNotExist()
        }
        builder(serverUrl = "http://10.0.0.2:8080") { _, _ ->
            onNodeWithText(text(Res.string.macro_builder_copy_link)).assertDoesNotExist()
            onNodeWithText(text(Res.string.macro_builder_run_from_companion)).performClick()
            onNodeWithText(text(Res.string.macro_builder_copy_link)).assertExists().performClick()
        }
    }

    @Test
    fun `the options toggle the macro's settings`() = builder { model, _ ->
        onNodeWithText(text(Res.string.macro_builder_option_ask)).performClick()
        onNodeWithText(text(Res.string.macro_builder_option_deck)).performClick()
        onNodeWithText(text(Res.string.macro_builder_option_once)).performClick()
        waitForIdle()
        val macro = model.selected!!
        assertTrue(macro.askBeforeRun)
        assertFalse(macro.showInDeck)
        assertTrue(macro.runOnce)
    }

    @Test
    fun `the swatches set the macro's colors`() = builder { model, _ ->
        onNodeWithContentDescription("Color ${MACRO_SWATCHES[3]}").performClick()
        onNodeWithContentDescription("Background ${MACRO_SWATCHES[2]}").performClick()
        waitForIdle()
        assertEquals(MACRO_SWATCHES[3], model.selected?.color)
        assertEquals(MACRO_SWATCHES[2], model.selected?.background)
    }

    @Test
    fun `the icon picker sets the macro's icon`() = builder { model, _ ->
        onNodeWithContentDescription("Choose icon").performClick()
        waitForIdle()
        onNodeWithContentDescription("No icon").performClick()
        waitForIdle()
        assertEquals("", model.selected?.icon)
        assertNull(MacroIcons.icon(model.selected!!.icon))
    }

    private companion object {
        const val DRAG_STEPS = 10
    }
}

private const val BUILDER_WIDTH = 1500
private const val BUILDER_HEIGHT = 1000
