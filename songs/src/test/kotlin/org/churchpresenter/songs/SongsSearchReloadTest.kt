package org.churchpresenter.songs

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import org.churchpresenter.core.models.songs.SongFileParser
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SongsSearchReloadTest {

    /** Runs work at once until [holding], then keeps it for [runNext]. */
    private class HeldDispatcher : CoroutineDispatcher() {
        var holding = false
        private val held = ArrayDeque<Runnable>()

        override fun isDispatchNeeded(context: CoroutineContext) = holding
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            held += block
        }

        fun runNext() = held.removeFirst().run()
        fun release() {
            holding = false
            while (held.isNotEmpty()) runNext()
        }
    }

    private val dir: File = Files.createTempDirectory("cp-search-reload").toFile()
    private val io = HeldDispatcher()
    private val vms = mutableListOf<SongsViewModel>()

    @AfterTest
    fun tearDown() {
        vms.forEach { it.dispose() }
        dir.deleteRecursively()
    }

    private fun write(number: String, title: String, lyric: String) {
        val file = File(File(dir, "Hymnal").apply { mkdirs() }, "$number - $title.song")
        SongFileParser().writeSongFile(
            SongItem(number = number, title = title, songbook = "Hymnal", lyrics = listOf("[Verse 1]", lyric)),
            file.absolutePath,
        )
    }

    private fun searching(query: String): SongsViewModel {
        write("1", "Grace", "saved a wretch like me")
        write("2", "Mercy", "the wretch undone")
        write("3", "Joy", "ring the bells")
        return SongsViewModel(
            AppSettings(songSettings = SongSettings(storageDirectory = dir.absolutePath)),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = io,
            enableFolderWatcher = false,
        ).also {
            vms += it
            it.updateSearchQuery(query)
        }
    }

    private val SongsViewModel.titles get() = filteredSongItems.value.map { it.title }.sorted()

    private fun SongsViewModel.rename(from: String, to: String) {
        val song = filteredSongItems.value.single { it.title == from }
        assertTrue(updateSong(song, song.copy(title = to)))
    }

    @Test
    fun `an edit saved during a lyric search shows once the lyrics are built in the background`() {
        val vm = searching("wretch")
        assertEquals(listOf("Grace", "Mercy"), vm.titles)

        io.holding = true
        vm.rename("Grace", "Amazing Grace")
        assertEquals(listOf("Grace", "Mercy"), vm.titles, "the list waits for the lyrics")

        io.release()
        assertEquals(listOf("Amazing Grace", "Mercy"), vm.titles)
        assertEquals("wretch", vm.searchQuery.value)
        assertEquals(3, vm.lyricSearchText.size, "every song's lyrics came with the list")
    }

    @Test
    fun `an edit shows at once when the lyrics are not being searched`() {
        listOf("" to listOf("Joy", "Mercy", "New"), "1" to listOf("New")).forEach { (query, expected) ->
            val vm = searching(query)
            io.holding = true
            vm.rename("Grace", "New")
            assertEquals(expected, vm.titles, "searching \"$query\"")
            io.release()
            dir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    @Test
    fun `a library shown while an edit's lyrics are built is not replaced by the older one`() {
        val vm = searching("wretch")
        io.holding = true
        vm.rename("Grace", "Amazing Grace")
        val newer = SongItem(number = "7", title = "Newer", songbook = "Hymnal", lyrics = listOf("a wretch"))
        vm.setInstanceLinkSource(active = true, catalog = listOf(newer), fetchLyrics = null)

        io.release()
        assertEquals(listOf("Newer"), vm.titles)
    }

    @Test
    fun `a folder read again during a lyric search shows once the lyrics are built in the background`() {
        val vm = searching("wretch")
        write("4", "Hope", "no wretch forgotten")
        io.holding = true
        vm.loadSongs()

        io.runNext() // the song cache
        io.runNext() // the folder
        assertEquals(listOf("Grace", "Mercy"), vm.titles, "the list waits for the lyrics")

        io.runNext()
        assertEquals(listOf("Grace", "Hope", "Mercy"), vm.titles)
        io.release()
    }
}
