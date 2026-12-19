@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import org.churchpresenter.sharedui.models.Presenting
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What a row in the song list does for the gestures an operator uses: a click picks it, a double-click
 * sends it, and with something already on air a click moves the screen to the song's first section
 * rather than leaving the old song's section highlighted.
 */
class SongsTabRowGesturesTest {

    private fun ComposeUiTest.doubleClickRow(title: String) {
        onNodeWithText(title).performMouseInput { doubleClick() }
        waitForIdle()
    }

    @Test
    fun `a double-click on a row puts that song on the output`() {
        songsTab { vm, reports ->
            doubleClickRow("Be Thou My Vision")

            assertEquals(listOf(Presenting.LYRICS), reports.presenting, "the double-click is a Go Live")
            assertEquals(3, vm.selectedSongIndex.value, "and the row it landed on is the one selected")
            assertNotNull(reports.selectedSection, "a section of the song was handed to the output")
        }
    }

    @Test
    fun `a single click picks a row without sending it`() {
        songsTab { vm, reports ->
            onNodeWithText("Amazing Love").performClick()
            waitForIdle()

            assertEquals(2, vm.selectedSongIndex.value)
            assertTrue(reports.presenting.isEmpty(), "picking is not presenting: ${reports.presenting}")
        }
    }

    // ── Deleting ────────────────────────────────────────────────────────────────────────────────

    /** Right-clicks [title], picks Delete from its menu and leaves the confirmation open. */
    private fun ComposeUiTest.askToDelete(title: String) {
        onNodeWithText(title).performMouseInput { rightClick() }
        waitForIdle()
        val items = onAllNodesWithText("Delete")
        items[items.fetchSemanticsNodes().size - 1].performClick()
        waitForIdle()
    }

    @Test
    fun `deleting a song asks first, naming the song and its file`() {
        songsTab { _, reports ->
            askToDelete("Amazing Love")

            assertTrue(shows("Confirm Delete"), rendered().toString())
            assertTrue(rendered().any { it.endsWith("12 - Amazing Love.song") }, "the file is named: ${rendered()}")
            assertTrue(File(reports.songsDir, "Hymnal/12 - Amazing Love.song").exists(), "nothing is deleted yet")
        }
    }

    @Test
    fun `cancelling the confirmation keeps the song and its file`() {
        songsTab { vm, reports ->
            askToDelete("Amazing Love")

            onNodeWithText("Cancel").performClick()
            waitForIdle()

            assertFalse(shows("Confirm Delete"), "the dialog is gone")
            assertTrue(vm.filteredSongItems.value.any { it.title == "Amazing Love" })
            assertTrue(File(reports.songsDir, "Hymnal/12 - Amazing Love.song").exists())
        }
    }

    @Test
    fun `confirming removes the song from the list and its file from the folder`() {
        songsTab { vm, reports ->
            askToDelete("Amazing Love")

            val confirm = onAllNodesWithText("Delete")
            confirm[confirm.fetchSemanticsNodes().size - 1].performClick()
            waitForIdle()

            assertFalse(vm.filteredSongItems.value.any { it.title == "Amazing Love" }, "gone from the library")
            assertFalse(File(reports.songsDir, "Hymnal/12 - Amazing Love.song").exists(), "and from the folder")
            assertTrue(vm.filteredSongItems.value.any { it.title == "Be Thou My Vision" }, "the others stay")
        }
    }
}
