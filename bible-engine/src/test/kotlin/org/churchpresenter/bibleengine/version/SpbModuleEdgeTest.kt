package org.churchpresenter.bibleengine.version

import org.churchpresenter.bibleengine.Config
import org.churchpresenter.bibleengine.bible.Script
import org.churchpresenter.bibleengine.bible.SpbLoader
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Modules that are untidy, thin or only partly alike: what is read from them, and which are kept apart. */
class SpbModuleEdgeTest {

    private lateinit var dir: File
    private var savedRoot = ""
    private var savedLabels = emptyList<String>()

    @BeforeTest fun setUp() {
        dir = Files.createTempDirectory("ble-spb-edge").toFile()
        savedRoot = Config.bibleRoot
        savedLabels = Config.versionCorpusLabels
        Config.bibleRoot = dir.absolutePath
    }

    @AfterTest fun tearDown() {
        Config.bibleRoot = savedRoot
        Config.versionCorpusLabels = savedLabels
        dir.deleteRecursively()
    }

    private fun code(chapter: Int, verse: Int) = "B040C%03dV%03d".format(chapter, verse)

    private fun row(chapter: Int, verse: Int, text: String) = "${code(chapter, verse)}\t40\t$chapter\t$verse\t$text"

    private fun module(
        name: String,
        rows: List<String>,
        header: List<String> = listOf("40\tMatthew\t28"),
        lineEnd: String = "\n",
    ): File = File(dir, name).apply {
        val top = listOf("##Title:$nameWithoutExtension", "##Abbreviation:$nameWithoutExtension")
        writeText((top + header + "-----" + rows).joinToString(lineEnd), Charsets.UTF_8)
    }

    private fun index(file: File) = assertNotNull(SpbVersionIndex.build(file, mutableMapOf()))

    private fun textAt(index: SpbVersionIndex, chapter: Int, verse: Int) =
        index.text(assertNotNull(SpbVersionIndex.packCode(code(chapter, verse))))

    // ── Looking a verse up across modules ─────────────────────────────────────

    @Test fun `a verse is rendered by every module that has it, and by no other`() {
        val long = module("LONG", (1..12).map { row(1, it, "long $it") })
        val short = module("SHORT", (1..11).map { row(1, it, "short $it") })
        val corpus = SpbVersionCorpus(listOf(index(long), index(short)))

        assertEquals(listOf("long 3", "short 3"), corpus.rendering(code(1, 3)).map { it.text })
        assertEquals(listOf("LONG"), corpus.rendering(code(1, 12)).map { it.label })
        assertTrue(corpus.rendering(code(9, 9)).isEmpty())
    }

    @Test fun `a repeated verse is answered from memory`() {
        val file = module("ONE", (1..12).map { row(1, it, "text $it") })
        val corpus = SpbVersionCorpus(listOf(index(file)))
        val first = corpus.rendering(code(1, 1))

        assertTrue(file.delete())

        assertSame(first, corpus.rendering(code(1, 1)))
        assertTrue(corpus.rendering(code(1, 2)).isEmpty(), "a verse not asked for before needs the file")
    }

    @Test fun `a code that is not a verse is rendered by nothing`() {
        val corpus = SpbVersionCorpus(listOf(index(module("ONE", (1..12).map { row(1, it, "text $it") }))))

        assertTrue(corpus.rendering("Matthew 1:1").isEmpty())
    }

    // ── Untidy files ──────────────────────────────────────────────────────────

    @Test fun `rows that are not verses are passed over`() {
        val good = (1..12).map { row(1, it, "text $it") }
        val broken = listOf(
            "a stray note",
            "",
            "B",
            "${code(2, 1)}\t40\t2\t1",
            "${code(2, 2)}\t40\t2\t2\t",
            "B040CxxxV003\t40\t2\t3\tbad chapter",
        )
        val index = index(module("UNTIDY", broken + good))

        assertEquals(good.size, index.codes().size)
        assertNull(textAt(index, 2, 1), "a row with no text field")
        assertNull(textAt(index, 2, 2), "a row whose text is empty")
        assertEquals("text 7", textAt(index, 1, 7))
    }

    @Test fun `windows line ends are not part of the verse`() {
        val index = index(module("WIN", (1..12).map { row(1, it, "text $it") }, lineEnd = "\r\n"))

        assertEquals("text 5", textAt(index, 1, 5))
        assertEquals(Script.LATIN, index.script)
    }

    @Test fun `verses out of order are still found`() {
        val index = index(module("MIXED", (12 downTo 1).map { row(1, it, "text $it") }))

        assertEquals("text 1", textAt(index, 1, 1))
        assertEquals("text 12", textAt(index, 1, 12))
    }

    @Test fun `text in neither latin nor cyrillic letters is its own script`() {
        val index = index(module("GRK", (1..12).map { row(1, it, "Βίβλος γενέσεως") }))

        assertEquals(Script.OTHER, index.script)
    }

    @Test fun `a book list with odd rows keeps only the real books`() {
        val header = listOf(
            "##Information:anything",
            "",
            " indented\tMatthew\t28",
            "\ttabbed\t28",
            "40\tMatthew",
            "forty\tMatthew\t28",
            "40\tMatthew\tmany",
            "40\t \t28",
            "40\tMatthew\t28",
        )
        module("BOOKS.spb", (1..20).map { row(1, it, "text $it") }, header)

        val books = SpbLoader.loadSelected(listOf("BOOKS.spb")).single().books

        assertEquals(listOf("Matthew"), books.map { it.name })
    }

    // ── Which modules count as the same version ───────────────────────────────

    /** Twelve verses in [chapter] of six words each, enough to tell two versions apart by. */
    private fun wordy(chapter: Int, word: String) =
        (1..12).map { v -> row(chapter, v, (1..6).joinToString(" ") { "$word${LETTERS[v]}${LETTERS[it]}" }) }

    private fun kept(vararg files: File) = VersionCorpusLoader.collapseDuplicates(files.map(::index)).map { it.label }

    @Test fun `modules with no verse in common are both kept`() {
        assertEquals(listOf("ONE", "TWO"), kept(module("ONE", wordy(1, "first")), module("TWO", wordy(2, "second"))))
    }

    @Test fun `modules too short to compare are both kept, however alike`() {
        val rows = (1..12).map { row(1, it, "the same few words") }

        assertEquals(listOf("ONE", "TWO"), kept(module("ONE", rows), module("TWO", rows)))
    }

    @Test fun `a full module is not merged into one too short to compare`() {
        val thin = module("THIN", (1..12).map { row(1, it, "a few words") })

        assertEquals(listOf("THIN", "FULL"), kept(thin, module("FULL", wordy(1, "full"))))
    }

    @Test fun `a third copy is merged while a different version stays`() {
        val files = arrayOf(
            module("ONE", wordy(1, "same")),
            module("OTHER", wordy(1, "different")),
            module("COPY", wordy(1, "same")),
        )

        assertEquals(listOf("ONE", "OTHER"), kept(*files))
    }

    private companion object {
        const val LETTERS = "abcdefghijklmnop"
    }
}
