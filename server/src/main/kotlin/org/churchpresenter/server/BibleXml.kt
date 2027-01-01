package org.churchpresenter.server

import org.churchpresenter.core.models.bible.SelectedVerse

private const val SUPERSCRIPT_DIGITS = "⁰¹²³⁴⁵⁶⁷⁸⁹"

/** The suffix of each translation's elements. Both sets are always written, so a title's links never break. */
private val TRANSLATION_SUFFIXES = listOf("", "2")

/**
 * [texts] in BibleShow's XML layout, which vMix titles are already linked to. The first translation
 * has BibleShow's own element names and the second the same names ending in 2.
 */
internal fun bibleXml(texts: List<LiveBibleText>): String = buildString {
    append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<BibleShowData>\n")
    TRANSLATION_SUFFIXES.forEachIndexed { index, suffix ->
        bibleXmlFields(texts.getOrNull(index)).forEach { (name, value) ->
            append("  <$name$suffix>").append(xmlText(value)).append("</$name$suffix>\n")
        }
    }
    append("</BibleShowData>\n")
}

private fun bibleXmlFields(text: LiveBibleText?): List<Pair<String, String>> {
    val verse = text?.verse ?: SelectedVerse()
    val chapter = if (verse.chapter > 0) verse.chapter.toString() else ""
    val verses = verse.verseRange.ifBlank { if (verse.verseNumber > 0) verse.verseNumber.toString() else "" }
    val reference = if (verse.bookName.isBlank()) "" else "${verse.bookName} $chapter:$verses"
    return listOf(
        "Reference" to reference,
        "Scripture" to plainVerseNumbers(verse.verseText),
        "BibleVersion" to verse.bibleAbbreviation,
        "BibleCopyright" to text?.copyright.orEmpty(),
        "BookName" to verse.bookName,
        "BookTitle" to verse.bookName,
        "BookAbbreviation" to text?.bookAbbreviation.orEmpty(),
        "ChapterNumber" to chapter,
        "VerseNumber" to verses,
    )
}

/** A passage's superscript verse numbers as ordinary digits, which every title font has. */
private fun plainVerseNumbers(text: String): String = buildString(text.length) {
    text.forEach { char ->
        val digit = SUPERSCRIPT_DIGITS.indexOf(char)
        if (digit >= 0) append(digit) else append(char)
    }
}

private fun xmlText(value: String): String = buildString(value.length) {
    value.forEach { char ->
        when {
            char == '&' -> append("&amp;")
            char == '<' -> append("&lt;")
            char == '>' -> append("&gt;")
            char >= ' ' || char == '\n' || char == '\t' -> append(char)
        }
    }
}
