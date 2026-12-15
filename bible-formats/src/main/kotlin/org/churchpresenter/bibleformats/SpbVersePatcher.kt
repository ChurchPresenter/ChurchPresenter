package org.churchpresenter.bibleformats

import org.churchpresenter.bible.checkSpbRows
import java.io.File

object SpbVersePatcher {

    /** A verse row is `id, book, chapter, verse, text` -- five tab-separated columns. */
    private const val VERSE_COLUMNS = 5
    private const val COLUMN_BOOK = 1
    private const val COLUMN_CHAPTER = 2
    private const val COLUMN_VERSE = 3
    private const val COLUMN_TEXT = 4
    private const val BACKUP_SUFFIX = ".bak"

    /**
     * Applies all known corrections to an SPB file in-place:
     *   1. Merges consecutive verse lines that share the same ID and verse (split superscriptions).
     *   2. Fixes wrong verse IDs listed in VersePatches.ID_CORRECTIONS.
     *   3. Fixes truncated verse texts listed in VersePatches.PATCHES.
     *   4. Inserts verses missing entirely, listed in VersePatches.MISSING_VERSES.
     *
     * A verse id with a fourth verse digit (`V0050`) is left as it is: it is a piece of a verse, which
     * the app reads (see `CodePassage.kt` in `:bible`), not a stray zero to cut off.
     *
     * When anything changes, the file as it was is first copied beside it as `<name>.spb.bak`. An
     * existing `.bak` is kept, so running this twice never overwrites the original.
     *
     * Returns the total number of changes made.
     */
    fun applyPatches(spbFile: File): Int {
        val rawLines = spbFile.readText(Charsets.UTF_8).split("\n")

        // Split into header lines (up to and including "-----") and verse lines.
        val separatorIndex = rawLines.indexOfFirst { it.trimEnd() == "-----" }
        val headerLines = if (separatorIndex >= 0) rawLines.subList(0, separatorIndex + 1) else rawLines
        val verseLines = if (separatorIndex >= 0) rawLines.subList(separatorIndex + 1, rawLines.size) else emptyList()

        var patchCount = 0
        val deduped = mergeSplitVerses(verseLines) { patchCount++ }
        val idFixed = correctVerseIds(deduped) { patchCount++ }
        val textFixed = correctVerseTexts(idFixed) { patchCount++ }.toMutableList()
        insertMissingVerses(textFixed) { patchCount++ }

        if (patchCount > 0) {
            val backup = File(spbFile.path + BACKUP_SUFFIX)
            if (!backup.exists()) spbFile.copyTo(backup)
            spbFile.writeText((headerLines + textFixed).joinToString("\n"), Charsets.UTF_8)
        }
        return patchCount
    }

    /** The display book, chapter and verse columns of a row's parts. */
    private val List<String>.display: List<String> get() = subList(COLUMN_BOOK, COLUMN_TEXT)

    /**
     * Pass 1: merges consecutive rows that share a verse ID and the verse they print.
     *
     * A superscription split off from its verse arrives as two rows with the same ID, and the app
     * shows one row per verse — so the second is appended to the first rather than shown alone. Two
     * rows that share an ID but print different verses (Ohienko's Revelation 12:18 and 13:1) are two
     * verses holding the same words of another translation, and stay apart.
     */
    private fun mergeSplitVerses(verseLines: List<String>, patched: () -> Unit): List<String> {
        val deduped = mutableListOf<String>()
        for (line in verseLines) {
            val parts = line.split("\t", limit = VERSE_COLUMNS).takeIf { it.size >= VERSE_COLUMNS }
            val previousIndex = deduped.indexOfLast { it.isNotBlank() }
            val previousParts = deduped.getOrNull(previousIndex)?.split("\t", limit = VERSE_COLUMNS)
                ?.takeIf { it.size >= VERSE_COLUMNS }
            if (parts == null || previousParts == null || !sameVerse(previousParts, parts)) {
                deduped.add(line)
                continue
            }
            deduped[previousIndex] = previousParts.take(COLUMN_TEXT).joinToString("\t") +
                "\t${previousParts[COLUMN_TEXT].trimEnd()} ${parts[COLUMN_TEXT]}"
            patched()
        }
        return deduped
    }

