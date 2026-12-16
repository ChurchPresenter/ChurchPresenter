package org.churchpresenter.songs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.churchpresenter.core.models.songs.SongItem

/**
 * Which of the tab's dialogs is being asked for, and about which song.
 *
 * Held together because all three regions of the tab raise them — the song list, the lyrics panel
 * and the dialogs themselves — so as long as they were loose `var`s no region could be lifted into
 * a file of its own without a fistful of write-back callbacks.
 */
internal class SongDialogRequests {
    var editing by mutableStateOf<SongItem?>(null)
        private set
    var deleting by mutableStateOf<SongItem?>(null)
        private set
    var creatingNew by mutableStateOf(false)
        private set

    /** Why the editor's last Save did not go through, until it is saved or closed. */
    var saveError by mutableStateOf<String?>(null)

    /** Whether Save is waiting for a songs folder to be chosen. */
    var folderPrompt by mutableStateOf(false)

    fun edit(song: SongItem?) { editing = song; saveError = null }
    fun delete(song: SongItem?) { deleting = song }
    fun createNew() { creatingNew = true; saveError = null }

    fun closeEditor() { editing = null; saveError = null; folderPrompt = false }
    fun closeDelete() { deleting = null }
    fun closeNew() { creatingNew = false; saveError = null; folderPrompt = false }
}

/**
 * What is on the presenter right now, as the Songs tab tracks it.
 *
 * [songId] is the song's stable id rather than a list index, so it survives the filtered list being
 * rebuilt by a search — see AGENT.md's "Song Edit While Live" note.
 */
internal class SongLiveState {
    var songId by mutableStateOf<String?>(null)

    /** The song [songId] names, as it was sent -- what the split view's live column lists. */
    var song by mutableStateOf<SongItem?>(null)
    var sectionIndex by mutableStateOf(0)
    var lineIndex by mutableStateOf(0)

    /** Whether the title slide, rather than a lyric section, is the selection in the panel. */
    var titleSlideSelected by mutableStateOf(false)

    /**
     * The song whose go-live was last counted. Unlike [songId] — set by every push, a preview of a
     * schedule row included — it moves only when a song actually reaches the screen, so the Go Live
     * that follows a preview still counts as a new song.
     */
    var wentLiveSongId: String? = null

    fun live(songId: String?, sectionIndex: Int, lineIndex: Int) {
        this.songId = songId
        this.sectionIndex = sectionIndex
        this.lineIndex = lineIndex
    }
}

@Composable
internal fun rememberSongDialogRequests(): SongDialogRequests = remember { SongDialogRequests() }

@Composable
internal fun rememberSongLiveState(): SongLiveState = remember { SongLiveState() }
