package org.churchpresenter.bible

/**
 * One verse as the person has corrected it, laid over a loaded module: [text] replaces the verse,
 * or puts it in where the file has none; null takes the verse out.
 *
 * In the module's own display numbering, so a correction finds its verse again on every load.
 */
data class VerseEdit(val book: Int, val chapter: Int, val verse: Int, val text: String?)

private val VERSE_CODE = Regex("^B(\\d{3})C(\\d{3})V(\\d{3})$")

/**
 * [verses] with [edits] laid over them, in reading order.
 *
 * A verse put in where the file has none takes its code from a verse of the same chapter, offset
 * by the same amount, so it lines up with the other translations as its neighbours do. One in a
 * chapter the module has no verse of is left out: there is nothing to number it by.
 */
internal fun overlaid(verses: List<BibleVerse>, edits: List<VerseEdit>): List<BibleVerse> {
    val byPlace = edits.associateBy { Triple(it.book, it.chapter, it.verse) }
    // A verse stored as several rows takes the corrected text once, in its first row; the others
    // stay, empty, so the codes they carry still line the verse up with other translations.
    val written = HashSet<Triple<Int, Int, Int>>()
    val out = verses.mapNotNull { v ->
        val place = Triple(v.book, v.chapter, v.verseNumber)
        val edit = byPlace[place] ?: return@mapNotNull v
        edit.text?.let { v.copy(verseText = if (written.add(place)) it else "") }
    }.toMutableList()
    val present = verses.map { Triple(it.book, it.chapter, it.verseNumber) }.toSet()
    edits.filter { it.text != null && Triple(it.book, it.chapter, it.verse) !in present }
        .sortedBy { it.verse }
        .forEach { edit -> insertAdded(out, edit) }
    return out
}

private fun insertAdded(out: MutableList<BibleVerse>, edit: VerseEdit) {
    val chapter = out.withIndex().filter { it.value.book == edit.book && it.value.chapter == edit.chapter }
    if (chapter.isEmpty()) return
    val before = chapter.lastOrNull { it.value.verseNumber < edit.verse }
    val after = chapter.firstOrNull { it.value.verseNumber > edit.verse }
    val taken = out.mapTo(HashSet()) { it.verseId }
    val code = listOfNotNull(before?.value, after?.value)
        .mapNotNull { neighbour -> codeOffsetFrom(neighbour, edit.verse) }
        .firstOrNull { it !in taken }
        ?: pieceOf(before?.value ?: chapter.first().value, taken)
        ?: return
    val verse = BibleVerse(
        verseId = code,
        book = edit.book,
        chapter = edit.chapter,
        verseNumber = edit.verse,
        verseText = edit.text.orEmpty(),
    )
    out.add(before?.index?.plus(1) ?: chapter.first().index, verse)
}

/** The code [verse] takes when it is numbered the way [neighbour] is: the same offset from its code. */
private fun codeOffsetFrom(neighbour: BibleVerse, verse: Int): String? {
    val code = VERSE_CODE.matchEntire(neighbour.verseId)?.groupValues ?: return null
    val codeVerse = verse + (code[REGEX_GROUP_THIRD].toInt() - neighbour.verseNumber)
    return "B%sC%sV%03d".format(code[1], code[2], codeVerse).takeIf { codeVerse >= 0 }
}

/**
 * A piece of [verse]'s code no row has, for a restored verse whose neighbours' numbering leads only
 * to codes other verses already hold: another Bible pairs it with [verse], the verse it follows.
 */
private fun pieceOf(verse: BibleVerse, taken: Set<String>): String? {
    val whole = VERSE_CODE.matchEntire(verse.verseId)?.value ?: return null
    return ('9' downTo '1').map { "$whole$it" }.firstOrNull { it !in taken }
}
