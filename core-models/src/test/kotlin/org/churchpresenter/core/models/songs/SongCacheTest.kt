package org.churchpresenter.core.models.songs

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The parse cache that keeps startup off the disk.
 *
 * The cache file is one fixed path under the user's home — the build points the test JVM at a
 * scratch home so this cannot touch a real library — and it is keyed by the storage directory it
 * was written for. Handing back songs from a different folder is the failure that matters here.
 */
class SongCacheTest {

    private val cacheFile = File(System.getProperty("user.home"), ".churchpresenter/song_cache.json")

    @AfterTest
    fun clearCache() {
        cacheFile.delete()
    }

    private fun cachedSong(title: String, path: String) = CachedSong(
        song = SongItem(number = "0001", title = title, sourceFile = path),
        lastModified = 1_000L,
        fileSize = 42L,
    )

    @Test
    fun `what was saved for a directory is what is loaded back for it`() {
        SongFileParser.saveSongCache("/library", listOf(cachedSong("Amazing Grace", "/library/a.song")))

        assertEquals(listOf("Amazing Grace"), SongFileParser.loadSongCache("/library")?.map { it.title })
    }

    @Test
    fun `titles outside ASCII survive the cache`() {
        val titles = listOf("Великий Бог", "Größer als alles", "主は素晴らしい", "Joy 🎵")
        val songs = titles.mapIndexed { i, title -> cachedSong(title, "/library/$i.song") }

        SongFileParser.saveSongCache("/library", songs)

        assertEquals(songs, SongFileParser.readSongCache("/library")?.cachedSongs)
    }

    @Test
    fun `a cache written for another directory is not offered`() {
        SongFileParser.saveSongCache("/library", listOf(cachedSong("Amazing Grace", "/library/a.song")))

        assertNull(
            SongFileParser.loadSongCache("/somewhere-else"),
            "songs from one library must never be handed to another",
        )
        assertEquals(emptyMap(), SongFileParser.loadCachedSongMap("/somewhere-else"))
    }

    @Test
    fun `the map is keyed by each song's own file`() {
        val a = cachedSong("A", "/library/a.song")
        val b = cachedSong("B", "/library/b.song")
        SongFileParser.saveSongCache("/library", listOf(a, b))

        val map = SongFileParser.loadCachedSongMap("/library")

        assertEquals(setOf("/library/a.song", "/library/b.song"), map.keys)
        assertEquals("A", map.getValue("/library/a.song").song.title)
        assertEquals(1_000L, map.getValue("/library/a.song").lastModified)
        assertEquals(42L, map.getValue("/library/a.song").fileSize)
    }

    @Test
    fun `no cache file at all reads as nothing`() {
        cacheFile.delete()

        assertNull(SongFileParser.loadSongCache("/library"))
        assertEquals(emptyMap(), SongFileParser.loadCachedSongMap("/library"))
    }

    @Test
    fun `a corrupt cache file is ignored rather than thrown`() {
        cacheFile.parentFile.mkdirs()
        cacheFile.writeText("{ this is not json")

        assertNull(SongFileParser.loadSongCache("/library"))
        assertEquals(emptyMap(), SongFileParser.loadCachedSongMap("/library"))
    }

    @Test
    fun `an empty cache is nothing rather than an empty library`() {
        SongFileParser.saveSongCache("/library", emptyList())

        assertNull(
            SongFileParser.loadSongCache("/library"),
            "an empty list would tell the app the library is empty rather than unknown",
        )
    }

    @Test
    fun `a cache from an older build without timestamps still loads its songs`() {
        // Written by hand in the legacy shape: `songs` populated, `cachedSongs` absent.
        cacheFile.parentFile.mkdirs()
        cacheFile.writeText(
            """{"storageDirectory":"/library","songs":[{"number":"0001","title":"Legacy"}]}""",
        )

        assertEquals(listOf("Legacy"), SongFileParser.loadSongCache("/library")?.map { it.title })
        assertEquals(emptyMap(), SongFileParser.loadCachedSongMap("/library"))
    }

    @Test
    fun `a saved cache stores each song once`() {
        SongFileParser.saveSongCache("/library", listOf(cachedSong("Amazing Grace", "/library/a.song")))

        val written = cacheFile.readText()

        // The legacy `songs` list repeated every song that `cachedSongs` already carries in full —
        // half of a 27 MB file on a real library, rewritten whenever the folder watcher fired.
        assertFalse(written.contains("\"songs\":[{"), "the legacy list must no longer be written")
        assertEquals(1, Regex("Amazing Grace").findAll(written).count())
    }

    @Test
    fun `a half-written cache never replaces a good one`() {
        SongFileParser.saveSongCache("/library", listOf(cachedSong("Amazing Grace", "/library/a.song")))

        // Whatever the write leaves behind, the folder holds the cache and nothing else: a sync
        // client watching this directory must never find a scratch file to replicate.
        val strays = cacheFile.parentFile.listFiles { f -> f.name.startsWith("song_cache.json.") }
        assertEquals(emptyList(), strays.orEmpty().map { it.name })
    }

    @Test
    fun `saving somewhere unwritable is swallowed rather than crashing the load`() {
        // The cache is an optimisation: failing to write it must never take the app down.
        cacheFile.parentFile.mkdirs()
        cacheFile.delete()
        cacheFile.mkdirs() // a directory where the file should be — writeText cannot succeed

        SongFileParser.saveSongCache("/library", listOf(cachedSong("A", "/library/a.song")))

        assertTrue(cacheFile.isDirectory, "the failed write must have left the path alone")
        cacheFile.delete()
    }

    @Test
    fun `one read gives both the songs to show and the map to rescan with`() {
        SongFileParser.saveSongCache("/library", listOf(cachedSong("A", "/library/a.song")))

        val cache = SongFileParser.readSongCache("/library")

        assertEquals(listOf("A"), cache?.let(SongFileParser::songsIn)?.map { it.title })
        assertEquals(setOf("/library/a.song"), SongFileParser.songMapIn(cache).keys)
    }

    @Test
    fun `no cache gives an empty map to rescan with`() {
        assertNull(SongFileParser.readSongCache("/library"))
        assertEquals(emptyMap(), SongFileParser.songMapIn(null))
    }
}
