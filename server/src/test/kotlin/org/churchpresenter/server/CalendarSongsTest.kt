package org.churchpresenter.server

import org.churchpresenter.core.models.songs.SongFileParser
import org.churchpresenter.core.models.songs.SongItem
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CalendarSongsTest {

    private val parent: File = Files.createTempDirectory("calendar-songs").toFile()
    private val library = File(parent, "songs")

    @AfterTest
    fun cleanUp() {
        parent.deleteRecursively()
    }

    private fun write(number: String, title: String) {
        File(library, "Hymnal").mkdirs()
        SongFileParser().writeSongFile(
            SongItem(number = number, title = title, songbook = "Hymnal", lyrics = listOf("Light of the world")),
            File(library, "Hymnal/$number - $title.song").path,
        )
    }

    private fun CalendarSongs.titles() = all().map { it.title }.toSet()

    @Test
    fun `a song added while the app runs is there after a refresh`() {
        write("1", "Shout")
        val songs = CalendarSongs(library)
        assertEquals(setOf("Shout"), songs.titles())

        write("2", "Amazing Grace")
        songs.refresh()

        assertEquals(setOf("Shout", "Amazing Grace"), songs.titles())
    }

    @Test
    fun `a library that has not changed is not read again`() {
        write("1", "Shout")
        val songs = CalendarSongs(library)
        val before = songs.all()

        songs.refresh()

        assertSame(before, songs.all())
    }

    @Test
    fun `a folder that turns up after the first look is still found`() {
        val songs = CalendarSongs(library)
        assertTrue(songs.all().isEmpty())

        write("1", "Shout")

        assertEquals(setOf("Shout"), songs.titles())
    }

    @Test
    fun `a library that goes missing keeps the songs it had`() {
        write("1", "Shout")
        val songs = CalendarSongs(library)
        songs.all()

        library.deleteRecursively()
        songs.refresh()

        assertEquals(setOf("Shout"), songs.titles())
    }

    @Test
    fun `no song folder is an empty library`() {
        assertTrue(CalendarSongs(null).all().isEmpty())
    }
}
