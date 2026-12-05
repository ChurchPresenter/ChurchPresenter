@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongColumnId
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SongTableHeaderMenuTest {

    private fun ComposeUiTest.roots() = onAllNodes(isRoot()).fetchSemanticsNodes().size

    private fun ComposeUiTest.escapeTopPopup() {
        onAllNodes(isRoot())[0].performMouseInput { click(Offset(2f, bottom - 2f)) }
        waitForIdle()
    }

    @Test
    fun `the columns button keeps its size and hands focus back to the tab`() = songsTab { _, _ ->
        val button = onNodeWithContentDescription("Filter columns")
        button.assertWidthIsEqualTo(36.dp).assertHeightIsEqualTo(36.dp)
        button.performClick()
        waitForIdle()

        button.assertIsNotFocused()
        assertEquals(2, roots(), "the menu opened")
    }

    @Test
    fun `title cannot be hidden from the column menu, and the menu closes on escape`() = songsTab { _, reports ->
        onNodeWithContentDescription("Filter columns").performClick()
        waitForIdle()
        val titles = onAllNodesWithText("Title")
        titles[titles.fetchSemanticsNodes().size - 1].performClick()
        waitForIdle()

        assertEquals(0, reports.settingsChanges)
        escapeTopPopup()
        assertEquals(1, roots())
    }

    /** Each toggle saves settings, which rebuilds the column state; the menu must survive that. */
    @Test
    fun `the column menu stays open while columns are toggled`() {
        val override = mutableStateOf<AppSettings?>(null)
        songsTab(settingsOverride = override) { _, reports ->
            onNodeWithContentDescription("Filter columns").performClick()
            waitForIdle()
            onAllNodesWithText("Author").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
            waitForIdle()
            override.value = reports.settingsAfterChange
            waitForIdle()

            assertTrue(SongColumnId.AUTHOR !in reports.settingsAfterChange!!.songHiddenCols)
            assertEquals(2, roots())
        }
    }

    @Test
    fun `a right click on the header opens the column menu where it was clicked`() = songsTab { _, _ ->
        onAllNodesWithText("Title")[0].performMouseInput { rightClick() }
        waitForIdle()
        assertEquals(2, roots())

        escapeTopPopup()
        assertEquals(1, roots())
    }
}
