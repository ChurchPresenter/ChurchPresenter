@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.bible.SelectedVerse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A swap of the stack with a verse on air: the verse is put up again in the new order of Bibles.
 *
 * The selection effect does that for a plain single-verse selection. Three other cases have no way
 * to -- Split Browse, where the browse selection is not what is on air; a multi-verse selection that
 * is live, which that effect leaves alone; and a hold, which keeps whatever is chosen off the
 * outputs -- so the tab reads what is on air and sends it again. The Swap button is the stack change
 * driven here: it ends where the macro and remote actions end, at the settings.
 */
class BibleTabStackChangeOnAirTest {

    private val second = SpbFixture.buildContent(
        title = "Second Bible",
        books = listOf(
            SpbFixture.Book(1, "Genesis", 2),
            SpbFixture.Book(19, "Psalms", 23),
            SpbFixture.Book(43, "John", 3),
        ),
        verses = listOf(
            SpbFixture.Verse(1, 1, 1, "At the first God made the heaven and the earth."),
            SpbFixture.Verse(1, 1, 2, "And the earth was waste and without form."),
            SpbFixture.Verse(1, 1, 3, "And God said, Let there be light, and there was light."),
            SpbFixture.Verse(43, 3, 16, "For God had such love for the world."),
        ),
    )

    private fun verse(file: String, text: String, number: Int = 1, range: String = "", id: Int = 1) = SelectedVerse(
        translationFileName = file,
        bibleName = file,
        bookName = "Genesis",
        chapter = 1,
        verseNumber = number,
        verseText = text,
        verseRange = range,
        bookId = id,
    )

    private val first1 = "In the beginning God created the heaven and the earth."
    private val second1 = "At the first God made the heaven and the earth."

    /** Genesis 1:1 as it is on air with the stack `[test, second]`. */
    private val onAir = listOf(verse("test.spb", first1), verse(SECOND_MODULE, second1))

    @Test
    fun `in Split Browse a swap puts the verse on air again in the new order`() {
        val output = FakeBibleOutput()
        bibleTab(
            secondContent = second,
            settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = true)) },
            presenter = output,
            isPresenting = true,
        ) { _, reports ->
            output.setDisplayedVerses(onAir)
            waitForIdle()

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            val sent = requireNotNull(reports.live) { "the verse on air was not sent again" }
            assertEquals(listOf(SECOND_MODULE, "test.spb"), sent.map { it.translationFileName })
            assertEquals(listOf(second1, first1), sent.map { it.verseText })
            assertEquals(listOf(1, 1), sent.map { it.chapter })
        }
    }

    @Test
    fun `in Split Browse the verse on air is what is sent, not what the browser is on`() {
        val output = FakeBibleOutput()
        bibleTab(
            secondContent = second,
            settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = true)) },
            presenter = output,
            isPresenting = true,
        ) { vm, reports ->
            output.setDisplayedVerses(onAir)
            // The browser moves to John while Genesis 1:1 stays on air
            onNodeWithText("John").performClick()
            waitForIdle()
            assertEquals(2, vm.selectedBookIndex.value, "the browser is on John")

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            val sent = requireNotNull(reports.live)
            assertEquals(setOf("Genesis"), sent.map { it.bookName }.toSet(), "Genesis, not John")
            assertEquals(SECOND_MODULE, sent.first().translationFileName)
        }
    }

    @Test
    fun `a multi-verse selection that is live is sent again, whole, in the new order`() {
        val output = FakeBibleOutput()
        val range = listOf(
            verse("test.spb", "$first1 And the earth was without form, and void.", range = "1-2"),
            verse(SECOND_MODULE, "$second1 And the earth was waste and without form.", range = "1-2"),
        )
        bibleTab(secondContent = second, presenter = output, isPresenting = true) { vm, reports ->
            vm._multiVerseEnabled.value = true
            vm._selectedVerseIndices.addAll(listOf(0, 1))
            output.setDisplayedVerses(range)
            waitForIdle()

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            val sent = requireNotNull(reports.live)
            assertEquals(listOf(SECOND_MODULE, "test.spb"), sent.map { it.translationFileName })
            assertEquals(listOf("1-2", "1-2"), sent.map { it.verseRange })
            assertEquals(
                "$second1 And the earth was waste and without form.",
                sent.first().verseText,
                "both verses, in the Bible that is first now",
            )
        }
    }

    @Test
    fun `under a hold the hold stays on and the held verse is redrawn in the new order`() {
        val output = FakeBibleOutput()
        bibleTab(secondContent = second, presenter = output, isPresenting = true) { _, _ ->
            output.setBibleHold(true)
            output.setDisplayedVerses(onAir)
            waitForIdle()

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertTrue(output.bibleHold.value, "the hold is still on")
            assertEquals(
                listOf(SECOND_MODULE, "test.spb"),
                output.displayedVerses.value.map { it.translationFileName },
                "the held verse is drawn in the new order",
            )
            assertEquals(listOf(second1, first1), output.displayedVerses.value.map { it.verseText })
        }
    }

    @Test
    fun `swapping back puts the verse on air in the first order again`() {
        val output = FakeBibleOutput()
        bibleTab(
            secondContent = second,
            settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = true)) },
            presenter = output,
            isPresenting = true,
        ) { _, reports ->
            output.setDisplayedVerses(onAir)
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()
            // What the output shows now is what was sent
            output.setDisplayedVerses(requireNotNull(reports.live))

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertEquals(listOf("test.spb", SECOND_MODULE), requireNotNull(reports.live).map { it.translationFileName })
        }
    }

    @Test
    fun `with nothing on air a swap sends nothing`() {
        val output = FakeBibleOutput()
        bibleTab(
            secondContent = second,
            settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = true)) },
            presenter = output,
            isPresenting = true,
        ) { _, reports ->
            val before = reports.selectedVerses.size

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertEquals(before, reports.selectedVerses.size)
        }
    }

    @Test
    fun `when the Bible is not what is presenting a swap sends nothing`() {
        val output = FakeBibleOutput()
        bibleTab(
            secondContent = second,
            settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = true)) },
            presenter = output,
            isPresenting = false,
        ) { _, reports ->
            output.setDisplayedVerses(onAir)
            val before = reports.selectedVerses.size

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertEquals(before, reports.selectedVerses.size, "something else is on air")
        }
    }
}
