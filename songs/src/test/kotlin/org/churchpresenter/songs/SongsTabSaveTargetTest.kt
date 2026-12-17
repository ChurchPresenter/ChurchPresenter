@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTuning
import org.churchpresenter.settings.AppSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Where the editor's Save writes: the songs folder chosen in Settings, and what happens when there
 * is none yet, when the folder is chosen at that moment, and when the write does not go through.
 */
class SongsTabSaveTargetTest {

    private class EditorSpy {
        var edit: SongEditorRequest? = null
        var new: SongEditorRequest? = null
        val slot: @Composable (SongEditorRequest) -> Unit = { r -> if (r.isNewSong) new = r else edit = r }
    }

    private val fresh = SongItem(number = "60", title = "Folder Song", songbook = "Hymnal", lyrics = listOf("x"))

    private fun ComposeUiTest.clickAction(label: String) {
        onAllNodes(hasContentDescription(label))[0].performClick()
        waitForIdle()
    }

    /** A tab with no songs folder set, so a Save has to ask for one. */
    private fun noFolder(
        spy: EditorSpy,
        chosen: suspend (String) -> String? = { null },
        block: ComposeUiTest.(SongsViewModel, TabReports) -> Unit,
    ) {
        val override = mutableStateOf<AppSettings?>(null)
        songsTab(songEditor = spy.slot, settingsOverride = override, chooseSongsFolder = chosen) { vm, reports ->
            val settings = vm.appSettings
            override.value = settings.copy(songSettings = settings.songSettings.copy(storageDirectory = ""))
            waitForIdle()
            block(vm, reports)
        }
    }

    @Test
    fun `a save with no songs folder asks for one and writes nothing`() {
        val spy = EditorSpy()
        noFolder(spy) { vm, _ ->
            clickAction("New Song")
            runOnIdle { spy.new!!.onSave(fresh, SongTuning()) }
            waitForIdle()

            assertNotNull(spy.new?.folderPrompt, "the editor is asked to show the warning")
            assertFalse(vm.filteredSongItems.value.any { it.title == "Folder Song" })
        }
    }

    @Test
    fun `cancelling the folder prompt drops the save`() {
        val spy = EditorSpy()
        noFolder(spy) { vm, _ ->
            clickAction("New Song")
            runOnIdle { spy.new!!.onSave(fresh, SongTuning()) }
            waitForIdle()
            runOnIdle { spy.new!!.folderPrompt!!.onCancel() }
            waitForIdle()

            assertNull(spy.new?.folderPrompt)
            assertFalse(vm.filteredSongItems.value.any { it.title == "Folder Song" })
        }
    }

    @Test
    fun `choosing a folder keeps it as the songs folder and finishes the save`() {
        val spy = EditorSpy()
        val chosen = Files.createTempDirectory("cp-chosen-songs").toFile()
        try {
            noFolder(spy, chosen = { chosen.absolutePath }) { _, reports ->
                clickAction("New Song")
                runOnIdle { spy.new!!.onSave(fresh, SongTuning()) }
                waitForIdle()
                runOnIdle { spy.new!!.folderPrompt!!.onChoose() }
                waitForIdle()

                assertEquals(chosen.absolutePath, reports.settingsAfterChange?.songSettings?.storageDirectory)
                // The tab's library follows the settings in the app; here only the file shows the write.
                assertTrue(chosen.walkTopDown().any { it.isFile && it.name.contains("Folder Song") })
                assertNull(spy.new?.folderPrompt)
            }
        } finally {
            chosen.deleteRecursively()
        }
    }

    @Test
    fun `a cancelled folder chooser leaves the prompt up`() {
        val spy = EditorSpy()
        noFolder(spy, chosen = { null }) { _, reports ->
            clickAction("New Song")
            runOnIdle { spy.new!!.onSave(fresh, SongTuning()) }
            waitForIdle()
            runOnIdle { spy.new!!.folderPrompt!!.onChoose() }
            waitForIdle()

            assertNotNull(spy.new?.folderPrompt)
            assertNull(reports.settingsAfterChange)
        }
    }

    @Test
    fun `an edit with no songs folder asks for one as well`() {
        val spy = EditorSpy()
        val override = mutableStateOf<AppSettings?>(null)
        songsTab(songEditor = spy.slot, settingsOverride = override) { vm, _ ->
            onAllNodes(androidx.compose.ui.test.hasText("Amazing Grace"))[0].performClick()
            clickAction("Edit Song")
            val settings = vm.appSettings
            override.value = settings.copy(songSettings = settings.songSettings.copy(storageDirectory = ""))
            waitForIdle()
            val request = assertNotNull(spy.edit)
            runOnIdle { request.onSave(request.song!!.copy(lyrics = listOf("[Verse 1]", "changed")), SongTuning()) }
            waitForIdle()

            assertNotNull(spy.edit?.folderPrompt)
        }
    }

    @Test
    fun `a folder that cannot be written to leaves the editor open with the reason`() {
        val spy = EditorSpy()
        val notAFolder = File.createTempFile("cp-not-a-folder", ".txt")
        val override = mutableStateOf<AppSettings?>(null)
        try {
            songsTab(songEditor = spy.slot, settingsOverride = override) { vm, _ ->
                val settings = vm.appSettings
                override.value = settings.copy(
                    songSettings = settings.songSettings.copy(storageDirectory = notAFolder.absolutePath),
                )
                waitForIdle()
                clickAction("New Song")
                runOnIdle { spy.new!!.onSave(fresh, SongTuning()) }
                waitForIdle()

                val error = assertNotNull(spy.new?.saveError, "the editor says why")
                assertTrue(error.contains(notAFolder.absolutePath), error)
                assertTrue(spy.new!!.isVisible, "the editor stays open")
            }
        } finally {
            notAFolder.delete()
        }
    }

    @Test
    fun `an edit that cannot be written says the library is another computer's while following one`() {
        val spy = EditorSpy()
        songsTab(songEditor = spy.slot) { vm, _ ->
            onAllNodes(androidx.compose.ui.test.hasText("Amazing Grace"))[0].performClick()
            clickAction("Edit Song")
            vm.remoteModeActive = true
            val request = assertNotNull(spy.edit)
            runOnIdle { request.onSave(request.song!!.copy(lyrics = listOf("[Verse 1]", "changed")), SongTuning()) }
            waitForIdle()

            val error = assertNotNull(spy.edit?.saveError)
            assertTrue(error.contains("follows another one"), error)
            assertTrue(spy.edit!!.isVisible, "the editor stays open")
        }
    }

    @Test
    fun `a new song cannot be saved while following another computer's library`() {
        val spy = EditorSpy()
        songsTab(songEditor = spy.slot) { vm, _ ->
            clickAction("New Song")
            vm.remoteModeActive = true
            runOnIdle { spy.new!!.onSave(fresh, SongTuning()) }
            waitForIdle()

            assertTrue(assertNotNull(spy.new?.saveError).contains("follows another one"))
            assertFalse(vm.filteredSongItems.value.any { it.title == "Folder Song" })
        }
    }
}
