@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonObject
import org.churchpresenter.schedule.ActionChoices
import org.churchpresenter.schedule.ActionKind
import org.churchpresenter.schedule.LocalActionChoices
import org.churchpresenter.schedule.LocalShowControlDevMode
import org.churchpresenter.schedule.hint
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.models.labelRes
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.MediaCommand
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_add_action
import org.churchpresenter.strings.generated.resources.macro_builder_add_tab_step
import org.churchpresenter.strings.generated.resources.macro_builder_duplicate_step
import org.churchpresenter.strings.generated.resources.macro_builder_no_fields
import org.churchpresenter.strings.generated.resources.macro_builder_pick_step
import org.churchpresenter.strings.generated.resources.macro_builder_step_header
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MacroBuilderAsideTest {

    private fun aside(
        actions: List<Action>,
        devMode: Boolean = false,
        dark: Boolean = false,
        block: ComposeUiTest.(MacroBuilderModel, () -> Int) -> Unit,
    ) = runComposeUiTest {
        var opened = 0
        val model = MacroBuilderModel(listOf(Macro("a", "A", actions)), startNew = false)
        setContent {
            CompositionLocalProvider(
                LocalActionChoices provides ActionChoices(obsScenes = listOf("Wide"), onOpen = { opened++ }),
                LocalShowControlDevMode provides devMode,
            ) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else MaterialTheme.colorScheme) {
                    Box(Modifier.size(320.dp, 1400.dp)) { MacroBuilderAside(model, emptyList()) }
                }
            }
        }
        waitForIdle()
        block(model) { opened }
    }

    private fun ComposeUiTest.group(group: MacroActionGroup) =
        onNode(isToggleable() and hasText(text(group.title)))

    @Test
    fun `with no step it asks for one, and asks OBS for its scenes on opening`() = aside(emptyList()) { _, opened ->
        onNodeWithText(text(Res.string.macro_builder_pick_step)).assertExists()
        assertEquals(1, opened())
    }

    @Test
    fun `a step with fields is edited in place and can be duplicated`() = aside(listOf(Action.Wait(2.0))) { model, _ ->
        onNodeWithText(text(Res.string.macro_builder_step_header, 1, text(MacroActionGroup.FLOW.title)).uppercase())
            .assertExists()
        onNode(hasSetTextAction()).performTextReplacement("5")
        waitForIdle()
        assertEquals(listOf<Action>(Action.Wait(5.0)), model.selected?.actions)
        onNodeWithText(text(Res.string.macro_builder_duplicate_step)).performClick()
        waitForIdle()
        assertEquals(listOf<Action>(Action.Wait(5.0), Action.Wait(5.0)), model.selected?.actions)
        assertEquals(1, model.step)
    }

    @Test
    fun `steps that need nothing more say so`() {
        val bare = listOf(
            Action.ClearAll, Action.NextItem, Action.PreviousItem, Action.Advance, Action.Retreat,
            Action.CycleBible(), Action.SwapBibles,
            Action.SongSection(), Action.SongTitle, Action.CycleSongLanguage(), Action.StepPicture(),
            Action.StepSlide(), Action.PauseSlideshow, Action.ToggleSlideshow, Action.PausePresentation,
            Action.TogglePresentation, Action.ClearPresentation, Action.WaitForMediaEnd,
            Action.Media(MediaCommand.PLAY), Action.ResetAnnouncementTimer, Action.Unknown(JsonObject(emptyMap())),
            Action.StopOtherMacros, Action.SongLine(), Action.ClearText, Action.ReleaseScreens, Action.HideLowerThird,
            Action.StepTab(), Action.StepBible(), Action.StepSongRow(), Action.NextQuestion, Action.ClearQuestion,
        )
        aside(bare) { model, _ ->
            bare.indices.forEach { i ->
                model.step = i
                waitForIdle()
                onNodeWithText(text(Res.string.macro_builder_no_fields)).assertExists()
            }
        }
    }

    @Test
    fun `a library group opens to its actions, each adding a step`() = aside(emptyList(), dark = true) { model, _ ->
        group(MacroActionGroup.INTEGRATIONS).performClick()
        val obs = text(ActionKind.OBS_SCENE.label)
        onNodeWithContentDescription(text(Res.string.macro_builder_add_action, obs)).performClick()
        onNodeWithContentDescription(text(Res.string.macro_builder_add_action, text(ActionKind.ATEM_MACRO.label)))
            .performScrollTo()
            .performClick()
        waitForIdle()
        assertEquals(listOf(Action.ObsScene("Wide"), Action.AtemMacro(0)), model.selected?.actions)
        group(MacroActionGroup.INTEGRATIONS).performClick()
        onNodeWithContentDescription(text(Res.string.macro_builder_add_action, obs)).assertDoesNotExist()
    }

    @Test
    fun `a chip explains itself in a tooltip under the pointer`() = aside(emptyList()) { _, _ ->
        group(MacroActionGroup.FLOW).performClick()
        onNodeWithContentDescription(text(Res.string.macro_builder_add_action, text(ActionKind.WAIT.label)))
            .performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        onNodeWithText(text(ActionKind.WAIT.hint)).assertExists()
    }

    @Test
    fun `the switch tab chip adds a step showing the tab picked`() = aside(emptyList()) { model, _ ->
        group(MacroActionGroup.NAVIGATION).performClick()
        onNodeWithContentDescription(text(Res.string.macro_builder_add_tab_step)).performClick()
        waitForIdle()
        onNodeWithText(text(Tabs.SONGS.labelRes)).performClick()
        waitForIdle()
        assertEquals(listOf<Action>(Action.SelectTab(Tabs.SONGS.name)), model.selected?.actions)
    }

    @Test
    fun `dev only actions are offered only in dev mode`() {
        val take = text(Res.string.macro_builder_add_action, text(ActionKind.TAKE.label))
        aside(emptyList()) { _, _ ->
            group(MacroActionGroup.SCHEDULE).performClick()
            onNodeWithContentDescription(take).assertDoesNotExist()
        }
        aside(emptyList(), devMode = true) { model, _ ->
            group(MacroActionGroup.SCHEDULE).performClick()
            onNodeWithContentDescription(take).performClick()
            waitForIdle()
            assertTrue(model.selected!!.actions.single() is Action.Take)
        }
    }
}
