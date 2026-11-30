package org.churchpresenter.songs

import kotlinx.coroutines.Dispatchers
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Song search and filtering — how an operator finds a song mid-service, under time pressure.
 *
 * Songs are injected through `setInstanceLinkSource`, the Instance Link follower path, because it
 * is the one public entry point that populates the catalog from a list rather than from disk. That
 * keeps these tests free of the filesystem and of `loadSongs`' async reload, while exercising the
 * same `applyFilters` code the local path uses.
 */
class SongsFilteringTest {

    private val created = mutableListOf<SongsViewModel>()

    @AfterTest
    fun cleanup() {
        created.forEach { runCatching { it.dispose() } }
        created.clear()
    }

    /** Builds a view model already holding [books] worth of songs. */
    private fun vmWith(vararg books: Pair<String, List<Pair<String, String>>>): SongsViewModel {
        val catalog = books.flatMap { (bookName, songs) ->
            songs.map { (number, title) -> SongItem(number = number, title = title, songbook = bookName) }
        }
        return SongsViewModel(
            AppSettings(),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
            enableFolderWatcher = false,
        ).also {
            created.add(it)
            it.setInstanceLinkSource(active = true, catalog = catalog, fetchLyrics = null)
        }
    }

    private val defaultCatalog = arrayOf(
        "Hymnal" to listOf(
            "1" to "Amazing Grace",
            "2" to "How Great Thou Art",
            "10" to "Great Is Thy Faithfulness",
        ),
        "Worship" to listOf(
            "1" to "Amazing Love",
            "5" to "Blessed Be Your Name",
        ),
    )

    /** The songs the query matched -- none while it found nothing, whatever the list keeps showing. */
    private val SongsViewModel.titles: List<String>
        get() = if (searchNotFound.value) emptyList() else filteredSongItems.value.map { it.title }

    // ── Baseline ────────────────────────────────────────────────────────────────

    @Test
    fun `a loaded library's lyric search is built before anyone searches`() {
        val vm = vmWith(*defaultCatalog)

        val deadline = System.currentTimeMillis() + WARM_WAIT_MS
        while (vm.lyricSearchText.size < 5 && System.currentTimeMillis() < deadline) Thread.onSpinWait()

        assertEquals(5, vm.lyricSearchText.size, "every song's searchable lyrics, built in the background")
        assertTrue(vm.lyricSearchTextFor === vm.allSongItemsState.value, "and kept for the library as loaded")
    }

    @Test
    fun `all songs are listed with no filter applied`() {
        val vm = vmWith(*defaultCatalog)
        assertEquals(5, vm.filteredSongItems.value.size)
    }

    @Test
    fun `songbooks are discovered from the catalog`() {
        val vm = vmWith(*defaultCatalog)
        assertTrue(vm.songbooks.value.containsAll(listOf("Hymnal", "Worship")))
    }

    @Test
    fun `a song filed under no songbook is listed under the root`() {
        val vm = vmWith("" to listOf("1" to "Loose Song"))

        assertTrue(vm.songbooks.value.contains("/"))
    }

    @Test
    fun `choosing the root lists only the songs filed under no songbook`() {
        val vm = vmWith("" to listOf("1" to "Loose Song"), *defaultCatalog)

        vm.updateSelectedSongbook("/")

        assertEquals(listOf("Loose Song"), vm.titles)
    }

    @Test
    fun `a search mode the list does not know leaves the list unfiltered rather than empty`() {
        val vm = vmWith(*defaultCatalog)

        vm.updateFilterType("fuzzy")
        vm.updateSearchQuery("nothing matches this")

        assertEquals(5, vm.titles.size)
    }

    @Test
    fun `a nested songbook contributes each of its parent folders`() {
        val vm = vmWith("Kids/AM/Preschool" to listOf("1" to "Jesus Loves Me"))

        assertTrue(vm.songbooks.value.contains("Kids"))
        assertTrue(vm.songbooks.value.contains("Kids/AM"))
        assertTrue(vm.songbooks.value.contains("Kids/AM/Preschool"))
    }

    @Test
    fun `selecting a song by details finds it by number and songbook`() {
        val vm = vmWith(*defaultCatalog)

        assertTrue(vm.selectSongByDetails(2, "How Great Thou Art", "Hymnal"))
        assertEquals("How Great Thou Art", vm.filteredSongItems.value[vm.selectedSongIndex.value].title)
    }

