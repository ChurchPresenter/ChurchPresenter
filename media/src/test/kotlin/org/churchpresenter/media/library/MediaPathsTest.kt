package org.churchpresenter.media.library

import org.churchpresenter.settings.utils.Constants
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaPathsTest {

    private val names = SuggestedCategories(music = "Music", backgrounds = "Backgrounds")
    private val categories = listOf("Backgrounds", "Music", "Testimonies")

    private fun suggested(
        path: String,
        seconds: Int? = null,
        sound: Boolean? = null,
        among: List<String> = categories,
    ) = suggestCategory(path, seconds, sound, among, names)

    @Test
    fun `an address is told from a path`() {
        assertTrue(isNetworkAddress("rtsp://camera.local/1"))
        assertFalse(isNetworkAddress("/clips/a.mp4"))
        assertFalse(isNetworkAddress("C:\\clips\\a.mp4"))
    }

    @Test
    fun `the type comes from the path`() {
        assertEquals(Constants.MEDIA_TYPE_URL, mediaTypeOf("https://example.org/a.mp3"))
        assertEquals(Constants.MEDIA_TYPE_AUDIO, mediaTypeOf("/clips/a.MP3"))
        assertEquals(Constants.MEDIA_TYPE_LOCAL, mediaTypeOf("/clips/a.mp4"))
    }

    @Test
    fun `a rename keeps the file's ending`() {
        val clip = libraryItemOf(File("clips", "Waves.mp4").path)
        assertEquals("Waves", clip.nameWithoutEnding())
        assertEquals("Sea.mp4", clip.renamed(" Sea ").name)
        assertEquals("Sea.mp4", clip.renamed("Sea.MP4").name, "typed again, it is not doubled")
        assertEquals("Sea.mov.mp4", clip.renamed("Sea.mov").name)
        assertEquals("Waves.mp4", clip.renamed("  ").name)
        assertEquals("Waves.mp4", clip.renamed(".mp4").name)
    }

    @Test
    fun `an address or a file without an ending is renamed whole`() {
        assertEquals("Lobby", libraryItemOf("rtsp://camera.local/1.mp4").renamed("Lobby").name)
        assertEquals("", libraryItemOf(File("clips", "README").path).ending())
    }

    @Test
    fun `only media files are taken in`() {
        assertTrue(isMediaFile(File("a.MP4")))
        assertTrue(isMediaFile(File("a.mp3")))
        assertFalse(isMediaFile(File("a.pdf")))
    }

    @Test
    fun `a category named in the file or its folder is suggested first`() {
        assertEquals("Testimonies", suggested(File("Testimonies", "Ann.mp3").path))
        assertEquals("Music", suggested(File("clips", "worship music.mp4").path))
    }

    @Test
    fun `sound goes to music, and a short silent video to backgrounds`() {
        assertEquals("Music", suggested(File("clips", "Hymn.mp3").path))
        assertEquals("Backgrounds", suggested(File("clips", "Waves.mp4").path, seconds = 60, sound = false))
    }

    @Test
    fun `a long, loud or unmeasured video gets no suggestion`() {
        val clip = File("clips", "Waves.mp4").path
        assertNull(suggested(clip, seconds = 61, sound = false))
        assertNull(suggested(clip, seconds = 20, sound = true))
        assertNull(suggested(clip, sound = false))
        assertNull(suggested("rtsp://music.local/1"))
    }

    @Test
    fun `a category that was deleted is not suggested`() {
        assertNull(suggested(File("clips", "Hymn.mp3").path, among = listOf("Kids")))
        assertNull(suggested(File("clips", "Waves.mp4").path, 20, false, among = listOf("Kids")))
    }

    @Test
    fun `lengths read as a clock`() {
        assertEquals("0:05", clockText(5))
        assertEquals("3:25", clockText(205))
        assertEquals("1:02:03", clockText(3723))
    }
}
