@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.signage.tab

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.signage.smugmug.SmugMugState
import org.churchpresenter.signage.smugmug.SmugMugSync
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test

/** The warning a slideshow shows on a computer without a SmugMug API key. */
class SignageNoKeyTest {
    private val slideshow = SmugMugPlaylist.create("Lobby photos").copy(site = "grace")

    private val picked = SignageFolderState(
        settings = SignageSettings(added = listOf(slideshow)),
        playlists = listOf(PlaylistSummary(slideshow.id, slideshow.name, 5, 0, kind = SourceKind.SMUGMUG)),
        ready = true,
        slideshows = mapOf(slideshow.id to SmugMugState(pickedAtMs = 0, photos = 5)),
    )

    private fun actions(key: String) = FolderActions(FakeDesktop().desktop, smugMug = SmugMugAccess(key))

    @Test
    fun `without a key the slideshow says so, and pressing that opens it`() = runComposeUiTest {
        setContent {
            ChurchPresenterTheme(ThemeMode.LIGHT) { SignageFolderPanel(picked, actions(""), Modifier) }
        }

        onNodeWithContentDescription("Pick new photos now").assertIsNotEnabled()
        onNodeWithText(WARNING, substring = true).performClick()

        onNodeWithText("Edit SmugMug slideshow").assertExists()
    }

    @Test
    fun `no warning with a key, while picking, or when the row already asks for one`() = runComposeUiTest {
        var state by mutableStateOf(picked)
        var actions by mutableStateOf(actions("a-key"))
        setContent {
            ChurchPresenterTheme(ThemeMode.LIGHT) { SignageFolderPanel(state, actions, Modifier) }
        }
        fun assertNoWarning() {
            waitForIdle()
            onAllNodesWithText(WARNING, substring = true).assertCountEquals(0)
        }
        assertNoWarning()

        actions = actions("")
        state = picked.copy(picking = setOf(slideshow.id))
        assertNoWarning()

        state = picked.copy(slideshows = mapOf(slideshow.id to SmugMugState(error = SmugMugSync.NO_KEY)))
        assertNoWarning()
    }

    private companion object {
        const val WARNING = "No SmugMug API key on this computer"
    }
}
