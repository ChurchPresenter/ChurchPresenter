package org.churchpresenter.media.tabs

import androidx.compose.runtime.mutableStateListOf
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.io.LatestWriteQueue
import org.churchpresenter.core.models.io.writeTextAtomically
import org.churchpresenter.diagnostics.Log

/**
 * Recent media files, mirroring `RecentPictureFolders` in `PicturesTab.kt`.
 *
 * `internal` rather than private so the bar it feeds can be driven from a test by seeding [paths]
 * and [pinned]. [file], [pinnedFile] and [load] are `internal var`/`internal fun` for the same
 * reason: a test points them at a temp dir before calling [add]/[togglePin]/[clear]/[load], so the
 * real read/write logic runs without ever touching the developer's own recent/pinned JSON files
 * under `~/.churchpresenter`. Nothing else is widened.
 */
object RecentMediaFiles {
    private const val MAX = 10
    internal var file = java.io.File(System.getProperty("user.home"), ".churchpresenter/recent_media_files.json")
    internal var pinnedFile = java.io.File(System.getProperty("user.home"), ".churchpresenter/pinned_media_files.json")
    val paths = mutableStateListOf<String>()
    val pinned = mutableStateListOf<String>()

    init { load() }

    fun add(path: String) {
        paths.remove(path)
        paths.add(0, path)
        while (paths.size > MAX) paths.removeLast()
        save()
    }

    fun togglePin(path: String) {
        if (path in pinned) {
            pinned.remove(path)
        } else {
            pinned.remove(path)
            pinned.add(0, path)
        }
        savePinned()
    }

    fun clear() {
        val keep = paths.filter { it in pinned }
        paths.clear()
        paths.addAll(keep)
        save()
    }

    internal fun load() {
        LatestWriteQueue.shared.flush(file)
        LatestWriteQueue.shared.flush(pinnedFile)
        try {
            if (file.exists()) {
                val json = Json { ignoreUnknownKeys = true }
                val list = json.decodeFromString<List<String>>(file.readText())
                paths.clear()
                paths.addAll(list.take(MAX))
            }
        } catch (_: Exception) {
            Log.warn("media", "Could not read the recent files list")
        }
        try {
            if (pinnedFile.exists()) {
                val json = Json { ignoreUnknownKeys = true }
                val list = json.decodeFromString<List<String>>(pinnedFile.readText())
                pinned.clear()
                pinned.addAll(list)
            }
        } catch (_: Exception) {
            Log.warn("media", "Could not read the pinned files list")
        }
    }

    private fun save() = persist(file, paths.toList())

    private fun savePinned() = persist(pinnedFile, pinned.toList())

    /** Queued for the file writer: a click on a recent file must not wait for the disk. */
    private fun persist(target: java.io.File, items: List<String>) {
        LatestWriteQueue.shared.submit(target) {
            try {
                target.parentFile?.mkdirs()
                target.writeTextAtomically(Json { encodeDefaults = true }.encodeToString(items))
            } catch (_: Exception) {
                Log.warn("media", "Could not save a recent or pinned files list")
            }
        }
    }
}
