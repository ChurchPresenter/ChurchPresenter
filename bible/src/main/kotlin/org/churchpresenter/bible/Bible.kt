package org.churchpresenter.bible

import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.Log
import java.nio.charset.CharacterCodingException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths

internal const val MIN_SHORTENABLE_WORD_LENGTH = 3
internal const val MAX_ACRONYM_WORDS = 4
internal const val SHORT_WORD_MAX_LENGTH = 4
internal const val SHORT_WORD_TRUNCATED_LENGTH = 3
internal const val SHORT_TITLE_MAX_LENGTH = 5
internal const val REGEX_GROUP_THIRD = 3
private const val VERSE_GROUP_NUMBER = 7
private const val VERSE_GROUP_TEXT = 8
private const val TITLE_PREFIX_LENGTH = 8
internal const val CHAPTER_KEY_BOOK_SHIFT = 20
private const val CHAPTER_KEY_CHAPTER_MASK = 0xFFFFFL

/**
 * Whether [e] says the file itself is not a Bible module's text -- an Office `~$` lock file or a
 * module saved in a legacy code page (CHURCH-PRESENTER-DESKTOP-9S/9T), or a file that is gone by
 * the time it is read (-1F2) -- rather than that loading went wrong.
 */
internal fun isFileFault(e: Exception): Boolean = e is CharacterCodingException || e is SpbFileMissingException

data class ChapterResult(val previewIds: List<String>, val verses: List<String>)

/** A parenthesised aside in a module title: "King James Version (KJV)", "… (Public Domain)". */
internal val PARENTHESISED_ASIDE = Regex("\\([^)]*\\)")

private val SPB_CODE_REGEX = Regex("^B(\\d{3})C(\\d{3})V(\\d{3})$")

// A verse code may carry a fourth verse digit: SoftProjector's matched Bibles mark a piece of a verse
// that way (`V0050` is the part of verse 5 another translation puts elsewhere). See CodePassage.kt.
private val SPB_VERSE_LINE_REGEX =
    Regex("^(B(\\d{3})C(\\d{3})V(\\d{3}\\d?))\\s+(\\d+)\\s+(\\d+)\\s+(\\d+)\\s+(.*)")
private val VERSE_CODE_REGEX = Regex("B(\\d{3})C(\\d{3})V(\\d{3})\\d?")
internal val SPB_BOOK_HEADER_REGEX = Regex("^(\\d+)\\s+(.+?)\\s+(\\d+)$")

/**
 * Why a module could not be read, in whole or in part.
 *
 * A load never throws — every caller loads several modules at once and one bad file must not take
 * the others down with it — so this is how a failure travels back out. It is what the Bible tab
 * shows the operator and what [CrashReporter] has already recorded by the time it exists.
 *
 * @property resourcePath what was asked for — the absolute path, or a classpath resource name.
 * @property reason the exception's own message, kept verbatim; it is the only thing that says
 *   *why*, and it is what someone asking for help has to send in.
 * @property partial true when some of the module parsed before the failure. Whatever did parse is
 *   kept and shown as far as it goes, so a file truncated three books in still opens on those
 *   three books rather than on nothing.
 */
data class BibleLoadError(
    val resourcePath: String,
    val reason: String,
    val partial: Boolean,
) {
    /** The file's own name, which is what the operator recognises — not the whole path. */
    val fileName: String
        get() = resourcePath.substringAfterLast('/').substringAfterLast('\\')
}

/**
 * One loaded `.spb` module: the books it contains, its verses, and the questions callers ask of it.
 *
 * **On [TooManyFunctions]:** this is suppressed rather than fixed, and that is a judgement call
 * worth overruling if you disagree. What could be moved out without redistributing state has been
 * -- see `SpbFormat.kt`, which took the six helpers that are pure functions of the file. What is
 * left is a loader that fills seven mutable fields and a read API over them, and callers
 * legitimately ask about twenty different questions of a Bible: its books, either numbering, a
 * chapter, a verse, an abbreviation, a code reference. Splitting that means distributing those
 * seven fields across classes in the path that decides which verse a congregation sees, and if it
 * is done by delegation -- the obvious way to keep the API -- every call site stays identical, so
 * the reader gains nothing the count did not already tell them.
 */
@Suppress("TooManyFunctions")
class Bible {
    private var bibleAbbreviation: String = ""
    private var bibleTitle: String = ""

