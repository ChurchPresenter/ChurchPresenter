package org.churchpresenter.media.library

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the library is narrowed to. */
@Stable
internal class LibraryBrowsing {
    var query by mutableStateOf("")
    var type by mutableStateOf<String?>(null)
    var filter by mutableStateOf<LibraryFilter>(LibraryFilter.All)

    fun visible(document: LibraryDocument): List<LibraryItem> = document.matching(filter, type, query)

    fun showEverything() {
        query = ""
        type = null
        filter = LibraryFilter.All
    }
}
