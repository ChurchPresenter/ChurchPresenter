package org.churchpresenter.app.churchpresenter

import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.schedule.PassageBook
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class PassageBooksTest {

    @Test
    fun `with no Bible loaded there are no books to pick from`() {
        assertEquals(emptyList(), passageBooks(null))
    }

    @Test
    fun `a loaded Bible's books come by its own names, with each chapter's verse count`() {
        val dir = createTempDirectory("passage-books").toFile()
        try {
            val content = SpbFixture.buildContent(
                title = "Test",
                books = listOf(SpbFixture.Book(19, "Psalms", 2), SpbFixture.Book(43, "John", 1)),
                verses = listOf(
                    SpbFixture.Verse(19, 1, 1, "Blessed"),
                    SpbFixture.Verse(19, 1, 2, "But his delight"),
                    SpbFixture.Verse(19, 2, 1, "Why do the heathen rage"),
                    SpbFixture.Verse(43, 1, 1, "In the beginning"),
                ),
            )
            val bible = SpbFixture.loadedBible(dir, content)
            assertEquals(
                listOf(PassageBook("Psalms", listOf(2, 1)), PassageBook("John", listOf(1))),
                passageBooks(bible),
            )
        } finally {
            dir.deleteRecursively()
        }
    }
}