    // The operator's own name for this module, kept apart from what the file said rather than
    // written over it: clearing a rename has to give the module's own title back, and the only
    // copy of that is the one the parse produced.
    private var titleOverride: String? = null
    private var abbreviationOverride: String? = null
    private var bookNameOverrides: Map<String, String> = emptyMap()
    private val books = mutableListOf<BibleBook>()
    private val operatorBible = mutableListOf<BibleVerse>()

    // Index: (bookId, chapterNum) -> ordered list of verses — built at load time for O(1) lookup
    private val chapterIndex = HashMap<Long, List<BibleVerse>>()

    // Maps code (BXXXCXXXVXXX) book/chapter to display book/chapter for cross-referencing
    private val codeToDisplayMap = HashMap<Long, Long>()

    // Index: full internal code id (BXXXCXXXVXXX) -> every row carrying it, in reading order, for
    // exact cross-Bible lookups. A module may give one code to two printed verses.
    private val codeIndex = HashMap<String, MutableList<BibleVerse>>()

    // Where each row sits in reading order, so a passage gathered from several codes reads in order.
    private val rowOrder = java.util.IdentityHashMap<BibleVerse, Int>()

    // The KJV codes a row holds where the module is numbered in another tradition and carries no
    // codes of its own to say so; see NumberingMap.kt. A row not in here holds its own code.
    private var numbered: Map<BibleVerse, List<String>> = emptyMap()

    /**
     * Why the last load failed, or null when it succeeded — see [BibleLoadError].
     *
     * Cleared at the start of every load, so it always describes the most recent one.
     */
    var loadError: BibleLoadError? = null
        private set

    /**
     * The verse rows of the last [loadFromSpb] whose ids [Bible] could not read — see [SpbRowIssue].
     *
     * Those verses are missing from the module, so this is what tells the operator the file, and not
     * the app, is why. Clean unless the module has such rows; cleared at the start of every load.
     */
    var rowReport: SpbRowReport = SpbRowReport.CLEAN
        private set

    /**
     * A short form of a book name, in whatever language the module names its books.
     *
     * Single words shorten to their first three or four characters ("Genesis" → "Gen", "Бытие" →
     * "Быт"). A name that leads with a numeral keeps it and shortens the word after it
     * ("1 Corinthians" → "1 Cor", "1 Коринфянам" → "1 Кор"), which is the form these books are
     * conventionally written in and is what makes them tellable apart at a glance. Anything else
     * multi-word takes the significant word — the first one longer than three characters, so
     * "Song of Solomon" → "Song" rather than "SoS".
     *
     * Initials remain the fallback for names with no word worth shortening.
     */
    internal fun generateAbbreviation(bookName: String): String {
        if (bookName.isBlank()) return ""

        val words = bookName.trim().split(Regex("\\s+"))
        return when {
            // Single word: take first 3-4 characters
            words.size == 1 -> shortenWord(words[0])
            // "1 Corinthians", "2 Samuel" — the numeral is the whole point of the name.
            words.size >= 2 && words[0].all { it.isDigit() } ->
                "${words[0]} ${shortenWord(words[1])}"
            else -> words.firstOrNull { it.length > MIN_SHORTENABLE_WORD_LENGTH }?.let(::shortenWord)
                ?: words.take(MAX_ACRONYM_WORDS).joinToString("") { it.first().uppercase() }
        }
    }

    /**
     * A folder of translations is loaded together, so one unreadable module must not take the rest
     * of the shelf with it: this reports through [loadError] and never throws. That is why the
     * catch is broad, and why narrowing it would be a behaviour change rather than a tidy-up --
     * anything it stopped catching would propagate into the caller that loads the next file.
     */
    @Suppress("TooGenericExceptionCaught")
    fun loadBooksOnly(resourcePath: String) {
        books.clear()
        loadError = null
        val headerOrder = mutableListOf<Int>()
        val parsedBookNames = mutableMapOf<Int, String>()
        val parsedChapterCounts = mutableMapOf<Int, Int>()
        try {
            openHeaderReader(resourcePath).use { r ->
                r.lineSequence()
                    .map { it.trimEnd('\r', '\n') }
                    .takeWhile { !it.startsWith("-----") && !it.startsWith("B") }
                    .filter { it.isNotEmpty() && !it.startsWith("##") }
                    .forEach { line ->
                        collectBookHeader(line, headerOrder, parsedBookNames, parsedChapterCounts)
                    }
            }
        } catch (e: Exception) {
            recordLoadFailure(e, resourcePath, parsedAnything = headerOrder.isNotEmpty())
        }
        // Built from whatever the scan managed to read: on a header that fails partway through,
        // that is the books it got to, not nothing.
        for (b in headerOrder) {
            val name = parsedBookNames[b] ?: "Book $b"
            books.add(
                BibleBook(
                    book = name,
                    bookId = b.toString(),
                    chapterCount = parsedChapterCounts[b] ?: 0,
                    abbreviation = generateAbbreviation(name),
                ),
            )
        }
    }

