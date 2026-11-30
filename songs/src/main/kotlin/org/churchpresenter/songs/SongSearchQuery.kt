package org.churchpresenter.songs

import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.utils.Constants

/** The songs of [songs] that [query] finds, by the filter type chosen; all of them for no query. */
internal fun SongsViewModel.matchingQuery(songs: List<SongItem>, query: String): List<SongItem> {
    var filtered = songs
    if (isNumberQuery(query)) {
        // Digits alone are a song number: matching them against titles and lyrics as well
        // would bury song 48 under every hymn with "48" somewhere in its words.
        filtered = when (filterTypeState.value) {
            Constants.CONTAINS -> filtered.filter { it.number.contains(query) }
            Constants.STARTS_WITH -> filtered.filter { it.number.startsWith(query) }
            Constants.EXACT_MATCH -> filtered.filter { it.number.trim() == query }
            else -> filtered
        }
    } else if (query.isNotEmpty()) {
        filtered = when (filterTypeState.value) {
            Constants.CONTAINS -> {
                // The lyrics are cached lowercased: a plain contains is many times faster over a
                // whole library than an ignoreCase one, which compared it char by char per keystroke.
                val lowerQuery = query.lowercase()
                filtered.filter { song ->
                    song.searchTitles().any { "${song.number}. $it".contains(query, ignoreCase = true) } ||
                        song.alias.contains(query, ignoreCase = true) ||
                        searchLyricsOf(song).contains(lowerQuery)
                }
            }
            Constants.STARTS_WITH -> filtered.filter { song ->
                song.number.startsWith(query, ignoreCase = true) ||
                    song.alias.startsWith(query, ignoreCase = true) ||
                    song.searchTitles().any { it.startsWith(query, ignoreCase = true) }
            }
            Constants.EXACT_MATCH -> filtered.filter { song ->
                song.number.trim().equals(query, ignoreCase = true) ||
                    song.alias.trim().equals(query, ignoreCase = true) ||
                    song.searchTitles().any { it.trim().equals(query, ignoreCase = true) }
            }
            else -> filtered
        }
    }
    return filtered
}
