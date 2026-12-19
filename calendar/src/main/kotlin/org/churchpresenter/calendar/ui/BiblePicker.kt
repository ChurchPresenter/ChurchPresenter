package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.CalendarBibleBook
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_pick_all_bible_books
import org.churchpresenter.calendar.generated.resources.calendar_pick_verse_hint
import org.churchpresenter.calendar.generated.resources.calendar_pick_chapters
import org.churchpresenter.calendar.generated.resources.calendar_pick_choose_chapter
import org.churchpresenter.calendar.generated.resources.calendar_pick_no_bible
import org.churchpresenter.calendar.generated.resources.calendar_pick_reference
import org.churchpresenter.calendar.generated.resources.calendar_pick_whole_chapter
import org.churchpresenter.calendar.model.parseReference
import org.churchpresenter.calendar.model.toScheduleItem
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.list.ListRow
import androidx.compose.foundation.layout.fillMaxWidth
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04

/** The trail back out of a book and a chapter, as the design draws it. */
@Composable
internal fun BibleCrumbs(
    book: CalendarBibleBook?,
    chapter: Int?,
    onAllBooks: () -> Unit,
    onBook: () -> Unit,
    wholeChapter: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        Crumb(stringResource(Res.string.calendar_pick_all_bible_books), onAllBooks)
        if (book != null) Crumb(book.shortName, onBook)
        if (chapter != null) Crumb(chapter.toString()) {}
        // The hint carries the weight, not the button. A Row measures its unweighted children
        // first, so a full-width Text here took every remaining pixel and squeezed the button down
        // to a box its own label wrapped inside. Weighted, the hint is measured last and is the
        // thing that shrinks.
        Text(
            text = when {
                book == null -> ""
                chapter == null -> stringResource(Res.string.calendar_pick_choose_chapter)
                else -> stringResource(Res.string.calendar_pick_verse_hint)
            },
            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        if (wholeChapter != null) {
            StandardButton(
                text = stringResource(Res.string.calendar_pick_whole_chapter),
                onClick = wholeChapter,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Default,
            )
        }
    }
}

@Composable
private fun Crumb(label: String, onClick: () -> Unit) {
    StandardButton(text = label, onClick = onClick, hierarchy = ButtonHierarchy.Tertiary)
}

/**
 * Scripture, browsed: books, then that book's chapters, then that chapter's verses.
 *
 * Every step is a grid of real values taken from the loaded Bible, so a chapter that has 25 verses
 * offers 25 — there is nothing to mistype and nothing to look up. Picking a chapter and stopping
 * adds the whole chapter; picking a verse adds that verse.
 */
@Composable
internal fun BibleResults(
    books: List<CalendarBibleBook>,
    query: String,
    book: CalendarBibleBook?,
    chapter: Int?,
    selection: IntRange?,
    onBook: (CalendarBibleBook) -> Unit,
    onChapter: (Int) -> Unit,
    onVerse: (Int) -> Unit,
    onAdd: (List<ScheduleItem>) -> Unit,
) {
    val reference = remember(query) { parseReference(query) }

    if (books.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing02)) {
            if (reference != null) {
                ResultRow(
                    title = reference.display,
                    subtitle = "",
                    badge = stringResource(Res.string.calendar_pick_reference),
                    color = AppTheme.colors.primary,
                    onClick = { onAdd(listOf(reference.toScheduleItem())) },
                )
            }
            EmptyBody(stringResource(Res.string.calendar_pick_no_bible), "")
        }
        return
    }

    when {
        book == null -> {
            val trimmed = query.trim()
            val matches = books.filter {
                trimmed.isEmpty() ||
                    it.shortName.contains(trimmed, ignoreCase = true) ||
                    it.name.contains(trimmed, ignoreCase = true)
            }
            ScrollableGrid(
                columns = GridCells.Adaptive(96.dp),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing04),
                verticalArrangement = Arrangement.spacedBy(spacing04),
            ) {
                // A fully typed reference still wins: it is more specific than any book tile.
                if (reference != null) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "reference") {
                        ResultRow(
                            title = reference.display,
                            subtitle = "",
                            badge = stringResource(Res.string.calendar_pick_reference),
                            color = AppTheme.colors.primary,
                            onClick = { onAdd(listOf(reference.toScheduleItem())) },
                        )
                    }
                }
                items(matches, key = { it.bookId }) { entry ->
                    BookTile(entry) { onBook(entry) }
                }
            }
        }

        chapter == null -> NumberGrid((1..book.chapterCount).toList(), selected = null, onPick = onChapter)

        else -> NumberGrid((1..book.verseCount(chapter)).toList(), selected = selection, onPick = onVerse)
    }
}

@Composable
private fun BookTile(book: CalendarBibleBook, onClick: () -> Unit) {
    ListRow(
        headline = book.shortName,
        onClick = onClick,
        supporting = stringResource(Res.string.calendar_pick_chapters, book.chapterCount),
    )
}

/**
 * The chapter and verse grids — same tile, different numbers.
 *
 * [selected] highlights a run of verses. Taps build it rather than committing straight away: the
 * first anchors the range, the second extends it, and the footer's Add is what commits it — so a
 * passage goes on as **one** row carrying `16-18`, which is what the Bible tab and the presenter
 * both understand, rather than three separate rows.
 */
@Composable
private fun NumberGrid(values: List<Int>, selected: IntRange?, onPick: (Int) -> Unit) {
    ScrollableGrid(
        columns = GridCells.Adaptive(64.dp),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(spacing04),
        verticalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        items(values, key = { it }) { value ->
            val on = selected?.contains(value) == true
            StandardButton(
                text = value.toString(),
                onClick = { onPick(value) },
                modifier = Modifier.fillMaxWidth(),
                hierarchy = if (on) ButtonHierarchy.Primary else ButtonHierarchy.Secondary,
                intent = if (on) ButtonIntent.Default else ButtonIntent.Neutral,
            )
        }
    }
}