    /**
     * Records a failed load and reports it, once, in the one place both load paths funnel through.
     *
     * The exception is deliberately not rethrown. A load failure has to reach the operator as a
     * message beside the book list, not as an exception unwinding through a coroutine that is
     * loading several translations at once — see [BibleLoadError].
     *
     * A file that is not UTF-8 text is the operator's to fix, not a fault in the app, so it is
     * logged rather than reported -- see [isFileFault].
     */
    private fun recordLoadFailure(e: Exception, resourcePath: String, parsedAnything: Boolean) {
        loadError = BibleLoadError(
            resourcePath = resourcePath,
            reason = e.message?.takeIf { it.isNotBlank() } ?: e.toString(),
            partial = parsedAnything,
        )
        if (isFileFault(e)) {
            Log.warn("Bible", "Could not read Bible module $resourcePath: ${e.message}")
        } else {
            CrashReporter.reportException(e, "Loading Bible module $resourcePath")
        }
    }

    // New: load from a BibleQuote .spb plain text module
    // resourcePath: either a classpath resource name (e.g. "ru_RST77.spb") or an absolute file path
    /** Reports through [loadError] and never throws, for the reason given on [loadBooksOnly]. */
    @Suppress("TooGenericExceptionCaught")
    fun loadFromSpb(resourcePath: String, bookNames: List<String> = emptyList()) {
        operatorBible.clear()
        books.clear()
        loadError = null
        rowReport = SpbRowReport.CLEAN

        // Declared out here so a failure partway through still has whatever parsed to build from.
        val state = SpbParseState()

        try {
            openSpbReader(resourcePath).use { r ->
                r.forEachLine { rawLine ->
                    val line = rawLine.trimEnd('\r', '\n')
                    state.rows.check(line)
                    parseSpbLine(line, state)
                }
                // Flush last verse if using multiline format
                flushPendingVerse(state)
            }
        } catch (e: Exception) {
            recordLoadFailure(
                e,
                resourcePath,
                parsedAnything = operatorBible.isNotEmpty() || state.headerOrder.isNotEmpty(),
            )
        }

        rowReport = state.rows.report()

        // Outside the try: on a module that stops being readable partway through, the books and
        // verses that did parse are still indexed and still shown, as far as they go.
        buildBooksFrom(state, bookNames)

        // Store full title and abbreviation
        this.bibleTitle = state.bibleTitle
            ?: resourcePath.substringBeforeLast(".").substringAfterLast("/").substringAfterLast("\\")
        bibleAbbreviation = extractBibleAbbreviation(state.bibleTitle, resourcePath)

        // Build chapter index for O(1) lookup in getChapter()
        buildChapterIndex()
    }

    /** Everything one .spb scan accumulates, so a failure partway through still has it. */
    private class SpbParseState {
        val bookChapterMap = mutableMapOf<Int, MutableSet<Int>>()
        val headerOrder = mutableListOf<Int>()
        val parsedBookNames = mutableMapOf<Int, String>()
        var bibleTitle: String? = null
        var currentCode: String? = null
        val pendingText = StringBuilder()
        var headerParsed = false
        val rows = SpbRowChecker()
    }

    private fun parseSpbLine(line: String, state: SpbParseState) {
        // Extract Bible title from ##Title: line
        if (line.startsWith("##Title:")) {
            state.bibleTitle = line.substring(TITLE_PREFIX_LENGTH).trim()
            return
        }
        // Skip other metadata lines
        if (line.startsWith("##")) return
        if (!state.headerParsed && line.isNotEmpty() && parseSpbHeaderLine(line, state)) return
        // Skip separator line
        if (line.startsWith("-----")) {
            state.headerParsed = true
            return
        }
        if (parseSpbVerseLine(line, state)) return
        parseSpbLegacyLine(line, state)
    }

