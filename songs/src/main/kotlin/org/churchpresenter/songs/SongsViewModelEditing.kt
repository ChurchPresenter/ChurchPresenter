package org.churchpresenter.songs

import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongFileName
import org.churchpresenter.core.models.songs.SongFileParser
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.diagnostics.Log
import java.io.File

private const val SONG_NUMBER_DIGITS = 4
private const val UNTITLED_SONG = "Untitled"

/** `0042 - Title.song`, with whatever in the title a file name cannot hold replaced. */
internal fun SongsViewModel.buildSongFileName(number: String, title: String): String {
    val safeTitle = SongFileName.sanitize(title).ifBlank { UNTITLED_SONG }
    return if (number.isNotBlank()) {
        "${number.padStart(SONG_NUMBER_DIGITS, '0')} - $safeTitle.song"
    } else {
        "$safeTitle.song"
    }
}

/**
 * Moves the .song file when the songbook, title or number changed, and returns the song with
 * its new path — or null when nothing had to move.
 */
internal fun SongsViewModel.moveSongFile(oldSong: SongItem, newSong: SongItem, storageDir: String): SongItem? {
    val oldFile = File(oldSong.sourceFile)
    if (!oldFile.exists()) return null
    val songbookChanged = oldSong.songbook != newSong.songbook
    val titleChanged = oldSong.title != newSong.title
    val numberChanged = oldSong.number != newSong.number
    if (!songbookChanged && !titleChanged && !numberChanged) return null

    val targetDir = if (songbookChanged) File(storageDir, newSong.songbook) else oldFile.parentFile
    if (!targetDir.exists()) targetDir.mkdirs()
    val newFileName = if (titleChanged || numberChanged) {
        buildSongFileName(newSong.number, newSong.title)
    } else {
        oldFile.name
    }

    val newFile = File(targetDir, newFileName)
    oldFile.copyTo(newFile, overwrite = true)
    if (oldFile.absolutePath != newFile.absolutePath) oldFile.delete()
    if (songbookChanged) deleteIfEmpty(oldFile.parentFile)
    return newSong.copy(sourceFile = newFile.absolutePath)
}

/**
 * Removes [dir] once its last song has gone — a song book folder, never the songs folder itself,
 * which holds the songs with no song book.
 */
internal fun SongsViewModel.deleteIfEmpty(dir: File?) {
    val songsFolder = appSettings.songSettings.storageDirectory
    if (dir == null || (songsFolder.isNotEmpty() && dir.absoluteFile == File(songsFolder).absoluteFile)) return
    if (dir.isDirectory && dir.listFiles()?.isEmpty() == true) dir.delete()
}

/**
 * Runs [edit] -- one of the edits below, which read, write, move and delete song files -- on the IO
 * dispatcher, and hands what it returned to [onDone] back on the view model's own dispatcher. The
 * editor and the Songs tab call this rather than an edit directly: a song folder on a cloud-synced
 * or network drive takes seconds to write, and the window froze for all of it.
 */
fun <T> SongsViewModel.editInBackground(edit: SongsViewModel.() -> T, onDone: (T) -> Unit = {}) {
    viewModelScope.launch {
        val result = withContext(ioDispatcher) { edit() }
        onDone(result)
    }
}

fun SongsViewModel.updateSong(
    oldSong: SongItem,
    newSong: SongItem,
    storageDir: String = appSettings.songSettings.storageDirectory,
): Boolean {
    if (remoteModeActive) return false
    return savingSong { writeEditedSong(oldSong, newSong, storageDir) }
}

