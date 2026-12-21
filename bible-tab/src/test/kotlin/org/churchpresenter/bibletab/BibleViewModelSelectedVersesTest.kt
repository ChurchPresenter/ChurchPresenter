package org.churchpresenter.bibletab

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The degraded shapes of [BibleViewModel.getSelectedVerses] — a partially translated secondary
 * Bible, an empty one, a missing verse.
 *
 * These matter because the secondary translation is optional *per verse*, not just per install:
 * real modules skip verses, and a bilingual church running a partial translation must still get
 * the primary language on screen rather than a blank slide or a mismatched pairing.
 */
class BibleViewModelSelectedVersesTest {

    private lateinit var dir: File

    @BeforeTest
    fun createDir() {
        dir = Files.createTempDirectory("cp-bible-selected-test").toFile()
    }

    @AfterTest
    fun deleteDir() {
        dir.deleteRecursively()
    }

    private fun awaitUntil(what: String, timeoutMs: Long = 5_000, condition: () -> Boolean) {
        try {
            runBlocking {
                withTimeout(timeoutMs) {
                    while (!condition()) yield()
                }
            }
        } catch (_: TimeoutCancellationException) {
            throw AssertionError("timed out after ${timeoutMs}ms waiting for $what")
        }
    }

    /** Primary always holds John 3:1-4; [secondaryVerses] decides what the second language has. */
    private fun viewModel(
        secondaryVerses: List<Int>? = null,
        secondaryHeaderOnly: Boolean = false,
    ): BibleViewModel {
        SpbFixture.spbFile(
            dir,
            name = "p.spb",
            content = SpbFixture.buildContent(
                title = "Primary",
                books = listOf(SpbFixture.Book(43, "John", 3)),
                verses = (1..4).map { SpbFixture.Verse(43, 3, it, "English $it") },
            ),
        )
        if (secondaryVerses != null || secondaryHeaderOnly) {
            SpbFixture.spbFile(
                dir,
                name = "s.spb",
                content = SpbFixture.buildContent(
                    title = "Secondary",
                    books = listOf(SpbFixture.Book(43, "Иоанна", 3)),
                    verses = if (secondaryHeaderOnly) {
                        emptyList()
                    } else {
                        secondaryVerses!!.map { SpbFixture.Verse(43, 3, it, "Русский $it") }
                    },
                ),
            )
        }
        val model = BibleViewModel(
            AppSettings(
                bibleSettings = BibleSettings(
                    storageDirectory = dir.absolutePath,
                    primaryBible = "p.spb",
                    secondaryBible = if (secondaryVerses != null || secondaryHeaderOnly) "s.spb" else "",
                ),
            ),
        )
        awaitUntil("load") { model.books.value.isNotEmpty() && model.isFullyLoaded }
        val token = model.verseSelectionToken.value
        model.loadChapter(0, 3)
        awaitUntil("chapter") { model.verseSelectionToken.value > token }
        return model
    }

    // ── Partial secondary translation ───────────────────────────────────────────

    @Test
    fun `one selected reference returns every configured translation in order`() {
        listOf(
            Triple("p.spb", "Primary", "English"),
            Triple("s.spb", "Secondary", "Русский"),
            Triple("t.spb", "Third", "Deutsch"),
        ).forEach { (file, title, text) ->
            SpbFixture.spbFile(
                dir,
                name = file,
                content = SpbFixture.buildContent(
                    title = title,
                    books = listOf(SpbFixture.Book(43, "John", 1)),
                    verses = listOf(SpbFixture.Verse(43, 1, 1, "$text 1")),
                ),
            )
        }
        val model = BibleViewModel(
            AppSettings(
                bibleSettings = BibleSettings(storageDirectory = dir.absolutePath).withTranslations(
                    listOf("p.spb", "s.spb", "t.spb").map { BibleTranslationSettings(fileName = it) },
                ),
            ),
        )
        runBlocking { model.isFullyLoadedFlow.first { it } }
        model.selectVerse(0)

        assertEquals(
            listOf("English 1", "Русский 1", "Deutsch 1"),
            model.getSelectedVerses().map { it.verseText },
        )
    }

