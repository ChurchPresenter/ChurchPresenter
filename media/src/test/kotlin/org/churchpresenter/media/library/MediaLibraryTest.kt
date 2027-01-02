package org.churchpresenter.media.library

import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class MediaLibraryTest {

    private val loop = libraryItemOf("/a/Loop.mp4").copy(category = "Backgrounds", favorite = true)
    private val hymn = LibraryItem("/a/Hymn.mp3", "Hymn.mp3", Constants.MEDIA_TYPE_AUDIO, "Music")
    private val camera = LibraryItem("rtsp://camera", "rtsp://camera", Constants.MEDIA_TYPE_URL)
    private val library = LibraryDocument(listOf("Backgrounds", "Music"), listOf(loop, hymn, camera))

    @Test
    fun `each filter keeps its own clips`() {
        assertEquals(3, library.count(LibraryFilter.All))
        assertEquals(listOf(loop), library.matching(LibraryFilter.Favorites, null, ""))
        assertEquals(listOf(camera), library.matching(LibraryFilter.NoCategory, null, ""))
        assertEquals(listOf(hymn), library.matching(LibraryFilter.Category("Music"), null, ""))
    }

    @Test
    fun `a search looks in names and categories, whatever the case`() {
        assertEquals(listOf(loop), library.matching(LibraryFilter.All, null, " LOOP "))
        assertEquals(listOf(hymn), library.matching(LibraryFilter.All, null, "music"))
        assertEquals(emptyList(), library.matching(LibraryFilter.All, null, "sermon"))
    }

    @Test
    fun `the type narrows what the filter and search found`() {
        assertEquals(listOf(camera), library.matching(LibraryFilter.All, Constants.MEDIA_TYPE_URL, ""))
        assertEquals(emptyList(), library.matching(LibraryFilter.Favorites, Constants.MEDIA_TYPE_AUDIO, ""))
    }

    @Test
    fun `a new category is trimmed, and a blank or repeated one is not added`() {
        assertEquals(listOf("Backgrounds", "Music", "Kids"), library.withCategory(" Kids ").categories)
        assertSame(library, library.withCategory("  "))
        assertSame(library, library.withCategory("music"))
    }

    @Test
    fun `renaming a category takes its clips along`() {
        val renamed = library.renamingCategory("Music", " Songs ")
        assertEquals(listOf("Backgrounds", "Songs"), renamed.categories)
        assertEquals("Songs", renamed.item(hymn.path)?.category)
        assertEquals("Backgrounds", renamed.item(loop.path)?.category)
    }

    @Test
    fun `a category can change its own case but not take another's name`() {
        assertEquals(listOf("Backgrounds", "MUSIC"), library.renamingCategory("Music", "MUSIC").categories)
        assertSame(library, library.renamingCategory("Music", "backgrounds"))
        assertSame(library, library.renamingCategory("Music", " "))
    }

    @Test
    fun `deleting a category keeps its clips`() {
        val left = library.withoutCategory("Music")
        assertEquals(listOf("Backgrounds"), left.categories)
        assertEquals(3, left.items.size)
        assertNull(left.item(hymn.path)?.category)
    }

    @Test
    fun `new clips go first, and one already there is not added again`() {
        val extra = libraryItemOf("/a/New.mp4")
        val grown = library.withNew(listOf(extra, extra, loop))
        assertEquals(listOf(extra, loop, hymn, camera), grown.items)
    }
}
