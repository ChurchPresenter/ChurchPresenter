@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.app.churchpresenter.tabs.AppSongEditor
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.songs.EditorWindowHost
import org.churchpresenter.songs.SongEditorRequest
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The Songs tab's editor: the one the setting names, and the switch that carries the song across. */
class AppSongEditorTest {

    private val song = SongItem(number = "1", title = "Grace", songbook = "Book", lyrics = listOf("[Verse 1]", "x"))

    private val inPlace: EditorWindowHost = { _, _, content -> content() }

    private class State {
        var settings by mutableStateOf(AppSettings())
        var saved: SongItem? = null
    }

    private fun editor(simple: Boolean, block: ComposeUiTest.(State) -> Unit) =
        runComposeUiTest {
            val state = State().apply { settings = AppSettings(simpleSongEditor = simple) }
            setContent {
                MaterialTheme {
                    AppSongEditor(
                        request = SongEditorRequest(
                            isVisible = true,
                            song = song,
                            songbooks = listOf("Book"),
                            existingSongs = emptyList(),
                            onChordsVisibleChange = {},
                            languageNames = emptyList(),
                            onDismiss = {},
                            onSave = { saved, _ -> state.saved = saved },
                        ),
                        theme = ThemeMode.LIGHT,
                        appSettings = state.settings,
                        onSettingsChange = { transform -> state.settings = transform(state.settings) },
                        simpleWindow = inPlace,
                        fullWindow = inPlace,
                    )
                }
            }
            block(state)
        }

    @Test
    fun `the simple editor opens when the setting says so, and offers the full one`() = editor(simple = true) { _ ->
        onNodeWithText("Full editor").assertExists()
        onNodeWithText("Simple editor").assertDoesNotExist()
    }

    @Test
    fun `the full editor opens otherwise, and offers the simple one`() = editor(simple = false) { _ ->
        onNodeWithText("Simple editor").assertExists()
        onNodeWithText("Full editor").assertDoesNotExist()
    }

    @Test
    fun `switching to the full editor remembers it and carries the title as typed so far`() =
        editor(simple = true) { state ->
            onAllNodes(hasSetTextAction())[0].performTextReplacement("Typed Title")
            waitForIdle()
            onNodeWithText("Full editor").performClick()
            waitForIdle()

            assertEquals(false, state.settings.simpleSongEditor)
            onNodeWithText("Simple editor").assertExists()
            onAllNodesWithText("Typed Title").onFirst().assertExists()
        }

    @Test
    fun `switching back to the simple editor remembers that too`() = editor(simple = false) { state ->
        onNodeWithText("Simple editor").performClick()
        waitForIdle()

        assertEquals(true, state.settings.simpleSongEditor)
        onNodeWithText("Full editor").assertExists()
    }

    @Test
    fun `saving from the simple editor hands the song to the tab`() = editor(simple = true) { state ->
        onNodeWithText("OK").performClick()
        assertEquals("Grace", assertNotNull(state.saved).title)
    }
}