    /** True once the line has been consumed as a book header or as the end of the header block. */
    private fun parseSpbHeaderLine(line: String, state: SpbParseState): Boolean {
        val headerMatch = SPB_BOOK_HEADER_REGEX.matchEntire(line)
        if (headerMatch != null) {
            val bookId = headerMatch.groupValues[1].toInt()
            state.headerOrder.add(bookId)
            state.parsedBookNames[bookId] = headerMatch.groupValues[2].trim()
            return true
        }
        // Check if we've reached the separator line (-----) or first verse
        if (line.startsWith("-----") || line.startsWith("B")) {
            state.headerParsed = true
            // A separator is done with here; a line starting with B is still a verse to process.
            return line.startsWith("-----")
        }
        return false
    }

    private fun parseSpbVerseLine(line: String, state: SpbParseState): Boolean {
        val verseMatch = SPB_VERSE_LINE_REGEX.matchEntire(line) ?: return false
        val code = verseMatch.groupValues[1]
        // Code numbers from BXXXCXXXVXXX (internal/Hebrew numbering)
        val codeBook = verseMatch.groupValues[2].toInt()
        val codeChapter = verseMatch.groupValues[3].toInt()
        // Display reference numbers (native numbering, e.g. LXX for Russian)
        val b = verseMatch.groupValues[5].toInt()
        val ch = verseMatch.groupValues[6].toInt()
        addVerse(
            state,
            BibleVerse(
                verseId = code,
                book = b,
                chapter = ch,
                verseNumber = verseMatch.groupValues[VERSE_GROUP_NUMBER].toInt(),
                verseText = verseMatch.groupValues[VERSE_GROUP_TEXT].trim(),
            ),
        )
        // Map code reference to display reference for cross-Bible lookups
        codeToDisplayMap[chapterKey(codeBook, codeChapter)] = chapterKey(b, ch)
        state.currentCode = null
        state.pendingText.setLength(0)
        return true
    }

    /** Fallback for older SPB format: a bare code line followed by its text on the lines after it. */
    private fun parseSpbLegacyLine(line: String, state: SpbParseState) {
        if (SPB_CODE_REGEX.matchEntire(line) != null) {
            flushPendingVerse(state)
            state.currentCode = line
            state.pendingText.setLength(0)
        } else if (state.currentCode != null) {
            if (state.pendingText.isNotEmpty()) state.pendingText.append("\n")
            state.pendingText.append(line)
        }
    }

    private fun flushPendingVerse(state: SpbParseState) {
        val code = state.currentCode ?: return
        val prev = SPB_CODE_REGEX.matchEntire(code) ?: error("Invalid verse code: $code")
        addVerse(
            state,
            BibleVerse(
                verseId = code,
                book = prev.groupValues[1].toInt(),
                chapter = prev.groupValues[2].toInt(),
                verseNumber = prev.groupValues[REGEX_GROUP_THIRD].toInt(),
                verseText = state.pendingText.toString().trim(),
            ),
        )
    }

    /** Records one parsed verse, and notes that its chapter exists. */
    private fun addVerse(state: SpbParseState, verse: BibleVerse) {
        operatorBible.add(verse)
        state.bookChapterMap.getOrPut(verse.book) { mutableSetOf() }.add(verse.chapter)
    }

    /** Book list in header order first, then any book seen only in verse data. */
    private fun buildBooksFrom(state: SpbParseState, bookNames: List<String>) {
        val headerBookIds = state.headerOrder.toSet()
        val maxBook = state.bookChapterMap.keys.maxOrNull() ?: 0
        val fromVerses = (1..maxBook).filter { it !in headerBookIds && state.bookChapterMap.containsKey(it) }
        for (b in state.headerOrder + fromVerses) {
            val fromHeader = state.parsedBookNames[b]?.takeIf { b in headerBookIds }
            val name = fromHeader?.takeUnless(::isPlaceholderBookName)
                ?: bookNames.getOrNull(b - 1)
                ?: fromHeader
                ?: "Book $b"
            books.add(
                BibleBook(
                    book = name,
                    bookId = b.toString(),
                    chapterCount = state.bookChapterMap[b]?.maxOrNull() ?: 0,
                    abbreviation = generateAbbreviation(name),
                ),
            )
        }
    }

