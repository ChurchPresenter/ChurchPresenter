package org.churchpresenter.bibletab

import kotlinx.coroutines.sync.withLock
import org.churchpresenter.bible.Bible
import org.churchpresenter.bible.BibleSearch
import org.churchpresenter.bibleedits.BibleEditsStore
import org.churchpresenter.bibleedits.applySavedEdits
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.SEARCH_ALL_TRANSLATIONS
import org.churchpresenter.sharedui.utils.bibleFilesIn
import java.io.File

/**
 * Searching in a translation other than the primary, or in all of them (Settings'
 * `searchTranslationFile`), and listing what it finds as the primary's verses.
 */

/** What a search looks in: the chosen translation while Search in is on, otherwise the primary alone (""). */
internal fun BibleSettings.searchTarget(): String = if (searchInEnabled) searchTranslationFile else ""

/**
 * The modules a search looks in for [choice] (`BibleSettings.searchTranslationFile`): the primary
 * alone for a blank one, every installed translation with the primary first for
 * [SEARCH_ALL_TRANSLATIONS], otherwise the one named, or the primary when it cannot be read.
 * Reads files, so call it off the event thread.
 */
internal suspend fun BibleViewModel.searchBiblesFor(choice: String, primary: Bible): List<Bible> = when (choice) {
    "" -> listOf(primary)
    SEARCH_ALL_TRANSLATIONS -> {
        val others = bibleFilesIn(appSettings.bibleSettings.storageDirectory).mapNotNull { searchBibleFor(it) }
        listOf(primary) + others.filter { it !== primary }
    }
    else -> listOf(searchBibleFor(choice) ?: primary)
}

/**
 * The module [fileName] names: one of the stack's if it is there, otherwise read off disk once and
 * kept in [BibleViewModel.searchOnlyTranslations]. Null for a file that is gone or holds no verses.
 */
private suspend fun BibleViewModel.searchBibleFor(fileName: String): Bible? {
    _loadedTranslations.value.firstOrNull { it.fileName == fileName }?.let { return it.bible }
    return searchOnlyTranslationLock.withLock {
        searchOnlyTranslations[fileName] ?: readSearchOnlyTranslation(fileName)
    }
}

private fun BibleViewModel.readSearchOnlyTranslation(fileName: String): Bible? {
    val directory = appSettings.bibleSettings.storageDirectory
    val file = directory.takeIf { it.isNotEmpty() }?.let { File(it, fileName) }?.takeIf { it.isFile }
        ?: return null
    val editsStore = verseEditsFolder()?.let(::BibleEditsStore)
    val bible = Bible().apply {
        loadFromSpb(file.absolutePath, _englishBookNames.value)
        editsStore?.let { applySavedEdits(it, fileName) }
    }
    if (bible.getVerseCount() == 0) return null
    searchOnlyTranslations[fileName] = bible
    return bible
}

/**
 * What each of [found] matched, as one list of [primary]'s verses in Bible order: a verse the
 * primary matched itself is listed as it always was, and a verse only another translation matched
 * is listed once, from the first translation that matched it (see [primaryResultsFor]). A search of
 * the primary alone comes back exactly as the primary found it.
 */
internal fun mergedResults(primary: Bible, found: List<Pair<Bible, List<BibleSearch>>>): List<BibleSearch> {
    val only = found.singleOrNull()
    if (only != null && only.first === primary) return only.second
    val byVerse = LinkedHashMap<String, BibleSearch>()
    found.forEach { (searched, hits) ->
        val rows = if (searched === primary) hits else primaryResultsFor(hits, searched, primary)
        rows.forEach { row ->
            val key = if (row.bookId == 0) {
                "${row.matchedIn} ${row.matchedReference}"
            } else {
                "${row.bookId}:${row.chapterNumber}:${row.verseNumber}"
            }
            byVerse.putIfAbsent(key, row)
        }
    }
    val (placed, unplaced) = byVerse.values.partition { it.bookId != 0 }
    return placed.sortedWith(
        compareBy({ primary.getDisplayIndexForBookId(it.bookId) }, { it.chapterNumber }, { it.verseNumber }),
    ) + unplaced
}

/**
 * [hits], found in [searched], listed as [primary]'s verses: each row is the primary's book,
 * numbers and text, carrying the line that matched in [BibleSearch.matchedText] and where it
 * matched in [BibleSearch.matchedIn] and [BibleSearch.matchedReference].
 *
 * The verse is found through the two modules' shared code numbering, so a translation numbered
 * differently (Synodal Psalm 135 against KJV 136) lands on the right one. A verse the primary does
 * not have stays the searched translation's, with no book ([BibleSearch.bookId] 0, a blank
 * [BibleSearch.book]) so choosing it goes nowhere.
 */
internal fun primaryResultsFor(hits: List<BibleSearch>, searched: Bible, primary: Bible): List<BibleSearch> {
    val matchedIn = searched.getBibleAbbreviation()
    return hits.map { hit ->
        val matchedReference = "${hit.book} ${hit.chapter}:${hit.verse}"
        val inPrimary = searched.getCodeReference(hit.bookId, hit.chapterNumber, hit.verseNumber)
            ?.let { (book, chapter, verse) -> primary.getVerseDetailsByCode(book, chapter, verse) }
        val primaryBookId = inPrimary?.let { primary.getBookIdByName(it.bookName) }
        if (inPrimary == null || primaryBookId == null) {
            hit.copy(book = "", bookId = 0, matchedIn = matchedIn, matchedReference = matchedReference)
        } else {
            BibleSearch(
                book = inPrimary.bookName,
                chapter = inPrimary.displayChapter.toString(),
                verse = inPrimary.displayVerse.toString(),
                verseText = "${inPrimary.bookName} ${inPrimary.displayChapter}:${inPrimary.displayVerse} " +
                    inPrimary.verseText,
                bookId = primaryBookId,
                chapterNumber = inPrimary.displayChapter,
                verseNumber = inPrimary.displayVerse,
                matchedText = hit.matchedText,
                matchedIn = matchedIn,
                matchedReference = matchedReference,
            )
        }
    }
}
