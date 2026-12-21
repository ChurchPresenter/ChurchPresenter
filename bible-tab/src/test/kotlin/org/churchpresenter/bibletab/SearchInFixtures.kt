package org.churchpresenter.bibletab

import org.churchpresenter.bible.SpbFixture

/**
 * Two translations for the Search in suites: a primary the operator cannot type in, and an English
 * one that is installed but not in the stack.
 *
 * The primary numbers Psalms as the Septuagint does, one lower than the English, over the same
 * code numbering, so a match in English Psalm 23 has to open the primary's Psalm 22. The English
 * module also has John 3:17, which the primary does not, and "Amen" ends Psalm 23 in both, so a
 * search in every Bible has one verse both of them matched.
 */
val searchInPrimary = SpbFixture.buildContent(
    title = "Синодальный перевод",
    books = listOf(
        SpbFixture.Book(1, "Бытие", 1),
        SpbFixture.Book(19, "Псалтирь", 22),
        SpbFixture.Book(43, "От Иоанна", 3),
    ),
    verses = listOf(
        SpbFixture.Verse(1, 1, 1, "В начале сотворил Бог небо и землю."),
        SpbFixture.Verse(
            19,
            22,
            1,
            "Господь — Пастырь мой; Amen.",
            codeBook = 19,
            codeChapter = 23,
            codeVerse = 1,
        ),
        SpbFixture.Verse(43, 3, 16, "Ибо так возлюбил Бог мир."),
    ),
)

/** The English translation: see [searchInPrimary]. */
val searchInEnglish = SpbFixture.buildContent(
    title = "King James Version",
    books = listOf(
        SpbFixture.Book(1, "Genesis", 1),
        SpbFixture.Book(19, "Psalms", 23),
        SpbFixture.Book(43, "John", 3),
    ),
    verses = listOf(
        SpbFixture.Verse(1, 1, 1, "In the beginning God created the heaven and the earth."),
        SpbFixture.Verse(19, 23, 1, "The LORD is my shepherd; Amen."),
        SpbFixture.Verse(43, 3, 16, "For God so loved the world."),
        SpbFixture.Verse(43, 3, 17, "For God sent not his Son to condemn the world."),
    ),
)

/** The file the English translation is written to. */
const val ENGLISH_MODULE = "kjv.spb"