    /** Lays [edits] over the loaded verses (see [VerseEdit]) and rebuilds the lookups over them. */
    fun applyVerseEdits(edits: List<VerseEdit>) {
        if (edits.isEmpty()) return
        val next = overlaid(operatorBible, edits)
        operatorBible.clear()
        operatorBible.addAll(next)
        buildChapterIndex()
    }

    private fun buildChapterIndex() {
        chapterIndex.clear()
        codeIndex.clear()
        rowOrder.clear()
        // Group verses by (book, chapter) preserving their parsed order
        val grouped = LinkedHashMap<Long, MutableList<BibleVerse>>()
        for ((position, verse) in operatorBible.withIndex()) {
            grouped.getOrPut(chapterKey(verse.book, verse.chapter)) { mutableListOf() }.add(verse)
            rowOrder[verse] = position
        }
        chapterIndex.putAll(grouped)
        numbered = numberedCodes(chapterIndex)
        // Index by code so a code reference resolves to this Bible's own display numbering exactly,
        // regardless of the code→display chapter map.
        for (verse in operatorBible) {
            codesOf(verse).forEach { code -> codeIndex.getOrPut(code) { mutableListOf() }.add(verse) }
        }
    }

    /** The codes [row] holds: its own, or the KJV verses it holds in another numbering (see [numbered]). */
    internal fun codesOf(row: BibleVerse): List<String> = numbered[row] ?: listOf(row.verseId)

    /** The module's books in header order, or empty when nothing has been loaded yet. */
    fun getBooks(): List<String> = books.map { it.shownName }

    private val BibleBook.shownName: String get() = bookNameOverrides[bookId] ?: book

    fun getChapter(book: Int, chapter: Int): ChapterResult {
        val previewIds = mutableListOf<String>()
        val verseList = mutableListOf<String>()

        // O(1) lookup via pre-built index — no full scan needed
        val verses = chapterIndex[chapterKey(book, chapter)] ?: emptyList()

        var verseOld = 0
        for (bv in verses) {
            val verse = bv.verseNumber
            val verseText: String
            val id: String
            if (verse == verseOld) {
                verseText = "${verseList.last().substringAfter(". ")} ${bv.verseText}".trim()
                id = "${previewIds.last()},${bv.verseId}"
                verseList.removeLast()
                previewIds.removeLast()
            } else {
                verseText = bv.verseText
                id = bv.verseId
            }
            verseList.add("$verse. $verseText")
            previewIds.add(id)
            verseOld = verse
        }

        return ChapterResult(previewIds = previewIds.toList(), verses = verseList.toList())
    }

    fun searchBible(allWords: Boolean, searchExp: Regex): List<BibleSearch> {
        return searchBibleInternal(allWords, searchExp)
    }

    fun searchBible(allWords: Boolean, searchExp: Regex, book: Int): List<BibleSearch> {
        return searchBibleInternal(allWords, searchExp, book)
    }

    fun searchBible(allWords: Boolean, searchExp: Regex, book: Int, chapter: Int): List<BibleSearch> {
        return searchBibleInternal(allWords, searchExp, book, chapter)
    }

    private fun searchBibleInternal(
        allWords: Boolean,
        searchExp: Regex,
        book: Int? = null,
        chapter: Int? = null,
    ): List<BibleSearch> = CrashReporter.trace("bible.search", "Search Bible") {
        val returnResults = mutableListOf<BibleSearch>()
        var sw = searchExp.pattern
        sw = sw.replace("\\b(", "").replace(")\\b", "")

        // Precompile per-word regexes outside the loop
        val wordRegexes = if (allWords) {
            sw.split("|").map { word ->
                Regex("\\b${Regex.escape(word)}\\b", RegexOption.IGNORE_CASE)
            }
        } else {
            emptyList()
        }

        operatorBible
            .filter { bv ->
                val matchesText = searchExp.containsMatchIn(bv.verseText)
                val matchesBook = book == null || bv.book == book
                val matchesChapter = chapter == null || bv.chapter == chapter
                matchesText && matchesBook && matchesChapter
            }
            .forEach { bv ->
                if (allWords) {
                    if (wordRegexes.all { it.containsMatchIn(bv.verseText) }) {
                        addSearchResult(bv, returnResults)
                    }
                } else {
                    addSearchResult(bv, returnResults)
                }
            }

        returnResults
    }

