package org.churchpresenter.bibletab

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_search
import org.churchpresenter.icons.generated.resources.ic_settings
import org.churchpresenter.icons.generated.resources.ic_storage_bible
import org.churchpresenter.sharedui.composables.EmptyStateButton
import org.churchpresenter.sharedui.composables.EmptyStateContent
import org.churchpresenter.sharedui.composables.EmptyStateSecondaryButton
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_empty_body
import org.churchpresenter.strings.generated.resources.bible_empty_open_settings
import org.churchpresenter.strings.generated.resources.bible_empty_title
import org.churchpresenter.strings.generated.resources.bible_no_match_body
import org.churchpresenter.strings.generated.resources.bible_no_match_body_book
import org.churchpresenter.strings.generated.resources.bible_no_match_body_exact
import org.churchpresenter.strings.generated.resources.bible_no_match_clear
import org.churchpresenter.strings.generated.resources.bible_no_match_inside_words
import org.churchpresenter.strings.generated.resources.bible_no_match_title
import org.churchpresenter.strings.generated.resources.bible_no_match_title_book
import org.jetbrains.compose.resources.stringResource

/** Nothing to show until a primary Bible is chosen: say so, with Settings one click away. */
@Composable
internal fun ColumnScope.BibleNoPrimaryHint(onOpenSettings: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        EmptyStateContent(
            icon = IconRes.drawable.ic_storage_bible,
            neutral = false,
            title = stringResource(Res.string.bible_empty_title),
            body = stringResource(Res.string.bible_empty_body),
        ) {
            EmptyStateButton(
                stringResource(Res.string.bible_empty_open_settings),
                IconRes.drawable.ic_settings,
                onOpenSettings,
            )
        }
    }
}

/** A search with no verses: what was searched for, where, and the way back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.BibleNoMatch(
    query: String,
    /** Where it searched, when not the whole primary: a book, a translation, or both. */
    scopeBook: String?,
    /** Whether the search was held to one book, which the body offers to lift. */
    bookScoped: Boolean,
    wholeWords: Boolean,
    onMatchInsideWords: () -> Unit,
    onClear: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        EmptyStateContent(
            icon = IconRes.drawable.ic_search,
            neutral = true,
            compact = true,
            title = if (scopeBook == null) {
                stringResource(Res.string.bible_no_match_title, query.trim())
            } else {
                stringResource(Res.string.bible_no_match_title_book, query.trim(), scopeBook)
            },
            body = stringResource(
                when {
                    wholeWords -> Res.string.bible_no_match_body_exact
                    !bookScoped -> Res.string.bible_no_match_body
                    else -> Res.string.bible_no_match_body_book
                },
            ),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (wholeWords) {
                    EmptyStateButton(
                        stringResource(Res.string.bible_no_match_inside_words),
                        IconRes.drawable.ic_search,
                        onMatchInsideWords,
                    )
                    EmptyStateSecondaryButton(
                        stringResource(Res.string.bible_no_match_clear),
                        IconRes.drawable.ic_close,
                        onClear,
                    )
                } else {
                    EmptyStateButton(
                        stringResource(Res.string.bible_no_match_clear),
                        IconRes.drawable.ic_close,
                        onClear,
                    )
                }
            }
        }
    }
}

/** The banner naming Bible rows that could not be read, until hidden for the session or for good. */
@Composable
internal fun BibleTabScope.BibleRowWarnings(viewModel: BibleViewModel) {
    // Hide lasts until the app restarts; "never remind me" is saved per file name, per install.
    var hiddenThisSession by remember { mutableStateOf(false) }
    val hiddenFiles = appSettings.bibleSettings.hiddenRowWarnings
    val rowWarnings = viewModel.loadWarnings.value.filter { it.fileName !in hiddenFiles }
    if (rowWarnings.isNotEmpty() && !hiddenThisSession) {
        BibleRowWarningBanner(
            warnings = rowWarnings,
            // Both remove the button just pressed, so the tab takes the keyboard back or the shortcuts go dead.
            onHide = {
                hiddenThisSession = true
                focusRequester.requestFocus()
            },
            onNeverRemind = {
                focusRequester.requestFocus()
                val names = rowWarnings.map { it.fileName }
                onSettingsChange { s ->
                    s.copy(bibleSettings = s.bibleSettings.copy(
                        hiddenRowWarnings = (s.bibleSettings.hiddenRowWarnings + names).distinct(),
                    ))
                }
            },
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
            onFix = onFixDamagedVerses?.let { fix -> { warning -> fix(warning.path) } },
        )
    }
}