    /** Whether two rows are one verse written twice: the same code, printing the same verse. */
    private fun sameVerse(previous: List<String>, row: List<String>): Boolean =
        row[0].startsWith("B") && previous[0] == row[0] && previous.display == row.display

    /** Pass 2: rewrites the verse IDs known to be corrupted, leaving the rest of the row alone. */
    private fun correctVerseIds(lines: List<String>, patched: () -> Unit): List<String> = lines.map { line ->
        if (line.isBlank()) return@map line
        val id = line.substringBefore('\t')
        val corrected = VersePatches.ID_CORRECTIONS[id] ?: return@map line
        patched()
        corrected + line.removePrefix(id)
    }

    /** Pass 3: replaces the verse texts known to be truncated or mis-worded. */
    private fun correctVerseTexts(lines: List<String>, patched: () -> Unit): List<String> = lines.map { line ->
        val parts = line.split("\t", limit = VERSE_COLUMNS)
        if (line.isBlank() || parts.size < VERSE_COLUMNS) return@map line
        val bookNum = parts[COLUMN_BOOK].toIntOrNull() ?: return@map line
        val chapNum = parts[COLUMN_CHAPTER].toIntOrNull() ?: return@map line
        val versNum = parts[COLUMN_VERSE].toIntOrNull() ?: return@map line
        val patch = VersePatches.PATCHES[Triple(bookNum, chapNum, versNum)] ?: return@map line

        val currentText = parts[COLUMN_TEXT].trimEnd('\r')
        if (!patch.applies(currentText)) return@map line
        patched()
        parts.take(COLUMN_TEXT).joinToString("\t") + "\t${patch.correctedText}"
    }

    /**
     * Whether this patch is the one for [currentText].
     *
     * A patch that names the wording it replaces only applies to that wording; one that completes a
     * truncated verse only applies to text the corrected version starts with. Everything else is
     * another translation of the same verse, and completing it from this one would be a
     * mistranslation.
     */
    private fun VersePatch.applies(currentText: String): Boolean = when {
        matchText != null -> currentText == matchText
        minimumPrefixLength > 0 && currentText.length < minimumPrefixLength -> false
        currentText == correctedText -> false
        else -> correctedText.startsWith(currentText)
    }

    /** Pass 4: inserts the verses a file leaves out entirely, after the verse they follow. */
    private fun insertMissingVerses(lines: MutableList<String>, patched: () -> Unit) {
        for (missing in VersePatches.MISSING_VERSES) {
            val alreadyPresent = lines.any { it.substringBefore('\t') == missing.verseId }
            val insertAfter = lines.indexOfLast { line -> line.follows(missing) }
            if (alreadyPresent || insertAfter < 0) continue
            lines.add(
                insertAfter + 1,
                listOf(
                    missing.verseId, missing.bookNum, missing.displayChap, missing.displayVers, missing.verseText,
                ).joinToString("\t"),
            )
            patched()
        }
    }

    /** Whether this row is the verse [missing] is inserted after. */
    private fun String.follows(missing: MissingVersePatch): Boolean {
        val parts = split("\t", limit = VERSE_COLUMNS)
        return isNotBlank() && parts.size >= COLUMN_TEXT &&
            parts[COLUMN_BOOK].toIntOrNull() == missing.bookNum &&
            parts[COLUMN_CHAPTER].toIntOrNull() == missing.displayChap &&
            parts[COLUMN_VERSE].toIntOrNull() == missing.insertAfterDisplayVers
    }
}

/**
 * How many verse rows of [spbFile] have an id the app cannot read: none in a sound file, and after
 * [SpbVersePatcher.applyPatches] the ones it could not repair without guessing.
 */
fun malformedSpbIdCount(spbFile: File): Int = spbFile.useLines(Charsets.UTF_8) { checkSpbRows(it).total }