    private val bookIdToName: Map<String, String> get() =
        books.associate { it.bookId to it.shownName }

    private fun addSearchResult(bv: BibleVerse, bsl: MutableList<BibleSearch>) {
        val bookName = bookIdToName[bv.book.toString()] ?: ""
        val chapter = bv.chapter.toString()
        val verse = bv.verseNumber.toString()

        bsl.add(
            BibleSearch(
                book = bookName,
                chapter = chapter,
                verse = verse,
                verseText = "$bookName $chapter:$verse ${bv.verseText}",
                bookId = bv.book,
                chapterNumber = bv.chapter,
                verseNumber = bv.verseNumber,
                matchedText = bv.verseText,
            ),
        )
    }

    fun getBookCount(): Int {
        return books.size
    }

    fun getChapterCount(bookIndex: Int): Int {
        // bookIndex is zero-based in the UI; our books list is 0-based
        val b = books.getOrNull(bookIndex)
        return b?.chapterCount ?: 0
    }

    /**
     * The last verse number the chapter prints, which is how far a list of its verses runs. Not the
     * number of rows: a verse can be stored as several rows (see [getCodeIds]).
     */
    fun getVerseCountForChapter(book: Int, chapter: Int): Int =
        chapterIndex[chapterKey(book, chapter)]?.maxOfOrNull { it.verseNumber } ?: 0

    /**
     * The book name, text and first code of the verse printed as [book] [chapter]:[verseNumber]; null
     * when there is none. A verse stored as several rows reads as all of them, as [getChapter] shows it.
     */
    fun getVerseDetails(book: Int, chapter: Int, verseNumber: Int): Triple<String, String, String>? {
        val rows = rowsPrintedAs(book, chapter, verseNumber).ifEmpty { return null }
        val bookName = books.firstOrNull { it.bookId == book.toString() }?.shownName ?: "Book $book"
        return Triple(bookName, joinedText(rows), rows.first().verseId)
    }

    /** The rows printed as [book] [chapter]:[verseNumber], in reading order. */
    internal fun rowsPrintedAs(book: Int, chapter: Int, verseNumber: Int): List<BibleVerse> =
        chapterIndex[chapterKey(book, chapter)]?.filter { it.verseNumber == verseNumber }.orEmpty()

    /** Every row carrying the code [codeId] exactly, in reading order. */
    internal fun rowsWithCode(codeId: String): List<BibleVerse> = codeIndex[codeId].orEmpty()

    /** Where [row], one of this module's rows, sits in its reading order. */
    internal fun readingPosition(row: BibleVerse): Int = rowOrder.getValue(row)

    /**
     * Returns the raw list of [BibleVerse] objects for the given book+chapter.
     * O(1) via chapterIndex — safe to call from any thread and does NOT mutate any state.
     */
    fun getChapterVerses(book: Int, chapter: Int): List<BibleVerse> =
        chapterIndex[chapterKey(book, chapter)] ?: emptyList()

    /**
     * Returns the book name for the given 1-based book id, or null if not found.
     */
    fun getBookName(bookId: Int): String? = books.firstOrNull { it.bookId == bookId.toString() }?.shownName

    /**
     * Returns the short form of the book name for the given 1-based book id, or null if not found.
     *
     * In the module's own language, since it is derived from the name the module gives the book —
     * which is what a reference shown beside this module's verse text has to be written in.
     */
    fun getBookAbbreviation(bookId: Int): String? {
        val key = bookId.toString()
        return bookNameOverrides[key]?.let(::generateAbbreviation)
            ?: books.firstOrNull { it.bookId == key }?.abbreviation?.takeIf { it.isNotBlank() }
    }

    /**
     * Returns the SPB book ID for the given 0-based display index.
     */
    fun getBookId(displayIndex: Int): Int =
        books.getOrNull(displayIndex)?.bookId?.toIntOrNull() ?: (displayIndex + 1)

    /**
     * Returns the SPB book ID for the given book name (as returned by [getBookName]/[getCanonicalBooks]),
     * or null if not found. Used to compute a canonical code reference (see [getCodeReference]) from a
     * plain book name — e.g. when broadcasting a live verse over Instance Link, where only the name
     * crosses the wire, not this Bible's internal book ID.
     */
    fun getBookIdByName(name: String): Int? =
        books.firstOrNull { it.shownName == name || it.book == name }?.bookId?.toIntOrNull()

