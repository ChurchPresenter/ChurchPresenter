@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.DEFAULT_HOLY_NAMES
import org.churchpresenter.settings.SongLayoutExtras
import org.churchpresenter.settings.TITLE_CREDITS_FONT_SIZE
import org.churchpresenter.sharedui.testing.retypeNumberField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The Songs page of the Options dialog: the simple-editor switch, the holy names and the credits
 * line under a song's title, each read back from the settings the tab hands on.
 */
class SongsSettingsTabTest {

    private class Harness {
        var current by mutableStateOf(AppSettings())
    }

    private fun tab(initial: AppSettings = AppSettings(), block: ComposeUiTest.(Harness) -> Unit) = runComposeUiTest {
        val harness = Harness().apply { current = initial }
        setContent {
            MaterialTheme {
                SongsSettingsTab(
                    settings = harness.current,
                    onSettingsChange = { transform -> harness.current = transform(harness.current) },
                )
            }
        }
        block(harness)
    }

    private fun ComposeUiTest.toggle(label: String) {
        onNode(isToggleable() and hasText(label)).performScrollTo().performClick()
        waitForIdle()
    }

    private val Harness.extras: SongLayoutExtras get() = current.songSettings.layoutExtras

    @Test
    fun `the simple editor is on until it is switched off, and back on`() = tab { h ->
        assertTrue(h.current.simpleSongEditor)
        toggle("Simplified song editor")
        assertFalse(h.current.simpleSongEditor)
        toggle("Simplified song editor")
        assertTrue(h.current.simpleSongEditor)
    }

    @Test
    fun `holy names are off, and their list shows only while they are on`() = tab { h ->
        assertFalse(h.extras.capitalizeHolyNames)
        onAllNodesWithText("Reset list").assertCountEquals(0)
        toggle("Capitalize holy names")
        assertTrue(h.extras.capitalizeHolyNames)
        onNode(hasSetTextAction()).assertExists()
    }

    @Test
    fun `the holy names are typed as a comma separated line and stored as a list`() = tab { h ->
        toggle("Capitalize holy names")
        onNode(hasSetTextAction()).performScrollTo().performTextReplacement("God,  Lord Jesus , ,Spirit")
        waitForIdle()
        assertEquals(listOf("God", "Lord Jesus", "Spirit"), h.extras.holyNames)
    }

    @Test
    fun `Reset list puts the starting names back`() = tab { h ->
        toggle("Capitalize holy names")
        onAllNodesWithText("Reset list").assertCountEquals(0)
        onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Only One")
        waitForIdle()
        assertEquals(listOf("Only One"), h.extras.holyNames)
        onNodeWithText("Reset list").performScrollTo().performClick()
        waitForIdle()
        assertEquals(DEFAULT_HOLY_NAMES, h.extras.holyNames)
    }

    @Test
    fun `parseHolyNames trims names and drops blanks`() {
        assertEquals(listOf("A", "B c"), parseHolyNames(" A,, B c ,"))
        assertEquals(emptyList(), parseHolyNames(" , "))
    }

    @Test
    fun `the credits line names the author, the composer or both, and only then offers a face and size`() =
        tab { h ->
            onAllNodesWithText("Credits size").assertCountEquals(0)
            toggle("Author")
            assertTrue(h.extras.titleCredits.showAuthor)
            assertFalse(h.extras.titleCredits.showComposer)
            onNodeWithText("Credits size").assertExists()
            toggle("Composer")
            assertTrue(h.extras.titleCredits.showComposer)
            toggle("Author")
            toggle("Composer")
            onAllNodesWithText("Credits size").assertCountEquals(0)
        }

    @Test
    fun `the credits size is its own and leaves the title's alone`() = tab { h ->
        val title = h.current.songSettings.titleFontSize
        toggle("Author")
        retypeNumberField(TITLE_CREDITS_FONT_SIZE, 28)
        assertEquals(28, h.extras.titleCredits.fontSize)
        assertEquals(title, h.current.songSettings.titleFontSize)
    }
}
