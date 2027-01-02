package org.churchpresenter.media.library

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.churchpresenter.media.utils.MediaProbe
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MediaImportTest {

    private val dir: File = Files.createTempDirectory("cp-media-import").toFile()
    private val categories = listOf("Backgrounds", "Music")
    private val names = SuggestedCategories("Music", "Backgrounds")

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun file(name: String) = File(dir, name).apply {
        parentFile.mkdirs()
        createNewFile()
    }.absolutePath

    private val import = MediaImport(
        scope = CoroutineScope(Dispatchers.Unconfined),
        names = names,
        io = Dispatchers.Unconfined,
        probe = { MediaProbe(seconds = 20, hasSound = false) },
    )

    @Test
    fun `a folder brings its media files, and nothing else`() {
        val clip = file("b/Waves.mp4")
        val song = file("a/Hymn.mp3")
        file("notes.pdf")
        import.add(listOf(dir.path), emptySet(), categories)
        assertEquals(listOf(song, clip), import.entries.map { it.item.path })
    }

    @Test
    fun `a file already in the library or the window is skipped`() {
        val known = file("Known.mp4")
        val fresh = file("Fresh.mp4")
        import.add(listOf(known, fresh, fresh), setOf(known), categories)
        import.add(listOf(fresh), setOf(known), categories)
        assertEquals(listOf(fresh), import.entries.map { it.item.path })
    }

    @Test
    fun `measuring a file brings its length and a suggestion`() {
        import.add(listOf(file("Waves.mp4")), emptySet(), categories)
        val entry = import.entries.single()
        assertEquals(20, entry.item.seconds)
        assertEquals("Backgrounds", entry.item.category)
        assertTrue(entry.suggested)
    }

    @Test
    fun `an address is taken as it is`() {
        import.add(listOf("rtsp://camera"), emptySet(), categories)
        val entry = import.entries.single()
        assertNull(entry.item.seconds)
        assertFalse(entry.suggested)
    }

    @Test
    fun `a chosen category is no longer a suggestion`() {
        val clip = file("Waves.mp4")
        val song = file("Hymn.mp3")
        import.add(listOf(clip, song), emptySet(), categories)
        import.setCategory(clip, null)
        assertEquals(listOf(null, "Music"), import.entries.map { it.item.category })
        import.setAllCategories("Backgrounds")
        assertEquals(listOf("Backgrounds", "Backgrounds"), import.entries.map { it.item.category })
        assertTrue(import.entries.none { it.suggested })
    }

    @Test
    fun `a category picked while a file is measured is kept`() {
        val scope = TestScope()
        val clip = file("Waves.mp4")
        lateinit var slow: MediaImport
        slow = MediaImport(scope, names, StandardTestDispatcher(scope.testScheduler)) {
            slow.setCategory(clip, "Music")
            MediaProbe(20, false)
        }
        slow.add(listOf(clip), emptySet(), categories)
        scope.advanceUntilIdle()
        assertEquals("Music" to 20, slow.entries.single().item.let { it.category to it.seconds })
    }

    @Test
    fun `closing the window stops what was still being added`() {
        val scope = TestScope()
        val slow = MediaImport(scope, names, StandardTestDispatcher(scope.testScheduler)) { MediaProbe() }
        slow.add(listOf(file("Waves.mp4")), emptySet(), categories)
        slow.clear()
        scope.advanceUntilIdle()
        assertEquals(emptyList(), slow.entries)
        slow.add(listOf(file("Waves.mp4")), emptySet(), categories)
        scope.advanceUntilIdle()
        assertEquals(1, slow.entries.size, "the window can be opened again")
    }
}