    /**
     * Returns the 0-based display index for the given canonical book ID, or -1 if not found.
     * Falls back to (bookId - 1) for Bibles where the internal numbering matches canonical order.
     */
    fun getDisplayIndexForBookId(bookId: Int): Int {
        val direct = books.indexOfFirst { it.bookId == bookId.toString() }
        return if (direct >= 0) direct else (bookId - 1)
    }

    /**
     * Extracts the internal code book/chapter/verse from a verseId like "B019C023V001", or from a
     * piece code like "B047C010V0050" (the verse it is a piece of).
     * Returns (book, chapter, verse) or null if the format doesn't match.
     */
    fun parseVerseCode(verseId: String): Triple<Int, Int, Int>? {
        // A piece code (`V0050`) reads as the verse it is a piece of.
        val m = VERSE_CODE_REGEX.matchEntire(verseId) ?: return null
        return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[REGEX_GROUP_THIRD].toInt())
    }

    /**
     * Returns the internal code book/chapter/verse for a given display reference in this Bible.
     * Used to cross-reference between Bibles with different numbering systems.
     */
    fun getCodeReference(book: Int, chapter: Int, verseNumber: Int): Triple<Int, Int, Int>? {
        val verse = chapterIndex[chapterKey(book, chapter)]
            ?.firstOrNull { it.verseNumber == verseNumber } ?: return null
        return parseVerseCode(codesOf(verse).first())
    }

    /**
     * Looks up a verse by its internal code reference (BXXXCXXXVXXX numbering),
     * translating to this Bible's display numbering first.
     * Returns: (bookName, verseText, verseId, displayChapter, displayVerse)
     */
    data class CodeLookupResult(
        val bookName: String,
        val verseText: String,
        val verseId: String,
        val displayChapter: Int,
        val displayVerse: Int,
    )

    fun getVerseDetailsByCode(codeBook: Int, codeChapter: Int, codeVerse: Int): CodeLookupResult? {
        // Preferred: resolve the exact verse by its internal code id. This yields this Bible's
        // own display book/chapter/verse directly, so a translation with different numbering
        // (e.g. Synodal Psalm 135 vs KJV 136) always shows its native reference — never the
        // incoming code number.
        val codeId = "B%03dC%03dV%03d".format(codeBook, codeChapter, codeVerse)
        codeIndex[codeId]?.firstOrNull()?.let { bv ->
            val bookName = books.firstOrNull { it.bookId == bv.book.toString() }?.shownName ?: "Book ${bv.book}"
            return CodeLookupResult(bookName, bv.verseText, bv.verseId, bv.chapter, bv.verseNumber)
        }

        // Fallback: map the code chapter to a display chapter, then look up the verse there.
        val displayKey = codeToDisplayMap[chapterKey(codeBook, codeChapter)]
        val displayBook: Int
        val displayChapter: Int
        if (displayKey != null) {
            displayBook = (displayKey shr CHAPTER_KEY_BOOK_SHIFT).toInt()
            displayChapter = (displayKey and CHAPTER_KEY_CHAPTER_MASK).toInt()
        } else {
            displayBook = codeBook
            displayChapter = codeChapter
        }
        val result = getVerseDetails(displayBook, displayChapter, codeVerse) ?: return null
        return CodeLookupResult(result.first, result.second, result.third, displayChapter, codeVerse)
    }

    // Diagnostic helper: number of parsed verses from SPB
    fun getVerseCount(): Int {
        return operatorBible.size
    }

    /**
     * Get Bible translation abbreviation (e.g., "RSV", "KJV")
     */
    fun getBibleAbbreviation(): String = abbreviationOverride ?: bibleAbbreviation

    fun getBibleTitle(): String = titleOverride ?: bibleTitle

    /** What the module's own header says it is called, whatever it has since been renamed to. */
    fun getModuleTitle(): String = bibleTitle

    /**
     * Renames this loaded module to what the operator calls it.
     *
     * The two are independent, so a church can rename the translation without touching the
     * abbreviation that labels every verse on screen, or the other way round; a blank or null
     * argument is not a rename to nothing but a return to what the module calls itself, which is
     * what makes emptying the settings field the way to undo one.
     *
     * Applied over the parse rather than into it: the `.spb` on disk is left exactly as downloaded,
     * and the same file loaded elsewhere without the override still reads as itself.
     */
    fun applyNameOverride(name: String?, abbreviation: String?) {
        titleOverride = name?.trim()?.takeIf { it.isNotEmpty() }
        abbreviationOverride = abbreviation?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Shows each book id in [overrides] under its name; like a rename, the file stays as it is. */
    fun applyBookNameOverrides(overrides: Map<Int, String>) {
        bookNameOverrides = overrides
            .mapValues { it.value.trim() }
            .filterValues { it.isNotEmpty() }
            .mapKeys { it.key.toString() }
    }

    companion object {
        /** Title and testament coverage of an SPB file, read without parsing any verse data. */
        data class TranslationSummary(val title: String?, val hasOldTestament: Boolean, val hasNewTestament: Boolean)

        // Canonical book numbering used throughout the .spb format: 1-39 = Old Testament,
        // 40-66 = New Testament (see the header book-list lines this reads).
        private val OLD_TESTAMENT_BOOK_IDS = 1..39
        private val NEW_TESTAMENT_BOOK_IDS = 40..66

        /**
         * How far in to keep looking for header content: the `##` block plus a full 66-book list,
         * with room to spare. The stop conditions below (`-----`, a verse line) are what normally
         * ends the scan; this is the backstop for a module that has neither, where without it a
         * "header scan" would read the whole multi-megabyte file.
         */
        const val HEADER_SCAN_LINE_LIMIT = 120

        /**
         * Far enough to pass the `##` block of any real module, and the limit the title-only callers
         * use. A title further in than this is not looked for -- scanning a folder of large modules
         * for one would stall the pickers that do it per file.
         */
        const val TITLE_SCAN_LINE_LIMIT = 10

        /**
         * Fast path like [loadBooksOnly]: reads only the header block of an SPB file -- its
         * `##Title:` line and which book IDs appear -- stopping at the first verse line, so a
         * caller can show a translation's title and OT/NT coverage without the full verse parse
         * [loadFromSpb] requires.
         *
         * [maxLines] bounds how far in it will look. A caller that only wants the title can pass
         * [TITLE_SCAN_LINE_LIMIT] and skip the book list entirely.
         */
        private class SummaryScan {
            var title: String? = null
            var hasOld = false
            var hasNew = false
        }

        private fun openSummaryReader(resourcePath: String): java.io.BufferedReader? {
            val inputStream = Thread.currentThread().contextClassLoader.getResourceAsStream(resourcePath)
            if (inputStream != null) return inputStream.bufferedReader(StandardCharsets.UTF_8)
            val path = Paths.get(resourcePath)
            if (!Files.exists(path)) return null
            return Files.newBufferedReader(path, StandardCharsets.UTF_8)
        }

        private fun scanSummaryLine(line: String, scan: SummaryScan) {
            // The converter writes a TAB after the colon and hand-made modules often write a
            // space, so the separator is trimmed, not counted.
            if (line.startsWith("##Title:")) scan.title = line.removePrefix("##Title:").trim()
            if (line.startsWith("##") || line.isEmpty()) return
            when (SPB_BOOK_HEADER_REGEX.matchEntire(line)?.groupValues?.get(1)?.toIntOrNull()) {
                in OLD_TESTAMENT_BOOK_IDS -> scan.hasOld = true
                in NEW_TESTAMENT_BOOK_IDS -> scan.hasNew = true
                else -> Unit
            }
        }

        fun readTranslationSummary(
            resourcePath: String,
            maxLines: Int = HEADER_SCAN_LINE_LIMIT,
        ): TranslationSummary? {
            try {
                val reader = openSummaryReader(resourcePath) ?: return null
                val scan = SummaryScan()
                reader.use { r ->
                    r.lineSequence()
                        .take(maxLines)
                        .map { it.trimEnd('\r', '\n') }
                        .takeWhile { !it.startsWith("-----") && !it.startsWith("B") }
                        .forEach { line -> scanSummaryLine(line, scan) }
                }
                return TranslationSummary(scan.title, scan.hasOld, scan.hasNew)
            } catch (_: Exception) {
                return null
            }
        }
    }
}
