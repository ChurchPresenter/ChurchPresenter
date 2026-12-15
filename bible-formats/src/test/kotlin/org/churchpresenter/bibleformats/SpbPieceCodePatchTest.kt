package org.churchpresenter.bibleformats

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Fix Known Bible Verses leaves SoftProjector's verse codes as they are.
 *
 * Its matched Bibles mark a piece of a verse with a fourth verse digit (`V0050`) and may print one
 * code under two verses; both are how translations are lined up, so a "repair" would throw that away.
 * The rows copy the shapes of its Synodal 2 Corinthians 10 and Ohienko Revelation 12-13. Issue #1210.
 */
class SpbPieceCodePatchTest {

    private val temp: File = Files.createTempDirectory("spb-piece-code").toFile()

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun spb(vararg verseLines: String): File = File(temp, "bible.spb").also { file ->
        file.writeText(
            buildString {
                appendLine("##Title:\tTest Version")
                appendLine("-----")
                verseLines.forEach { appendLine(it) }
            },
            Charsets.UTF_8,
        )
    }

    @Test
    fun `a piece of a verse is left as it is`() {
        val file = spb(
            "B047C010V004\t47\t10\t4\tFour",
            "B047C010V005\t47\t10\t4\tand the start of five",
            "B047C010V0050\t47\t10\t5\tFive",
        )
        val before = file.readText()

        assertEquals(0, SpbVersePatcher.applyPatches(file))

        assertEquals(before, file.readText())
        assertFalse(File(file.path + ".bak").exists(), "nothing changed, so nothing was copied")
        assertEquals(0, malformedSpbIdCount(file), "and nothing is counted as damaged")
    }

    @Test
    fun `one code printed under two verses stays two verses`() {
        val file = spb(
            "B066C013V001\t66\t12\t18\tEighteen",
            "B066C013V001\t66\t13\t1\tOne",
        )
        val before = file.readText()

        assertEquals(0, SpbVersePatcher.applyPatches(file))
        assertEquals(before, file.readText())
    }

    @Test
    fun `an id the app cannot read is still counted`() {
        assertEquals(1, malformedSpbIdCount(spb("B047C010V05\t47\t10\t5\tFive")))
    }

    @Test
    fun `the file as it was is copied beside it, once`() {
        val file = spb("B001C001V001\t1\t1\t1\tA title", "B001C001V001\t1\t1\t1\tand its verse")
        val original = file.readText()

        SpbVersePatcher.applyPatches(file)
        val backup = File(file.path + ".bak")
        assertEquals(original, backup.readText())

        file.writeText(original + "B001C001V001\t1\t1\t1\tagain\n", Charsets.UTF_8)
        SpbVersePatcher.applyPatches(file)
        assertEquals(original, backup.readText(), "a second run keeps the first copy")
    }
}
