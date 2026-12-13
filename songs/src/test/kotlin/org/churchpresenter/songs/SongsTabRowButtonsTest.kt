@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The buttons a song row carries in the list itself, the favourites panel they feed, and the column
 * menu's Show all.
 *
 * The context menu does all of this too, but an operator who has the two button columns on the list
 * (they are on by default) uses the buttons: one click to put the hymn on the schedule, one to star
 * it. They have to act on the row they sit in, and a star has to be able to come off again.
 */
class SongsTabRowButtonsTest {

    private fun ComposeUiTest.clickFirst(description: String) {
        onAllNodesWithContentDescription(description)[0].performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.countOf(title: String) =
        onAllNodesWithText(title).fetchSemanticsNodes(atLeastOneRootRequired = false).size

    // ── Add to Schedule ─────────────────────────────────────────────────────────────────────────

    /** The Add to Schedule button of the [row]th song row: the toolbar's own button comes first. */
    private fun ComposeUiTest.clickRowAdd(row: Int) {
        onAllNodesWithContentDescription(ADD_TO_SCHEDULE)[row + 1].performClick()
        waitForIdle()
    }

    @Test
    fun `the add button on a row puts that row's song on the schedule`() {
        songsTab { _, reports ->
            clickRowAdd(row = 1)

            assertEquals(listOf("Amazing Grace"), reports.scheduled, "the button acts on the row it sits in")
        }
    }

    @Test
    fun `two rows' add buttons schedule two songs in the order they were pressed`() {
        songsTab { _, reports ->
            clickRowAdd(row = 3)
            clickRowAdd(row = 0)

            assertEquals(listOf("Be Thou My Vision", "How Great Thou Art"), reports.scheduled)
        }
    }

    // ── Favourites ──────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the star on a row favourites its song and the same star takes it back`() {
        songsTab { vm, _ ->
            assertTrue(vm.favorites.value.isEmpty())

            clickFirst(ADD_TO_FAVORITES)
            assertEquals(1, vm.favorites.value.size, "the star has to stick to the song")

            clickFirst(REMOVE_FROM_FAVORITES)
            assertTrue(vm.favorites.value.isEmpty(), "a second press must undo the first")
        }
    }

    @Test
    fun `a favourite is listed under Favorites and the header folds the list away and back`() {
        songsTab { _, _ ->
            clickFirst(ADD_TO_FAVORITES)
            assertEquals(1, countOf(FIRST_FAVOURITE), "the starred song is listed in the panel")

            onNodeWithText(FAVORITES).performClick()
            waitForIdle()
            assertEquals(0, countOf(FIRST_FAVOURITE), "a folded panel hides its list")

            onNodeWithText(FAVORITES).performClick()
            waitForIdle()
            assertEquals(1, countOf(FIRST_FAVOURITE), "and unfolding brings it back")
        }
    }

    @Test
    fun `Clear favorites empties the panel`() {
        songsTab { vm, _ ->
            clickFirst(ADD_TO_FAVORITES)
            assertFalse(vm.favorites.value.isEmpty())

            onNodeWithContentDescription(CLEAR_FAVORITES).performClick()
            waitForIdle()

            assertTrue(vm.favorites.value.isEmpty())
        }
    }

    // ── The column menu ─────────────────────────────────────────────────────────────────────────

    @Test
    fun `Show all in the column menu brings every hidden column back`() {
        songsTab { _, reports ->
            onNodeWithContentDescription(FILTER_COLUMNS).performClick()
            waitForIdle()
            onNodeWithText(SHOW_ALL).performClick()
            waitForIdle()

            assertTrue(reports.settingsChanges > 0, "the layout is saved, or it is gone after a restart")
            assertEquals(
                emptySet<String>(),
                reports.settingsAfterChange?.songHiddenCols?.toSet(),
                "nothing is hidden after Show all",
            )
        }
    }

    private companion object {
        const val ADD_TO_SCHEDULE = "Add to Schedule"
        const val ADD_TO_FAVORITES = "Add to favorites"
        const val REMOVE_FROM_FAVORITES = "Remove from favorites"
        const val FAVORITES = "Favorites"

        /** The first row's song as the favourites panel writes it: number, dot, title. */
        const val FIRST_FAVOURITE = "3. How Great Thou Art"
        const val CLEAR_FAVORITES = "Clear favorites"
        const val FILTER_COLUMNS = "Filter columns"
        const val SHOW_ALL = "Show all"
    }
}
