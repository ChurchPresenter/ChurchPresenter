package org.churchpresenter.converter.song

import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An EasyWorship 7 library as EasyWorship 7 writes it: `song` holds `vendor_id` as a 0/1 flag and
 * the CCLI number in `reference_number`, and a song can be listed with no row in `SongWords.db`.
 */
class EasyWorship7LibraryTest {

    private val dir: File = Files.createTempDirectory("ew7-library").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun rtf(text: String) = "{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Arial;}}$text}"

    /** Songs as (title, vendor_id, reference_number); words for the first [withWords] of them. */
    private fun library(songs: List<Triple<String, Int, String?>>, withWords: Int): File {
        val songsDb = File(dir, "Songs.db")
        DriverManager.getConnection("jdbc:sqlite:${songsDb.absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate(
                    "CREATE TABLE song (rowid INTEGER PRIMARY KEY, title TEXT, author TEXT, copyright TEXT, " +
                        "reference_number TEXT, vendor_id INTEGER)",
                )
            }
            c.prepareStatement(
                "INSERT INTO song (rowid, title, author, copyright, reference_number, vendor_id) " +
                    "VALUES (?, ?, 'Author', 'Public Domain', ?, ?)",
            ).use { st ->
                songs.forEachIndexed { i, (title, vendor, reference) ->
                    st.setInt(1, i + 1)
                    st.setString(2, title)
                    st.setString(3, reference)
                    st.setInt(4, vendor)
                    st.executeUpdate()
                }
            }
        }
        DriverManager.getConnection("jdbc:sqlite:${File(dir, "SongWords.db").absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate("CREATE TABLE word (rowid INTEGER PRIMARY KEY, song_id INTEGER, words TEXT)")
            }
            c.prepareStatement("INSERT INTO word (song_id, words) VALUES (?, ?)").use { st ->
                repeat(withWords) { i ->
                    st.setInt(1, i + 1)
                    st.setString(2, rtf("Verse 1\\par Line of song ${i + 1}\\par"))
                    st.executeUpdate()
                }
            }
        }
        return songsDb
    }

    @Test
    fun `the CCLI number comes from reference_number, not the vendor flag`() {
        val songs = EasyWorshipConverter.parse(
            library(
                listOf(
                    Triple("Numbered", 1, "22025"),
                    Triple("Flag only", 1, null),
                    Triple("Named reference", 0, "Den Danske"),
                ),
                withWords = 3,
            ),
        )
        assertEquals(listOf("22025", "", ""), songs.map { it.ccli })
    }

    @Test
    fun `a song with no words is reported and not written as an empty file`() {
        val library = library(listOf(Triple("Has words", 0, null), Triple("No words", 0, null)), withWords = 1)
        val songs = EasyWorshipConverter.parse(library)
        val out = File(dir, "out")
        val result = EasyWorshipConverter.write(songs, out)
        assertEquals(listOf("Has words.song"), result.outputFiles.map { it.name })
        assertEquals(listOf("No words: no lyrics in SongWords.db, skipped"), result.errors)
    }

    @Test
    fun `the CCLI number is written into the song file`() {
        val songs = EasyWorshipConverter.parse(library(listOf(Triple("Numbered", 1, "22025")), 1))
        val written = EasyWorshipConverter.write(songs, File(dir, "out")).outputFiles.single()
        assertTrue("ccli: 22025" in written.readLines(), written.readText())
    }
}
