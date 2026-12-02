package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_bible_n
import org.churchpresenter.strings.generated.resources.action_field_bible_none
import org.churchpresenter.strings.generated.resources.book
import org.churchpresenter.strings.generated.resources.chapter
import org.churchpresenter.strings.generated.resources.verse
import org.churchpresenter.strings.generated.resources.action_field_passage
import org.jetbrains.compose.resources.stringResource

/**
 * The Bible stack a Set Bible order step sets: a picker per place, in order, and one more after them
 * to add a translation. Picking None takes a place out; picking one already set moves it here.
 */
@Composable
internal fun BibleOrderFields(action: Action.BibleOrder, bibles: List<BibleChoice>, onChange: (Action) -> Unit) {
    val order = action.translations
    val places = if (order.size < Constants.MAX_BIBLE_TRANSLATIONS) order + "" else order
    places.forEachIndexed { index, fileName ->
        BiblePicker(
            stringResource(Res.string.action_field_bible_n, index + 1),
            fileName,
            bibles,
        ) { picked -> onChange(action.copy(translations = placedAt(order, index, picked))) }
    }
}

/** [order] with [picked] at [index] -- taken from where else it was -- or that place taken out for blank. */
internal fun placedAt(order: List<String>, index: Int, picked: String): List<String> {
    val without = order.toMutableList().also { if (index < it.size) it.removeAt(index) }
    if (picked.isBlank()) return without
    without.remove(picked)
    without.add(index.coerceAtMost(without.size), picked)
    return without
}

/** A dropdown of None, then the Bibles the app has, by name. */
@Composable
private fun BiblePicker(label: String, value: String, bibles: List<BibleChoice>, onPick: (String) -> Unit) {
    val none = "" to stringResource(Res.string.action_field_bible_none)
    Picker(label, value, listOf(none) + bibles.map { it.fileName to it.name }, onPick = onPick)
}

/**
 * A passage picked from the loaded Bible: its book, chapter and verse. With no Bible loaded, the
 * reference is typed as before.
 */
@Composable
internal fun PassageFields(action: Action.ShowPassage, books: List<PassageBook>, onChange: (Action) -> Unit) {
    if (books.isEmpty()) {
        TextField(stringResource(Res.string.action_field_passage), action.reference, FULL) {
            onChange(action.copy(reference = it))
        }
        return
    }
    val (bookIndex, chapter, verse) = passageOf(action.reference, books)
    val book = books[bookIndex]
    fun pick(b: Int, c: Int, v: Int) = onChange(action.copy(reference = passageReference(books, b, c, v)))
    val bookOptions = books.mapIndexed { i, b -> i.toString() to b.name }
    Picker(stringResource(Res.string.book), bookIndex.toString(), bookOptions) { pick(it.toInt(), 1, 1) }
    Picker(stringResource(Res.string.chapter), chapter.toString(), numbers(book.verses.size)) {
        pick(bookIndex, it.toInt(), 1)
    }
    Picker(stringResource(Res.string.verse), verse.toString(), numbers(book.verses.getOrElse(chapter - 1) { 1 })) {
        pick(bookIndex, chapter, it.toInt())
    }
}

/** `Book chapter:verse`, as the Bible tab reads it. */
internal fun passageReference(books: List<PassageBook>, book: Int, chapter: Int, verse: Int): String =
    "${books[book].name} $chapter:$verse"

/**
 * The book (by its place in [books]), chapter and verse [reference] names: the longest book name it
 * starts with, then its numbers. What it does not name falls back to the first book, chapter 1,
 * verse 1, and numbers past the book's end are kept to it.
 */
internal fun passageOf(reference: String, books: List<PassageBook>): Triple<Int, Int, Int> {
    val typed = reference.trim()
    val matched = books.indices
        .filter { typed.startsWith(books[it].name, ignoreCase = true) }
        .maxByOrNull { books[it].name.length }
    val book = matched ?: 0
    // Numbers count only after a book the reference names: an unknown one is the first book's 1:1.
    val numbers = if (matched == null) {
        emptyList()
    } else {
        Regex("\\d+").findAll(typed.drop(books[book].name.length)).map { it.value.toInt() }.toList()
    }
    val chapters = books[book].verses.size.coerceAtLeast(1)
    val chapter = (numbers.getOrNull(0) ?: 1).coerceIn(1, chapters)
    val verses = books[book].verses.getOrElse(chapter - 1) { 1 }.coerceAtLeast(1)
    val verse = (numbers.getOrNull(1) ?: 1).coerceIn(1, verses)
    return Triple(book, chapter, verse)
}

private fun numbers(count: Int): List<Pair<String, String>> =
    (1..count.coerceAtLeast(1)).map { it.toString() to it.toString() }
