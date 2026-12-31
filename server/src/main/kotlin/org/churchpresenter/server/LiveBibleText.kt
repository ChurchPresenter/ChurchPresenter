package org.churchpresenter.server

import org.churchpresenter.core.models.bible.SelectedVerse

/** One translation of the verse on screen, with what the verse itself does not carry. */
data class LiveBibleText(
    val verse: SelectedVerse,
    val bookAbbreviation: String = "",
    val copyright: String = "",
)
