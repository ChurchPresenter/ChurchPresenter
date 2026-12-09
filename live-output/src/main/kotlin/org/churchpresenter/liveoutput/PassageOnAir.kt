package org.churchpresenter.liveoutput

import org.churchpresenter.core.models.bible.SelectedVerse

/*
 * Telling one Bible passage from another, for [PreviewBus]: whether verses sent again are the
 * passage that is on air.
 */

/** Which chapter [verse] is from, as far as telling one passage from another goes. */
internal fun chapterOf(verse: SelectedVerse?): Pair<String, Int>? = verse?.let { it.bookName to it.chapter }

/**
 * Whether [verses], pushed again, are the passage [onAir] belongs to -- a step in it, or the same
 * verses with the Bibles in another order.
 *
 * The verse of the Bible that is on air is found among the new ones by its file name, and book and
 * chapter are compared there: after a swap the first verse is another Bible's, with the book in
 * another language, so comparing the first verses by name would call the same passage another one.
 * The book is compared within that one module, never across Bibles; a verse with no file name to
 * find it by falls back to comparing the first verses by name.
 */
internal fun samePassage(verses: List<SelectedVerse>, onAir: SelectedVerse?): Boolean {
    val file = onAir?.translationFileName.orEmpty()
    val same = if (file.isEmpty()) null else verses.firstOrNull { it.translationFileName == file }
    return when {
        onAir == null || same == null -> chapterOf(verses.firstOrNull()) == chapterOf(onAir)
        else -> same.chapter == onAir.chapter && sameBook(same, onAir)
    }
}

/**
 * Whether two verses of one module are in the same book: the module's own name for it is the same,
 * or the id. Either is enough because a module's primary verse carries its own id and its parallel
 * ones the shared code, which need not be the same number.
 */
private fun sameBook(a: SelectedVerse, b: SelectedVerse): Boolean =
    a.bookName == b.bookName || (a.bookId != 0 && a.bookId == b.bookId)
