package org.churchpresenter.server

import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongLibrary
import org.churchpresenter.diagnostics.Log
import java.io.File
import java.io.IOException

/**
 * The song library as calendar sync uses it: a phone names songs by id and title, and both come
 * from here. Read when first asked for, and again by [refresh] once a file in [folder] changed.
 */
internal class CalendarSongs(private val folder: File?) {

    private class Loaded(val fingerprint: Long, val songs: List<SongItem>)

    @Volatile
    private var loaded: Loaded? = null

    /** The library; an empty one is looked for again, as its folder may be on a drive not there yet. */
    fun all(): List<SongItem> {
        loaded?.let { return it.songs }
        refresh()
        return loaded?.songs.orEmpty()
    }

    /** Reads the library again when its files changed; one that has gone missing keeps the last list. */
    @Synchronized
    fun refresh() {
        val root = folder ?: return
        try {
            val fingerprint = fingerprint(root)
            if (loaded?.fingerprint == fingerprint) return
            val songs = SongLibrary(root).load()
            if (songs.isNotEmpty()) loaded = Loaded(fingerprint, songs)
        } catch (e: IOException) {
            Log.warn(TAG, "Calendar sync could not read the song library: ${e.javaClass.simpleName}")
        }
    }

    /** Changes when a file is added, removed, renamed or saved; costs a listing, not a read. */
    private fun fingerprint(root: File): Long =
        root.walkTopDown().filter { it.isFile }.sumOf { file ->
            var hash = file.path.hashCode().toLong()
            hash = hash * HASH_STEP + file.lastModified()
            hash * HASH_STEP + file.length()
        }

    private companion object {
        const val TAG = "CalendarSongs"
        const val HASH_STEP = 1_000_003L
    }
}
