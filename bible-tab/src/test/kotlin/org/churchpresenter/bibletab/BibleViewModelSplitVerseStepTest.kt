package org.churchpresenter.bibletab

import kotlinx.coroutines.Dispatchers
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BibleViewModelSplitVerseStepTest {

    private lateinit var dir: File
    private lateinit var vm: BibleViewModel

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("cp-bible-split-step").toFile()
        SpbFixture.spbFile(
            dir,
            name = "test.spb",
            content = SpbFixture.buildContent(
                title = "Long",
                books = listOf(SpbFixture.Book(1, "Genesis", 2), SpbFixture.Book(43, "John", 1)),
                verses = listOf(
                    SpbFixture.Verse(1, 1, 1, LONG_VERSE),
                    SpbFixture.Verse(1, 1, 2, "And the earth was without form, and void."),
                    SpbFixture.Verse(1, 1, 3, "And God said, Let there be light."),
                    SpbFixture.Verse(1, 2, 1, "Thus the heavens and the earth were finished."),
                ),
            ),
        )
        vm = BibleViewModel(
            AppSettings().withBibleEverywhere(
                BibleSettings(
                    storageDirectory = dir.absolutePath,
                    primaryBible = "test.spb",
                    splitLongVerses = true,
                    longVerseWordCount = 25,
                ),
            ),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
        )
        val deadline = System.currentTimeMillis() + 5_000
        while (!(vm.isFullyLoaded && vm.verses.value.isNotEmpty())) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("timed out")
            Thread.yield()
        }
        vm.selectVerse(0)
    }

    @AfterTest
    fun tearDown() {
        vm.dispose()
        dir.deleteRecursively()
    }

    @Test
    fun `after a split verse's first page the next thing up is its second page`() {
        val next = vm.getNextVerses().first()

        assertEquals(1, next.verseNumber)
        assertEquals(splitIntoPages(LONG_VERSE, PAGES)[1], next.verseText)
    }

    @Test
    fun `on a split verse's last page the next thing up is the next verse`() {
        repeat(PAGES - 1) { assertTrue(vm.navigateNextVerse()) }

        assertEquals(2, vm.getNextVerses().first().verseNumber)
    }

    @Test
    fun `down steps through every page of a split verse before the next verse`() {
        val pages = splitIntoPages(LONG_VERSE, PAGES)
        assertEquals(pages[0], vm.getSelectedVerses().first().verseText)
        for (page in 1 until PAGES) {
            assertTrue(vm.navigateNextVerse())
            assertEquals(0, vm.selectedVerseIndex.value, "still verse one, now page ${page + 1}")
            assertEquals(pages[page], vm.getSelectedVerses().first().verseText)
        }

        assertTrue(vm.navigateNextVerse())
        assertEquals(1, vm.selectedVerseIndex.value)
    }

    @Test
    fun `up from a verse lands on the previous verse's last page and climbs through the rest`() {
        val pages = splitIntoPages(LONG_VERSE, PAGES)
        vm.selectVerse(1)

        assertTrue(vm.navigatePreviousVerse())
        assertEquals(0, vm.selectedVerseIndex.value)
        assertEquals(pages.last(), vm.getSelectedVerses().first().verseText)
        assertTrue(vm.navigatePreviousVerse())
        assertEquals(pages[1], vm.getSelectedVerses().first().verseText)
        assertTrue(vm.navigatePreviousVerse())
        assertEquals(pages[0], vm.getSelectedVerses().first().verseText)
    }

    @Test
    fun `the verse list marks the page on screen and every break`() {
        repeat(2) { vm.navigateNextVerse() }

        val mark = assertNotNull(vm.liveVerseSplitMark(vm.getSelectedVerses().first()))
        assertEquals(2, mark.livePage)
        assertEquals(PAGES - 1, mark.breakOffsets.size)
    }

    @Test
    fun `up on a chapter's first verse opens the previous chapter on its last verse`() {
        vm.loadChapter(0, 2)
        assertEquals(2, vm.selectedChapter.value)

        assertTrue(vm.navigatePreviousVerse())
        assertEquals(1, vm.selectedChapter.value)
        assertEquals(2, vm.selectedVerseIndex.value)
        assertEquals(3, vm.getSelectedVerses().first().verseNumber)
    }

    @Test
    fun `up on a book's first chapter opens the previous book's last chapter`() {
        vm.loadChapter(1, 1)

        assertTrue(vm.navigatePreviousVerse())
        assertEquals(0, vm.selectedBookIndex.value)
        assertEquals(2, vm.selectedChapter.value)
        assertEquals(0, vm.selectedVerseIndex.value)
    }

    @Test
    fun `up at the first verse of the Bible stays put`() {
        assertFalse(vm.navigatePreviousVerse())
        assertEquals(1, vm.selectedChapter.value)
        assertEquals(0, vm.selectedVerseIndex.value)
    }

    @Test
    fun `after a passage ending the chapter the next verse opens the next chapter`() {
        vm.selectVerse(1)
        vm.ctrlClickVerse(2)

        val next = vm.getNextVerses().first()
        assertEquals(2, next.chapter)
        assertEquals(1, next.verseNumber)
    }

    private companion object {
        val LONG_VERSE = List(60) { "word$it" }.joinToString(" ")
        const val PAGES = 3
    }
}
