package org.churchpresenter.bibletab

import kotlinx.coroutines.flow.first
import org.churchpresenter.bible.Bible
import org.churchpresenter.core.models.bible.SelectedVerse

/**
 * What is currently selected, resolved into the verses that go on screen — including the
 * look-ahead list the stage monitor shows next.
 */

fun BibleViewModel.getSelectedVerses(): List<SelectedVerse> {
    return selectedVersesUnsplit().versePage(currentVersePage(), splitLongVersesEnabled, longVerseWordCount)
}

/** The selection as the modules hold it, before a long verse is broken into pages. */
internal fun BibleViewModel.selectedVersesUnsplit(): List<SelectedVerse> {
    if (_verses.value.isEmpty()) return emptyList()

    val bookId = currentBookId()
    return if (_multiVerseEnabled.value && _selectedVerseIndices.isNotEmpty()) {
        multiVerseSelection(bookId)
    } else {
        singleVerseSelection(bookId)
    }
}

/**
 * Ctrl/Shift-selected verses, joined into one primary entry plus one per parallel translation, each
 * parallel one in its own chapter and range.
 */
private fun BibleViewModel.multiVerseSelection(bookId: Int): List<SelectedVerse> {
    val sortedIndices = _selectedVerseIndices.sorted()
    val verseNumbers = sortedIndices.mapNotNull { idx -> _verses.value.getOrNull(idx)?.let(::verseNumberOf) }
    val codes = codeIdsOf(_primaryBible.value, bookId, _selectedChapter.value, verseNumbers)
    // Each verse leads with its number once there is more than one to tell apart.
    val numbered = sortedIndices.size > 1
    val parallel = if (numbered) numberedParallelVerses(bookId, verseNumbers, codes) else parallelVerses(codes)
    return listOfNotNull(primaryPassage(sortedIndices, bookId, numbered)) + parallel
}

/** The primary translation's verses at [indices] joined into one passage; null when none has any text. */
internal fun BibleViewModel.primaryPassage(indices: List<Int>, bookId: Int, numbered: Boolean = false): SelectedVerse? {
    val lines = indices.mapNotNull { _verses.value.getOrNull(it) }.filter { verseNumberOf(it) != null }
    val verseNumbers = lines.mapNotNull(::verseNumberOf)
    val texts = lines.mapNotNull { line ->
        verseTextOf(line).takeIf { it.isNotEmpty() }?.let { text ->
            if (numbered) numberedVerse(verseNumberOf(line) ?: 0, text) else text
        }
    }
    if (texts.isEmpty()) return null
    return SelectedVerse(
        translationFileName = _loadedTranslations.value.firstOrNull()?.fileName.orEmpty(),
        bibleAbbreviation = _primaryBible.value?.getBibleAbbreviation() ?: "",
        bibleName = _primaryBible.value?.getBibleTitle() ?: "",
        bookName = _primaryBible.value?.getBookName(bookId) ?: "",
        chapter = _selectedChapter.value,
        verseNumber = verseNumbers.first(),
        verseText = texts.joinToString(" "),
        verseRange = formatVerseRange(verseNumbers),
        bookId = bookId,
    )
}

/** The single selected verse, with the same verse from every other loaded translation. */
private fun BibleViewModel.singleVerseSelection(bookId: Int): List<SelectedVerse> {
    val verseList = mutableListOf<SelectedVerse>()

    val safeIndex = _selectedVerseIndex.value.coerceIn(0, _verses.value.size - 1)

    if (safeIndex != _selectedVerseIndex.value) {
        _selectedVerseIndex.value = safeIndex
    }

    val verse = _verses.value[safeIndex]
    val verseNumber = verseNumberOf(verse) ?: 1

    val primaryVerseText = verseTextOf(verse)
    val primaryBookName = _primaryBible.value?.getBookName(bookId) ?: ""
    if (primaryVerseText.isNotEmpty()) {
        verseList.add(
            SelectedVerse(
                translationFileName = _loadedTranslations.value.firstOrNull()?.fileName.orEmpty(),
                bibleAbbreviation = _primaryBible.value?.getBibleAbbreviation() ?: "",
                bibleName = _primaryBible.value?.getBibleTitle() ?: "",
                bookName = primaryBookName,
                chapter = _selectedChapter.value,
                verseNumber = verseNumber,
                verseText = primaryVerseText,
                bookId = bookId,
            ),
        )
    }

    verseList += parallelVerses(codeIdsOf(_primaryBible.value, bookId, _selectedChapter.value, listOf(verseNumber)))
    return verseList
}

