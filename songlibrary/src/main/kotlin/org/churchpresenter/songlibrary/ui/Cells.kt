package org.churchpresenter.songlibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.songlibrary.generated.resources.Res
import org.churchpresenter.songlibrary.generated.resources.new_song_book_menu
import org.churchpresenter.songlibrary.generated.resources.no_song_book
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/**
 * A cell that is text until it is clicked, and a field while it is being typed in.
 *
 * Committing on Enter and on losing focus, and abandoning on Escape, is what a grid is expected to
 * do — and it is what keeps a mistyped number from being written just because the row scrolled out
 * of sight.
 */
@Composable
fun EditableCell(value: String, strong: Boolean = false, onCommit: (String) -> Unit) {
    val scheme = AppTheme.colors
    var editing by remember(value) { mutableStateOf(false) }
    var draft by remember(value) { mutableStateOf(value) }
    var everFocused by remember(value) { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    if (!editing) {
        Box(
            Modifier.fillMaxWidth()
                .height(LibraryMetrics.rowHeight)
                .clickable {
                    draft = value
                    editing = true
                }
                .padding(horizontal = spacing08),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                value,
                style = if (strong) LibraryType.bodyStrong else LibraryType.body,
                color =
                    if (value.isBlank()) scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA) else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }

    fun commit() {
        editing = false
        if (draft != value) onCommit(draft)
    }

    Box(
        Modifier.fillMaxWidth().height(LibraryMetrics.rowHeight).padding(horizontal = spacing04),
        contentAlignment = Alignment.CenterStart,
    ) {
        TextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth()
                .focusRequester(focus)
                // Only once it HAS been focused. `onFocusChanged` also fires as the modifier
                // attaches, unfocused, before the LaunchedEffect below has asked for focus --
                // committing on that one closed the field on the frame it opened, so clicking a
                // cell flashed a box and put the text straight back.
                .onFocusChanged { state ->
                    if (state.hasFocus) everFocused = true else if (everFocused && editing) commit()
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            commit()
                            true
                        }
                        // Escape abandons what was typed, which is the way back out of a mistake.
                        Key.Escape -> {
                            draft = value
                            editing = false
                            true
                        }
                        else -> false
                    }
                },
        )
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
}

/**
 * The song book cell: a menu of the books that exist, rather than a field to mistype one into.
 *
 * Typing a name here would make a new song book by accident on every typo, since a book is a
 * folder — so a new one is asked for explicitly, through the same dialog the header offers.
 */
@Composable
fun SongbookCell(
    value: String,
    songbooks: List<String>,
    onPick: (String) -> Unit,
    onNewBook: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().height(LibraryMetrics.rowHeight).padding(horizontal = spacing04),
        contentAlignment = Alignment.CenterStart,
    ) {
        SongbookDropdown(
            value = value,
            songbooks = songbooks,
            onPick = onPick,
            modifier = Modifier.fillMaxWidth(),
            onNewBook = onNewBook,
            inline = true,
        )
    }
}

/**
 * A pick of one song book, or none; with [onNewBook], a last line that asks for a new one.
 *
 * Each book's key is prefixed, so a book named like one of the fixed keys is still that book.
 */
@Composable
internal fun SongbookDropdown(
    value: String,
    songbooks: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onNewBook: (() -> Unit)? = null,
    inline: Boolean = false,
) {
    val none = stringResource(Res.string.no_song_book)
    val newBook = stringResource(Res.string.new_song_book_menu)
    val entries = buildList {
        add(MenuEntry.Item(NO_BOOK_KEY, none))
        songbooks.forEach { add(MenuEntry.Item(BOOK_KEY_PREFIX + it, it)) }
        if (onNewBook != null) {
            add(MenuEntry.Divider)
            add(MenuEntry.Item(NEW_BOOK_KEY, newBook))
        }
    }
    Dropdown(
        entries = entries,
        selectedKey = if (value.isBlank()) NO_BOOK_KEY else BOOK_KEY_PREFIX + value,
        onSelect = { key ->
            when (key) {
                NEW_BOOK_KEY -> onNewBook?.invoke()
                NO_BOOK_KEY -> onPick("")
                else -> onPick(key.removePrefix(BOOK_KEY_PREFIX))
            }
        },
        modifier = modifier,
        enabled = enabled,
        inline = inline,
    )
}

internal const val NO_BOOK_KEY = "none"
internal const val NEW_BOOK_KEY = "new"
internal const val BOOK_KEY_PREFIX = "book:"
