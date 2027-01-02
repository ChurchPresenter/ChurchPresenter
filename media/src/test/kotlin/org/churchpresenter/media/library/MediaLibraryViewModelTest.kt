package org.churchpresenter.media.library

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.core.models.io.LatestWriteQueue
import org.churchpresenter.media.utils.MediaProbe
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaLibraryViewModelTest {

    private val dir: File = Files.createTempDirectory("cp-media-library").toFile()
    private val file = File(dir, "media_library.json")
    private val store = MediaLibraryStore(file)
    private val probed = mutableListOf<String>()

    @AfterTest
    fun cleanUp() {
        LatestWriteQueue.shared.flush(file)
        dir.deleteRecursively()
    }

    private fun library(seconds: Int? = 30) = MediaLibraryViewModel(
        scope = CoroutineScope(Dispatchers.Unconfined),
        store = store,
        io = Dispatchers.Unconfined,
        probe = {
            probed += it
            MediaProbe(seconds)
        },
    )

    private fun opened(vararg paths: String) = library().apply {
        open(LibrarySeed(listOf("Music"), paths.toList(), favorites = setOf("/clips/a.mp4")))
    }

    @Test
    fun `a first library starts from the recent files and is saved`() {
        val library = opened("/clips/a.mp4", "/clips/a.mp4", "/clips/b.mp3")
        assertTrue(library.ready)
        assertEquals(listOf("/clips/a.mp4", "/clips/b.mp3"), library.document.items.map { it.path })
        assertEquals(listOf(true, false), library.document.items.map { it.favorite })
        assertEquals(library.document, store.load())
    }

    @Test
    fun `a saved library is opened instead of the recent files`() {
        val saved = LibraryDocument(listOf("Kids"), listOf(libraryItemOf("/clips/kids.mp4").copy(seconds = 9)))
        store.save(saved)
        assertEquals(saved, opened("/clips/a.mp4").document)
        assertEquals(emptyList(), probed, "its length is already known")
    }

    @Test
    fun `missing lengths are measured, but not an address`() {
        val library = opened("/clips/a.mp4", "rtsp://camera")
        assertEquals(listOf("/clips/a.mp4"), probed)
        assertEquals(30, library.document.item("/clips/a.mp4")?.seconds)
        assertNull(library.document.item("rtsp://camera")?.seconds)
    }

    @Test
    fun `a file that cannot be measured stays without a length`() {
        val library = library(seconds = null)
        library.open(LibrarySeed(emptyList(), listOf("/clips/a.mp4"), emptySet()))
        assertNull(library.document.items.single().seconds)
    }

    @Test
    fun `nothing changes before the library is read`() {
        val library = library()
        library.change { it.withCategory("Early") }
        assertEquals(LibraryDocument(), library.document)
        assertFalse(file.exists())
    }

    @Test
    fun `each edit is kept and saved`() {
        val library = opened("/clips/a.mp4", "/clips/b.mp3")
        library.setCategory(setOf("/clips/a.mp4"), "Music")
        library.toggleFavorite("/clips/b.mp3")
        library.rename("/clips/a.mp4", "Waves")
        library.setTileWidth(240)
        library.import(listOf(libraryItemOf("/clips/new.mp4")))
        val saved = assertNotNull(store.load())
        assertEquals(library.document, saved)
        assertEquals("Waves.mp4" to "Music", saved.item("/clips/a.mp4")?.let { it.name to it.category })
        assertEquals(true, saved.item("/clips/b.mp3")?.favorite)
        assertEquals(240, saved.tileWidth)
        assertEquals(30, saved.item("/clips/new.mp4")?.seconds, "an import is measured too")
        library.remove("/clips/a.mp4")
        assertNull(store.load()?.item("/clips/a.mp4"))
    }

    @Test
    fun `the category on show follows its new name`() {
        val library = opened()
        library.browsing.filter = LibraryFilter.Category("Music")
        library.renameCategory("Music", " Songs ")
        assertEquals(LibraryFilter.Category("Songs"), library.browsing.filter)
        library.browsing.filter = LibraryFilter.All
        library.renameCategory("Songs", "Hymns")
        assertEquals(LibraryFilter.All, library.browsing.filter)
    }

    @Test
    fun `a library that cannot be read is set aside, not overwritten`() {
        file.writeText("{ not json")
        assertNull(store.load())
        val aside = dir.listFiles().orEmpty().single()
        assertTrue(aside.name.startsWith("media_library-unreadable-"))
        assertEquals("{ not json", aside.readText())
    }

    @Test
    fun `showing everything lifts every narrowing`() {
        val browsing = LibraryBrowsing().apply {
            query = "a"
            type = "audio"
            filter = LibraryFilter.Favorites
        }
        browsing.showEverything()
        assertEquals(Triple("", null, LibraryFilter.All), Triple(browsing.query, browsing.type, browsing.filter))
    }
}
