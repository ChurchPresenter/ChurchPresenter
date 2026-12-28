package org.churchpresenter.converter.song

import org.xml.sax.SAXException
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class XmlDoctypeTest {

    private val temp: File = Files.createTempDirectory("song-doctype-test").toFile()
    private val note = File(temp, "note.txt").apply { writeText("outside") }
    private val dtd = File(temp, "song.dtd").apply { writeText("<!ENTITY extra 'outside'>") }
    private val missingDtd = File(temp, "missing.dtd")

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun linkedEntity(root: String) = """<!DOCTYPE $root [<!ENTITY extra SYSTEM "${note.toURI()}">]>"""

    private fun linkedDtd(root: String, file: File = dtd) = """<!DOCTYPE $root SYSTEM "${file.toURI()}">"""

    private fun parameterEntity(root: String) =
        """<!DOCTYPE $root [<!ENTITY % shared SYSTEM "${dtd.toURI()}"> %shared;]>"""

    private fun internalEntity(root: String) = """<!DOCTYPE $root [<!ENTITY extra "light">]>"""

    private fun nestedEntities(root: String): String {
        val levels = (1..9).joinToString("") { level ->
            "<!ENTITY e$level \"${"&e${level - 1};".repeat(10)}\">"
        }
        return """<!DOCTYPE $root [<!ENTITY e0 "x">$levels<!ENTITY extra "&e9;">]>"""
    }

    private fun freeWorshipTitle(doctype: String): String {
        val file = File(temp, "free-worship.xml").apply {
            writeText(
                """$doctype<song><properties><titles><title>Let there be &extra;</title></titles></properties>
                   <lyrics><verse name="v1"><lines>Line</lines></verse></lyrics></song>""",
            )
        }
        return FreeWorshipConverter.parse(file).title
    }

    private fun openSongTitle(doctype: String): String {
        val file = File(temp, "open-song").apply {
            writeText("$doctype<song><title>Let there be &extra;</title><lyrics>[V1]\n Line\n</lyrics></song>")
        }
        return OpenSongConverter.parse(file).title.trim()
    }

    @Test
    fun `Free Worship keeps only the text in the file itself`() {
        assertEquals("Let there be", freeWorshipTitle(linkedEntity("song")))
        assertEquals("Let there be", freeWorshipTitle(linkedDtd("song")))
        assertFailsWith<SAXException> { freeWorshipTitle(parameterEntity("song")) }
    }

    @Test
    fun `Free Worship reads a file with a DOCTYPE`() {
        assertEquals("Let there be light", freeWorshipTitle(internalEntity("song")))
        assertEquals("Let there be", freeWorshipTitle(linkedDtd("song", missingDtd)))
    }

    @Test
    fun `Free Worship rejects deeply nested entities`() {
        assertFailsWith<SAXException> { freeWorshipTitle(nestedEntities("song")) }
    }

    @Test
    fun `the shared song parser keeps only the text in the file itself`() {
        assertEquals("Let there be", openSongTitle(linkedEntity("song")))
        assertEquals("Let there be", openSongTitle(linkedDtd("song")))
        assertFailsWith<SAXException> { openSongTitle(parameterEntity("song")) }
    }

    @Test
    fun `the shared song parser reads a file with a DOCTYPE`() {
        assertEquals("Let there be light", openSongTitle(internalEntity("song")))
        assertEquals("Let there be", openSongTitle(linkedDtd("song", missingDtd)))
    }

    @Test
    fun `the shared song parser rejects deeply nested entities`() {
        assertFailsWith<SAXException> { openSongTitle(nestedEntities("song")) }
    }
}
