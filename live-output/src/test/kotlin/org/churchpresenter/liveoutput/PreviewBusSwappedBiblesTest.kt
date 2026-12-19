package org.churchpresenter.liveoutput

import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * With preview mode on, the same passage sent again after the stack of Bibles changed order is the
 * passage on air and goes straight there; any other passage is cued. The Bibles are told apart by
 * file: after a swap the first verse is another Bible's, with its book in another language, so
 * comparing the first verses by name called the same passage another one and left the output where
 * it was.
 */
class PreviewBusSwappedBiblesTest {

    private val program = PresenterManager(showPresenterWindowInitially = false)
    private val bus = program.previewBus
    private val preview = bus.manager

    private fun kjv(book: String = "Genesis", chapter: Int = 1, number: Int = 1, id: Int = 1) = SelectedVerse(
        translationFileName = "kjv.spb",
        bookName = book,
        chapter = chapter,
        verseNumber = number,
        verseText = "kjv $book $chapter:$number",
        bookId = id,
    )

    private fun rst(book: String = "Бытие", chapter: Int = 1, number: Int = 1, id: Int = 1) = SelectedVerse(
        translationFileName = "rst.spb",
        bookName = book,
        chapter = chapter,
        verseNumber = number,
        verseText = "rst $book $chapter:$number",
        bookId = id,
    )

    private fun onAir(vararg verses: SelectedVerse) {
        bus.forVerses(verses.toList()).setSelectedVerses(verses.toList())
        bus.present(Presenting.BIBLE)
    }

    /** What the Bible tab does with a selection: the verses go where [PreviewBus.forVerses] says, then the go-live. */
    private fun send(vararg verses: SelectedVerse) {
        bus.forVerses(verses.toList()).setSelectedVerses(verses.toList())
        bus.present(Presenting.BIBLE)
    }

    @Test
    fun `the passage on air in the other order of Bibles goes straight to air`() {
        onAir(kjv(), rst())
        bus.setEnabled(true)

        send(rst(), kjv())

        assertEquals(listOf(rst(), kjv()), program.selectedVerses.value)
        assertFalse(bus.anythingCued)
        assertTrue(preview.selectedVerses.value.isEmpty(), "nothing is waiting in Preview")
    }

    @Test
    fun `swapped back it goes straight to air again`() {
        onAir(kjv(), rst())
        bus.setEnabled(true)
        send(rst(), kjv())

        send(kjv(), rst())

        assertEquals(listOf(kjv(), rst()), program.selectedVerses.value)
        assertFalse(bus.anythingCued)
    }

    @Test
    fun `another chapter in the other order is cued, and the passage on air stays up`() {
        onAir(kjv(), rst())
        bus.setEnabled(true)

        send(rst(chapter = 2), kjv(chapter = 2))

        assertTrue(bus.isCued(Presenting.BIBLE))
        assertEquals(listOf(kjv(), rst()), program.selectedVerses.value)
    }

    @Test
    fun `another book in the other order is cued`() {
        onAir(kjv(), rst())
        bus.setEnabled(true)

        send(rst(book = "Исход", id = 2), kjv(book = "Exodus", id = 2))

        assertTrue(bus.isCued(Presenting.BIBLE))
        assertEquals(listOf(kjv(), rst()), program.selectedVerses.value)
    }

    @Test
    fun `a Bible's verse as a parallel carries the shared code, which is still its book`() {
        onAir(kjv(id = 1), rst(id = 1))
        bus.setEnabled(true)

        // kjv is second now, so it is read out by the shared code rather than by its own id
        send(rst(id = 1), kjv(id = 101))

        assertEquals(listOf(rst(id = 1), kjv(id = 101)), program.selectedVerses.value)
        assertFalse(bus.anythingCued)
    }

    @Test
    fun `a step in the chapter on air is still a step when the stack changed order`() {
        onAir(kjv(), rst())
        bus.setEnabled(true)
        send(rst(), kjv())

        send(rst(number = 2), kjv(number = 2))

        assertEquals(listOf(rst(number = 2), kjv(number = 2)), program.selectedVerses.value)
        assertFalse(bus.anythingCued)
    }

    @Test
    fun `verses with no file name keep the rule of comparing the first verse by name`() {
        fun plain(book: String, chapter: Int = 1) =
            SelectedVerse(bookName = book, chapter = chapter, verseNumber = 1, verseText = "$book $chapter:1")
        onAir(plain("John", 3))
        bus.setEnabled(true)

        send(plain("John", 3))
        assertFalse(bus.anythingCued, "the same chapter by name goes straight out")

        send(plain("Иоанна", 3))
        assertTrue(bus.isCued(Presenting.BIBLE), "another name is another passage, as before")
    }

    @Test
    fun `off, the passage goes to air whatever the order`() {
        onAir(kjv(), rst())

        send(rst(chapter = 5), kjv(chapter = 5))

        assertEquals(listOf(rst(chapter = 5), kjv(chapter = 5)), program.selectedVerses.value)
        assertFalse(bus.anythingCued)
    }
}
