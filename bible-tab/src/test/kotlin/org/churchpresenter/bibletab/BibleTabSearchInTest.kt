@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SEARCH_ALL_TRANSLATIONS
import org.churchpresenter.sharedui.testing.renderedText
import org.churchpresenter.sharedui.testing.showsContainingText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Search in on the Bible tab (#1139): the picker, what it lists, and how a match found in another
 * translation is shown. The view model's half -- what is searched and how a match maps to the
 * primary -- is [BibleViewModelSearchInTest].
 */
class BibleTabSearchInTest {

    private fun searchIn(file: String = "", matchOnly: Boolean = false): (AppSettings) -> AppSettings = {
        it.copy(
            bibleSettings = it.bibleSettings.copy(
                searchInEnabled = true,
                searchTranslationFile = file,
                searchResultsShowMatchOnly = matchOnly,
            ),
        )
    }

    private fun searchInTab(
        settings: (AppSettings) -> AppSettings = searchIn(),
        width: Int? = null,
        settingsEdit: MutableState<((AppSettings) -> AppSettings)?> = mutableStateOf(null),
        block: ComposeUiTest.(BibleViewModel, BibleReports) -> Unit,
    ) = bibleTab(
        content = searchInPrimary,
        modules = mapOf(ENGLISH_MODULE to searchInEnglish),
        settings = settings,
        width = width?.dp,
        settingsEdit = settingsEdit,
        block = block,
    )

    /**
     * The picker's choices are read off disk, so they land a moment after the tab does; the picker
     * shows the one chosen.
     */
    private fun ComposeUiTest.awaitPicker() = waitUntil(timeoutMillis = 5_000) {
        listOf("(primary)", "King James", "All Bibles").any { choice ->
            onAllNodesWithText(choice, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeUiTest.runSearch(query: String) {
        bibleSearch(query)
        actionButton(BibleLabel.SEARCH).performClick()
        waitForIdle()
    }

    @Test
    fun `with Search in off in Settings the picker is not offered`() = searchInTab(settings = { it }) { _, _ ->
        waitForIdle()

        assertFalse(showsContainingText("(primary)"), renderedText().toString())
    }

    @Test
    fun `the picker lists All Bibles first, then the primary, then the other translations`() =
        searchInTab { _, reports ->
            awaitPicker()
            onNodeWithText("(primary)", substring = true).performClick()
            waitForIdle()

            val listed = renderedText().joinToString("\n")
            val all = listed.indexOf("All Bibles")
            val primary = listed.lastIndexOf("(primary)")
            val english = listed.indexOf("King James")
            assertTrue(all in 0 until primary && primary < english, listed)

            onNodeWithText("King James", substring = true).performClick()
            waitForIdle()
            assertEquals(ENGLISH_MODULE, reports.settingsAfterChange?.bibleSettings?.searchTranslationFile)
        }

    @Test
    fun `picking a translation in the picker changes the results on screen without searching again`() =
        searchInTab(settings = searchIn(file = "")) { _, _ ->
            awaitPicker()
            runSearch("shepherd")
            assertFalse(showsContainingText("Psalms 23:1"), "the primary alone has no English")

            onNodeWithText("(primary)", substring = true).performClick()
            waitForIdle()
            onNodeWithText("King James", substring = true).performClick()
            waitForIdle()

            assertTrue(showsContainingText("Psalms 23:1"), renderedText().toString())
        }

    @Test
    fun `turning Search in off in Settings drops the other translation from the results on screen`() {
        val edit = mutableStateOf<((AppSettings) -> AppSettings)?>(null)
        searchInTab(settings = searchIn(file = ENGLISH_MODULE), settingsEdit = edit) { _, _ ->
            awaitPicker()
            runSearch("shepherd")
            assertTrue(showsContainingText("Psalms 23:1"), renderedText().toString())

            edit.value = { it.copy(bibleSettings = it.bibleSettings.copy(searchInEnabled = false)) }
            waitForIdle()

            assertFalse(showsContainingText("Psalms 23:1"), renderedText().toString())
        }
    }

    @Test
    fun `a match in English is listed as the primary's verse with the English line under it`() =
        searchInTab(settings = searchIn(file = ENGLISH_MODULE)) { _, _ ->
            awaitPicker()
            runSearch("shepherd")

            assertTrue(showsContainingText("Псалтирь 22:1 Господь"), renderedText().toString())
            assertTrue(showsContainingText("Psalms 23:1"))
            assertTrue(showsContainingText("The LORD is my shepherd"))
            assertTrue(showsContainingText("Found 1 result(s) in King James"), renderedText().toString())
        }

    @Test
    fun `with match only on the English line is listed alone`() =
        searchInTab(settings = searchIn(file = ENGLISH_MODULE, matchOnly = true)) { _, _ ->
            awaitPicker()
            runSearch("shepherd")

            assertTrue(showsContainingText("Psalms 23:1"), renderedText().toString())
            assertFalse(showsContainingText("Господь"), "the primary's verse is not listed with match only on")
        }

    @Test
    fun `choosing a match opens the primary's verse`() =
        searchInTab(settings = searchIn(file = ENGLISH_MODULE)) { vm, _ ->
            awaitPicker()
            runSearch("shepherd")

            onNodeWithText("Psalms 23:1", substring = true).performClick()
            waitForIdle()

            assertEquals(1, vm.selectedBookIndex.value)
            assertEquals(22, vm.selectedChapter.value)
        }

    @Test
    fun `the count names All Bibles, and no match there does not offer the entire Bible`() =
        searchInTab(settings = searchIn(file = SEARCH_ALL_TRANSLATIONS)) { _, _ ->
            awaitPicker()
            runSearch("God")
            assertTrue(showsContainingText("Found 3 result(s) in All Bibles"), renderedText().toString())

            runSearch("zzzznowhere")
            assertTrue(showsContainingText("All Bibles"), renderedText().toString())
            assertTrue(showsContainingText("Check the spelling, or try fewer words."))
        }

    @Test
    fun `the current book scope and the translation are both named`() =
        searchInTab(settings = searchIn(file = ENGLISH_MODULE)) { vm, _ ->
            awaitPicker()
            runOnIdle {
                vm.selectBook(2)
                vm.updateSelectedScopeIndex(SCOPE_CURRENT_BOOK)
            }
            runSearch("loved")

            assertTrue(showsContainingText("in От Иоанна (King James"), renderedText().toString())
        }

    @Test
    fun `the picker is offered in the narrow layout too`() = searchInTab(width = 400) { _, _ ->
        awaitPicker()

        assertTrue(showsContainingText("(primary)"), renderedText().toString())
    }

    @Test
    fun `with one translation installed there is nothing to pick`() =
        bibleTab(content = searchInPrimary, settings = searchIn()) { _, _ ->
            runSearch("Ибо")

            assertTrue(showsContainingText("От Иоанна 3:16"), renderedText().toString())
            assertFalse(showsContainingText("(primary)"))
        }

    @Test
    fun `a saved choice that is no longer installed shows the primary`() =
        searchInTab(settings = searchIn(file = "gone.spb")) { _, _ ->
            awaitPicker()

            assertTrue(showsContainingText("(primary)"), renderedText().toString())
        }
}
