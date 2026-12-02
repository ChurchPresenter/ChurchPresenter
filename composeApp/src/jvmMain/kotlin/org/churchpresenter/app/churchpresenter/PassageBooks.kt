package org.churchpresenter.app.churchpresenter

import org.churchpresenter.bible.Bible
import org.churchpresenter.schedule.PassageBook

/** [bible]'s books, by their names there, with each chapter's verse count; empty with none loaded. */
internal fun passageBooks(bible: Bible?): List<PassageBook> =
    bible?.getBooks()?.mapIndexed { i, name ->
        val id = bible.getBookId(i)
        PassageBook(name, (1..bible.getChapterCount(i)).map { chapter -> bible.getVerseCountForChapter(id, chapter) })
    }.orEmpty()
