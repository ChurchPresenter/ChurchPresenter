package org.churchpresenter.slides.tabs

import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.runBlocking
import org.churchpresenter.sharedui.filechooser.FileChooser
import java.io.File
import java.nio.file.Files
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.nio.file.Path as NioPath

/**
 * Choosing audio for a slideshow (#1175): one file or several, where the dialog starts, and a
 * cancelled or empty choice. The native dialog is stood in for as in `SlidesFileChooserTest`.
 */
class AudioChooserTest {

    private class FakeChooser(private val picked: List<String>?) : FileChooser() {
        var start: NioPath? = null
        var multipleAsked: Boolean? = null
        var filters: List<FileNameExtensionFilter> = emptyList()

        override suspend fun chooseImpl(
            path: NioPath,
            filters: List<FileNameExtensionFilter>,
            title: String,
            selectDirectory: Boolean,
            multiple: Boolean,
        ): List<NioPath>? {
            start = path
            multipleAsked = multiple
            this.filters = filters
            return picked?.map { Path(it) }
        }

        override suspend fun saveImpl(
            location: NioPath,
            suggestedName: String,
            filters: List<FileNameExtensionFilter>,
            title: String,
        ): NioPath? = null
    }

    @AfterTest
    fun cleanUp() {
        unmockkObject(FileChooser.Companion)
    }

    private fun chooser(picked: List<String>?): FakeChooser {
        mockkObject(FileChooser.Companion)
        return FakeChooser(picked).also { every { FileChooser.platformInstance } returns it }
    }

    private val a = File("/music/a.mp3").absolutePath
    private val b = File("/music/b.mp3").absolutePath

    @Test
    fun `several files come back in order, from the folder given`() = runBlocking {
        val fake = chooser(listOf(a, b))
        // A real folder: the chooser falls back to the home folder for one that is not there.
        val start = Files.createTempDirectory("cp-audio-start").toFile()
        try {
            assertEquals(listOf(a, b), chooseAudioFiles("Choose", "Audio files", start, multiple = true))
            assertEquals(true, fake.multipleAsked)
            assertEquals(Path(start.absolutePath), fake.start)
        } finally {
            start.deleteRecursively()
        }
        assertTrue("mp3" in fake.filters.single().extensions)
    }

    @Test
    fun `one file comes back alone`() = runBlocking {
        val fake = chooser(listOf(a))
        assertEquals(listOf(a), chooseAudioFiles("Choose", "Audio files", null, multiple = false))
        assertEquals(false, fake.multipleAsked)
    }

    @Test
    fun `a cancelled or empty choice is null`() = runBlocking {
        chooser(null)
        assertNull(chooseAudioFiles("Choose", "Audio files", null, multiple = true))
        assertNull(chooseAudioFiles("Choose", "Audio files", null, multiple = false))
        unmockkObject(FileChooser.Companion)
        chooser(emptyList())
        assertNull(chooseAudioFiles("Choose", "Audio files", null, multiple = true))
    }

    @Test
    fun `clock and seconds read the way the strip shows them`() {
        assertEquals("0:05", audioClock(5))
        assertEquals("3:45", audioClock(225))
        assertEquals("1:02:03", audioClock(3723))
        assertEquals("0:00", audioClock(-4))
        assertEquals("5", secondsText(5f))
        assertEquals("37.5", secondsText(37.5f).replace(',', '.'))
    }
}