internal fun BibleViewModel.getNextVerses(): List<SelectedVerse> {
    if (_verses.value.isEmpty()) return emptyList()

    // The next page of the live verse is what comes next, before the next verse does.
    nextPageOfLiveVerse()?.let { return it }

    val referenceIndex = if (_multiVerseEnabled.value && _selectedVerseIndices.isNotEmpty()) {
        _selectedVerseIndices.max()
    } else {
        _selectedVerseIndex.value.coerceIn(0, _verses.value.size - 1)
    }

    val bookId = currentBookId()

    val next = if (referenceIndex < _verses.value.size - 1) {
        val verse = _verses.value[referenceIndex + 1]
        verseNumberOf(verse)?.let { verseNumber ->
            buildNextVerseList(bookId, _selectedChapter.value, verseNumber, verseTextOf(verse))
        }.orEmpty()
    } else {
        firstVersesOfNextChapter()
    }
    // The verse after this one is looked ahead to at its own first page, for the same reason.
    return next.versePage(VERSE_PAGE_FIRST, splitLongVersesEnabled, longVerseWordCount)
}

/** The next page of the verse on screen, when it is split and its last page is not what is showing. */
private fun BibleViewModel.nextPageOfLiveVerse(): List<SelectedVerse>? {
    if (!splitLongVersesEnabled) return null
    val current = selectedVersesUnsplit()
    val pages = current.firstOrNull()?.let { versePageCount(it.verseText, longVerseWordCount) } ?: return null
    val next = currentVersePage() + 1
    return if (next < pages) current.versePage(next, enabled = true, wordThreshold = longVerseWordCount) else null
}

private fun BibleViewModel.firstVersesOfNextChapter(): List<SelectedVerse> {
    val bible = _primaryBible.value ?: return emptyList()
    val (nextBookIndex, nextChapter) = nextChapterPosition(bible) ?: return emptyList()
    val nextBookId = bible.getBookId(nextBookIndex)
    val firstVerse = bible.getChapter(nextBookId, nextChapter).verses.firstOrNull() ?: return emptyList()
    val verseNumber = verseNumberOf(firstVerse) ?: return emptyList()
    return buildNextVerseList(nextBookId, nextChapter, verseNumber, verseTextOf(firstVerse))
}

private fun BibleViewModel.nextChapterPosition(bible: Bible): Pair<Int, Int>? {
    val bookIndex = _selectedBookIndex.value
    val chapter = _selectedChapter.value + 1
    if (chapter <= bible.getChapterCount(bookIndex)) return bookIndex to chapter
    return (bookIndex + 1).takeIf { it < _books.value.size }?.let { it to 1 }
}

internal fun BibleViewModel.buildNextVerseList(
    bookId: Int,
    chapter: Int,
    verseNumber: Int,
    verseText: String,
): List<SelectedVerse> {
    val verseList = mutableListOf<SelectedVerse>()
    if (verseText.isNotEmpty()) {
        verseList.add(
            SelectedVerse(
                translationFileName = _loadedTranslations.value.firstOrNull()?.fileName.orEmpty(),
                bibleAbbreviation = _primaryBible.value?.getBibleAbbreviation() ?: "",
                bibleName = _primaryBible.value?.getBibleTitle() ?: "",
                bookName = _primaryBible.value?.getBookName(bookId) ?: "",
                chapter = chapter,
                verseNumber = verseNumber,
                verseText = verseText,
            ),
        )
    }
    // The look-ahead never carried a book id for the other translations; it still does not.
    verseList += parallelVerses(codeIdsOf(_primaryBible.value, bookId, chapter, listOf(verseNumber)))
        .map { it.copy(bookId = 0) }
    return verseList
}
