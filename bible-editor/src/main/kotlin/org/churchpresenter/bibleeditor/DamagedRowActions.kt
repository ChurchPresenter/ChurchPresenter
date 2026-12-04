package org.churchpresenter.bibleeditor

import org.churchpresenter.bible.DamagedRow
import org.churchpresenter.bibleedits.VerseAddress
import org.churchpresenter.bibleedits.VerseChange

/** The damaged rows of the open chapter, in file order. */
fun BibleEditorState.damagedInChapter(): List<DamagedRow> {
    val key = selected?.key ?: return emptyList()
    return damaged[key].orEmpty().filter { it.book == bookId && it.chapter == chapter }
}

/** Where a damaged row's own history lives: a verse number no real verse has, so it never meets one. */
fun BibleEditorState.damagedAddress(row: DamagedRow): VerseAddress? =
    selected?.let { VerseAddress(it.key, row.book, row.chapter, -row.lineNumber) }

/** Whether [row] has been taken out: removed, or used as a verse. */
fun BibleEditorState.isDismissed(row: DamagedRow): Boolean {
    val address = damagedAddress(row) ?: return false
    return address in history.changes
}

/** The open Bible's damaged rows that are neither used nor removed yet. */
val BibleEditorState.openDamaged: List<DamagedRow>
    get() = selected?.let { damaged[it.key] }.orEmpty().filterNot { isDismissed(it) }

/** Takes a damaged row out of the list for good; the file is not touched, and History can bring it back. */
fun BibleEditorState.removeDamaged(row: DamagedRow) {
    val address = damagedAddress(row) ?: return
    history.commit(address, VerseChange(removed = true), row.text)
}

/** Puts back a damaged row that was taken out. */
fun BibleEditorState.bringBackDamaged(row: DamagedRow) {
    val address = damagedAddress(row) ?: return
    history.commit(address, null, row.text)
}

/**
 * Uses a damaged row's words as [verse]: put in where the chapter has none, in place of what it has
 * there otherwise. This is how a damaged row is renumbered. The row is taken out of the list too.
 */
fun BibleEditorState.useDamagedAsVerse(row: DamagedRow, verse: Int) {
    val key = selected?.key ?: return
    val address = VerseAddress(key, row.book, row.chapter, verse)
    val present = bible?.getChapterVerses(row.book, row.chapter)?.firstOrNull { it.verseNumber == verse }?.verseText
    val after = when {
        present == null -> VerseChange(text = row.text, added = true)
        row.text == present -> null
        else -> VerseChange(text = row.text)
    }
    history.commit(address, after, present)
    removeDamaged(row)
    flashVerse(verse)
}