    @Test
    fun `selecting by details falls back to the title when the number does not match`() {
        val vm = vmWith(*defaultCatalog)

        assertTrue(vm.selectSongByDetails(999, "Blessed Be Your Name", "Nowhere"))
        assertEquals("Blessed Be Your Name", vm.filteredSongItems.value[vm.selectedSongIndex.value].title)
    }

    @Test
    fun `three songs sharing a number in one book are told apart by title`() {
        val vm = vmWith(
            "Hymnal" to listOf(
                "1" to "Great Is Thy Faithfulness",
                "1" to "Silent Night",
                "1" to "Amazing Grace",
                "2" to "How Great Thou Art",
            ),
        )

        assertTrue(vm.selectSongByDetails(1, "Silent Night", "Hymnal", songId = "Hymnal::1"))
        assertEquals("Silent Night", vm.selectedTitle())

        assertTrue(vm.selectSongByDetails(1, "amazing grace", "Hymnal", songId = "Hymnal::1"))
        assertEquals("Amazing Grace", vm.selectedTitle(), "case does not matter")

        assertTrue(vm.selectSongByDetails(1, "", "Hymnal", songId = "Hymnal::1"))
        assertEquals("Great Is Thy Faithfulness", vm.selectedTitle(), "no title: the first, as before")

        assertTrue(vm.selectSongByDetails(1, "Silent Night", "Hymnal", songId = ""))
        assertEquals("Silent Night", vm.selectedTitle(), "and by number without an id")
    }

    private fun SongsViewModel.selectedTitle() = filteredSongItems.value[selectedSongIndex.value].title

    @Test
    fun `selecting by details for a song the library lacks is refused`() {
        val vm = vmWith(*defaultCatalog)

        assertFalse(vm.selectSongByDetails(404, "Not In The Library", "Hymnal"))
    }

    @Test
    fun `selecting by details clears a filter that hides the song`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateSelectedSongbook("Worship")
        assertEquals(2, vm.filteredSongItems.value.size)

