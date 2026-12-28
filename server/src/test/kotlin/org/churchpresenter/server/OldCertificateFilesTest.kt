package org.churchpresenter.server

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class OldCertificateFilesTest {

    private val dir: File = Files.createTempDirectory("cp-old-certificates").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun remaining() = dir.list().orEmpty().sorted()

    @Test
    fun `the old certificate files are deleted and everything else is kept`() {
        listOf("ca.jks", "server.jks", "ca.crt", "settings.json", "other.jks").forEach { File(dir, it).writeText("x") }

        deleteOldCertificateFiles(dir)

        assertEquals(listOf("other.jks", "settings.json"), remaining())
    }

    @Test
    fun `a folder without them, or no folder at all, is left alone`() {
        deleteOldCertificateFiles(dir)
        deleteOldCertificateFiles(File(dir, "missing"))

        assertEquals(emptyList(), remaining())
    }

    @Test
    fun `a folder of the same name is not a certificate file`() {
        File(dir, "ca.crt").mkdirs()

        deleteOldCertificateFiles(dir)

        assertEquals(listOf("ca.crt"), remaining())
    }
}
