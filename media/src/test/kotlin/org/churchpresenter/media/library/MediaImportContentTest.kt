@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.media.library

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.media.utils.MediaProbe
import org.churchpresenter.theme.ChurchPresenterTheme
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MediaImportContentTest {

    private val fixture = LibraryFixture()
    private val categories = listOf("Backgrounds", "Music")
    private val calls = mutableListOf<String>()
    private val import = MediaImport(
        CoroutineScope(Dispatchers.Unconfined),
        SuggestedCategories("Music", "Backgrounds"),
        Dispatchers.Unconfined,
    ) { MediaProbe(25, hasSound = false) }

    @AfterTest
    fun cleanUp() = fixture.close()

    private fun window(vararg paths: String, drive: ComposeUiTest.() -> Unit) = runComposeUiTest {
        import.add(paths.toList(), emptySet(), categories)
        setContent {
            ChurchPresenterTheme {
                MediaImportContent(
                    import = import,
                    categories = categories,
                    onChoose = { folder -> calls += if (folder) "folder" else "files" },
                    onAddAddress = { calls += it },
                    onImport = { calls += "import" },
                    onDismiss = { calls += "dismiss" },
                )
            }
        }
        waitForIdle()
        drive()
    }

    @Test
    fun `each file shows what it is and where it would go`() = window(fixture.waves, LibraryFixture.CAMERA) {
        onNodeWithText("Files to import: 2").assertExists()
        onNodeWithText("Video, 0:25, no sound").assertExists()
        onNodeWithText("Network stream").assertExists()
        onNodeWithText("Suggested").assertExists()
    }

    @Test
    fun `one category can be given to all`() = window(fixture.waves, fixture.hymn) {
        press(onNodeWithText("Choose…"))
        press(onAllNodesWithText("No category").onLast())
        assertEquals(listOf(null, null), import.entries.map { it.item.category })
    }

    @Test
    fun `a file's own category can be changed`() = window(fixture.waves) {
        press(onNodeWithText("Backgrounds"))
        press(onAllNodesWithText("Music").onLast())
        assertEquals("Music", import.entries.single().item.category)
    }

    @Test
    fun `the buttons ask for what they say`() = window(fixture.waves) {
        listOf("Add more files", "Add a folder", "Cancel", "Import").forEach { press(onNodeWithText(it)) }
        assertEquals(listOf("files", "folder", "dismiss", "import"), calls)
    }

    @Test
    fun `an address is added once it is one`() = window(fixture.waves) {
        press(onNodeWithText("Add URL"))
        onNodeWithText("Add").assertIsNotEnabled()
        onNode(hasSetTextAction()).performTextInput(" rtsp://camera ")
        press(onNodeWithText("Add"))
        assertEquals(listOf("rtsp://camera"), calls)
    }

    @Test
    fun `with nothing new there is nothing to import`() = window {
        onNodeWithText("No new media files to import.").assertExists()
        onNodeWithText("Import").assertIsNotEnabled()
    }
}