    @Test
    fun `moving a multi translation to first makes it the navigation bible`() {
        listOf(
            Triple("p.spb", "John", "English"),
            Triple("s.spb", "Иоанна", "Русский"),
            Triple("t.spb", "Johannes", "Deutsch"),
        ).forEach { (file, bookName, text) ->
            SpbFixture.spbFile(
                dir,
                name = file,
                content = SpbFixture.buildContent(
                    title = file,
                    books = listOf(SpbFixture.Book(43, bookName, 1)),
                    verses = listOf(SpbFixture.Verse(43, 1, 1, text)),
                ),
            )
        }
        val initialSettings = BibleSettings(storageDirectory = dir.absolutePath).withTranslations(
            listOf("p.spb", "s.spb", "t.spb").map { BibleTranslationSettings(fileName = it) },
        )
        val model = BibleViewModel(AppSettings(bibleSettings = initialSettings))
        // The modules land partway through the load, before the chapter is read and well before the
        // load reports itself finished. Reordering from that point raced the first load against the
        // second and could leave the verses behind, so wait for the whole thing to settle.
        awaitUntil("initial multi load") {
            model.loadedTranslations.value.size == 3 && model.isFullyLoaded && model.books.value.isNotEmpty()
        }

        val tokenBeforeReorder = model.verseSelectionToken.value
        model.updateSettings(
            AppSettings(bibleSettings = initialSettings.moveTranslation(2, -2)),
        )
        // The token is bumped after the reloaded chapter is published and before the load flags
        // itself done, so it is the signal that the verses below are the reordered ones rather than
        // the ones still on screen from a moment ago.
        awaitUntil("reordered multi load") {
            model.loadedTranslations.value.firstOrNull()?.fileName == "t.spb" &&
                model.isFullyLoaded &&
                model.verseSelectionToken.value != tokenBeforeReorder
        }

        assertEquals("Johannes", model.books.value.first())
        assertEquals("Deutsch", model.getSelectedVerses().first().verseText)
        assertEquals(
            listOf("t.spb", "p.spb", "s.spb"),
            model.loadedTranslations.value.map { it.fileName },
        )
    }

    @Test
    fun `a missing middle translation does not change the identity of later verses`() {
        listOf(
            Triple("p.spb", "Primary", "English 1"),
            Triple("s.spb", "Secondary", null),
            Triple("t.spb", "Third", "Deutsch 1"),
        ).forEach { (file, title, text) ->
            SpbFixture.spbFile(
                dir,
                name = file,
                content = SpbFixture.buildContent(
                    title = title,
                    books = listOf(SpbFixture.Book(43, "John", 1)),
                    verses = text?.let { listOf(SpbFixture.Verse(43, 1, 1, it)) }.orEmpty(),
                ),
            )
        }
        val model = BibleViewModel(
            AppSettings(
                bibleSettings = BibleSettings(storageDirectory = dir.absolutePath).withTranslations(
                    listOf("p.spb", "s.spb", "t.spb").map { BibleTranslationSettings(fileName = it) },
                ),
            ),
        )
        runBlocking { model.isFullyLoadedFlow.first { it } }
        model.selectVerse(0)

        val selected = model.getSelectedVerses()
        assertEquals(listOf("p.spb", "t.spb"), selected.map { it.translationFileName })
        assertEquals(listOf("English 1", "Deutsch 1"), selected.map { it.verseText })
    }

    @Test
    fun `a missing primary module never promotes a later translation to primary`() {
        SpbFixture.spbFile(
            dir,
            name = "s.spb",
            content = SpbFixture.buildContent(
                title = "Secondary",
                books = listOf(SpbFixture.Book(43, "John", 1)),
                verses = listOf(SpbFixture.Verse(43, 1, 1, "Secondary 1")),
            ),
        )
        val model = BibleViewModel(
            AppSettings(
                bibleSettings = BibleSettings(storageDirectory = dir.absolutePath).withTranslations(
                    listOf("missing.spb", "s.spb").map { BibleTranslationSettings(fileName = it) },
                ),
            ),
        )
        runBlocking { model.isFullyLoadedFlow.first { it } }

        assertEquals(null, model.primaryBible.value)
        assertTrue(model.books.value.isEmpty())
    }

    @Test
    fun `a verse the secondary lacks still shows the primary alone`() {
        val vm = viewModel(secondaryVerses = listOf(1, 2)) // 3 and 4 untranslated
        vm.selectVerse(2) // verse 3

        val verses = vm.getSelectedVerses()
        assertEquals(1, verses.size, "the untranslated verse must not blank the slide")
        assertEquals("English 3", verses.single().verseText)
    }

    @Test
    fun `a verse the secondary has shows both languages`() {
        val vm = viewModel(secondaryVerses = listOf(1, 2))
        vm.selectVerse(0)
        assertEquals(2, vm.getSelectedVerses().size)
    }

