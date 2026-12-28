package org.churchpresenter.slides.tabs

import androidx.compose.runtime.mutableStateListOf
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.io.LatestWriteQueue
import org.churchpresenter.core.models.io.writeTextAtomically
import org.churchpresenter.diagnostics.Log
import java.io.File

/**
 * Recent picture folders, mirroring `data/RecentPresentationFiles` for the Pictures tab.
 *
 * `internal` rather than private so the bar it feeds can be driven from a test by seeding [folders]
 * and [pinned] — they are the state the bar renders from, and the sibling object this copies is
 * public for the same reason. [file], [pinnedFile] and [load] are `internal var`/`internal fun` for
 * the same reason: a test points them at a temp dir before calling [add]/[togglePin]/[clear]/[load],
 * so the real read/write logic runs without ever touching the developer's own recent/pinned JSON
 * files under `~/.churchpresenter`. Nothing else is widened.
 */
internal object RecentPictureFolders {
    private const val MAX = 10
    internal var file = File(System.getProperty("user.home"), ".churchpresenter/recent_picture_folders.json")
    internal var pinnedFile = File(System.getProperty("user.home"), ".churchpresenter/pinned_picture_folders.json")
    val folders = mutableStateListOf<String>()
    val pinned = mutableStateListOf<String>()

    init { load() }

    fun add(path: String) {
        folders.remove(path)
        folders.add(0, path)
        while (folders.size > MAX) folders.removeLast()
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
        val keep = folders.filter { it in pinned }
        folders.clear()
        folders.addAll(keep)
        save()
    }

    internal fun load() {
        LatestWriteQueue.shared.flush(file)
        LatestWriteQueue.shared.flush(pinnedFile)
        try {
            if (file.exists()) {
                val json = Json { ignoreUnknownKeys = true }
                val list = json.decodeFromString<List<String>>(file.readText())
                folders.clear()
                folders.addAll(list.take(MAX))
            }
        } catch (_: Exception) {
            Log.warn("pictures", "Could not read the recent folders list")
        }
        try {
            if (pinnedFile.exists()) {
                val json = Json { ignoreUnknownKeys = true }
                val list = json.decodeFromString<List<String>>(pinnedFile.readText())
                pinned.clear()
                pinned.addAll(list)
            }
        } catch (_: Exception) {
            Log.warn("pictures", "Could not read the pinned folders list")
        }
    }

    private fun save() = persist(file, folders.toList())

    private fun savePinned() = persist(pinnedFile, pinned.toList())

    /** Queued for the file writer: a click on a recent item must not wait for the disk. */
    private fun persist(target: java.io.File, items: List<String>) {
        LatestWriteQueue.shared.submit(target) {
            try {
                target.parentFile?.mkdirs()
                target.writeTextAtomically(Json { encodeDefaults = true }.encodeToString(items))
            } catch (_: Exception) {
                Log.warn("pictures", "Could not save a recent or pinned folders list")
            }
        }
    }
}
