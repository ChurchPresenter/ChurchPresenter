package org.churchpresenter.bible

/*
 * Lining up a Bible numbered in another tradition, for a module whose codes are just its printed
 * numbers (what the app's own XML converter writes outside the Psalms).
 *
 * A Synodal Bible prints Acts 19:40 for the words the KJV numbers 19:40-41, and 2 Cor 13:13 for the
 * KJV's 13:14. The map (`versification/tvtms-kjv.txt`, from STEPBible's TVTMS, CC BY 4.0; see
 * THIRD_PARTY_TVTMS.md and bible/tools/build_versification_map.py) says, verse by verse, which KJV verses
 * a printed verse holds, with tests on the Bible's own verse counts that tell which tradition each
 * passage follows. The first rule of a verse whose tests all hold wins.
 */

/** A verse the map names: book, chapter and verse, the verse 0 for a psalm's title. */
internal data class VersePlace(val book: Int, val chapter: Int, val verse: Int) {
    /** This place as a `.spb` verse code. */
    val code: String get() = "B%03dC%03dV%03d".format(book, chapter, verse)
}

/** What a test asks of a Bible: which verses it prints, which ends its chapter, how long a verse is. */
internal interface PrintedVerses {
    /** Whether [place] is printed with text in it. */
    fun exists(place: VersePlace): Boolean

    /** The last verse number printed in [book] [chapter], 0 when the chapter is not there. */
    fun lastVerse(book: Int, chapter: Int): Int

    /** How many words [place] holds, 0 when it is not printed. */
    fun words(place: VersePlace): Int
}

/** One rule of the map: when every test holds, the verse holds the KJV verses [targets]. */
internal class NumberingRule(val tests: List<(PrintedVerses) -> Boolean>, val targets: List<VersePlace>)

/** The map, read from its resource on first use, which is file I/O: only ever off the event thread. */
internal object NumberingMap {

    private const val RESOURCE = "/versification/tvtms-kjv.txt"

    val rules: Map<VersePlace, List<NumberingRule>> by lazy {
        val text = NumberingMap::class.java.getResource(RESOURCE)?.readText().orEmpty()
        parse(text)
    }

    /** The rules in [text], a verse's rules in their order; a line with a test this cannot read is left out. */
    fun parse(text: String): Map<VersePlace, List<NumberingRule>> =
        text.lineSequence()
            .filterNot { it.isBlank() || it.startsWith("#") }
            .mapNotNull(::parseRule)
            .groupBy({ it.first }, { it.second })

    /** One line: `<book> <chapter>:<verse> | <tests> | <KJV verses>`. */
    private fun parseRule(line: String): Pair<VersePlace, NumberingRule>? {
        val fields = line.split(" | ").takeIf { it.size == RULE_FIELDS } ?: return null
        val from = place(fields[0].replace(' ', '.'), book = 0) ?: return null
        val tests = fields[1].split(" & ").map(::parseTest)
        val targets = fields[2].split(' ').map { place(it, from.book) }
        return if (tests.any { it == null } || targets.any { it == null }) {
            null
        } else {
            from to NumberingRule(tests.filterNotNull(), targets.filterNotNull())
        }
    }

    private const val RULE_FIELDS = 3
    private const val GROUP_BOOK = 1
    private const val GROUP_CHAPTER = 2
    private const val GROUP_VERSE = 3
    private const val GROUP_SUBVERSE = 4
    private const val GROUP_KIND = 5

    /** `book.chapter:verse`, or `chapter:verse` in [book]. */
    private fun place(text: String, book: Int): VersePlace? {
        val m = PLACE.matchEntire(text) ?: return null
        val inBook = m.groupValues[GROUP_BOOK].takeIf { it.isNotEmpty() }?.toInt() ?: book
        return VersePlace(inBook, m.groupValues[GROUP_CHAPTER].toInt(), m.groupValues[GROUP_VERSE].toInt())
    }

    private val PLACE = Regex("""(?:(\d+)\.)?(\d+):(\d+)""")
    private val VERSE_TEST = Regex("""(\d+)\.(\d+):(\d+)(?:\.(\d+))?=(Exist|NotExist|Last)""")
    private val TITLE_TEST = Regex("""\d+\.\d+:TextBeforeV1=(Exist|NotExist)""")
    private val COMPARE_TEST = Regex("""([^<>]+)([<>])([^<>]+)""")
    private val SIDE = Regex("""(.+?)(?:\*(\d+))?""")

    /** One test, or null when it is not one of TVTMS's forms. */
    fun parseTest(test: String): ((PrintedVerses) -> Boolean)? =
        VERSE_TEST.matchEntire(test)?.let(::verseTest)
            ?: TITLE_TEST.matchEntire(test)?.let(::titleTest)
            ?: COMPARE_TEST.matchEntire(test)?.let(::compareTest)

