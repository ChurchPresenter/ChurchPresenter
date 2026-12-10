package org.churchpresenter.songs

/** What a show-control step asks of the Songs tab, which it carries out as its own keys and menus do. */
sealed interface SongCommand {
    /** Steps to the next section of the song, or the previous one. */
    data class Section(val forward: Boolean) : SongCommand

    /**
     * Steps to the next section of the song, or the previous one, and -- at the end of the song --
     * hands over to the schedule: the next row goes live, or the previous one.
     */
    data class Advance(val forward: Boolean) : SongCommand

    /** Puts the section labelled [label] up -- `Chorus`, `Verse 2` -- matched by its name, any case. */
    data class GoTo(val label: String) : SongCommand

    /** Steps to the next line of the song, or the previous one. */
    data class Line(val forward: Boolean) : SongCommand

    /** Puts the selected song's title slide live. */
    data object TitleSlide : SongCommand

    /** Types [query] into the search box. */
    data class Search(val query: String) : SongCommand

    /** Shows only [songbook] in the list; blank shows every songbook. */
    data class Songbook(val songbook: String) : SongCommand

    /** Turns the selected song's languages a place. */
    data class CycleLanguage(val forward: Boolean) : SongCommand
}
