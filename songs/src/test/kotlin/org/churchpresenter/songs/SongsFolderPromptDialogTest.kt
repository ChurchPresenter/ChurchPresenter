@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.theme.ThemeMode
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The warning the editor shows when Save finds no songs folder, and the helpers a Save leans on. */
class SongsFolderPromptDialogTest {

    @Test
    fun `nothing is drawn without a prompt`() = runComposeUiTest {
        setContent { MaterialTheme { SongsFolderPromptDialog(null) } }
        onNodeWithText("Set your songs folder first").assertDoesNotExist()
    }

    @Test
    fun `the warning offers to choose the folder or to cancel the save`() = runComposeUiTest {
        var chose = 0
        var cancelled = 0
        setContent {
            MaterialTheme { SongsFolderPromptDialog(SongsFolderPrompt({ chose++ }, { cancelled++ })) }
        }
        onNodeWithText("Set your songs folder first").assertExists()
        onNodeWithText("Choose folder…").performClick()
        assertEquals(1, chose)
        onNodeWithText("Cancel").performClick()
        assertEquals(1, cancelled)
    }

    @Test
    fun `a save that goes through reports true`() {
        assertTrue(savingSong { true })
    }

    @Test
    fun `a save that finds nothing to write reports false`() {
        assertFalse(savingSong { false })
    }

    @Test
    fun `an I-O failure, a refused write or any other failure is a false rather than a crash`() {
        assertFalse(savingSong { throw IOException("disk full") })
        assertFalse(savingSong { throw SecurityException("no") })
        assertFalse(savingSong { error("boom") })
    }

    @Test
    fun `the editor can switch to the simple editor and hand its song across`() = runComposeUiTest {
        var handed: SongItem? = null
        setContent {
            MaterialTheme {
                EditSongContent(
                    backgroundButton = testBackgroundButton,
                    song = SongItem(number = "1", title = "Grace", songbook = "Book", lyrics = listOf("x")),
                    songbooks = listOf("Book"),
                    existingSongs = emptyList(),
                    isNewSong = false,
                    theme = ThemeMode.LIGHT,
                    onDismiss = {},
                    onSave = { _, _ -> },
                    onUseSimpleEditor = { handed = it },
                )
            }
        }
        onNodeWithText("Simple editor").performClick()
        assertEquals("Grace", handed?.title)
    }

    @Test
    fun `without a simple editor to go to the editor offers no switch`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                EditSongContent(
                    backgroundButton = testBackgroundButton,
                    song = SongItem(number = "1", title = "Grace", songbook = "Book", lyrics = listOf("x")),
                    songbooks = listOf("Book"),
                    existingSongs = emptyList(),
                    isNewSong = false,
                    theme = ThemeMode.LIGHT,
                    onDismiss = {},
                    onSave = { _, _ -> },
                )
            }
        }
        onNodeWithText("Simple editor").assertDoesNotExist()
    }

    private class Opened {
        val titles = mutableListOf<String>()
        var closed = 0
    }

    /** A host that draws the editor's content where it is and records what it was asked to open. */
    private fun hostFor(opened: Opened): EditorWindowHost = { title, onClose, content ->
        opened.titles += title
        content()
    }

    private val aSong = SongItem(number = "1", title = "Grace", songbook = "Book", lyrics = listOf("x"))

    @Test
    fun `the simple editor opens a window titled for an edit or a new song and draws the editor in it`() =
        runComposeUiTest {
            val opened = Opened()
            var isNew by androidx.compose.runtime.mutableStateOf(false)
            setContent {
                MaterialTheme {
                    SimpleSongEditorDialog(
                        isVisible = true, song = aSong, songbooks = listOf("Book"), existingSongs = emptyList(),
                        isNewSong = isNew, theme = ThemeMode.LIGHT, onDismiss = {}, onSave = {}, onUseFullEditor = {},
                        host = hostFor(opened),
                    )
                }
            }
            onNodeWithText("Full editor").assertExists()
            isNew = true
            waitForIdle()
            assertEquals(listOf("Edit Song", "New Song"), opened.titles.distinct())
        }

    @Test
    fun `neither editor opens a window while hidden or with no song`() = runComposeUiTest {
        val opened = Opened()
        setContent {
            MaterialTheme {
                SimpleSongEditorDialog(
                    isVisible = false, song = aSong, songbooks = emptyList(), existingSongs = emptyList(),
                    isNewSong = false, theme = ThemeMode.LIGHT, onDismiss = {}, onSave = {}, onUseFullEditor = {},
                    host = hostFor(opened),
                )
                SimpleSongEditorDialog(
                    isVisible = true, song = null, songbooks = emptyList(), existingSongs = emptyList(),
                    isNewSong = false, theme = ThemeMode.LIGHT, onDismiss = {}, onSave = {}, onUseFullEditor = {},
                    host = hostFor(opened),
                )
                EditSongDialog(
                    isVisible = false,
                    song = aSong,
                    backgroundButton = testBackgroundButton,
                    theme = ThemeMode.LIGHT,
                    onDismiss = {},
                    onSave = { _, _ -> },
                    host = hostFor(opened),
                )
            }
        }
        assertEquals(emptyList(), opened.titles)
    }

    @Test
    fun `the full editor opens a window titled for the song and draws the editor and its folder prompt in it`() =
        runComposeUiTest {
            val opened = Opened()
            setContent {
                MaterialTheme {
                    EditSongDialog(
                        isVisible = true, song = aSong, backgroundButton = testBackgroundButton,
                        theme = ThemeMode.LIGHT, isNewSong = true, onDismiss = {}, onSave = { _, _ -> },
                        folderPrompt = SongsFolderPrompt({}, {}), host = hostFor(opened),
                    )
                }
            }
            assertEquals(listOf("New Song"), opened.titles.distinct())
            onNodeWithText("Set your songs folder first").assertExists()
        }
}
