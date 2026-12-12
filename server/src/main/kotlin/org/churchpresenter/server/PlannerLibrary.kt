package org.churchpresenter.server

import org.churchpresenter.bible.Bible
import org.churchpresenter.calendar.model.ItemPreset
import org.churchpresenter.calendar.sync.Projection
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.sharedui.utils.bibleFilesIn
import java.io.File
import java.util.Collections

private const val MAX_SONG_HITS = 200
private const val FIRST_LINE_CHARS = 80
private const val CACHED_BIBLES = 4

/**
 * What the web planner browses: the song library, every installed Bible and the saved presets.
 *
 * Read only. The Bibles are opened here, each on first use and a few kept open, rather than taken
 * from the Bible tab: a planner reads translations the tab may never have loaded. Every call reads
 * the disk, so a route calls it from `Dispatchers.IO`.
 */
internal class PlannerLibrary(private val bibleFolder: () -> String) {
    private val openBibles: MutableMap<String, Bible> = Collections.synchronizedMap(
        object : LinkedHashMap<String, Bible>(CACHED_BIBLES, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bible>) = size > CACHED_BIBLES
        },
    )

    /**
     * The installed translations, in the folder listing's order. Named after their files, which is
     * what costs nothing: a translation's own title is in [books], once it has been opened.
     */
    fun bibles(): List<PlannerBible> = bibleFiles().mapIndexed { index, path ->
        val name = File(path).nameWithoutExtension
        openBibles[path]?.let { PlannerBible(index, it.getBibleTitle(), it.getBibleAbbreviation()) }
            ?: PlannerBible(index, name, name)
    }

    /** Translation [id]'s books with their chapter counts, or null when there is no such translation. */
    fun books(id: Int): PlannerBibleBooksResponse? {
        val (bible, info) = bible(id) ?: return null
        val books = (0 until bible.getBookCount()).map { index ->
            val bookId = bible.getBookId(index)
            PlannerBibleBook(bookId, bible.getBookName(bookId).orEmpty(), bible.getChapterCount(index))
        }
        return PlannerBibleBooksResponse(info, books)
    }

    /** One chapter of translation [id], or null when the translation, book or chapter is not there. */
    fun chapter(id: Int, bookId: Int, chapter: Int): PlannerChapterResponse? {
        val (bible, info) = bible(id) ?: return null
        val verses = bible.getChapterVerses(bookId, chapter)
        if (verses.isEmpty()) return null
        return PlannerChapterResponse(
            bible = info,
            bookId = bookId,
            bookName = bible.getBookName(bookId).orEmpty(),
            chapter = chapter,
            verses = verses.map { PlannerVerse(it.verseNumber, it.verseText) },
        )
    }

    private fun bible(id: Int): Pair<Bible, PlannerBible>? {
        val path = bibleFiles().getOrNull(id) ?: return null
        val bible = open(path) ?: return null
        return bible to PlannerBible(id, bible.getBibleTitle(), bible.getBibleAbbreviation())
    }

    private fun bibleFiles(): List<String> {
        val folder = bibleFolder()
        return bibleFilesIn(folder).map { File(folder, it).absolutePath }
    }

    private fun open(path: String): Bible? = openBibles[path] ?: Bible().let { bible ->
        bible.loadFromSpb(path)
        if (bible.getBookCount() == 0) return null
        openBibles[path] = bible
        bible
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}

/** Songs matching [query] in title, number or words, in [songbook] when it is not blank. */
internal fun plannerSongs(songs: List<SongItem>, query: String, songbook: String): PlannerSongsResponse {
    val needle = query.trim().lowercase()
    val inBook = if (songbook.isBlank()) songs else songs.filter { it.songbook == songbook }
    val matches = if (needle.isEmpty()) inBook else inBook.filter { it.matches(needle) }
    val hits = matches
        .sortedWith(compareBy({ it.songbook }, { it.number.toIntOrNull() ?: Int.MAX_VALUE }, { it.title }))
        .take(MAX_SONG_HITS)
        .map { song ->
            PlannerSongHit(
                songId = song.songId,
                number = song.number,
                title = song.title,
                songbook = song.songbook,
                firstLine = song.lyrics.firstOrNull()?.lineSequence()?.firstOrNull { it.isNotBlank() }
                    ?.trim()?.take(FIRST_LINE_CHARS).orEmpty(),
            )
        }
    val books = songs.map { it.songbook }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
    return PlannerSongsResponse(books, hits, matches.size)
}

private fun SongItem.matches(needle: String): Boolean =
    number == needle ||
        title.lowercase().contains(needle) ||
        secondaryTitle.lowercase().contains(needle) ||
        lyrics.any { it.lowercase().contains(needle) }

/** The presets a planner can add, by name and kind; the item each holds stays on this desktop. */
internal fun plannerPresets(presets: List<ItemPreset>): List<PlannerPreset> = presets.map { preset ->
    PlannerPreset(preset.id, preset.name, Projection.kindOf(preset.item), preset.item.plannerDetail())
}

/** What a preset shows beside its name: a file's name, never its path. */
private fun ScheduleItem.plannerDetail(): String = when (this) {
    is ScheduleItem.PictureItem -> File(folderPath).name
    is ScheduleItem.PresentationItem -> File(filePath).name
    is ScheduleItem.MediaItem -> mediaUrl.substringAfterLast('/').substringAfterLast('\\')
    else -> displayText
}