        assertTrue(vm.selectSongByDetails(1, "Amazing Grace", "Hymnal"))
        assertEquals("Amazing Grace", vm.filteredSongItems.value[vm.selectedSongIndex.value].title)
    }

    // ── Contains ────────────────────────────────────────────────────────────────

    @Test
    fun `contains matches anywhere in the title`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("great")
        assertEquals(listOf("How Great Thou Art", "Great Is Thy Faithfulness"), vm.titles)
    }

    @Test
    fun `contains is case-insensitive`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("AMAZING")
        assertEquals(listOf("Amazing Grace", "Amazing Love"), vm.titles)
    }

    @Test
    fun `contains finds a lyric line whatever the case of the query or the lyric`() {
        val vm = SongsViewModel(
            AppSettings(),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
            enableFolderWatcher = false,
        ).also { created.add(it) }
        val catalog = listOf(
            SongItem(number = "1", title = "First", lyrics = listOf("Was BLIND but now I see")),
            SongItem(number = "2", title = "Second", lyrics = listOf("Святый Боже")),
            SongItem(number = "3", title = "Third", lyrics = listOf("Nothing here")),
        )
        vm.setInstanceLinkSource(active = true, catalog = catalog, fetchLyrics = null)

        vm.updateSearchQuery("blind BUT")
        assertEquals(listOf("First"), vm.titles)

        vm.updateSearchQuery("СВЯТЫЙ")
        assertEquals(listOf("Second"), vm.titles)
    }

    @Test
    fun `contains searches the number and title together`() {
        // The haystack is "<number>. <title>", so an operator can type "10. Great".
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("10. Great")
        assertEquals(listOf("Great Is Thy Faithfulness"), vm.titles)
    }

    @Test
    fun `a query matching nothing yields an empty list`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("no such song exists")
        assertTrue(vm.searchNotFound.value, "the search reports that it found nothing")
        assertEquals(5, vm.filteredSongItems.value.size, "and the list keeps the songs it showed")
    }

    @Test
    fun `clearing the query restores the full list`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("amazing")
        assertEquals(2, vm.filteredSongItems.value.size)
        vm.updateSearchQuery("")
        assertEquals(5, vm.filteredSongItems.value.size)
    }

    // ── Starts with ─────────────────────────────────────────────────────────────

    @Test
    fun `starts-with anchors to the beginning of the title`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.STARTS_WITH)
        vm.updateSearchQuery("Great")
        assertEquals(listOf("Great Is Thy Faithfulness"), vm.titles, "'How Great' must not match")
    }

    @Test
    fun `starts-with also matches the song number`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.STARTS_WITH)
        vm.updateSearchQuery("1")
        // Numbers 1, 10 and 1 (Worship) all start with "1"; number 2 and 5 do not.
        assertEquals(listOf("Amazing Grace", "Great Is Thy Faithfulness", "Amazing Love"), vm.titles)
    }

    // ── Whitespace around the query (issue #70) ─────────────────────────────────

    @Test
    fun `contains ignores space around the query`() {
        // A query pasted from a service plan or an email routinely carries one. Matching it raw
        // returned nothing, with nothing on screen to say why — mid-service, that reads as "the
        // song is missing".
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("  amazing  ")
        assertEquals(listOf("Amazing Grace", "Amazing Love"), vm.titles)
    }

    @Test
    fun `starts-with ignores space around the query`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.STARTS_WITH)
        vm.updateSearchQuery(" Great ")
        assertEquals(listOf("Great Is Thy Faithfulness"), vm.titles, "still anchored, just not by the space")
    }

    @Test
    fun `exact match ignores space around the query`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("  Amazing Grace  ")
        assertEquals(listOf("Amazing Grace"), vm.titles)
    }

    @Test
    fun `exact match still reaches a title stored with its own stray space`() {
        // The objection to trimming was that a title carrying real leading or trailing whitespace
        // would become unreachable under exact match. Both sides are trimmed, so it stays findable
        // — which is the behaviour an operator would expect, since the space is invisible on screen.
        val vm = vmWith("Hymnal" to listOf("1" to "Amazing Grace "))
        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("Amazing Grace")
        assertEquals(listOf("Amazing Grace "), vm.titles)
    }

    @Test
    fun `space inside the query is still part of it`() {
        // Only the ends are trimmed; this must not become "normalise all whitespace".
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("Amazing  Grace")
        assertEquals(emptyList(), vm.titles, "the doubled inner space is part of what was asked for")
    }

    @Test
    fun `a query of only spaces is the same as an empty box`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("   ")
        assertEquals(5, vm.filteredSongItems.value.size, "whitespace alone is not a search")
    }

    // ── Exact match ─────────────────────────────────────────────────────────────

    @Test
    fun `exact match requires the whole title`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("Amazing Grace")
        assertEquals(listOf("Amazing Grace"), vm.titles)

        vm.updateSearchQuery("Amazing")
        assertTrue(vm.searchNotFound.value, "a partial title must not match exactly")
    }

    @Test
    fun `exact match on a number finds that number in every songbook`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("1")
        assertEquals(listOf("Amazing Grace", "Amazing Love"), vm.titles)
    }

    @Test
    fun `exact match is case-insensitive`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("amazing grace")
        assertEquals(listOf("Amazing Grace"), vm.titles)
    }

    // ── Songbook filter ─────────────────────────────────────────────────────────

    @Test
    fun `selecting a songbook narrows the list to it`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateSelectedSongbook("Worship")
        assertEquals(listOf("Amazing Love", "Blessed Be Your Name"), vm.titles)
    }

    @Test
    fun `a songbook filter combines with a search query`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateSelectedSongbook("Hymnal")
        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("amazing")
        assertEquals(listOf("Amazing Grace"), vm.titles, "the Worship 'Amazing Love' must be excluded")
    }

    @Test
    fun `a parent songbook includes its sub-books`() {
        // Selecting "Kids" must also show "Kids/AM" and "Kids/PM" — prefix matching on the path.
        val vm = vmWith(
            "Kids" to listOf("1" to "Jesus Loves Me"),
            "Kids/AM" to listOf("2" to "This Little Light"),
            "Kids/PM" to listOf("3" to "Deep And Wide"),
            "Adults" to listOf("4" to "Amazing Grace"),
        )
        vm.updateSelectedSongbook("Kids")
        assertEquals(
            listOf("Jesus Loves Me", "This Little Light", "Deep And Wide"),
            vm.titles,
        )
        assertFalse("Amazing Grace" in vm.titles, "an unrelated songbook must not leak in")
    }

    @Test
    fun `a similarly named songbook is not treated as a sub-book`() {
        // "Kidsongs" starts with "Kids" as a string but is a different book; the separator matters.
        val vm = vmWith(
            "Kids" to listOf("1" to "Jesus Loves Me"),
            "Kidsongs" to listOf("2" to "Unrelated Song"),
        )
        vm.updateSelectedSongbook("Kids")
        assertEquals(listOf("Jesus Loves Me"), vm.titles)
    }

    @Test
    fun `an unknown songbook selection is ignored rather than emptying the list`() {
        // "All Song Books" and any stale selection fall through to showing everything.
        val vm = vmWith(*defaultCatalog)
        vm.updateSelectedSongbook("Not A Real Songbook")
        assertEquals(5, vm.filteredSongItems.value.size)
    }

    // ── Sorting ─────────────────────────────────────────────────────────────────

    @Test
    fun `sorting by number is numeric, not lexicographic`() {
        // Lexicographic order would put "10" before "2".
        val vm = vmWith("Hymnal" to listOf("2" to "Two", "10" to "Ten", "1" to "One"))
        vm.updateSort(Constants.SORT_NUMBER)
        assertEquals(listOf("One", "Two", "Ten"), vm.titles)
    }

    @Test
    fun `sorting the same column again reverses the order`() {
        val vm = vmWith("Hymnal" to listOf("2" to "Two", "10" to "Ten", "1" to "One"))
        vm.updateSort(Constants.SORT_NUMBER)
        assertTrue(vm.sortAscending.value)
        vm.updateSort(Constants.SORT_NUMBER)
        assertFalse(vm.sortAscending.value)
        assertEquals(listOf("Ten", "Two", "One"), vm.titles)
    }

    @Test
    fun `sorting by title is alphabetical`() {
        val vm = vmWith("Hymnal" to listOf("1" to "Zion", "2" to "Abide", "3" to "Marvellous"))
        vm.updateSort(Constants.SORT_TITLE)
        assertEquals(listOf("Abide", "Marvellous", "Zion"), vm.titles)
    }

    @Test
    fun `the sort indicator reflects the active column and direction`() {
        val vm = vmWith(*defaultCatalog)
        vm.updateSort(Constants.SORT_TITLE)
        assertTrue(vm.getSortIndicator(Constants.SORT_TITLE).isNotEmpty())
        assertEquals("", vm.getSortIndicator(Constants.SORT_NUMBER), "inactive columns show no indicator")

        val ascending = vm.getSortIndicator(Constants.SORT_TITLE)
        vm.updateSort(Constants.SORT_TITLE)
        assertTrue(vm.getSortIndicator(Constants.SORT_TITLE) != ascending, "direction should be visible")
    }

    // ── Selection and navigation ────────────────────────────────────────────────

    @Test
    fun `songs can be stepped through in the filtered order`() {
        val vm = vmWith(*defaultCatalog)
        vm.selectSong(0)
        assertTrue(vm.navigateNextSong())
        assertEquals(1, vm.selectedSongIndex.value)
        assertTrue(vm.navigatePreviousSong())
        assertEquals(0, vm.selectedSongIndex.value)
    }

    @Test
    fun `navigation stops at both ends of the list`() {
        val vm = vmWith(*defaultCatalog)
        vm.selectSong(0)
        assertFalse(vm.navigatePreviousSong(), "already at the first song")

        vm.selectSong(vm.filteredSongItems.value.lastIndex)
        assertFalse(vm.navigateNextSong(), "already at the last song")
    }

    @Test
    fun `selecting a song by its details finds it`() {
        val vm = vmWith(*defaultCatalog)
        assertTrue(vm.selectSongByDetails(songNumber = 5, title = "Blessed Be Your Name", songbook = "Worship"))
        assertEquals("Blessed Be Your Name", vm.filteredSongItems.value[vm.selectedSongIndex.value].title)
    }

    @Test
    fun `selecting a song that is not present reports failure`() {
        val vm = vmWith(*defaultCatalog)
        assertFalse(vm.selectSongByDetails(songNumber = 999, title = "Nonexistent", songbook = "Hymnal"))
    }

    // ── Favourites ──────────────────────────────────────────────────────────────

    @Test
    fun `favourites toggle on and off`() {
        val vm = vmWith(*defaultCatalog)
        val songId = vm.filteredSongItems.value.first().songId

        vm.toggleFavorite(songId)
        assertTrue(songId in vm.favorites.value)
        vm.toggleFavorite(songId)
        assertFalse(songId in vm.favorites.value)
    }

    @Test
    fun `favourite songs can be listed back`() {
        val vm = vmWith(*defaultCatalog)
        val first = vm.filteredSongItems.value[0]
        val third = vm.filteredSongItems.value[2]
        vm.toggleFavorite(first.songId)
        vm.toggleFavorite(third.songId)

        val favourites = vm.getFavoriteSongs().map { it.title }
        assertEquals(2, favourites.size)
        assertTrue(first.title in favourites && third.title in favourites)
    }

    @Test
    fun `clearing favourites empties the set`() {
        val vm = vmWith(*defaultCatalog)
        vm.toggleFavorite(vm.filteredSongItems.value.first().songId)
        vm.clearFavorites()
        assertTrue(vm.favorites.value.isEmpty())
        assertTrue(vm.getFavoriteSongs().isEmpty())
    }

    @Test
    fun `a song id distinguishes the same number in different songbooks`() {
        // Both catalogs have a number 1; without the songbook in the id, favouriting one
        // would favourite the other.
        val vm = vmWith(*defaultCatalog)
        val ids = vm.filteredSongItems.value.filter { it.number == "1" }.map { it.songId }
        assertEquals(2, ids.size)
        assertEquals(2, ids.toSet().size, "song ids collided: $ids")
    }

    // ── Lettered song numbers ───────────────────────────────────────────────────

    private val lettered = arrayOf(
        "Supplement" to listOf(
            "12a" to "Abide With Me",
            "12" to "Be Still My Soul",
            "A1" to "Come Thou Fount",
        ),
    )

    @Test
    fun `a number with letters is found by starts-with and by exact match on its whole number`() {
        val vm = vmWith(*lettered)

        vm.updateFilterType(Constants.STARTS_WITH)
        vm.updateSearchQuery("A")
        assertEquals(listOf("Abide With Me", "Come Thou Fount"), vm.titles.sorted(), "A1 by number, Abide by title")

        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("a1")
        assertEquals(listOf("Come Thou Fount"), vm.titles)
    }

    @Test
    fun `a digits-only query matches numbers by the search mode chosen`() {
        val vm = vmWith(*lettered)

        vm.updateFilterType(Constants.CONTAINS)
        vm.updateSearchQuery("2")
        assertEquals(setOf("Abide With Me", "Be Still My Soul"), vm.titles.toSet())

        vm.updateFilterType(Constants.EXACT_MATCH)
        vm.updateSearchQuery("12")
        assertEquals(listOf("Be Still My Soul"), vm.titles, "12, not 12a")
    }

    @Test
    fun `a song whose number is not a plain number is selected by its title`() {
        val vm = vmWith(*lettered)

        assertTrue(vm.selectSongByDetails(0, "Come Thou Fount", "Supplement"))
        assertEquals("Come Thou Fount", vm.filteredSongItems.value[vm.selectedSongIndex.value].title)
    }

    @Test
    fun `adding the selected song to the schedule hands over a lettered number as unnumbered`() {
        val vm = vmWith(*lettered)
        val added = mutableListOf<Pair<Int, String>>()

        vm.updateSearchQuery("no such hymn")
        assertFalse(vm.addCurrentSongToSchedule { _, _, _, _ -> error("the list is empty") })
        vm.updateSearchQuery("")

        assertTrue(vm.selectSongByDetails(0, "Abide With Me", "Supplement"))
        assertTrue(vm.addCurrentSongToSchedule { number, title, _, _ -> added += number to title })
        assertEquals(listOf(0 to "Abide With Me"), added)
    }

    private companion object {
        const val WARM_WAIT_MS = 5_000L
    }
}
