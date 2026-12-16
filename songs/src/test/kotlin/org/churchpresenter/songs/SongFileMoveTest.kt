package org.churchpresenter.songs

import kotlinx.coroutines.Dispatchers
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongBackgroundType
import org.churchpresenter.core.models.songs.SongFileParser
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What editing a song does to its file. The `.song` file's name carries the number and the title and
 * its folder is the songbook, so changing any of the three has to move the file with the edit: an edit
 * that is saved into the old path leaves a second copy of the song behind after the next scan, and one
 * that is saved nowhere is gone by the next service.
 */
class SongFileMoveTest {

    private lateinit var dir: File
    private val created = mutableListOf<SongsViewModel>()

    private val dusk = SongBackground(type = SongBackgroundType.COLOR, color = "#2a1130", dim = 40)

    @BeforeTest
    fun createLibrary() {
        dir = Files.createTempDirectory("cp-song-move-test").toFile()
        writeSong("Hymnal", "0001", "Amazing Grace")
        writeSong("Hymnal", "0002", "How Great Thou Art")
        writeSong("Chorus Book", "0003", "Only Song Here")
    }

    @AfterTest
    fun cleanUp() {
        created.forEach { runCatching { it.dispose() } }
        created.clear()
        dir.deleteRecursively()
    }

    private fun writeSong(songbook: String, number: String, title: String) {
        SongFileParser().writeSongFile(
            SongItem(
                number = number,
                title = title,
                songbook = songbook,
                lyrics = listOf("[Verse 1]", "a line", "", "[Chorus]", "a chorus line"),
            ),
            File(File(dir, songbook).apply { mkdirs() }, "$number - $title.song").absolutePath,
        )
    }

    private fun viewModel(): SongsViewModel {
        val vm = SongsViewModel(
            AppSettings(songSettings = SongSettings(storageDirectory = dir.absolutePath)),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
            enableFolderWatcher = false,
        )
        created.add(vm)
        assertTrue(vm.filteredSongItems.value.size >= 3, "the library loaded synchronously")
        return vm
    }

    private fun SongsViewModel.song(title: String): SongItem = allSongItemsState.value.first { it.title == title }

    private fun files(songbook: String): List<String> =
        File(dir, songbook).listFiles().orEmpty().map { it.name }.sorted()

    // ── The file's name ─────────────────────────────────────────────────────────

    @Test
    fun `a file name is the padded number then the title`() {
        val vm = viewModel()
        assertEquals("0042 - Holy Holy Holy.song", vm.buildSongFileName("42", "Holy Holy Holy"))
    }

    @Test
    fun `a song with no number is named by its title alone`() {
        val vm = viewModel()
        assertEquals("Be Thou My Vision.song", vm.buildSongFileName("", "Be Thou My Vision"))
    }

    @Test
    fun `a title that is nothing but characters a file cannot hold is called Untitled`() {
        val vm = viewModel()
        assertEquals("Untitled.song", vm.buildSongFileName("", "???"))
    }

    // ── Moving the file with the edit ───────────────────────────────────────────

    @Test
    fun `renaming a song renames its file and leaves no copy under the old name`() {
        val vm = viewModel()
        val old = vm.song("Amazing Grace")

        assertTrue(vm.updateSong(old, old.copy(title = "Amazing Grace (Chris Tomlin)")))

        assertEquals(
            listOf("0001 - Amazing Grace (Chris Tomlin).song", "0002 - How Great Thou Art.song"),
            files("Hymnal"),
        )
    }

    @Test
    fun `moving a song to another songbook moves its file into that songbook's folder`() {
        val vm = viewModel()
        val old = vm.song("Amazing Grace")

        assertTrue(vm.updateSong(old, old.copy(songbook = "Chorus Book")))

        assertEquals(listOf("0003 - Only Song Here.song", "0001 - Amazing Grace.song").sorted(), files("Chorus Book"))
        assertEquals(listOf("0002 - How Great Thou Art.song"), files("Hymnal"), "the old book keeps its other song")
    }

    @Test
    fun `a songbook folder emptied by a move is removed with its last song`() {
        val vm = viewModel()
        val last = vm.song("Only Song Here")

        assertTrue(vm.updateSong(last, last.copy(songbook = "Hymnal")))

        assertFalse(File(dir, "Chorus Book").exists(), "an empty songbook is not left behind")
        assertTrue(File(dir, "Hymnal/0003 - Only Song Here.song").exists())
    }

    @Test
    fun `the songs folder itself is never removed, even when its last song goes`() {
        val vm = viewModel()
        val loose = SongItem(
            number = "0009",
            title = "Loose Song",
            songbook = "",
            lyrics = listOf("[Verse 1]", "a line"),
            sourceFile = File(dir, "0009 - Loose Song.song").absolutePath,
        )
        SongFileParser().writeSongFile(loose, loose.sourceFile)
        vm.deleteIfEmpty(dir)

        assertTrue(dir.exists(), "the folder that holds the library stays")
    }

    @Test
    fun `an edit that changes neither name nor number nor book rewrites the file where it is`() {
        val vm = viewModel()
        val old = vm.song("How Great Thou Art")

        assertTrue(vm.updateSong(old, old.copy(author = "Carl Boberg")))

        assertEquals(listOf("0001 - Amazing Grace.song", "0002 - How Great Thou Art.song"), files("Hymnal"))
        assertEquals("Carl Boberg", vm.song("How Great Thou Art").author)
    }

    @Test
    fun `a song whose file has gone is not moved`() {
        val vm = viewModel()
        val old = vm.song("Amazing Grace")
        File(old.sourceFile).delete()

        assertEquals(null, vm.moveSongFile(old, old.copy(title = "Renamed"), dir.absolutePath))
    }

    @Test
    fun `nothing is edited while the library is a mirror of another instance's`() {
        val vm = viewModel()
        val old = vm.song("Amazing Grace")
        vm.remoteModeActive = true

        assertFalse(vm.updateSong(old, old.copy(title = "Renamed")))
        assertEquals(0, vm.applyBackgroundToSongbook("Hymnal", dusk, dusk))
        assertTrue(File(old.sourceFile).exists(), "the mirror's files are not this machine's to change")
    }

    @Test
    fun `a song with no file and no songs folder to write into is not saved`() {
        val vm = viewModel()
        val old = vm.song("Amazing Grace").copy(sourceFile = "")

        assertFalse(vm.updateSong(old, old.copy(title = "Elsewhere"), storageDir = ""))
    }

    // ── A background for a whole songbook ───────────────────────────────────────

    @Test
    fun `a blank songbook name applies nothing`() {
        val vm = viewModel()
        assertEquals(0, vm.applyBackgroundToSongbook("", dusk, dusk))
    }

    @Test
    fun `a song whose file was deleted outside the app is skipped, not brought back`() {
        val vm = viewModel()
        File(vm.song("Amazing Grace").sourceFile).delete()

        val written = vm.applyBackgroundToSongbook("Hymnal", dusk, dusk)

        assertEquals(1, written, "only the song that is still on disk is written")
        assertFalse(File(dir, "Hymnal/0001 - Amazing Grace.song").exists(), "a deleted song stays deleted")
        assertNotNull(vm.allSongItemsState.value.firstOrNull { it.title == "How Great Thou Art" })
    }
}
