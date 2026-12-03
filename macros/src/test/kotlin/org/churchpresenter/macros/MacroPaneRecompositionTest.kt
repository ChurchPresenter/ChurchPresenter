@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.apply
import org.churchpresenter.strings.generated.resources.macro_builder_list_title
import org.churchpresenter.strings.generated.resources.macro_builder_step_removed
import kotlin.test.Test
import kotlin.test.assertEquals

/** Each pane drawn again three ways: the same model with another size, a new model, and the same again. */
class MacroPaneRecompositionTest {

    private fun model(name: String): MacroBuilderModel =
        MacroBuilderModel(listOf(Macro(name, name, listOf(Action.Wait(1.0), Action.NextItem))), startNew = false)
            .apply { removeStep(1) }

    private fun context() = MacroBuilderContext(emptyList(), ShortcutMap.DEFAULT, "", null) {}

    private fun redraws(
        pane: @Composable (MacroBuilderModel, Modifier) -> Unit,
        check: ComposeUiTest.(MacroBuilderModel) -> Unit,
    ) = runDesktopComposeUiTest(1500, 1000) {
        var model by mutableStateOf(model("first"))
        var width by mutableStateOf(1400)
        setContent {
            MaterialTheme { Box(Modifier.size(1500.dp, 1000.dp)) { pane(model, Modifier.size(width.dp, 900.dp)) } }
        }
        waitForIdle()
        width = 1300
        waitForIdle()
        model = model("second")
        waitForIdle()
        width = 1400
        waitForIdle()
        check(model)
    }

    @Test
    fun `the builder`() {
        val saved = mutableListOf<List<Macro>>()
        redraws({ model, modifier ->
            Box(modifier) { MacroBuilderContent(model, context(), { saved += it }) {} }
        }) {
            onNodeWithText(text(Res.string.apply)).performClick()
            assertEquals(listOf("second"), saved.single().map { it.id })
        }
    }

    @Test
    fun `the form`() = redraws({ model, modifier -> MacroBuilderForm(model, context(), modifier) }) { model ->
        onNodeWithText("second", substring = true).assertExists()
        assertEquals("second", model.selectedId)
    }

    @Test
    fun `the list`() = redraws({ model, modifier -> MacroBuilderList(model, ShortcutMap.DEFAULT, modifier) }) {
        onNodeWithText(text(Res.string.macro_builder_list_title, 1)).assertExists()
    }

    @Test
    fun `the steps`() = redraws({ model, modifier -> MacroBuilderSteps(model, emptyList(), modifier) }) {
        onNodeWithText(text(Res.string.macro_builder_step_removed, 2)).assertExists()
    }

    @Test
    fun `the aside`() = redraws({ model, modifier -> MacroBuilderAside(model, emptyList(), modifier) }) { model ->
        assertEquals(0, model.step)
    }
}
