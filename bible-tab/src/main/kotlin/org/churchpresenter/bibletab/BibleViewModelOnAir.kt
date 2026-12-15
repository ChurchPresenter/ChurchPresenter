package org.churchpresenter.bibletab

import org.churchpresenter.bible.Bible
import org.churchpresenter.bible.getCodeIds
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
    val passage = _loadedTranslations.value.mapIndexedNotNull { place, translation ->
        val verse = parallelVerse(translation, codes) ?: return@mapIndexedNotNull null
        // The first Bible carries its own id for the book, the others the shared code, as when picked
        if (place == 0) verse.copy(bookId = translation.bible.getBookIdByName(verse.bookName) ?: verse.bookId)
        else verse
    }
    return passage.versePage(pageOnAir(passage, anchor), splitLongVersesEnabled, longVerseWordCount)
}

/**
 * The codes of every verse [anchor] shows, read in the Bible it came from; none when that Bible has
 * left. A range that runs into the next chapter (`18-13:1` under chapter 12) is read in both.
 */
private fun BibleViewModel.codesOnAir(anchor: SelectedVerse): List<String> {
    val source = _loadedTranslations.value.firstOrNull { it.fileName == anchor.translationFileName }?.bible
        ?: return emptyList()
    return versesOnAir(source, anchor).flatMap { (chapter, verse) ->
        source.getCodeIds(anchor.bookId, chapter, verse)
    }
}

/** A range that runs into a later chapter: `18-13:1` is verse 18 through chapter 13 verse 1. */
private val INTO_LATER_CHAPTER = Regex("""(\d+)-(\d+):(\d+)""")

/** The (chapter, verse) places [anchor] shows in [source]: its range, or its one verse. */
private fun BibleViewModel.versesOnAir(source: Bible, anchor: SelectedVerse): List<Pair<Int, Int>> {
    val later = INTO_LATER_CHAPTER.matchEntire(anchor.verseRange)
        ?: return parseVerseNumbers(anchor.verseRange).ifEmpty { listOf(anchor.verseNumber) }
            .map { anchor.chapter to it }
    val (start, endChapter, endVerse) = later.groupValues.drop(1).map(String::toInt)
    return (anchor.chapter..endChapter).flatMap { chapter ->
        val from = if (chapter == anchor.chapter) start else 1
        val to = if (chapter == endChapter) endVerse else source.getVerseCountForChapter(anchor.bookId, chapter)
        (from..to).map { chapter to it }
    }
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
