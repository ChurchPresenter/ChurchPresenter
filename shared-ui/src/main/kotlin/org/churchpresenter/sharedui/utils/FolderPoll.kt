package org.churchpresenter.sharedui.utils

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/*
 * Looking at a folder again and again, beside the operating system's own folder events. A folder
 * another computer shares is why: those events are not sent for its writes everywhere (never on
 * Linux, late on macOS), and a share that drops takes the watch with it.
 */

/** How often a folder is looked at. */
const val FOLDER_POLL_MS = 5_000L

/** A folder that takes long to list is looked at less often: this many times as long as a look took. */
private const val COST_FACTOR = 20L

private const val NANOS_PER_MS = 1_000_000L

/**
 * Whether folders that already have a watcher are looked at as well: the app keeps this at the
 * user's "check shared folders" setting. Off, only what has no watcher is looked at.
 */
object FolderChecks {
    @Volatile var enabled: Boolean = false
}

/** A file as a look at its folder sees it. */
data class FileStamp(val size: Long, val modifiedMs: Long)

/**
 * The files of [folder] that [accept] takes, by their path in it, with those of its subfolders when
 * [recursive]; null while it is not a folder that can be read. Blocking: run it on `Dispatchers.IO`.
 */
fun folderStamps(folder: File, recursive: Boolean, accept: (name: String) -> Boolean): Map<String, FileStamp>? {
    if (!folder.isDirectory) return null
    val root = folder.toPath()
    val found = HashMap<String, FileStamp>()
    val visitor = object : SimpleFileVisitor<Path>() {
        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            if (!attrs.isDirectory && accept(file.fileName.toString())) {
                found[root.relativize(file).toString()] = FileStamp(attrs.size(), attrs.lastModifiedTime().toMillis())
            }
            return FileVisitResult.CONTINUE
        }

        // A file or subfolder that goes while it is being listed is simply not there.
        override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult = FileVisitResult.CONTINUE
    }
    return try {
        Files.walkFileTree(root, emptySet(), if (recursive) Int.MAX_VALUE else 1, visitor)
        found
    } catch (_: IOException) {
        null
    }
}

/**
 * Calls [onChange] each time what [read] returns differs from before and has stood still for one
 * more look, so a copy in progress is not reported half-written. Runs until cancelled. A null from
 * [read] (the folder is gone, the share dropped) is not reported: what was there is kept until it is
 * back. While [enabled] says no, nothing is read; turned on, what the folder holds is reported once.
 */
suspend fun <T : Any> pollForChanges(
    read: () -> T?,
    intervalMs: Long = FOLDER_POLL_MS,
    io: CoroutineDispatcher = Dispatchers.IO,
    enabled: () -> Boolean = { FolderChecks.enabled },
    onChange: suspend (T) -> Unit,
) {
    var reported = if (enabled()) withContext(io) { read() } else null
    var previous = reported
    var cost = 0L
    while (currentCoroutineContext().isActive) {
        delay(maxOf(intervalMs, cost * COST_FACTOR))
        if (!enabled()) continue
        val started = System.nanoTime()
        val now = withContext(io) { read() }
        cost = (System.nanoTime() - started) / NANOS_PER_MS
        if (now != null && now != reported && now == previous) {
            reported = now
            onChange(now)
        }
        previous = now
    }
}
