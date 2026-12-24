package org.churchpresenter.sharedui.utils

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class FolderPollTest {
    private val dir = Files.createTempDirectory("folder-poll").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun `a folder's stamps name the files taken, with its subfolders only when asked`() {
        File(dir, "a.song").writeText("one")
        File(dir, "notes.txt").writeText("no")
        File(dir, "book").mkdirs()
        File(dir, "book/b.song").writeText("four")
        val songs = { name: String -> name.endsWith(".song") }

        assertEquals(setOf("a.song"), folderStamps(dir, recursive = false, songs)?.keys)
        val all = folderStamps(dir, recursive = true, songs).orEmpty()
        assertEquals(setOf("a.song", "book${File.separator}b.song"), all.keys)
        assertEquals(3L, all.getValue("a.song").size)
        assertNull(folderStamps(File(dir, "missing"), recursive = true, songs))
        assertNull(folderStamps(File(dir, "a.song"), recursive = true, songs))
    }

    @Test
    fun `a change is reported once it stands still, and a folder that goes is not`() = runTest {
        var holds: String? = "first"
        val heard = mutableListOf<String>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val job = launch {
            pollForChanges({ holds }, intervalMs = STEP, io = dispatcher, enabled = { true }) { heard += it }
        }
        suspend fun look() {
            advanceTimeBy(STEP)
            runCurrent()
        }
        runCurrent()

        holds = "half written"
        look()
        holds = "written"
        look()
        assertEquals(emptyList(), heard, "still moving")
        look()
        assertEquals(listOf("written"), heard)
        look()
        assertEquals(listOf("written"), heard, "told once")

        holds = null
        look()
        look()
        holds = "written"
        look()
        assertEquals(listOf("written"), heard, "back as it was")
        holds = "edited"
        look()
        look()
        assertEquals(listOf("written", "edited"), heard)
        job.cancel()
    }

    @Test
    fun `nothing is read while checking is off, and turning it on reports what is there`() = runTest {
        var on = false
        var reads = 0
        val heard = mutableListOf<String>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val read = { "written".also { reads++ } }
        val job = launch { pollForChanges(read, STEP, dispatcher, { on }) { heard += it } }
        advanceTimeBy(STEP * 3)
        runCurrent()
        assertEquals(0, reads)

        on = true
        advanceTimeBy(STEP * 3)
        runCurrent()
        assertEquals(listOf("written"), heard)
        job.cancel()
    }

    private companion object {
        const val STEP = 1_000L
    }
}
