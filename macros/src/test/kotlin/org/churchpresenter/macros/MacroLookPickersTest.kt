@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.Macro
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.macro_builder_background_default
import org.churchpresenter.strings.generated.resources.macro_builder_background_named
import org.churchpresenter.strings.generated.resources.macro_builder_choose_icon
import org.churchpresenter.strings.generated.resources.macro_builder_color_named
import org.churchpresenter.strings.generated.resources.macro_builder_custom_background
import org.churchpresenter.strings.generated.resources.macro_builder_custom_color
import org.churchpresenter.strings.generated.resources.macro_builder_icon_count
import org.churchpresenter.strings.generated.resources.macro_builder_no_icon
import kotlin.test.Test
import kotlin.test.assertEquals

class MacroLookPickersTest {

    private fun picker(icon: String, block: ComposeUiTest.(MutableList<String>) -> Unit) = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { MaterialTheme { MacroIconPicker(icon, Color.Red) { picked += it } } }
        block(picked)
    }

    private fun ComposeUiTest.openGrid() {
        onNodeWithContentDescription(text(Res.string.macro_builder_choose_icon)).performClick()
        waitForIdle()
    }

    @Test
    fun `the picker names the icon chosen, or no icon`() {
        picker("MusicNote") { onNodeWithText("Music note", useUnmergedTree = true).assertExists() }
        picker("") { onNodeWithText(text(Res.string.macro_builder_no_icon), useUnmergedTree = true).assertExists() }
    }

    @Test
    fun `the grid loads every icon, searches, and picks one`() = picker("Tv") { picked ->
        openGrid()
        val count = MacroIcons.allNames().size
        waitUntil(timeoutMillis = 5_000) {
            onAllNodes(hasText(text(Res.string.macro_builder_icon_count, count))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(hasSetTextAction()).performTextReplacement("musicnote")
        waitForIdle()
        onNodeWithContentDescription("Church").assertDoesNotExist()
        onNodeWithContentDescription("Music note").performClick()
        waitForIdle()
        assertEquals(listOf("MusicNote"), picked)
        openGrid()
        onNodeWithContentDescription("Church").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        onNodeWithText("Church").assertExists()
        onNodeWithContentDescription(text(Res.string.macro_builder_no_icon)).performClick()
        waitForIdle()
        assertEquals(listOf("MusicNote", ""), picked)
    }

    private fun chooser(macro: Macro, block: ComposeUiTest.(MutableList<String>, MutableList<String>) -> Unit) =
        runComposeUiTest {
            val colors = mutableListOf<String>()
            val backgrounds = mutableListOf<String>()
            setContent {
                MaterialTheme { ColorChooser(macro, 0, { colors += it }, { backgrounds += it }) }
            }
            block(colors, backgrounds)
        }

    @Test
    fun `the swatches pick a color and a background, default included`() =
        chooser(Macro("a", "A", background = "#123456")) { colors, backgrounds ->
            onNodeWithContentDescription(text(Res.string.macro_builder_color_named, MACRO_SWATCHES[1])).performClick()
            onNodeWithContentDescription(text(Res.string.macro_builder_background_named, MACRO_SWATCHES[2]))
                .performClick()
            onNodeWithContentDescription(text(Res.string.macro_builder_background_default)).performClick()
            assertEquals(listOf(MACRO_SWATCHES[1]), colors)
            assertEquals(listOf(MACRO_SWATCHES[2], ""), backgrounds)
        }

    @Test
    fun `the custom swatches open the color picker, which cancels without a change`() =
        chooser(Macro("a", "A", color = "#123456")) { colors, backgrounds ->
            val title = text(Res.string.dialog_choose_color)
            onNodeWithContentDescription(text(Res.string.macro_builder_custom_color)).performClick()
            waitForIdle()
            onNodeWithText(title).assertExists()
            onNodeWithText(text(Res.string.cancel)).performClick()
            waitForIdle()
            onNodeWithText(title).assertDoesNotExist()
            onNodeWithContentDescription(text(Res.string.macro_builder_custom_background)).performClick()
            waitForIdle()
            onNodeWithText(title).assertExists()
            onNodeWithText(text(Res.string.cancel)).performClick()
            waitForIdle()
            onNodeWithText(title).assertDoesNotExist()
            assertEquals(emptyList(), colors)
            assertEquals(emptyList(), backgrounds)
        }
}
