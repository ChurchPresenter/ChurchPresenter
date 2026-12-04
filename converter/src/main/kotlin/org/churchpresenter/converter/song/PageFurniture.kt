package org.churchpresenter.converter.song

/** The running headers and footers of a printed document, which are not lyrics. */
internal object PageFurniture {

    /** How many non-blank lines at the top and bottom of a page can be a running header or footer. */
    private const val PAGE_EDGE_LINES = 3

    /** A line that is only a page number: `3`, `Page 3`, `3 / 7`, `Page 3 of 7`. */
    private val PAGE_NUMBER = Regex("""(?i)^(?:page\s*)?\d+(?:\s*(?:/|of)\s*\d+)?$""")

    /** The footer Word prints from its file-name field: `Song.docx / 1`. */
    private val FILE_NAME_FOOTER = Regex("""(?i)^\S.*\.(?:docx?|odt|rtf|pages|pdf)\s*/\s*\d+$""")

    /**
     * The [pages] joined, without the running headers and footers a printed sheet carries.
     *
     * Dropped: a page number on its own line, Word's file-name footer, and a line near a page's
     * top or bottom that recurs at the edge of another page with only its numbers changed. A line
     * repeated word for word — a chorus — is never dropped, and neither is a section label
     * (`Verse 1` heading one page, `Verse 2` the next).
     */
    fun strip(pages: List<String>): String {
        val edges = pages.map { page -> edgeLines(page.lines()) }
        val running = edges.flatMap { it.toList() }
            .filter { LyricBlocks.headingOf(it) == null }
            .groupBy { it.replace(Regex("""\d+"""), "#") }
            .filterValues { versions -> versions.distinct().size > 1 }
            .values.flatten().toSet()
        return pages.joinToString("\n") { page ->
            page.lines().filterNot { line ->
                val trimmed = line.trim()
                trimmed in running || PAGE_NUMBER.matches(trimmed) || FILE_NAME_FOOTER.matches(trimmed)
            }.joinToString("\n")
        }
    }

    private fun edgeLines(lines: List<String>): Set<String> {
        val nonBlank = lines.map { it.trim() }.filter { it.isNotEmpty() }
        return (nonBlank.take(PAGE_EDGE_LINES) + nonBlank.takeLast(PAGE_EDGE_LINES)).toSet()
    }
}
