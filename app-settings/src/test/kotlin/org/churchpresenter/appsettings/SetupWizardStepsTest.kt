package org.churchpresenter.appsettings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import org.churchpresenter.bibleformats.catalog.BibleInstallSupport
import org.churchpresenter.profiles.FileManager
import org.churchpresenter.sharedui.language.Language
import org.churchpresenter.theme.ThemeMode
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SetupWizardStepsTest {

    @TempDir
    lateinit var temp: File

    // ── Step 4: Bible ───────────────────────────────────────────────────────────

    @Test
    fun `a Bible folder with files says linked and lists them`() = runComposeUiTest {
        File(temp, "kjv.spb").writeText("x")
        File(temp, "rst.spb").writeText("x")
        setContent { MaterialTheme { bibleStep(temp.path) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Linked · 2 files").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Detected:").assertExists()
        onNodeWithText("kjv.spb").assertExists()
        onNodeWithText("Download Bibles…").assertIsEnabled()
    }

    @Test
    fun `an empty Bible folder is linked with nothing detected`() = runComposeUiTest {
        setContent { MaterialTheme { bibleStep(temp.path) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Linked").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Detected:").assertDoesNotExist()
    }

    @Test
    fun `no Bible folder says not set and holds back the download`() = runComposeUiTest {
        setContent { MaterialTheme { bibleStep("") } }
        onNodeWithText("Not set").assertExists()
        onNodeWithText("Already have Bible files? Choose the folder they’re in.").assertExists()
        onNodeWithText("Download Bibles…").assertIsNotEnabled()
    }

    @Test
    fun `a Bible folder that is gone says so`() = runComposeUiTest {
        setContent { MaterialTheme { bibleStep(File(temp, "missing").path) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Folder not found").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Download Bibles…").assertIsNotEnabled()
    }

    @Test
    fun `the Bible step opens the converter and names where its settings live`() = runComposeUiTest {
        var opened = 0
        setContent { MaterialTheme { bibleStep("", onOpenConverter = { opened++ }) } }
        onNodeWithText("Open Converter").performClick()
        assertEquals(1, opened)
        onNodeWithText("Settings › System › Storage", substring = true).assertExists()
    }

    @Test
    fun `a Bible folder that stops being writable says so when a download is asked for`() = runComposeUiTest {
        val folder = File(temp, "locked").apply { mkdirs() }
        setContent { MaterialTheme { bibleStep(folder.path) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Linked").fetchSemanticsNodes().isNotEmpty() }
        // Skipped where the permission does not hold, as for root.
        if (!folder.setWritable(false) || BibleInstallSupport.usableDirectory(folder)) return@runComposeUiTest
        try {
            onNodeWithText("Download Bibles…").performClick()
            onNodeWithText("This folder can't be written to", substring = true).assertExists()
        } finally {
            folder.setWritable(true)
        }
    }

    // ── Step 5: song books ──────────────────────────────────────────────────────

    @Test
    fun `a songs folder lists its books`() = runComposeUiTest {
        File(temp, "Hymnal").mkdirs()
        File(temp, "Hymnal/a.song").writeText("x")
        setContent { MaterialTheme { songsStep(temp.path) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Linked · 1 books").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Hymnal (1 songs)").assertExists()
    }

    @Test
    fun `no songs folder says not set and holds back the samples`() = runComposeUiTest {
        setContent { MaterialTheme { songsStep("") } }
        onNodeWithText("Not set").assertExists()
        onNodeWithText("No songs yet? Add the samples to try things out.").assertExists()
        onNodeWithText("Add Song Samples").assertIsNotEnabled()
    }

    @Test
    fun `Add Song Samples copies them and the new book shows up`() = runComposeUiTest {
        setContent { MaterialTheme { songsStep(temp.path) } }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Linked").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Add Song Samples").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Song Samples", substring = true).fetchSemanticsNodes().size > 1
        }
        assertTrue(File(temp, "Song Samples").listFiles().orEmpty().isNotEmpty())
    }

    @Test
    fun `the songs step names the apps the converter reads and opens it`() = runComposeUiTest {
        var opened = 0
        setContent { MaterialTheme { songsStep("", onOpenConverter = { opened++ }) } }
        onNodeWithText("OpenLP").assertExists()
        onNodeWithText("SongBeamer").assertExists()
        onNodeWithText("Open Converter").performClick()
        assertEquals(1, opened)
    }

    // ── Step 8: all set ─────────────────────────────────────────────────────────

    @Test
    fun `an empty library offers Add, which goes back to the step that fills it`() = runComposeUiTest {
        val went = mutableListOf<Int>()
        setContent {
            MaterialTheme {
                ReadyStep(Language.ENGLISH, ThemeMode.LIGHT, SetupSummary(0, 0, 0), onGoToStep = { went += it })
            }
        }
        onNodeWithText("You’re all set").assertExists()
        assertEquals(2, onAllNodesWithText("Add").fetchSemanticsNodes().size)
        onAllNodesWithText("Add")[0].performClick()
        onAllNodesWithText("Add")[1].performClick()
        assertEquals(listOf(STEP_BIBLE, STEP_SONGS), went)
    }

    @Test
    fun `a full library offers no Add and says where to find things again`() = runComposeUiTest {
        setContent { MaterialTheme { ReadyStep(Language.ENGLISH, ThemeMode.LIGHT, SetupSummary(1, 2, 32)) } }
        onNodeWithText("Add").assertDoesNotExist()
        onNodeWithText("Help › Getting Started").assertExists()
        onNodeWithText("The Settings button in the toolbar").assertExists()
    }

    @Test
    fun `while counting, the summary says loading and offers no Add`() = runComposeUiTest {
        setContent { MaterialTheme { ReadyStep(Language.ENGLISH, ThemeMode.LIGHT, summary = null) } }
        onNodeWithText("Add").assertDoesNotExist()
    }

    // ── The later note ──────────────────────────────────────────────────────────

    @Test
    fun `the later note puts each place in bold where its placeholder was`() {
        val text = withBoldPlaces("Later: %1\$s for the folder, %2\$s too.", listOf("A › B", "C"), Color.Red)
        assertEquals("Later: A › B for the folder, C too.", text.text)
        val bold = text.spanStyles.filter { it.item.fontWeight == FontWeight.SemiBold }
            .map { text.text.substring(it.start, it.end) }
        assertEquals(listOf("A › B", "C"), bold)
    }

    @Test
    fun `a later note without placeholders is left as it is`() {
        assertEquals("Nothing to fill.", withBoldPlaces("Nothing to fill.", emptyList(), Color.Red).text)
    }

    @Test
    fun `a missing place leaves its placeholder empty rather than failing`() {
        assertEquals("A and .", withBoldPlaces("%1\$s and %2\$s.", listOf("A"), Color.Red).text)
    }

    // ── The folder chip and the media footer ────────────────────────────────────

    @Test
    fun `the folder chip names every state a folder can be in`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                androidx.compose.foundation.layout.Column {
                    FolderStatusChip(DirStatus.READ_ONLY, null)
                    FolderStatusChip(DirStatus.INVALID, null)
                    FolderStatusChip(DirStatus.CHECKING, null)
                    FolderStatusChip(DirStatus.WRITABLE, "3 files")
                }
            }
        }
        onNodeWithText("Read only").assertExists()
        onNodeWithText("Folder not found").assertExists()
        onNodeWithText("Linked · 3 files").assertExists()
    }

    @Test
    fun `the media footer says how VLC stands`() {
        fun status(available: Boolean = false, arch: Boolean = false, failed: Boolean = false) =
            vlcFooterStatus(VlcCheckResult(available, arch, failed)).key
        assertEquals("setup_media_ready", status(available = true))
        assertEquals("setup_media_wrong_arch_status", status(arch = true))
        assertEquals("setup_media_failed_status", status(failed = true))
        assertEquals("setup_media_missing_status", status())
    }

    @androidx.compose.runtime.Composable
    private fun bibleStep(directory: String, onOpenConverter: () -> Unit = {}) = BibleStep(
        directory = directory,
        fileManager = FileManager(),
        onDirectoryChange = {},
        onBibleInstalled = {},
        onOpenConverter = onOpenConverter,
    )

    @androidx.compose.runtime.Composable
    private fun songsStep(directory: String, onOpenConverter: () -> Unit = {}) = SongsStep(
        directory = directory,
        fileManager = FileManager(),
        onDirectoryChange = {},
        onOpenConverter = onOpenConverter,
    )
}
