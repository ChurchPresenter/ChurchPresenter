package org.churchpresenter.calendar

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.sharedui.utils.FOLDER_POLL_MS
import org.churchpresenter.sharedui.utils.folderStamps
import org.churchpresenter.sharedui.utils.pollForChanges
import java.io.File
import java.io.IOException
import java.nio.file.FileSystems
import java.nio.file.StandardWatchEventKinds
import java.nio.file.WatchEvent
import java.nio.file.WatchService
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Watches `calendar.json` and `presets.json` for a write this window did not make.
 *
 * What it is for is a **shared folder**: point two machines at one Dropbox/OneDrive/Syncthing
 * directory and the other machine's save arrives here as a file change. Without this the window
 * reads the file once, when it opens, and a planner watching the screen sees nothing until they
 * reopen it — which is the difference between "it syncs" and "it syncs, eventually, if you know".
 *
 * Two details it exists to handle:
 *
 * - **Its own writes look identical.** Every save this window makes is a write to the same file, so
 *   the watcher reports them too. [savedHere] and [savedPresetsHere] are called by the stores' own
 *   save paths; a change whose content matches what was just written is not reported back.
 * - **A sync client writes more than once.** A file arriving over a network is commonly written as
 *   a temporary file and renamed, or written in parts, so one logical change is several events.
 *   They are coalesced over [QUIET_PERIOD_MS], after which the file is read once.
 */
class CalendarFileWatcher(
    private val folder: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** How often the files are looked at, beside waiting for events. */
    private val pollMs: Long = FOLDER_POLL_MS,
) {
    /** A digest of each file as this window last wrote or read it — see [savedHere]. */
    private val lastWrittenHere = ConcurrentHashMap<String, String>()

    /** Called after this window saves the calendar, so its own write is not read back as somebody else's. */
    fun savedHere() = noteWritten(CALENDAR_FILE)

    /** The same for `presets.json`. */
    fun savedPresetsHere() = noteWritten(PRESET_FILE)

    private fun noteWritten(name: String) {
        lastWrittenHere[name] = digestOf(File(folder, name))
    }

    /** Whether [name] differs from what this window last wrote, remembering the new length either way. */
    private fun changedElsewhere(name: String): Boolean {
        val now = digestOf(File(folder, name))
        return lastWrittenHere.put(name, now) != now
    }

    /**
     * Looks at the two files as well as waiting for events: another computer's writes to a shared
     * folder do not always raise them.
     */
    private suspend fun poll(onChanged: suspend () -> Unit, onPresetsChanged: suspend () -> Unit) {
        val names = listOf(CALENDAR_FILE, PRESET_FILE)
        withContext(io) { names.forEach { lastWrittenHere.putIfAbsent(it, digestOf(File(folder, it))) } }
        pollForChanges({ folderStamps(folder, recursive = false) { it in names } }, pollMs, io) {
            if (withContext(io) { changedElsewhere(CALENDAR_FILE) }) onChanged()
            if (withContext(io) { changedElsewhere(PRESET_FILE) }) onPresetsChanged()
        }
    }

    /**
     * Watches until the coroutine is cancelled.
     *
     * A watch that cannot be started — a folder that is not there, a filesystem with no watch
     * service — is not an error worth showing: the window still works, it simply does not notice
     * the other machine. Editing on one machine at a time is what most of them do anyway.
     */
    suspend fun run(onChanged: suspend () -> Unit, onPresetsChanged: suspend () -> Unit = {}) {
        // Made on [io]: the caller is the window's composition scope, on the event thread, and
        // checking the folder and registering it touch the disk (CHURCH-PRESENTER-DESKTOP-R5).
        if (!withContext(io) { folder.isDirectory }) return
        coroutineScope {
            launch { poll(onChanged, onPresetsChanged) }
            watch(onChanged, onPresetsChanged)
        }
    }

    /**
     * The whole wait is made on [io], and the caller, on the event thread, is resumed only when
     * something did happen: coming back after every empty look woke it five times a second for as long
     * as the app ran (CHURCH-PRESENTER-DESKTOP-R5).
     */
    private suspend fun watch(onChanged: suspend () -> Unit, onPresetsChanged: suspend () -> Unit) {
        flow {
            val service = openWatch() ?: return@flow
            try {
                while (currentCoroutineContext().isActive) {
                    val key = service.poll(POLL_MS, TimeUnit.MILLISECONDS) ?: continue
                    val events = key.pollEvents()
                    key.reset()
                    emit(events)
                }
            } finally {
                // Closing waits for the watch's own thread to stop, hundreds of milliseconds on Windows.
                runCatching { service.close() }
            }
        }.flowOn(io).collect { report(it, onChanged, onPresetsChanged) }
    }

    /** A watch on [folder], or null when there is no folder or it cannot be watched. */
    private fun openWatch(): WatchService? {
        val service = runCatching { FileSystems.getDefault().newWatchService() }.getOrNull() ?: return null
        val registered = runCatching {
            folder.toPath().register(
                service,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
            )
        }.isSuccess
        if (!registered) runCatching { service.close() }
        return service.takeIf { registered }
    }

    /** What one batch of events means; the loop above hands it what the watch delivered. */
    internal suspend fun report(
        events: List<WatchEvent<*>>,
        onChanged: suspend () -> Unit,
        onPresetsChanged: suspend () -> Unit,
    ) {
        val calendar = events.any { it.touches(CALENDAR_FILE) }
        val presets = events.any { it.touches(PRESET_FILE) }
        if (!calendar && !presets) return
        // Let a sync client finish writing before reading what it wrote.
        delay(QUIET_PERIOD_MS)
        if (calendar && withContext(io) { changedElsewhere(CALENDAR_FILE) }) onChanged()
        if (presets && withContext(io) { changedElsewhere(PRESET_FILE) }) onPresetsChanged()
    }

    private fun WatchEvent<*>.touches(file: String): Boolean {
        if (kind() == StandardWatchEventKinds.OVERFLOW) return true
        val name = context()?.toString() ?: return false
        // The backups and the quarantine copies are this app's own bookkeeping; only the file
        // itself, and whatever a sync client renames into place, is a change worth reading.
        return name == file || name.startsWith("$file.sync") || name.endsWith(".tmp")
    }

    private companion object {
        /** How long to wait for a write to settle before reading it. */
        const val QUIET_PERIOD_MS = 400L

        /** How often the watch gives the coroutine a chance to be cancelled. */
        const val POLL_MS = 500L
    }
}

/** What [file] holds, as a digest: an edit that leaves the length alone is still an edit. */
private fun digestOf(file: File): String {
    val bytes = try {
        file.readBytes()
    } catch (_: IOException) {
        return ""
    }
    return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
