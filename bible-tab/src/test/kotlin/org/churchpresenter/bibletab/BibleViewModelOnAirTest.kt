@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import kotlinx.coroutines.runBlocking
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.bible.SelectedVerse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Reading what is on air again against the stack as it is now (`versesOnAirInStackOrder`), the stack
 * being `[test, second]`: each case hands it the passage as it was on air and reads what it makes of it.
 */
class BibleViewModelOnAirTest {

    private val long1 = (1..40).joinToString(" ") { "alpha$it" }
    private val long2 = (1..40).joinToString(" ") { "omega$it" }

    private fun content(title: String, one: String, two: String, three: String) = SpbFixture.buildContent(
        title = title,
        books = listOf(SpbFixture.Book(1, "Genesis", 2)),
        verses = listOf(
            SpbFixture.Verse(1, 1, 1, one),
            SpbFixture.Verse(1, 1, 2, two),
            SpbFixture.Verse(1, 1, 3, three),
        ),
    )

    private val test = content("Test", "test one", "test two", "test three")
    private val second = content("Second", "second one", "second two", "second three")
    private val longTest = content("Test", long1, "test two", "test three")
    private val longSecond = content("Second", long2, "second two", "second three")

    private fun verse(file: String, text: String, number: Int = 1, range: String = "", id: Int = 1) = SelectedVerse(
        translationFileName = file,
        bookName = "Genesis",
        chapter = 1,
        verseNumber = number,
        verseText = text,
        verseRange = range,
        bookId = id,
    )

    private fun BibleViewModel.read(onAir: List<SelectedVerse>) = runBlocking { versesOnAirInStackOrder(onAir) }

    @Test
    fun `the passage on air in the other order is read out in the stack's order`() =
        bibleTab(content = test, secondContent = second) { vm, _ ->
            val read = vm.read(listOf(verse(SECOND_MODULE, "second one"), verse("test.spb", "test one")))

            assertEquals(listOf("test.spb", SECOND_MODULE), read.map { it.translationFileName })
            assertEquals(listOf("test one", "second one"), read.map { it.verseText })
            assertEquals(listOf("Genesis", "Genesis"), read.map { it.bookName })
            assertEquals(listOf(1, 1), read.map { it.chapter })
        }

    @Test
    fun `a range is read out whole in each Bible, whether it is run or a list`() =
        bibleTab(content = test, secondContent = second) { vm, _ ->
            val run = vm.read(listOf(verse(SECOND_MODULE, "second one second two", range = "1-2", id = 1)))
            assertEquals(listOf("test one test two", "second one second two"), run.map { it.verseText })
            assertEquals(listOf("1-2", "1-2"), run.map { it.verseRange })

            val list = vm.read(listOf(verse(SECOND_MODULE, "second one second three", range = "1,3", id = 1)))
            assertEquals(listOf("test one test three", "second one second three"), list.map { it.verseText })
            assertEquals(listOf("1,3", "1,3"), list.map { it.verseRange })
        }

    @Test
    fun `nothing to go on gives nothing`() = bibleTab(content = test, secondContent = second) { vm, _ ->
        assertTrue(vm.read(emptyList()).isEmpty(), "nothing is on air")
        assertTrue(
            vm.read(listOf(verse("gone.spb", "x"))).isEmpty(),
            "the Bible it came from has left the stack",
        )
        assertTrue(
            vm.read(listOf(verse("test.spb", "test one", id = 0))).isEmpty(),
            "a verse relayed with no book id cannot be found again",
        )
    }

    @Test
    fun `the first Bible carries its own id for the book and the others the shared code`() =
        bibleTab(content = test, secondContent = second) { vm, _ ->
            val read = vm.read(listOf(verse("test.spb", "test one")))

            assertEquals(1, read[0].bookId)
            assertEquals(1, read[1].bookId)
        }

    @Test
    fun `a long verse stays on the page it was on`() = bibleTab(
        content = longTest,
        secondContent = longSecond,
        settings = {
            it.withBibleEverywhere(it.bibleSettings.copy(splitLongVerses = true, longVerseWordCount = 10))
        },
    ) { vm, _ ->
        val pages = versePageCount(long2, 10)
        val onSecondPage = splitIntoPages(long2, pages)[1]
        val firstPage = vm.read(listOf(verse(SECOND_MODULE, splitIntoPages(long2, pages)[0])))
        assertEquals(splitIntoPages(long1, pages)[0], firstPage.first().verseText, "the first page stays the first")

        val read = vm.read(
            listOf(verse(SECOND_MODULE, onSecondPage), verse("test.spb", splitIntoPages(long1, pages)[1])),
        )

        assertEquals(splitIntoPages(long1, pages)[1], read.first().verseText, "page two, in the Bible now first")
        assertEquals(onSecondPage, read[1].verseText)
    }

    @Test
    fun `a page that matches nothing on air any more goes back to the first`() = bibleTab(
        content = longTest,
        secondContent = longSecond,
        settings = {
            it.withBibleEverywhere(it.bibleSettings.copy(splitLongVerses = true, longVerseWordCount = 10))
        },
    ) { vm, _ ->
        val pages = versePageCount(long1, 10)

        val read = vm.read(listOf(verse(SECOND_MODULE, "words that are on no page")))

        assertEquals(splitIntoPages(long1, pages)[0], read.first().verseText)
    }

    @Test
    fun `with no splitting a long verse is read out whole`() =
        bibleTab(content = longTest, secondContent = longSecond) { vm, _ ->
            val read = vm.read(listOf(verse(SECOND_MODULE, long2)))

            assertEquals(listOf(long1, long2), read.map { it.verseText })
        }
}
