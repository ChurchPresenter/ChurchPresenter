package org.churchpresenter.bibletab

import kotlinx.coroutines.Dispatchers
import org.churchpresenter.bible.Bible
import org.churchpresenter.bible.BibleSearch
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.SEARCH_ALL_TRANSLATIONS
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Searching in a translation other than the primary (#1139): an operator types English while the
 * primary is not English, and every match is listed, and opened, as the primary's verse.
 *
 * The fixture's primary numbers Psalms one lower than the English (see [searchInPrimary]), so a
 * match listed or opened by display number instead of through the shared code numbering would be
 * the wrong psalm -- in a language the operator may not read.
 */
class BibleViewModelSearchInTest {

    private lateinit var dir: File

    @BeforeTest
    fun writeModules() {
        dir = Files.createTempDirectory("cp-bible-search-in").toFile()
        SpbFixture.spbFile(dir, name = "primary.spb", content = searchInPrimary)
        SpbFixture.spbFile(dir, name = ENGLISH_MODULE, content = searchInEnglish)
    }

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun settings(enabled: Boolean = true, file: String = ENGLISH_MODULE, matchOnly: Boolean = false) =
        AppSettings(
            bibleSettings = BibleSettings(
                storageDirectory = dir.absolutePath,
                primaryBible = "primary.spb",
                searchInEnabled = enabled,
                searchTranslationFile = file,
                searchResultsShowMatchOnly = matchOnly,
            ),
        )

    private fun viewModel(settings: AppSettings = settings(), editsFolder: File? = null) = BibleViewModel(
        settings,
        dispatcher = Dispatchers.Unconfined,
        ioDispatcher = Dispatchers.Unconfined,
        verseEditsFolder = { editsFolder },
    ).also { vm -> assertTrue(vm.books.value.isNotEmpty(), "the primary loads before a search") }

    private fun BibleViewModel.search(query: String): List<BibleSearch> {
        updateSearchQuery(query)
        performSearch()
        return searchResults.value
    }

    private val englishAbbreviation: String by lazy {
        Bible().apply { loadFromSpb(File(dir, ENGLISH_MODULE).absolutePath) }.getBibleAbbreviation()
    }

    @Test
    fun `with Search in off an English word finds nothing in a primary that is not English`() {
        val vm = viewModel(settings(enabled = false))

        assertTrue(vm.search("shepherd").isEmpty(), "the saved translation must not be searched while it is off")
    }

    @Test
    fun `an English match is listed as the primary's verse with the English line it matched`() {
        val vm = viewModel()

        val row = vm.search("shepherd").single()

        assertEquals("Псалтирь", row.book)
        assertEquals("22", row.chapter, "Septuagint Psalm 22 is English Psalm 23")
        assertEquals("1", row.verse)
        assertEquals("Псалтирь 22:1 Господь — Пастырь мой; Amen.", row.verseText)
        assertEquals(19, row.bookId)
        assertEquals(22, row.chapterNumber)
        assertEquals(1, row.verseNumber)
        assertEquals("The LORD is my shepherd; Amen.", row.matchedText)
        assertEquals(englishAbbreviation, row.matchedIn)
        assertEquals("Psalms 23:1", row.matchedReference)
    }

    @Test
    fun `choosing an English match opens the primary's verse by its own numbering`() {
        val vm = viewModel()
        val row = vm.search("shepherd").single()

        vm.selectSearchResult(row)

        assertEquals(1, vm.selectedBookIndex.value, "Psalms is the primary's second book")
        assertEquals(22, vm.selectedChapter.value)
        assertEquals(0, vm.selectedVerseIndex.value)
        assertTrue(vm.verses.value.single().startsWith("1. Господь"), vm.verses.value.toString())
    }

    @Test
    fun `a verse the primary does not have is listed in English and goes nowhere when chosen`() {
        val vm = viewModel()
        val before = vm.selectedBookIndex.value to vm.selectedChapter.value

        val row = vm.search("condemn").single()
        vm.selectSearchResult(row)

        assertEquals(0, row.bookId)
        assertEquals("", row.book)
        assertEquals("John 3:17", row.matchedReference)
        assertEquals(before, vm.selectedBookIndex.value to vm.selectedChapter.value)
    }

    @Test
    fun `the current book scope searches the same book in the other translation`() {
        val vm = viewModel()
        vm.selectBook(2)
        vm.updateSelectedScopeIndex(SCOPE_CURRENT_BOOK)

        assertTrue(vm.search("beginning").isEmpty(), "Genesis is not the current book")
        assertEquals(listOf("16"), vm.search("loved").map { it.verse })
    }

    @Test
    fun `All Bibles lists a verse both matched once, as the primary's own match`() {
        val vm = viewModel(settings(file = SEARCH_ALL_TRANSLATIONS))

        val row = vm.search("Amen").single()

        assertEquals("", row.matchedIn, "the primary matched it itself, so it is the primary's own row")
        assertEquals("22", row.chapter)
    }

    @Test
    fun `All Bibles lists matches from every translation in Bible order`() {
        val vm = viewModel(settings(file = SEARCH_ALL_TRANSLATIONS))

        // English only: Genesis 1:1 and John 3:16 in the primary's names, then John 3:17, which the
        // primary does not have, last.
        val rows = vm.search("God")

        assertEquals(listOf("Бытие", "От Иоанна", ""), rows.map { it.book }, rows.toString())
    }

    @Test
    fun `a translation that cannot be read falls back to the primary`() {
        val vm = viewModel(settings(file = "gone.spb"))

        assertTrue(vm.search("shepherd").isEmpty())
        val own = vm.search("Ибо").single()
        assertEquals("От Иоанна", own.book)
        assertEquals("", own.matchedIn, "the primary's own match carries no other translation")
    }

    @Test
    fun `picking another translation reruns the search on screen`() {
        val vm = viewModel(settings(file = ""))
        assertTrue(vm.search("shepherd").isEmpty())

        vm.updateSettings(settings(file = ENGLISH_MODULE))

        assertEquals("Псалтирь", vm.searchResults.value.single().book)
    }

    @Test
    fun `picking a translation changes the key the view model follows settings by`() {
        assertTrue(settings(file = "").bibleFollowKey() != settings(file = ENGLISH_MODULE).bibleFollowKey())
        assertTrue(settings(enabled = false).bibleFollowKey() != settings(enabled = true).bibleFollowKey())
    }

    @Test
    fun `turning Search in off reruns the search on screen without the other translation`() {
        val vm = viewModel(settings(enabled = true))
        assertEquals("Псалтирь", vm.search("shepherd").single().book)

        vm.updateSettings(settings(enabled = false))

        assertTrue(vm.searchResults.value.isEmpty())
    }

    @Test
    fun `a translation read for the search is kept, and read again after the Bibles reload`() {
        val vm = viewModel()
        vm.search("shepherd")
        val kept = assertNotNull(vm.searchOnlyTranslations[ENGLISH_MODULE])

        vm.search("loved")
        assertSame(kept, vm.searchOnlyTranslations[ENGLISH_MODULE], "a second search must not read the file again")

        vm.loadBibles()
        assertTrue(vm.searchOnlyTranslations.isEmpty())
    }

    @Test
    fun `a translation in the stack is searched without being read again`() {
        val stacked = settings().let { s ->
            s.copy(bibleSettings = s.bibleSettings.copy(secondaryBible = ENGLISH_MODULE))
        }
        val vm = viewModel(stacked)

        assertEquals("Псалтирь", vm.search("shepherd").single().book)
        assertTrue(vm.searchOnlyTranslations.isEmpty())
    }

    @Test
    fun `a module with no verses is not searched, and the primary is`() {
        SpbFixture.spbFile(
            dir, name = "empty.spb",
            content = SpbFixture.buildContent("Empty", listOf(SpbFixture.Book(1, "Genesis", 1)), emptyList()),
        )
        val vm = viewModel(settings(file = "empty.spb"))

        assertEquals("От Иоанна", vm.search("Ибо").single().book)
        assertTrue(vm.searchOnlyTranslations.isEmpty(), "a module with nothing in it is not kept")
    }

    @Test
    fun `a translation read for the search is read with the corrections folder the app uses`() {
        val edits = File(dir, "edits").apply { mkdirs() }
        val vm = viewModel(editsFolder = edits)

        assertEquals("Псалтирь", vm.search("shepherd").single().book)
    }
}
