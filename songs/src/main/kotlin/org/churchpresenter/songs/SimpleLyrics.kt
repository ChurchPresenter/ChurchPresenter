package org.churchpresenter.songs

import org.churchpresenter.sharedui.utils.isHeaderLine
import org.churchpresenter.sharedui.utils.sectionLabelOf
import org.churchpresenter.songchords.ChordTransposer

/*
 * The simplified song editor's lyrics, as plain text, and the song file's lyrics they stand for.
 *
 * The simple form is the plain way to type a song: a section starts with its name alone on a line
 * ("Verse 1", "Chorus", "Bridge") and an empty line starts the next slide. The file form is the one
 * every other part of the app reads: `[Verse 1]` and `{Chorus}` headers -- braces marking a chorus --
 * and `[---]` between the slides of a section, with blank lines meaning nothing.
 *
 * The two convert both ways without losing anything the file form can say. A header whose name is
 * not one of the [SECTION_NAMES] stays bracketed in the simple text, since typed bare it would read
 * back as a lyric; anything else bracketed -- chords, directives, voice markup -- is left exactly as
 * written.
 */

/** The section names typed bare, optionally numbered and followed by a colon: "Verse 2", "Chorus:". */
private val SIMPLE_HEADER = Regex(
    """^(intro|verse|pre-?chorus|chorus|refrain|bridge|tag|ending|outro|interlude|instrumental|coda)""" +
        """(\s+\d+[a-z]?)?\s*:?$""",
    RegexOption.IGNORE_CASE,
)

/** The names whose sections are choruses, written in braces so the app repeats them. */
private val CHORUS_NAMES = Regex("""^(chorus|refrain)\b""", RegexOption.IGNORE_CASE)

/** Whether [line] alone on its line starts a section in the simple form. */
internal fun isSimpleHeader(line: String): Boolean = SIMPLE_HEADER.matches(line.trim())

/** The song file's lyrics as the simplified editor shows them. */
internal fun simpleTextOf(lyrics: List<String>): String {
    val out = mutableListOf<String>()
    for (raw in lyrics) {
        val line = raw.trimEnd()
        when {
            // Blank lines mean nothing in the file, but an empty line is a slide break here.
            line.isBlank() -> Unit
            ChordTransposer.isSlideBreak(line) -> if (out.isNotEmpty() && out.last().isNotEmpty()) out.add("")
            isHeaderLine(line) -> {
                if (out.isNotEmpty() && out.last().isNotEmpty()) out.add("")
                val name = sectionLabelOf(line)
                out.add(if (isSimpleHeader(name)) name else line.trim())
            }
            else -> out.add(line)
        }
    }
    return out.dropLastWhile { it.isEmpty() }.joinToString("\n")
}

/** The simplified editor's text as the song file's lyrics. */
internal fun lyricsFromSimpleText(text: String): List<String> {
    val out = mutableListOf<String>()
    // Set by an empty line once the section has words; turned into a slide break by the next lyric.
    var pendingBreak = false
    var sectionHasWords = false
    for (raw in text.lines()) {
        val line = raw.trimEnd()
        when {
            line.isBlank() -> if (sectionHasWords) pendingBreak = true
            isSimpleHeader(line) || isHeaderLine(line) -> {
                out.add(fileHeaderOf(line))
                pendingBreak = false
                sectionHasWords = false
            }
            else -> {
                if (pendingBreak) out.add(ChordTransposer.SLIDE_BREAK)
                pendingBreak = false
                out.add(line)
                sectionHasWords = true
            }
        }
    }
    return out
}

/** [line] as a file header: kept if it already is one, else bracketed -- in braces for a chorus. */
private fun fileHeaderOf(line: String): String {
    val trimmed = line.trim()
    if (isHeaderLine(trimmed)) return trimmed
    val name = trimmed.removeSuffix(":").trim().replaceFirstChar { it.uppercaseChar() }
    return if (CHORUS_NAMES.containsMatchIn(name)) "{$name}" else "[$name]"
}
