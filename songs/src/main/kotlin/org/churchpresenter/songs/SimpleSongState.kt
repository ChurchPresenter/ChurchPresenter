package org.churchpresenter.songs

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.churchpresenter.core.models.songs.SongItem

/**
 * What the simplified editor holds while a song is open: the five fields it shows and the lyrics
 * as plain text ([simpleTextOf]).
 *
 * Everything it does not show -- languages, backgrounds, comments, section order and cues, the
 * song's own text look -- is carried through from the song as it was, so editing a song here never
 * loses what the full editor gave it.
 */
@Stable
internal class SimpleSongState(private val song: SongItem) {
    var title by mutableStateOf(song.title)
        private set
    private var titleTyped by mutableStateOf(song.title.isNotBlank())
    var number by mutableStateOf(song.number.filter { it.isDigit() })
    var songbook by mutableStateOf(song.songbook)
    var author by mutableStateOf(song.author)
    var ccli by mutableStateOf(song.ccliNumber)
    var lyrics by mutableStateOf(simpleTextOf(song.lyrics))
        private set

    /** The song's own font, size, colour and styles, as the formatting bar sets them. */
    var look by mutableStateOf(song.textOverrides)

    val originalSongbook: String = song.songbook

    fun editTitle(value: String) {
        title = value
        titleTyped = value.isNotBlank()
    }

    /** The lyrics typed; a new song's title follows its first sung line until a title is typed. */
    fun editLyrics(value: String, isNewSong: Boolean) {
        lyrics = value
        if (isNewSong && !titleTyped) title = firstLyricLine(lyricsFromSimpleText(value).joinToString("\n"))
    }

    fun isDuplicateIn(index: SongDuplicateIndex): Boolean =
        index.hasDuplicate(number, title, songbook, song.sourceFile)

    /** The song with what has been typed, and everything this editor does not show kept as it was. */
    fun toSongItem(): SongItem {
        val fileLyrics = lyricsFromSimpleText(lyrics)
        return song.copy(
            title = title.trim(),
            number = number,
            songbook = songbook,
            author = author.trim(),
            ccliNumber = ccli.trim(),
            lyrics = fileLyrics,
            textOverrides = look,
            sectionOrder = orderKeysStillWritten(song.sectionOrder, fileLyrics, title, number),
            sectionNotes = sectionNotesStillWritten(song.sectionNotes, fileLyrics, title, number),
        )
    }
}
