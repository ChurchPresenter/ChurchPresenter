package org.churchpresenter.bibleeditor

/** What a chapter of the open book shows in the chapter picker. */
enum class ChapterStatus { COMPLETE, MISSING, RESTORED }

/** Whether [chapter] of the open book still lacks a verse, had every one typed back in, or never lacked any. */
fun BibleEditorState.chapterStatus(chapter: Int): ChapterStatus {
    val here = missingHere.orEmpty().filter { it.book == bookId && it.chapter == chapter }
    return when {
        here.any { !isRestored(it) } -> ChapterStatus.MISSING
        here.any { isRestored(it) } -> ChapterStatus.RESTORED
        else -> ChapterStatus.COMPLETE
    }
}

/** Whether any chapter of the open book still lacks a verse. */
val BibleEditorState.bookHasMissing: Boolean get() = openMissing.any { it.book == bookId }

/**
 * The first verse still missing after the open chapter, in reading order, going round to the start
 * of the Bible when there is none after it.
 */
fun BibleEditorState.nextMissing(): MissingVerse? {
    val loaded = bible ?: return null
    val order = compareBy<MissingVerse>({ loaded.getDisplayIndexForBookId(it.book) }, { it.chapter }, { it.verse })
    val open = openMissing.sortedWith(order)
    val here = MissingVerse(bookId, chapter, Int.MAX_VALUE)
    return open.firstOrNull { order.compare(it, here) > 0 } ?: open.firstOrNull()
}

/** Opens the chapter of the next missing verse and lights the verse's place up. */
fun BibleEditorState.goToNextMissing() {
    val key = selected?.key ?: return
    val next = nextMissing() ?: return
    goTo(key, next.book, next.chapter, next.verse)
}

/** [EditorIssue.damagedLine] of an issue that is a missing verse and no row. */
const val NO_ROW = 0

/** Which way the header's issue buttons step through the Bible's open issues. */
enum class IssueStep { PREVIOUS, NEXT }

/**
 * Something the open Bible still needs fixed at one place: a verse it lacks, or -- when
 * [damagedLine] is not [NO_ROW] -- the row of the file with a damaged id at that line.
 */
data class EditorIssue(val book: Int, val chapter: Int, val verse: Int, val damagedLine: Int = NO_ROW)

/**
 * Every issue the open Bible still has: its missing verses and its damaged rows, where a missing
 * verse that has a damaged row of its own counts once, as that row -- using the row fixes both.
 */
val BibleEditorState.openIssues: List<EditorIssue>
    get() {
        val rows = openDamaged
        val covered = rows.map { Triple(it.book, it.chapter, it.verse) }.toSet()
        val missingOnly = openMissing.filter { Triple(it.book, it.chapter, it.verse) !in covered }
        return missingOnly.map { EditorIssue(it.book, it.chapter, it.verse) } +
            rows.map { EditorIssue(it.book, it.chapter, it.verse, it.lineNumber) }
    }

/**
 * The issue [step] away: the one before or after where the last jump landed, or -- when that was in
 * another chapter, or there was none -- before or after the start of the open chapter, so an issue in
 * the chapter being looked at is the next one. Going past the last issue comes round to the first,
 * and back from the first to the last. Null when the Bible has no open issue.
 */
fun BibleEditorState.issueAt(step: IssueStep): EditorIssue? {
    val loaded = bible ?: return null
    val order = compareBy<EditorIssue>(
        { loaded.getDisplayIndexForBookId(it.book) },
        { it.chapter },
        { it.verse },
        { it.damagedLine },
    )
    val open = openIssues.sortedWith(order)
    val from = issueCursor?.takeIf { it.book == bookId && it.chapter == chapter } ?: EditorIssue(bookId, chapter, 0)
    return when (step) {
        IssueStep.NEXT -> open.firstOrNull { order.compare(it, from) > 0 } ?: open.firstOrNull()
        IssueStep.PREVIOUS -> open.lastOrNull { order.compare(it, from) < 0 } ?: open.lastOrNull()
    }
}

/** Opens the chapter of the issue [step] away and lights its place up; see [issueAt]. */
fun BibleEditorState.goToIssue(step: IssueStep) {
    val key = selected?.key ?: return
    val target = issueAt(step) ?: return
    issueCursor = target
    goTo(key, target.book, target.chapter, target.verse)
}
