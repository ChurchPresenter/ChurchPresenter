@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.macros.MacroDeckActions
import org.churchpresenter.macros.MacroDeckRuns
import org.churchpresenter.macros.MacroDeckState
import org.churchpresenter.macros.MacroRunStatus
import org.churchpresenter.macros.MacroStrip
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.screenshot.captureComponent
import org.churchpresenter.showcontrol.Action
import kotlin.test.Test

/** The Macros strip along the bottom of the main window, in each state it reports. */
class MacroStripScreenshotTest {

    private val macros = listOf(
        Macro("pre", "Pre-Service", listOf(Action.ClearAll, Action.NextItem), icon = "Schedule", color = "#5B8DEF"),
        Macro("wor", "Worship Start", listOf(Action.ClearAll), icon = "MusicNote", color = "#A77BF3"),
        Macro("scr", "Scripture", listOf(Action.ShowPassage("Psalm 23:1-6")), icon = "MenuBook", color = "#2FB59D"),
        Macro("ann", "Announcements", listOf(Action.ShowAnnouncement()), color = "#D96A8A", background = "#3E2230"),
        Macro("hid", "Hidden", showInDeck = false),
    )

    private val keys = mapOf("pre" to "⌃⌥1", "wor" to "⌃⌥2", "scr" to "⌃⌥3", "ann" to "⌃⌥4")

    private fun shoot(name: String, runs: MacroDeckRuns, shown: List<Macro> = macros) =
        captureComponent(SECTION, name) {
            Box(Modifier.width(WIDTH.dp)) {
                MacroStrip(
                    MacroDeckState(shown, runs, emptyList(), keys),
                    MacroDeckActions(onRun = {}, onStop = {}, onConfirm = {}, onCancelAsk = {}, onOpenBuilder = {}),
                )
            }
        }

    @Test
    fun `idle, with no run yet`() = shoot("idle", MacroDeckRuns(null, null, null))

    @Test
    fun `a macro running, on its second step`() =
        shoot("running", MacroDeckRuns(MacroRunStatus("pre", step = 1, steps = 2), null, null))

    @Test
    fun `after a run has finished`() = shoot("finished", MacroDeckRuns(null, "Scripture", null))

    @Test
    fun `asking before it runs`() = shoot("asking", MacroDeckRuns(null, null, macros[1]))

    @Test
    fun `waiting for the operator`() =
        shoot("waiting", MacroDeckRuns(MacroRunStatus("pre", 0, 2), null, null, waiting = "Pastor ready?"))

    @Test
    fun `with no macros on it`() = shoot("empty", MacroDeckRuns(null, null, null), shown = emptyList())

    private companion object {
        const val SECTION = "macroStrip"
        const val WIDTH = 920
    }
}
