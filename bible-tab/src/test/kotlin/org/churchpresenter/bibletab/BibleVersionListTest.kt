@file:OptIn(
    androidx.compose.ui.test.ExperimentalTestApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package org.churchpresenter.bibletab

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.settings.BibleTranslationSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The Bibles list beside the books: what it lists, which place a click fills, and what it reports. */
class BibleVersionListTest {

    private val dirs = mutableListOf<File>()

    @AfterTest
    fun cleanUp() = dirs.forEach { it.deleteRecursively() }

    /** A Bibles folder of [titles] by file name. */
    private fun folder(vararg titles: Pair<String, String>): File =
        Files.createTempDirectory("cp-bible-list").toFile().also { dir ->
            dirs += dir
            titles.forEach { (file, title) -> File(dir, file).writeText("##Title: $title\n") }
        }

    private class Shown {
        val calls = mutableListOf<Triple<Int, String, Boolean>>()
    }

    private fun card(
        dir: File,
        stack: List<String> = emptyList(),
        block: ComposeUiTest.(Shown) -> Unit,
    ) = runComposeUiTest {
        val shown = Shown()
        setContent {
            MaterialTheme {
                BibleVersionsCard(
                    storageDirectory = dir.absolutePath,
                    stack = stack.map { BibleTranslationSettings(fileName = it) },
                    onShowBible = { place, file, live -> shown.calls += Triple(place, file, live) },
                )
            }
        }
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithTextCount("Looking for Bibles…") == 0
        }
        block(shown)
    }

    private fun ComposeUiTest.onAllNodesWithTextCount(text: String, ignoreCase: Boolean = false) =
        onAllNodes(androidx.compose.ui.test.hasText(text, ignoreCase = ignoreCase))
            .fetchSemanticsNodes(atLeastOneRootRequired = false).size

    /** A row's click waits out the double-click window before it is a click. */
    private fun ComposeUiTest.settleClick() {
        mainClock.advanceTimeBy(CLICK_WINDOW_MS)
        waitForIdle()
    }

    private companion object {
        const val CLICK_WINDOW_MS = 500L
    }

    @Test
    fun `every Bible in the folder is listed by its title, and the title of the list is shown`() {
        val dir = folder("kjv.spb" to "King James", "rst.spb" to "Russian")
        card(dir) { _ ->
            assertEquals(1, onAllNodesWithTextCount("Bibles", ignoreCase = true))
            onNodeWithText("King James").assertExists()
            onNodeWithText("Russian").assertExists()
        }
    }

    @Test
    fun `an empty folder says no Bibles are installed`() {
        card(folder()) { _ -> onNodeWithText("No Bibles installed").assertExists() }
    }

    @Test
    fun `a click previews the Bible in the primary place and a double-click puts it live`() {
        val dir = folder("kjv.spb" to "King James")
        card(dir) { shown ->
            onNodeWithText("King James").performClick()
            settleClick()
            assertEquals(Triple(0, "kjv.spb", false), shown.calls.single())
            onNodeWithText("King James").performTouchInput { doubleClick() }
            waitForIdle()
            assertEquals(Triple(0, "kjv.spb", true), shown.calls.last())
        }
    }

    @Test
    fun `choosing the second place sends the next click there`() {
        val dir = folder("kjv.spb" to "King James")
        card(dir, stack = listOf("kjv.spb")) { shown ->
            onNodeWithText("2").performClick()
            waitForIdle()
            onNodeWithText("King James").performClick()
            settleClick()
            assertEquals(1, shown.calls.single().first)
        }
    }

    @Test
    fun `a Bible in the stack carries the number of its place`() {
        val dir = folder("kjv.spb" to "King James", "rst.spb" to "Russian")
        card(dir, stack = listOf("rst.spb", "kjv.spb")) { _ ->
            // Each place has its chip above the list and its badge on the Bible that fills it.
            assertEquals(2, onAllNodesWithTextCount("1"))
            assertEquals(2, onAllNodesWithTextCount("2"))
        }
    }

    @Test
    fun `a stack longer than two offers a chip for every place`() {
        val dir = folder("a.spb" to "A", "b.spb" to "B", "c.spb" to "C")
        card(dir, stack = listOf("a.spb", "b.spb", "c.spb")) { _ ->
            assertEquals(2, onAllNodesWithTextCount("3"), "a chip for the place and the badge on the Bible in it")
        }
    }

    @Test
    fun `the list entries name each module, mark its place, and sort by name`() {
        val entries = bibleListEntries(
            files = listOf("z.spb", "a.spb", "m.spb"),
            titles = mapOf("z.spb" to "Zulu", "a.spb" to "Afrikaans", "m.spb" to "Maori"),
            stack = listOf(BibleTranslationSettings(fileName = "m.spb", customName = " My Maori ")),
        )
        assertEquals(listOf("Afrikaans", "My Maori", "Zulu"), entries.map { it.name })
        assertEquals(listOf(null, 0, null), entries.map { it.place })
    }

    @Test
    fun `a module with no title is named by its file, and one the stack names but the folder lacks is left out`() {
        val entries = bibleListEntries(
            files = listOf("plain.spb"),
            titles = emptyMap(),
            stack = listOf(BibleTranslationSettings(fileName = "gone.spb")),
        )
        assertEquals(listOf("plain"), entries.map { it.name })
        assertNull(entries.single().place)
    }
}
