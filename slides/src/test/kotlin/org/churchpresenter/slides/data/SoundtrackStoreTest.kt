package org.churchpresenter.slides.data

import org.churchpresenter.core.models.schedule.PictureSoundtrack
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Each folder's remembered audio: kept across a restart, forgotten when removed, safe on a bad file. */
class SoundtrackStoreTest {
    private val dir: File = Files.createTempDirectory("cp-soundtracks").toFile()
    private val file = File(dir, "nested/picture_soundtracks.json")
    private val music = PictureSoundtrack(tracks = listOf("/music/a.mp3"), volume = 0.5f, fitToAudio = true)

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun `a folder's soundtrack is kept across a restart`() {
        SoundtrackStore(file).set("/pics", music)
        assertTrue(file.isFile)
        assertEquals(music, SoundtrackStore(file).soundtrack("/pics"))
        assertNull(SoundtrackStore(file).soundtrack("/other"))
    }

    @Test
    fun `null or no tracks forgets the folder`() {
        val store = SoundtrackStore(file)
        store.set("/pics", music)
        store.set("/pics", PictureSoundtrack())
        assertNull(SoundtrackStore(file).soundtrack("/pics"))
        store.set("/pics", music)
        store.set("/pics", null)
        assertNull(SoundtrackStore(file).soundtrack("/pics"))
    }

    @Test
    fun `setting what is already there does not write`() {
        val store = SoundtrackStore(file)
        store.set("/pics", null)
        assertFalse(file.exists(), "forgetting a folder never remembered writes nothing")
        store.set("/pics", music)
        file.delete()
        store.set("/pics", music)
        assertFalse(file.exists())
    }

    @Test
    fun `a damaged file reads as empty`() {
        file.parentFile.mkdirs()
        file.writeText("{ not json")
        assertNull(SoundtrackStore(file).soundtrack("/pics"))
    }

    @Test
    fun `a file that cannot be written is passed over`() {
        // The parent is a file, so the store cannot make its folder.
        val blocker = File(dir, "blocker").apply { writeText("x") }
        val store = SoundtrackStore(File(blocker, "picture_soundtracks.json"))
        store.set("/pics", music)
        assertEquals(music, store.soundtrack("/pics"))
    }
}
