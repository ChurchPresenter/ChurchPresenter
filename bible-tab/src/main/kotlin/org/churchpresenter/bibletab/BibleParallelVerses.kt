package org.churchpresenter.bibletab

import org.churchpresenter.bible.Bible
import org.churchpresenter.bible.getCodeIds
import org.churchpresenter.bible.getPassageByCodeIds
import org.churchpresenter.core.models.bible.SelectedVerse

/**
 * The codes of the verses [verseNumbers] that [source] prints in [bookId] [chapter], in order: every
 * code of a verse stored as several rows. A verse [source] has no row for is named by its own
 * numbers, so a Bible without it still finds the verse those numbers name.
 */
internal fun codeIdsOf(source: Bible?, bookId: Int, chapter: Int, verseNumbers: List<Int>): List<String> =
    verseNumbers.flatMap { verse ->
        source?.getCodeIds(bookId, chapter, verse).orEmpty()
            .ifEmpty { listOf("B%03dC%03dV%03d".format(bookId, chapter, verse)) }
    }

/**
 * [translation]'s own passage for [codeIds], the codes of what is selected in another translation:
 * its text, chapter, first verse and range in its own numbering. Null when it holds none of them.
 *
 * [SelectedVerse.bookId] is the book's number, which every module shares.
 */
internal fun parallelVerse(translation: BibleViewModel.LoadedTranslation, codeIds: List<String>): SelectedVerse? {
    val bible = translation.bible
    if (bible.getVerseCount() == 0) return null
    val passage = bible.getPassageByCodeIds(codeIds) ?: return null
    return SelectedVerse(
        translationFileName = translation.fileName,
        bibleAbbreviation = bible.getBibleAbbreviation(),
        bibleName = bible.getBibleTitle(),
        bookName = passage.bookName,
        chapter = passage.displayChapter,
        verseNumber = passage.displayVerse,
        verseText = passage.verseText,
        verseRange = passage.verseRange,
        bookId = passage.book,
    )
}

/** Every translation after the first, each in its own passage for [codeIds]; see [parallelVerse]. */
internal fun BibleViewModel.parallelVerses(codeIds: List<String>): List<SelectedVerse> =
    _loadedTranslations.value.drop(1).mapNotNull { parallelVerse(it, codeIds) }

/**
 * Every translation after the first, its passage for [codes] with each verse led by its number. A
 * translation that prints several selected verses as one verse, as a split verse is, has nothing to
 * tell apart and keeps its single passage as it is.
 */
internal fun BibleViewModel.numberedParallelVerses(
    bookId: Int,
    verseNumbers: List<Int>,
    codes: List<String>,
): List<SelectedVerse> = _loadedTranslations.value.drop(1).mapNotNull { translation ->
    val whole = parallelVerse(translation, codes) ?: return@mapNotNull null
    val found = verseNumbers.mapNotNull { number ->
        val codeIds = codeIdsOf(_primaryBible.value, bookId, _selectedChapter.value, listOf(number))
        translation.bible.getPassageByCodeIds(codeIds)?.let { number to it }
    }
    val printed = found.distinctBy { (_, passage) -> passage.displayChapter to passage.displayVerse }
    if (found.size > 1 && printed.size == 1) {
        whole
    } else {
        whole.copy(
            verseText = printed.joinToString(" ") { (number, passage) -> numberedVerse(number, passage.verseText) },
        )
    }
}
