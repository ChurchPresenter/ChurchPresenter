package org.churchpresenter.calendar

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.churchpresenter.sharedui.utils.FolderChecks
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardWatchEventKinds
import java.nio.file.WatchEvent
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalendarFileWatcherTest {

    private val folder: File = Files.createTempDirectory("calendar-watch").toFile()

    @AfterTest
    fun cleanUp() {
        FolderChecks.enabled = false
        folder.deleteRecursively()
    }

    private class Event<T>(
        private val kind: WatchEvent.Kind<T>,
        private val context: T?,
    ) : WatchEvent<T> {
        override fun kind(): WatchEvent.Kind<T> = kind
        override fun count(): Int = 1
        override fun context(): T? = context
    }

    /** A change as the watch service would deliver it, by file name alone. */
    private fun changed(name: String?) =
        Event(StandardWatchEventKinds.ENTRY_MODIFY, name?.let { File(it).toPath() })

    private class Heard {
        var calendar = 0
        var presets = 0
    }

    private suspend fun CalendarFileWatcher.hear(vararg events: WatchEvent<*>): Heard {
        val heard = Heard()
        report(events.toList(), onChanged = { heard.calendar++ }, onPresetsChanged = { heard.presets++ })
        return heard
    }

    @Test
    fun `a folder that is not there is watched by doing nothing`() = runTest {
        var heard = false

        CalendarFileWatcher(File(folder, "missing")).run(onChanged = { heard = true })

        assertFalse(heard)
    }

    @Test
    fun `both files are noticed by looking, whether or not events arrive`() = runBlocking {
        FolderChecks.enabled = true
        File(folder, CALENDAR_FILE).writeText("{}")
        val calendar = CompletableDeferred<Unit>()
        val presets = CompletableDeferred<Unit>()
        val job = launch(Dispatchers.IO) {
            CalendarFileWatcher(folder, pollMs = 20).run({ calendar.complete(Unit) }, { presets.complete(Unit) })
        }
        withTimeout(WAIT_MS) {
            // Written again until heard: the watcher may not have taken its first look yet.
            var edit = 0
            while (!calendar.isCompleted || !presets.isCompleted) {
                edit++
                if (!calendar.isCompleted) File(folder, CALENDAR_FILE).writeText("x".repeat(edit))
                if (!presets.isCompleted) File(folder, PRESET_FILE).writeText("x".repeat(edit))
                delay(100)
            }
        }
        job.cancelAndJoin()
    }

    @Test
    fun `an event for a file that has gone is read once, not for ever`() = runTest {
        val watcher = CalendarFileWatcher(folder)

        assertEquals(1, watcher.hear(changed(CALENDAR_FILE)).calendar)
        assertEquals(0, watcher.hear(changed(CALENDAR_FILE)).calendar)
    }

    @Test
    fun `a change to the calendar alone does not reload the presets`() = runBlocking {
        FolderChecks.enabled = true
        File(folder, CALENDAR_FILE).writeText("{}")
        File(folder, PRESET_FILE).writeText("{}")
        File(folder, "notes.txt").writeText("not one of the two")
        val calendar = CompletableDeferred<Unit>()
        var presets = 0
        val job = launch(Dispatchers.IO) {
            CalendarFileWatcher(folder, pollMs = 20).run({ calendar.complete(Unit) }, { presets++ })
        }
        withTimeout(WAIT_MS) {
            var edit = 0
            while (!calendar.isCompleted) {
                File(folder, CALENDAR_FILE).writeText("x".repeat(++edit))
                delay(100)
            }
        }
        job.cancelAndJoin()

        assertEquals(0, presets)
    }

    /** Counts the times a coroutine is resumed on it, as the event thread would be. */
    private class Counting : CoroutineDispatcher() {
        val resumed = AtomicInteger()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            resumed.incrementAndGet()
            Dispatchers.Default.dispatch(context, block)
        }
    }

    @Test
    fun `a quiet folder does not wake the caller, and a change to it still arrives`() = runBlocking {
        val caller = Counting()
        val heard = CompletableDeferred<Unit>()
        val job = launch(caller) {
            CalendarFileWatcher(folder, pollMs = WAIT_MS * 10).run({ heard.complete(Unit) })
        }
        delay(SETTLE_MS)
        val before = caller.resumed.get()
        delay(SETTLE_MS)
        assertEquals(before, caller.resumed.get(), "nothing happened, so nothing to come back for")

        withTimeout(WAIT_MS) {
            var edit = 0
            while (!heard.isCompleted) {
                File(folder, CALENDAR_FILE).writeText("x".repeat(++edit))
                delay(WRITE_EVERY_MS)
            }
        }
        job.cancelAndJoin()
    }

    @Test
    fun `the watch stops when the window closes`() = runTest {
        val job = launch { CalendarFileWatcher(folder).run(onChanged = {}) }
        yield()

        job.cancelAndJoin()

        assertTrue(job.isCancelled)
    }

    @Test
    fun `a change to the calendar file is reported`() = runTest {
        File(folder, CALENDAR_FILE).writeText("{}")

        val heard = CalendarFileWatcher(folder).hear(changed(CALENDAR_FILE))

        assertEquals(1, heard.calendar)
        assertEquals(0, heard.presets)
    }

    @Test
    fun `a change to the presets file goes to its own callback`() = runTest {
        File(folder, PRESET_FILE).writeText("{}")

        val heard = CalendarFileWatcher(folder).hear(changed(PRESET_FILE))

        assertEquals(0, heard.calendar)
        assertEquals(1, heard.presets)
    }

    @Test
    fun `this window's own save is not read back as somebody else's`() = runTest {
        val watcher = CalendarFileWatcher(folder)
        File(folder, CALENDAR_FILE).writeText("{}")
        watcher.savedHere()

        assertEquals(0, watcher.hear(changed(CALENDAR_FILE)).calendar, "what we just wrote")

        File(folder, CALENDAR_FILE).writeText("""{"services":[]}""")

        assertEquals(1, watcher.hear(changed(CALENDAR_FILE)).calendar, "what somebody else wrote")
    }

    @Test
    fun `the presets file remembers its own save the same way`() = runTest {
        val watcher = CalendarFileWatcher(folder)
        File(folder, PRESET_FILE).writeText("{}")
        watcher.savedPresetsHere()

        assertEquals(0, watcher.hear(changed(PRESET_FILE)).presets)
    }

    @Test
    fun `what a sync client writes on the way in counts as the file`() = runTest {
        File(folder, CALENDAR_FILE).writeText("{}")

        assertEquals(1, CalendarFileWatcher(folder).hear(changed("$CALENDAR_FILE.sync-conflict")).calendar)
        assertEquals(1, CalendarFileWatcher(folder).hear(changed("incoming.tmp")).calendar)
    }

    @Test
    fun `an overflow is taken as a change to both files`() = runTest {
        File(folder, CALENDAR_FILE).writeText("{}")
        File(folder, PRESET_FILE).writeText("{}")

        val heard = CalendarFileWatcher(folder).hear(Event(StandardWatchEventKinds.OVERFLOW, null))

        assertEquals(1, heard.calendar)
        assertEquals(1, heard.presets)
    }

    @Test
    fun `the backups and anything else in the folder are not changes`() = runTest {
        val heard = CalendarFileWatcher(folder).hear(
            changed("$CALENDAR_FILE.bak1"),
            changed("$CALENDAR_FILE.corrupt-20260920"),
            changed("notes.txt"),
            changed(null),
        )

        assertEquals(0, heard.calendar)
        assertEquals(0, heard.presets)
    }

    @Test
    fun `an edit that leaves the file the same length is still somebody else's`() = runTest {
        val watcher = CalendarFileWatcher(folder)
        File(folder, CALENDAR_FILE).writeText("{\"a\":1}")
        watcher.savedHere()

        File(folder, CALENDAR_FILE).writeText("{\"a\":2}")

        assertEquals(1, watcher.hear(changed(CALENDAR_FILE)).calendar)
    }

    private companion object {
        const val WAIT_MS = 30_000L
        const val SETTLE_MS = 600L
        const val WRITE_EVERY_MS = 2_000L
    }
}