    @Test
    fun `a multi-selection spanning translated and untranslated verses keeps both entries`() {
        val vm = viewModel(secondaryVerses = listOf(1, 2))
        vm.selectVerse(0)
        vm.shiftClickVerse(3) // verses 1-4, only 1-2 translated

        val verses = vm.getSelectedVerses()
        assertEquals(2, verses.size)
        assertEquals("¹ English 1 ² English 2 ³ English 3 ⁴ English 4", verses[0].verseText)
        assertEquals(
            "¹ Русский 1 ² Русский 2",
            verses[1].verseText,
            "the secondary shows what it has rather than dropping out entirely",
        )
        assertEquals("1-4", verses[0].verseRange, "the range describes the primary selection")
        assertEquals("1-2", verses[1].verseRange, "and each translation's range what it shows")
    }

    @Test
    fun `a multi-selection with nothing translated yields only the primary`() {
        val vm = viewModel(secondaryVerses = listOf(1))
        vm.selectVerse(1)
        vm.shiftClickVerse(3) // verses 2-4, none translated

        val verses = vm.getSelectedVerses()
        assertEquals(1, verses.size)
        assertEquals("² English 2 ³ English 3 ⁴ English 4", verses.single().verseText)
    }

    // ── Empty or absent secondary ───────────────────────────────────────────────

    @Test
    fun `a secondary module with no verses is treated as absent`() {
        // A header-only or failed-to-parse module must not add an empty second slide.
        val vm = viewModel(secondaryHeaderOnly = true)
        vm.selectVerse(0)
        assertEquals(1, vm.getSelectedVerses().size)
    }

    @Test
    fun `an empty secondary is also ignored for a multi-selection`() {
        val vm = viewModel(secondaryHeaderOnly = true)
        vm.selectVerse(0)
        vm.shiftClickVerse(2)
        assertEquals(1, vm.getSelectedVerses().size)
    }

    @Test
    fun `no secondary configured yields a single entry`() {
        val vm = viewModel()
        vm.selectVerse(0)
        assertEquals(1, vm.getSelectedVerses().size)
    }

    // ── Look-ahead under the same conditions ────────────────────────────────────

    @Test
    fun `the look-ahead drops the secondary when the next verse is untranslated`() {
        val vm = viewModel(secondaryVerses = listOf(1, 2))
        vm.selectVerse(1) // showing verse 2; verse 3 is untranslated

        val next = vm.getNextVerses()
        assertEquals(1, next.size)
        assertEquals("English 3", next.single().verseText)
    }

    @Test
    fun `the look-ahead shows both languages when the next verse is translated`() {
        val vm = viewModel(secondaryVerses = listOf(1, 2))
        vm.selectVerse(0)

        val next = vm.getNextVerses()
        assertEquals(2, next.size)
        assertEquals("English 2", next[0].verseText)
        assertEquals("Русский 2", next[1].verseText)
    }

    @Test
    fun `the look-ahead is empty at the very end of the bible`() {
        // Last verse of the last chapter of the only book — there is nothing after it.
        val vm = viewModel()
        vm.selectVerse(3)
        assertTrue(vm.getNextVerses().isEmpty(), "the platform panel should simply be blank")
    }

    // ── Metadata carried onto the slide ─────────────────────────────────────────

    @Test
    fun `each entry carries its own translation's abbreviation and title`() {
        val vm = viewModel(secondaryVerses = listOf(1))
        vm.selectVerse(0)
        val verses = vm.getSelectedVerses()

        assertEquals("Primary", verses[0].bibleName)
        assertEquals("Secondary", verses[1].bibleName)
        assertTrue(verses[0].bibleAbbreviation.isNotEmpty(), "the slide shows an abbreviation")
        assertTrue(verses[1].bibleAbbreviation.isNotEmpty())
    }

    @Test
    fun `the secondary entry reports its own display numbering`() {
        val vm = viewModel(secondaryVerses = listOf(1, 2, 3, 4))
        vm.selectVerse(2)
        val secondary = vm.getSelectedVerses()[1]
        assertEquals(3, secondary.verseNumber)
        assertEquals(3, secondary.chapter)
        assertEquals("Иоанна", secondary.bookName)
    }

    @Test
    fun `a single selection reports no range`() {
        val vm = viewModel(secondaryVerses = listOf(1))
        vm.selectVerse(0)
        assertTrue(vm.getSelectedVerses().all { it.verseRange.isEmpty() })
    }
}
