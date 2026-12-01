@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.Macro
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_clear_all
import org.churchpresenter.strings.generated.resources.action_next
import org.churchpresenter.strings.generated.resources.macro_builder_delete_step
import org.churchpresenter.strings.generated.resources.macro_builder_drag_step
import org.churchpresenter.strings.generated.resources.macro_builder_no_steps
import org.churchpresenter.strings.generated.resources.macro_builder_step_removed
import org.churchpresenter.strings.generated.resources.macro_builder_undo
import kotlin.test.Test
import kotlin.test.assertEquals

class MacroBuilderStepsTest {

    private val obs = Action.ObsScene("Wide")
    private val next = Action.NextItem
    private val clear = Action.ClearAll

    private fun steps(
        macros: List<Macro> = listOf(Macro("a", "A", listOf(obs, next, clear)), Macro("b", "B")),
        block: ComposeUiTest.(MacroBuilderModel) -> Unit,
    ) = runComposeUiTest {
        val model = MacroBuilderModel(macros, startNew = false)
        setContent {
            MaterialTheme {
                Box(Modifier.size(700.dp, 600.dp)) { MacroBuilderSteps(model, emptyList()) }
            }
        }
        block(model)
    }

    private fun ComposeUiTest.step(title: String) = onNode(hasText(title) and hasClickAction())

    private fun ComposeUiTest.deleteOf(index: Int, title: String) =
        onNodeWithContentDescription(text(Res.string.macro_builder_delete_step, index + 1, title))

    @Test
    fun `a step shows its kind and detail and is picked when clicked`() = steps { model ->
        onNodeWithText("Wide").assertExists()
        step(text(Res.string.action_next)).performClick()
        assertEquals(1, model.step)
    }

    @Test
    fun `a macro with no steps says so, and none picked shows nothing`() =
        steps(macros = listOf(Macro("b", "B"))) { model ->
            onNodeWithText(text(Res.string.macro_builder_no_steps)).assertExists()
            model.selectedId = null
            waitForIdle()
            onNodeWithText(text(Res.string.macro_builder_no_steps)).assertDoesNotExist()
        }

    @Test
    fun `deleting a step offers undo for that macro only`() = steps { model ->
        val title = text(Res.string.action_next)
        deleteOf(1, title).performMouseInput { moveTo(center) }
        waitForIdle()
        deleteOf(1, title).performClick()
        waitForIdle()
        assertEquals(listOf(obs, clear), model.selected?.actions)
        val removed = text(Res.string.macro_builder_step_removed, 2)
        onNodeWithText(removed).assertExists()
        model.select("b")
        waitForIdle()
        onNodeWithText(removed).assertDoesNotExist()
        model.select("a")
        waitForIdle()
        onNodeWithText(text(Res.string.macro_builder_undo)).performClick()
        waitForIdle()
        assertEquals(listOf(obs, next, clear), model.selected?.actions)
        onNodeWithText(removed).assertDoesNotExist()
    }

    @Test
    fun `alt and the arrows move a step, other keys do nothing`() = steps { model ->
        step(text(Res.string.action_next)).requestFocus().performKeyInput {
            withKeyDown(Key.AltLeft) { pressKey(Key.DirectionDown) }
        }
        waitForIdle()
        assertEquals(listOf(obs, clear, next), model.selected?.actions)
        step(text(Res.string.action_clear_all)).requestFocus().performKeyInput {
            withKeyDown(Key.AltLeft) { pressKey(Key.DirectionUp) }
            withKeyDown(Key.AltLeft) { pressKey(Key.A) }
            pressKey(Key.DirectionUp)
        }
        waitForIdle()
        assertEquals(listOf(clear, obs, next), model.selected?.actions)
    }

    @Test
    fun `dragging a step's handle moves it, and a short drag does not`() = steps { model ->
        handle(1).performTouchInput {
            down(center)
            moveBy(Offset(0f, 30f))
            moveBy(Offset(0f, 100f))
            up()
        }
        waitForIdle()
        assertEquals(listOf(next, clear, obs), model.selected?.actions)
        handle(1).performTouchInput {
            down(center)
            moveBy(Offset(0f, 25f))
            up()
        }
        waitForIdle()
        assertEquals(listOf(next, clear, obs), model.selected?.actions)
    }

    private fun ComposeUiTest.handle(position: Int) =
        onNodeWithContentDescription(text(Res.string.macro_builder_drag_step, position), useUnmergedTree = true)
}
