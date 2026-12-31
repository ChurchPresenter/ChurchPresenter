package org.churchpresenter.songs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.utils.Constants
import java.util.IdentityHashMap

internal fun SongsViewModel.fetchRemoteDetailIfNeeded(index: Int) {
    val fetchLyrics = remoteFetchLyrics ?: return
    val items = filteredSongItemsState.value
    if (index < 0 || index >= items.size) return
    val song = items[index]
    if (song.lyrics.isNotEmpty()) return
    viewModelScope.launch {
        val lyrics = fetchLyrics(song.number, song.songbook)
        remoteSyncLog(
            "song_detail_fetch_result",
            mapOf("number" to song.number, "songbook" to song.songbook, "success" to (lyrics != null)),
        )
        if (lyrics == null) return@launch
        val updated = song.copy(lyrics = lyrics)
        fun List<SongItem>.replaced() = map { if (it.songId == song.songId) updated else it }
        filteredSongItemsState.value = filteredSongItemsState.value.replaced()
        allSongItemsState.value = allSongItemsState.value.replaced()
        songsDataState.value = Songs().also { it.addSongs(allSongItemsState.value) }
        // The fetched lyrics are the first sections this song has had; an index carried over from
        // whatever was selected before must not survive past their end.
        clampSectionSelection()
        // Only nudge the presenter if this song is still the one selected — the operator may
        // have already moved on to a different song by the time this fetch resolves.
        val currentIdx = selectedSongIndexState.value
        val current = filteredSongItemsState.value.getOrNull(currentIdx)
        if (current?.songId == song.songId) {
            remoteLyricsUpdatedState.value++
        }
    }
}

/** How the song book list names the songs at the top of the songs folder, which have no song book. */
internal const val ROOT_SONGBOOK = "/"

/** Shows [songItems] as the library; [lyrics] is their search text where [lyricsForSearch] built it. */
internal fun SongsViewModel.applySongList(
    songItems: List<SongItem>,
    songsObj: Songs? = null,
    lyrics: Map<SongItem, String>? = null,
) {
    val songs = songsObj ?: Songs().also { it.addSongs(songItems) }
    songsDataState.value = songs

    // Collect songbooks including parent paths (e.g. "Kids/AM" also adds "Kids")
    // Use [ROOT_SONGBOOK] for songs in the root directory
    val allPaths = mutableSetOf<String>()
    for (item in songItems) {
        val sb = item.songbook
        if (sb.isBlank()) {
            allPaths.add(ROOT_SONGBOOK)
            continue
        }
        allPaths.add(sb)
        // Add all parent segments
        var idx = sb.indexOf('/')
        while (idx > 0) {
            allPaths.add(sb.substring(0, idx))
            idx = sb.indexOf('/', idx + 1)
        }
    }
    songbooksState.value = allPaths.sorted()

    allSongItemsState.value = songItems
    if (lyrics != null) keepLyricSearch(songItems, lyrics)
    applyFilters()
    if (lyrics == null) warmLyricSearch(songItems)

    onSongsLoaded?.invoke(songItems)
}

/**
 * The lyric search's text for [songItems], built off the event thread -- or null when nothing is
 * being searched for in the lyrics, and the list can be shown without waiting for it.
 *
 * With a search in the box, showing a list searches it at once, and building the text there strips
 * the chords of the whole library on the event thread (CHURCH-PRESENTER-DESKTOP-1V8, -19J).
 */
internal suspend fun SongsViewModel.lyricsForSearch(songItems: List<SongItem>): Map<SongItem, String>? {
    if (!searchesLyrics()) return null
    return withContext(ioDispatcher) { lyricSearchTextsOf(songItems) }
}

/** Whether [applyFilters] would look in the songs' lyrics for what is in the search box now. */
private fun SongsViewModel.searchesLyrics(): Boolean {
    val query = searchQueryState.value.trim()
    return query.isNotEmpty() && !isNumberQuery(query) && filterTypeState.value == Constants.CONTAINS
}

private fun lyricSearchTextsOf(songItems: List<SongItem>): Map<SongItem, String> =
    songItems.associateWithTo(IdentityHashMap()) { lyricSearchTextOf(it) }

private fun SongsViewModel.keepLyricSearch(songItems: List<SongItem>, lyrics: Map<SongItem, String>) {
    if (lyricSearchTextFor !== songItems) {
        lyricSearchText.clear()
        lyricSearchTextFor = songItems
    }
    lyricSearchText.putAll(lyrics)
}

/**
 * Builds the lyric search's text for every song in [songItems] off the event thread, so the first
 * search after a library loads does not strip the chords of the whole library while the operator
 * types. Dropped if the library changed again in the meantime.
 */
internal fun SongsViewModel.warmLyricSearch(songItems: List<SongItem>) {
    viewModelScope.launch {
        val built = withContext(Dispatchers.Default) { lyricSearchTextsOf(songItems) }
        if (allSongItemsState.value === songItems) keepLyricSearch(songItems, built)
    }
}
