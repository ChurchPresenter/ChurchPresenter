@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.macros.MacroBuilderContent
import org.churchpresenter.macros.MacroBuilderContext
import org.churchpresenter.macros.MacroBuilderModel
import org.churchpresenter.macros.MacroRunStatus
import org.churchpresenter.schedule.LocalTwentyFourHourClock
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.bothThemes
import org.churchpresenter.sharedui.screenshot.captureTo
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.MediaCommand
import org.churchpresenter.theme.ChurchPresenterTheme
import kotlin.test.Test

/** The Macro Builder window's body, at the size its window opens at, in production (dev mode off). */
class MacroBuilderScreenshotTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")

    private val macros = listOf(
        Macro(
            "walk",
            "Walk in",
            actions = listOf(
                Action.ShowMedia("/media/Welcome loop.mp4"),
                Action.Wait(2.0),
                Action.ShowPassage("Psalm 23:1-6"),
                Action.Media(MediaCommand.STOP),
                Action.ShowAnnouncement("Welcome!"),
                Action.Repeat(2),
                Action.WaitUntil("10:30"),
            ),
            icon = "Church",
            color = "#5B8DEF",
            keySlot = 1,
        ),
        Macro("sermon", "Sermon", listOf(Action.GoLive("s1")), icon = "MenuBook", color = "#E2A53B", keySlot = 2),
        Macro("outro", "Outro", listOf(Action.ClearAll), color = "#2FB59D", background = "#1E3540", keySlot = 3),
    )

    /** A macro of the integration steps, for its own shot: the others keep their list as it was. */
    private val welcome = Macro(
        "welcome",
        "Welcome banner",
        actions = listOf(Action.AnnouncementFont("Inter", 48, bold = true, shadow = true)),
    )

    private val stream = Macro(
        "stream",
        "Go live online",
        actions = listOf(
            Action.ObsStream(on = true),
            Action.AtemTransition(style = "DIP"),
            Action.AtemAuto(),
            Action.HttpRequest("http://192.168.1.20/api/lights/scene", "POST", "{\"scene\": 2}"),
            Action.SendOsc("/lights/house", "0.2"),
            Action.VmixFunction(function = "OverlayInput1In", input = "3"),
        ),
        icon = "Videocam",
        color = "#E05D5D",
        keySlot = 4,
    )

    private fun shoot(
        name: String,
        running: MacroRunStatus? = null,
        startNew: Boolean = false,
        shown: List<Macro> = macros,
        rootIndex: Int = 0,
        drive: ComposeUiTest.() -> Unit = {},
    ) = bothThemes(SECTION, name) { mode, file ->
        // At the size its window opens at: the default test window is smaller, and would squeeze it.
        runDesktopComposeUiTest(WIDTH, HEIGHT) {
            setContent {
                PinnedFonts {
                    // The machine's own 12- or 24-hour clock would leak into the Wait until step.
                    CompositionLocalProvider(LocalTwentyFourHourClock provides true) {
                        ChurchPresenterTheme(themeMode = mode) {
                            Box(Modifier.fillMaxSize()) {
                                MacroBuilderContent(
                                    MacroBuilderModel(shown, startNew),
                                    MacroBuilderContext(listOf(song), ShortcutMap.DEFAULT, "", running) {},
                                    onSave = {},
                                    onDismiss = {},
                                )
                            }
                        }
                    }
                }
            }
            waitUntilAtLeastOneExists(hasText("Walk in"), timeoutMillis = RESOURCE_TIMEOUT_MS)
            drive()
            captureTo(file, rootIndex)
        }
    }

    @Test
    fun `as it opens, on the first macro`() = shoot("default")

    @Test
    fun `with a macro running`() = shoot("running", running = MacroRunStatus("walk", step = 2, steps = 7))

    @Test
    fun `adding a new macro`() = shoot("new_macro", startNew = true)

    @Test
    fun `with a library group opened`() = shoot("library_open") {
        // The library's group header -- the steps' badges say MEDIA too.
        onNode(hasText("MEDIA") and isToggleable()).performClick()
        waitForIdle()
    }

    @Test
    fun `with the integrations opened`() = shoot("library_integrations") {
        onNode(hasText("INTEGRATIONS") and isToggleable()).performClick()
        waitForIdle()
        // Its chips sit below the other groups: scrolled to its last, the whole group shows.
        onAllNodes(hasText("HTTP request")).onLast().performScrollTo()
        waitForIdle()
    }

    @Test
    fun `editing an HTTP request step`() = shoot("step_editor_http", shown = macros + stream) {
        onNodeWithText("Go live online").performClick()
        waitForIdle()
        onNodeWithText("HTTP request", substring = true).performClick()
        waitForIdle()
    }

    @Test
    fun `editing a step`() = shoot("step_editor") {
        onNodeWithText("Wait until a time").performClick()
        waitForIdle()
    }

    @Test
    fun `editing an announcement font step`() = shoot("step_editor_font", shown = macros + welcome) {
        onNodeWithText("Welcome banner").performClick()
        waitForIdle()
    }

    @Test
    fun `with a macro's right-click menu open`() = shoot("context_menu", rootIndex = 1) {
        onNodeWithText("Sermon").performMouseInput { rightClick() }
        waitUntilAtLeastOneExists(hasText("Duplicate macro"), timeoutMillis = RESOURCE_TIMEOUT_MS)
    }

    private companion object {
        const val SECTION = "macroBuilder"
        const val WIDTH = 1280
        const val HEIGHT = 820
        const val RESOURCE_TIMEOUT_MS = 5_000L
    }
}
