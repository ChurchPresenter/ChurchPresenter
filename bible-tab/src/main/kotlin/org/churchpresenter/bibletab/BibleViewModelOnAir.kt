package org.churchpresenter.bibletab

import org.churchpresenter.core.models.bible.SelectedVerse

/**
 * The verses [onAir] puts up, read again against the translations as they are stacked now.
 *
 * A change to the stack -- a swap, a cycle, an order set from a macro or a remote -- reorders the
 * Bibles a passage is drawn in, and what is on air has to follow without the operator picking the
 * passage again. It cannot be read back from the browse selection: in Split Browse that is a chapter
 * being looked at, not the verse on air, and a multi-verse selection that is live was joined into
 * the verses on air when it was sent. So it is read from [onAir] itself: the book, chapter and verse
 * or range of the Bible that was first, taken to the code reference every module shares, and read
 * out of each translation in the new order.
 *
 * Empty when there is nothing to go on -- [onAir] is empty, its first Bible has left the stack, or
 * its book carries no id (a verse relayed from another instance) -- and the caller then leaves what
 * is on air as it is.
 */
internal suspend fun BibleViewModel.versesOnAirInStackOrder(onAir: List<SelectedVerse>): List<SelectedVerse> {
    awaitFullyLoaded()
    val anchor = onAir.firstOrNull() ?: return emptyList()
    val codes = codesOnAir(anchor)
    if (codes.isEmpty()) return emptyList()
    val numbers = parseVerseNumbers(anchor.verseRange).ifEmpty { listOf(anchor.verseNumber) }
    val range = if (numbers.size > 1) formatVerseRange(numbers) else ""
    val passage = _loadedTranslations.value.mapIndexedNotNull { place, translation ->
        val found = codes.mapNotNull { (book, chapter, verse) ->
            translation.bible.getVerseDetailsByCode(book, chapter, verse)
        }
        val first = found.firstOrNull() ?: return@mapIndexedNotNull null
        SelectedVerse(
            translationFileName = translation.fileName,
            bibleAbbreviation = translation.bible.getBibleAbbreviation(),
            bibleName = translation.bible.getBibleTitle(),
            bookName = first.bookName,
            chapter = first.displayChapter,
            verseNumber = first.displayVerse,
            verseText = found.joinToString(" ") { it.verseText },
            verseRange = range,
            // The first Bible carries its own id for the book, the others the shared code, as when picked
            bookId = if (place == 0) translation.bible.getBookIdByName(first.bookName) ?: codes.first().first
            else codes.first().first,
        )
    }
    return passage.versePage(pageOnAir(passage, anchor), splitLongVersesEnabled, longVerseWordCount)
}

/** The code reference of each verse [anchor] shows, read in the Bible it came from; none when that Bible has left. */
private fun BibleViewModel.codesOnAir(anchor: SelectedVerse): List<Triple<Int, Int, Int>> {
    val source = _loadedTranslations.value.firstOrNull { it.fileName == anchor.translationFileName }?.bible
    val numbers = parseVerseNumbers(anchor.verseRange).ifEmpty { listOf(anchor.verseNumber) }
    return numbers.mapNotNull { source?.getCodeReference(anchor.bookId, anchor.chapter, it) }
}

/**
 * The page of a long verse that was showing, so a split verse stays on its page across the change.
 * Found by drawing the passage with [anchor]'s Bible first, as it was, and matching its text.
 */
private fun BibleViewModel.pageOnAir(passage: List<SelectedVerse>, anchor: SelectedVerse): Int {
    if (!splitLongVersesEnabled) return VERSE_PAGE_FIRST
    val own = passage.firstOrNull { it.translationFileName == anchor.translationFileName } ?: return VERSE_PAGE_FIRST
    val asWas = listOf(own) + passage.filter { it !== own }
    val pages = versePageCount(own.verseText, longVerseWordCount)
    return (0 until pages).firstOrNull { page ->
        asWas.versePage(page, enabled = true, wordThreshold = longVerseWordCount).first().verseText == anchor.verseText
    } ?: VERSE_PAGE_FIRST
}

/** Publishes the selection again because the stack changed, and says so: see [BibleViewModel.stackChangeToken]. */
internal fun BibleViewModel.bumpSelectionForStackChange() {
    _verseSelectionToken.value++
    stackChangeToken = _verseSelectionToken.value
}
