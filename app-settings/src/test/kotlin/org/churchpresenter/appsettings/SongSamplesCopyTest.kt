package org.churchpresenter.appsettings

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The sample songs the storage pane copies into a song folder on request. */
class SongSamplesCopyTest {

    @TempDir
    lateinit var root: File

    /** The sample songs this module bundles, as its index lists them. */
    private val bundled: List<String> = checkNotNull(javaClass.getResourceAsStream("/song_samples/index.txt"))
        .use { it.readBytes().toString(Charsets.UTF_8) }
        .lines()
        .filter { it.isNotBlank() }

    @Test
    fun `every bundled song is copied into a samples folder it makes`() = runBlocking {
        val copied = copySongSamples(root.absolutePath)

        val samples = File(root, "Song Samples")
        assertEquals(bundled.size, copied)
        assertEquals(bundled.toSet(), samples.list().orEmpty().toSet())
    }

    @Test
    fun `copying again into the folder that is already there writes the songs over it`() = runBlocking {
        val samples = File(root, "Song Samples").apply { mkdirs() }
        val stale = File(samples, bundled.first()).apply { writeText("stale") }

        assertEquals(bundled.size, copySongSamples(root.absolutePath))
        assertTrue(stale.readText() != "stale", "the old copy is replaced by the bundled song")
    }
}
