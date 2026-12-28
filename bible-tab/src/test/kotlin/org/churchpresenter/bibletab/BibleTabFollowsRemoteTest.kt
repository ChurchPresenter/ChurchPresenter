@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The open tab moving to a verse a phone put on screen: it follows, and touches nothing that is live. */
class BibleTabFollowsRemoteTest {

    private val john = 2

    @Test
    fun `the tab goes to the verse without sending it or holding the output`() {
        val output = FakeBibleOutput()
        bibleTab(presenter = output, isPresenting = true) { vm, reports ->
            waitForIdle()
            val sent = reports.selectedVerses.size

            runOnIdle { vm.followRemoteVerse(john, chapter = 3, verseNumber = 16, verseRange = "", page = 0) }
            waitForIdle()

            assertEquals(john, vm.selectedBookIndex.value)
            assertEquals(3, vm.selectedChapter.value)
            assertEquals(16, vm.getSelectedVerses().single().verseNumber)
            assertEquals(sent, reports.selectedVerses.size, "the phone's text must stay on screen")
            assertFalse(output.bibleHold.value, "a phone's verse is not the operator browsing away")
        }
    }

    @Test
    fun `what the operator picks next is sent as usual`() = bibleTab(isPresenting = true) { vm, reports ->
        waitForIdle()
        runOnIdle { vm.followRemoteVerse(0, chapter = 1, verseNumber = 2, verseRange = "", page = 0) }
        waitForIdle()
        val sent = reports.selectedVerses.size

        runOnIdle { vm.selectVerse(2) }
        waitForIdle()

        assertTrue(reports.selectedVerses.size > sent)
        assertEquals(3, reports.selectedVerses.last().first().verseNumber)
    }

    @Test
    fun `leaving the chapter after following a verse in it still holds the output`() {
        val output = FakeBibleOutput()
        bibleTab(presenter = output, isPresenting = true) { vm, _ ->
            waitForIdle()
            runOnIdle { vm.followRemoteVerse(0, chapter = 1, verseNumber = 2, verseRange = "", page = 0) }
            waitForIdle()

            runOnIdle { vm.selectBook(john) }
            waitForIdle()

            assertTrue(output.bibleHold.value)
        }
    }

    @Test
    fun `a range is selected as one`() = bibleTab(isPresenting = true) { vm, _ ->
        waitForIdle()
        runOnIdle { vm.followRemoteVerse(0, chapter = 1, verseNumber = 1, verseRange = "1-2", page = 0) }
        waitForIdle()

        assertEquals(listOf(1, 2), vm.getSelectedVerseNumbers())
    }

    @Test
    fun `the tab is on the page the phone showed`() = bibleTab(
        content = SpbFixture.buildContent(
            title = "Split Bible",
            books = listOf(SpbFixture.Book(17, "Esther", 1)),
            verses = listOf(
                SpbFixture.Verse(17, 1, 1, "Short"),
                SpbFixture.Verse(17, 1, 2, (1..80).joinToString(" ") { "word$it" }),
            ),
        ),
        settings = { app: AppSettings -> app.withBibleEverywhere(app.bibleSettings.copy(splitLongVerses = true)) },
        isPresenting = true,
    ) { vm, _ ->
        waitForIdle()
        runOnIdle { vm.followRemoteVerse(0, chapter = 1, verseNumber = 2, verseRange = "", page = 1) }
        waitForIdle()

        assertTrue(vm.getSelectedVerses().single().verseText.endsWith("word80"))
    }

    @Test
    fun `phones are told the words a page, or nothing to split by`() {
        val split = BibleSettings(splitLongVerses = true, longVerseWordCount = 30)
        assertEquals(30, split.wordsPerVersePage())
        assertEquals(LONG_VERSE_WORDS_MIN, split.copy(longVerseWordCount = 1).wordsPerVersePage())
        assertEquals(LONG_VERSE_WORDS_MAX, split.copy(longVerseWordCount = 500).wordsPerVersePage())
        assertEquals(0, split.copy(splitLongVerses = false).wordsPerVersePage())
    }
}
