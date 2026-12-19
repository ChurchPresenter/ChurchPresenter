package org.churchpresenter.sharedui.utils

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [bibleFilesIn]: the folder listing the Bible settings and the Bible tab's Search in both read.
 * A file it names is the identity every other Bible setting keys on, so the shape of each name
 * matters as much as which files are found.
 */
class BibleFilesTest {

    private lateinit var root: File

    @BeforeTest
    fun createRoot() {
        root = Files.createTempDirectory("cp-bible-files").toFile()
    }

    @AfterTest
    fun deleteRoot() {
        root.deleteRecursively()
    }

    private fun write(path: String) = File(root, path).apply {
        parentFile.mkdirs()
        writeText("x")
    }

    @Test
    fun `modules in subfolders are listed by their path from the folder, sorted`() {
        write("rus/synodal.spb")
        write("ENG/King James/kjv.spb")
        write("web.SPB")

        assertEquals(listOf("ENG/King James/kjv.spb", "rus/synodal.spb", "web.SPB"), bibleFilesIn(root.path))
    }

    @Test
    fun `other files and the system's shadow copies are left out`() {
        write("kjv.spb")
        write("._kjv.spb")
        write("notes.txt")

        assertEquals(listOf("kjv.spb"), bibleFilesIn(root.path))
    }

    @Test
    fun `a blank, missing or non-folder path lists nothing`() {
        val file = write("kjv.spb")

        assertTrue(bibleFilesIn("").isEmpty())
        assertTrue(bibleFilesIn(File(root, "missing").path).isEmpty())
        assertTrue(bibleFilesIn(file.path).isEmpty())
    }
}