private fun SongsViewModel.writeEditedSong(oldSong: SongItem, newSong: SongItem, storageDir: String): Boolean {
    var songToSave = newSong

    // Handle .song file moves/renames when songbook, title, or number change
    if (oldSong.sourceFile.isNotEmpty() && storageDir.isNotEmpty()) {
        songToSave = moveSongFile(oldSong, newSong, storageDir) ?: songToSave
    }

    // Update in memory
    songsDataState.value.updateSong(oldSong, songToSave)

    // Save to file (pass BOTH old and new song)
    val saved = songsDataState.value.saveSongToFile(oldSong, songToSave, storageDir)
    if (!saved) {
        val which = oldSong.sourceFile.ifEmpty { oldSong.title }
        Log.warn(SONG_SAVE_LOG_TAG, "Song not saved: nothing written for $which")
        return false
    }
    // Re-selected by applyFilters once the list is shown again.
    pendingSelectSourceFile = songToSave.sourceFile
    // The library in memory already holds the edit: show it now, rather than re-reading
    // every song file to find the one just written -- seconds to minutes on a large library.
    // The folder watcher still notices the write and checks the folder behind it.
    val edited = songsDataState.value
    viewModelScope.launch {
        val lyrics = lyricsForSearch(edited.getSongs())
        // The library was read again, or another shown, while the lyrics were built: that one stays.
        if (songsDataState.value === edited) applySongList(edited.getSongs(), edited, lyrics)
    }
    return true
}

/**
 * Gives every song in [songbook] the same pair of backgrounds, rewriting each `.song` file.
 * Returns how many were written — 0 when nothing matched or the library is remote.
 *
 * A song whose file has gone missing is skipped rather than recreated: the library on disk is
 * the record, and this must not resurrect a song someone deleted outside the app.
 */
fun SongsViewModel.applyBackgroundToSongbook(
    songbook: String,
    background: SongBackground,
    lowerThirdBackground: SongBackground,
): Int {
    if (remoteModeActive || songbook.isBlank()) return 0
    val parser = SongFileParser()
    var written = 0
    allSongItemsState.value
        .filter { it.songbook == songbook && it.sourceFile.isNotBlank() }
        .forEach { song ->
            if (!File(song.sourceFile).exists()) return@forEach
            try {
                parser.writeSongFile(
                    song.copy(background = background, lowerThirdBackground = lowerThirdBackground),
                    song.sourceFile,
                )
                written++
            } catch (_: Exception) {
                // One unwritable file must not abandon the rest of the book.
            }
        }
    if (written > 0) loadSongs()
    return written
}

fun SongsViewModel.createSong(
    song: SongItem,
    storageDir: String = appSettings.songSettings.storageDirectory,
): Boolean {
    if (remoteModeActive || storageDir.isEmpty()) return false
    return savingSong {
        // No song book is the top of the songs folder.
        val targetDir = if (song.songbook.isBlank()) File(storageDir) else File(storageDir, song.songbook)
        if (!targetDir.exists()) targetDir.mkdirs()

        val filePath = File(targetDir, buildSongFileName(song.number, song.title)).absolutePath
        SongFileParser().writeSongFile(song.copy(sourceFile = filePath), filePath)

        loadSongs()
        true
    }
}

fun SongsViewModel.deleteSong(song: SongItem): Boolean {
    if (remoteModeActive) return false
    return try {
        if (song.sourceFile.isNotEmpty()) {
            val file = File(song.sourceFile)
            if (file.exists()) file.delete()
            deleteIfEmpty(file.parentFile)
        }
        loadSongs()
        true
    } catch (_: Exception) {
        false
    }
}

/**
 * Adds the currently selected song to the schedule.
 * Returns true if successfully added, false otherwise.
 */
fun SongsViewModel.addCurrentSongToSchedule(
    onAdd: (songNumber: Int, title: String, songbook: String, songId: String) -> Unit,
): Boolean {
    val items = filteredSongItemsState.value
    val idx = selectedSongIndexState.value
    if (idx < 0 || idx >= items.size) return false
    val song = items[idx]
    onAdd(
        song.number.toIntOrNull() ?: 0,
        song.title,
        song.songbook,
        song.songId,
    )
    return true
}
