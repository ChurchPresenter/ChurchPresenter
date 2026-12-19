package org.churchpresenter.bibleeditor

import org.churchpresenter.bible.DamagedRow
import org.churchpresenter.bibleedits.EditEntry
import org.churchpresenter.bibleedits.VerseAddress
import org.churchpresenter.bibleedits.VerseChange

/** One line of the open chapter: a verse, or the place a missing one goes. */
sealed interface ChapterRow {
    val verse: Int

    /** What a list keeps this row by: a verse number alone is not enough, a damaged row shares its verse's. */
    val key: String

    /** [joinedTo] is the chapter's last verse when this gap comes after it: often where its words are. */
    data class Gap(override val verse: Int, val joinedTo: Int? = null) : ChapterRow {
        override val key: String get() = "v$verse"
    }

    /**
     * A row of the file whose id is damaged, shown where it says it belongs. [existing] is what the
     * chapter reads at that verse now -- null when nothing is there -- and [dismissed] says it was taken out.
     */
    data class Damaged(val row: DamagedRow, val existing: String?, val dismissed: Boolean) : ChapterRow {
        override val verse: Int get() = row.verse
        override val key: String get() = "d${row.lineNumber}"
    }

    data class Verse(
        override val verse: Int,
        val text: String,
        /** What the file has, or null for a verse the person added. */
        val original: String?,
        val change: VerseChange?,
        val last: EditEntry?,
    ) : ChapterRow {
        override val key: String get() = "v$verse"
        val removed: Boolean get() = change?.removed == true
        val added: Boolean get() = change?.added == true
        val edited: Boolean get() = change != null && !added && !removed && change.text != null
    }
}

/** The open chapter, verse by verse, with a gap wherever a verse is missing. */
fun BibleEditorState.chapterRows(): List<ChapterRow> {
    val key = selected?.key ?: return emptyList()
    val loaded = bible ?: return emptyList()
    // A verse stored as several rows (a join another translation keeps apart) is read whole.
    val verses = loaded.getChapterVerses(bookId, chapter).map { it.verseNumber }.distinct()
        .associateWith { loaded.getVerseDetails(bookId, chapter, it)?.second.orEmpty() }
    val changes = history.changes
    val missingHere = missingInChapter()
    val addedHere = changes.keys
        .filter { it.bible == key && it.book == bookId && it.chapter == chapter }
        .map { it.verse }
    val damagedHere = damagedInChapter()
    val count = maxOf(
        verses.keys.maxOrNull() ?: 0,
        missingHere.maxOrNull() ?: 0,
        addedHere.maxOrNull() ?: 0,
        damagedHere.maxOfOrNull { it.verse } ?: 0,
    )
    val pastEnd = missingPastEnd()
    val lastVerse = verses.keys.maxOrNull()
    return (1..count).flatMap { n ->
        val address = VerseAddress(key, bookId, chapter, n)
        val change = changes[address]
        val base = verses[n]
        val row = if (base == null && change?.added != true) {
            ChapterRow.Gap(n, joinedTo = lastVerse.takeIf { n in pastEnd })
        } else {
            ChapterRow.Verse(n, change?.text ?: base.orEmpty(), base, change, history.lastFor(address))
        }
        val now = (row as? ChapterRow.Verse)?.takeUnless { it.removed }?.text
        listOf(row) + damagedHere.filter { it.verse == n }.map { ChapterRow.Damaged(it, now, isDismissed(it)) }
    }
}

/** The missing verses of the open chapter, by number. */
fun BibleEditorState.missingInChapter(): Set<Int> {
    val key = selected?.key ?: return emptySet()
    return missing[key].orEmpty().filter { it.book == bookId && it.chapter == chapter }.map { it.verse }.toSet()
}

/** Missing verses of the open chapter that come after its last verse: the ones often joined, not lost. */
fun BibleEditorState.missingPastEnd(): Set<Int> {
    val key = selected?.key ?: return emptySet()
    return missing[key].orEmpty().filter { it.book == bookId && it.chapter == chapter && it.atChapterEnd }
        .map { it.verse }.toSet()
}

/** The open Bible's missing verses that are not typed back in yet. */
val BibleEditorState.openMissing: List<MissingVerse> get() = missingHere.orEmpty().filterNot { isRestored(it) }

/** [book]'s name in the open Bible, or its number when the Bible has no such book. */
fun BibleEditorState.bookNameOf(book: Int): String = bible?.getBookName(book) ?: book.toString()

/** [book]'s name in [bibleKey]: the open Bible names its books; another one is shown by number. */
fun BibleEditorState.bookNameIn(bibleKey: String, book: Int): String =
    if (selected?.key == bibleKey) bookNameOf(book) else book.toString()

/** Whether [verse] of the open Bible has been typed back in. */
fun BibleEditorState.isRestored(verse: MissingVerse): Boolean {
    val key = selected?.key ?: return false
    val change = history.changes[VerseAddress(key, verse.book, verse.chapter, verse.verse)]
    return change?.added == true && !change.text.isNullOrBlank()
}

/** Saves what is typed for [row]; a gap goes in as an added verse. */
fun BibleEditorState.saveDraft(row: ChapterRow) {
    val address = address(row.verse) ?: return
    val typed = draft.trim()
    if (typed.isEmpty()) return
    val verse = row as? ChapterRow.Verse
    val after = when {
        verse == null || verse.added -> VerseChange(text = typed, added = true)
        typed == verse.original -> null
        else -> VerseChange(text = typed)
    }
    history.commit(address, after, verse?.original)
    clearEditing()
}

/** Removes [row], or puts back a verse that was removed. An added verse is simply taken out. */
fun BibleEditorState.toggleRemoved(row: ChapterRow.Verse) {
    val address = address(row.verse) ?: return
    val after = when {
        row.removed -> row.change?.text?.let { VerseChange(text = it, added = row.change.added) }
        row.added -> null
        else -> (row.change ?: VerseChange()).copy(removed = true)
    }
    history.commit(address, after, row.original)
}

/** The history the panel lists, newest first, for the scope it is set to. */
fun BibleEditorState.visibleHistory(): List<EditEntry> {
    val key = selected?.key
    val list = when (historyScope) {
        HistoryScope.CHAPTER -> history.entries.filter {
            it.bible == key && it.book == bookId && it.chapter == chapter &&
                (historyVerse == null || it.verse == historyVerse)
        }
        HistoryScope.BIBLE -> history.entries.filter { it.bible == key }
        HistoryScope.ALL -> history.entries
    }
    return list.asReversed()
}

/** What [change] makes the verse read, given what the file had. */
fun textOf(change: VerseChange?, original: String?): String {
    val text = change?.text
    return when {
        change?.removed == true -> ""
        text != null -> text
        change?.added == true -> ""
        else -> original.orEmpty()
    }
}