    /** A .spb has no text before a psalm's verse 1: a title is a verse of its own or part of verse 1. */
    private fun titleTest(m: MatchResult): (PrintedVerses) -> Boolean {
        val absent = m.groupValues[1] == "NotExist"
        return { absent }
    }

    private fun compareTest(m: MatchResult): ((PrintedVerses) -> Boolean)? {
        val left = side(m.groupValues[1])
        val right = side(m.groupValues[GROUP_VERSE])
        if (left == null || right == null) return null
        val more = m.groupValues[2] == ">"
        return { bible -> if (more) left(bible) > right(bible) else left(bible) < right(bible) }
    }

    private fun verseTest(m: MatchResult): (PrintedVerses) -> Boolean {
        val g = m.groupValues
        val place = VersePlace(g[GROUP_BOOK].toInt(), g[GROUP_CHAPTER].toInt(), g[GROUP_VERSE].toInt())
        val kind = g[GROUP_KIND]
        // A .spb has no subverses: one past the verse itself (subverse 0) is never there.
        if (g[GROUP_SUBVERSE].isNotEmpty() && g[GROUP_SUBVERSE].toInt() > 0) return { kind == "NotExist" }
        return when (kind) {
            "Exist" -> { bible -> bible.exists(place) }
            "Last" -> { bible -> bible.lastVerse(place.book, place.chapter) == place.verse }
            // Absent, where the chapter has not already ended before it.
            else -> { bible ->
                !bible.exists(place) && (place.verse == 1 || bible.exists(place.copy(verse = place.verse - 1)))
            }
        }
    }

    /** The word count one side of a comparison names: verses added together, times a whole number. */
    private fun side(text: String): ((PrintedVerses) -> Int)? {
        val m = SIDE.matchEntire(text.trim()) ?: return null
        val places = m.groupValues[1].split('+').map { place(it.trim().removeSuffix(".0"), book = 0) }
        if (places.any { it == null }) return null
        val times = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 1
        return { bible -> places.sumOf { bible.words(it!!) } * times }
    }
}

/**
 * The KJV codes [rows] hold under [NumberingMap], for every printed verse the map numbers otherwise.
 *
 * Only a module whose codes are its printed numbers outside the Psalms is read this way, and only in
 * a chapter whose codes are its printed numbers: codes a module carries of its own (SoftProjector's
 * matched Bibles, the Psalms the app's converter codes in Hebrew numbering) already say which verse
 * is which.
 */
internal fun numberedCodes(
    chapters: Map<Long, List<BibleVerse>>,
    rules: Map<VersePlace, List<NumberingRule>> = NumberingMap.rules,
): Map<BibleVerse, List<String>> {
    val all = chapters.values.flatten()
    val ownCodes = all.any { it.book != PSALMS && !codedAsPrinted(it) }
    if (ownCodes || all.isEmpty()) return emptyMap()
    val printed = PrintedChapters(chapters)
    val out = java.util.IdentityHashMap<BibleVerse, List<String>>()
    chapters.values.filter { rows -> rows.all(::codedAsPrinted) }
        .flatMap { rows -> rows.groupBy { it.verseNumber }.values }
        .forEach { verseRows ->
            val codes = ruledCodes(verseRows.first(), rules, printed)
            if (codes != null && codes != listOf(verseRows.first().verseId)) verseRows.forEach { out[it] = codes }
        }
    return out
}

/** The KJV codes the first rule of [row]'s verse whose tests hold gives it; null when none holds. */
private fun ruledCodes(
    row: BibleVerse,
    rules: Map<VersePlace, List<NumberingRule>>,
    printed: PrintedVerses,
): List<String>? = rules[VersePlace(row.book, row.chapter, row.verseNumber)]
    ?.firstOrNull { option -> option.tests.all { it(printed) } }
    ?.targets?.map { it.code }

private const val PSALMS = 19

/** Whether [row]'s code is its printed book, chapter and verse. */
private fun codedAsPrinted(row: BibleVerse): Boolean =
    row.verseId == VersePlace(row.book, row.chapter, row.verseNumber).code

/** [PrintedVerses] over a module's chapters, as `Bible` indexes them. */
private class PrintedChapters(private val chapters: Map<Long, List<BibleVerse>>) : PrintedVerses {
    private fun rows(place: VersePlace): List<BibleVerse> =
        chapters[chapterKey(place.book, place.chapter)].orEmpty().filter { it.verseNumber == place.verse }

    override fun exists(place: VersePlace): Boolean = rows(place).any { it.verseText.isNotBlank() }

    override fun lastVerse(book: Int, chapter: Int): Int =
        chapters[chapterKey(book, chapter)]?.maxOfOrNull { it.verseNumber } ?: 0

    override fun words(place: VersePlace): Int =
        rows(place).sumOf { row -> row.verseText.split(WHITESPACE).count { it.isNotEmpty() } }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
