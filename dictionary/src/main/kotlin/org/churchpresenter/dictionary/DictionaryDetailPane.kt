package org.churchpresenter.dictionary

import org.churchpresenter.hosanna.composables.feedback.Tooltip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.dictionary_definition
import org.churchpresenter.strings.generated.resources.dictionary_filter_greek
import org.churchpresenter.strings.generated.resources.dictionary_filter_hebrew
import org.churchpresenter.strings.generated.resources.dictionary_back
import org.churchpresenter.strings.generated.resources.dictionary_forward
import org.churchpresenter.strings.generated.resources.dictionary_switch_language
import org.churchpresenter.icons.generated.resources.ic_redo
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import org.churchpresenter.icons.generated.resources.ic_undo
import org.churchpresenter.strings.generated.resources.dictionary_kjv_usage
import org.churchpresenter.strings.generated.resources.dictionary_pronunciation
import org.churchpresenter.strings.generated.resources.dictionary_transliteration
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.dictionary.data.InterlinearVerse
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing24

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DictionaryDetailPane(
    modifier: Modifier,
    entry: StrongsEntry?,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    dictLanguage: String,
    onToggleDictLanguage: () -> Unit,
    interlinearVerses: List<InterlinearVerse>,
    totalInterlinearCount: Int,
    isInterlinearLoading: Boolean,
    interlinearDisplayLimit: Int,
    onShowMore: () -> Unit,
    cardBookFilter: Int?,
    cardChapterFilter: Int?,
    cardAvailableBooks: List<Int>,
    cardAvailableChapters: List<Int>,
    onFilterCardsByBook: (Int?) -> Unit,
    onFilterCardsByChapter: (Int?) -> Unit,
    getVerseText: ((bookId: Int, chapter: Int, verse: Int) -> String?)?,
    getBookName: ((bookId: Int) -> String?)?,
    onWordClick: ((String) -> Unit)?,
    onVerseClick: ((bookId: Int, chapter: Int, verse: Int) -> Unit)?,
    getEntry: ((strongsNumber: String) -> StrongsEntry?)?,
    onAddToSchedule: ((StrongsEntry) -> Unit)?,
    onGoLive: ((StrongsEntry) -> Unit)?,
    /** Opens the entry with this number, from the examples shown while none is chosen. */
    onPickEntry: (strongsNumber: String) -> Unit = {},
) {
    Column(modifier = modifier) {
        DictionaryDetailActionRow(
            entry = entry,
            canGoBack = canGoBack,
            canGoForward = canGoForward,
            onGoBack = onGoBack,
            onGoForward = onGoForward,
            dictLanguage = dictLanguage,
            onToggleDictLanguage = onToggleDictLanguage,
            onAddToSchedule = onAddToSchedule,
            onGoLive = onGoLive,
        )

        HorizontalDivider()

        if (entry == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                NoEntrySelected(getEntry, onPickEntry)
            }
        } else {
            // The scrolling scaffold stays here rather than travelling with either section:
            // `scrollState` is the only thing the column and the scrollbar share, so keeping both
            // in one place leaves the two extracted sections sharing no state at all.
            val scrollState = rememberScrollState()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(spacing24),
                    verticalArrangement = Arrangement.spacedBy(spacing16),
                ) {
                    StrongsEntrySummary(entry = entry, onStrongsClick = onWordClick)
                    InScriptureSection(
                        highlightedNumber = entry.number,
                        interlinearVerses = interlinearVerses,
                        totalInterlinearCount = totalInterlinearCount,
                        isInterlinearLoading = isInterlinearLoading,
                        interlinearDisplayLimit = interlinearDisplayLimit,
                        onShowMore = onShowMore,
                        cardBookFilter = cardBookFilter,
                        cardChapterFilter = cardChapterFilter,
                        cardAvailableBooks = cardAvailableBooks,
                        cardAvailableChapters = cardAvailableChapters,
                        onFilterCardsByBook = onFilterCardsByBook,
                        onFilterCardsByChapter = onFilterCardsByChapter,
                        getVerseText = getVerseText,
                        getBookName = getBookName,
                        onWordClick = onWordClick,
                        onVerseClick = onVerseClick,
                        getEntry = getEntry,
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }

                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scrollState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                )
            }
        }
    }
}

/**
 * The detail pane's toolbar: history, the dictionary's own language, and the two live actions.
 *
 * Its own composable because the pane it sits in is long enough to be over detekt's `LongMethod`
 * threshold with it inline, and because the gear below belongs beside Go Live rather than in a
 * toolbar of its own -- an earlier attempt floated it over the pane's top-right corner, where its
 * bounds covered Go Live and swallowed clicks meant for it.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DictionaryDetailActionRow(
    entry: StrongsEntry?,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    dictLanguage: String,
    onToggleDictLanguage: () -> Unit,
    onAddToSchedule: ((StrongsEntry) -> Unit)?,
    onGoLive: ((StrongsEntry) -> Unit)?,
) {
    val addScheduleStr = stringResource(Res.string.add_to_schedule)
    val goLiveStr = stringResource(Res.string.go_live)
    val backStr = stringResource(Res.string.dictionary_back)
    val forwardStr = stringResource(Res.string.dictionary_forward)
    val switchLangStr = stringResource(Res.string.dictionary_switch_language)

    // Wraps rather than squeezes: the pane is whatever the list beside it leaves, and a Row would
    // measure the last buttons -- Go Live among them -- into zero width once it runs out.
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing16, vertical = spacing04),
        horizontalArrangement = Arrangement.spacedBy(spacing06, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(spacing06),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Tooltip(text = backStr) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_undo),
                contentDescription = backStr,
                onClick = onGoBack,
                enabled = canGoBack,
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Subtle,
            )
        }
        Tooltip(text = forwardStr) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_redo),
                contentDescription = forwardStr,
                onClick = onGoForward,
                enabled = canGoForward,
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Subtle,
            )
        }
        Tooltip(text = switchLangStr) {
            StandardButton(
                text = if (dictLanguage == "en") "EN" else "RU",
                onClick = onToggleDictLanguage,
                // A minimum of its own keeps the button to its two letters, as before.
                modifier = Modifier.widthIn(min = 1.dp),
                intent = ButtonIntent.Subtle,
            )
        }
        if (onAddToSchedule != null) {
            Tooltip(text = addScheduleStr) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_playlist_add),
                    contentDescription = addScheduleStr,
                    onClick = { entry?.let { onAddToSchedule(it) } },
                    enabled = entry != null,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        // Go Live stays last, as it does on every other tab: it is the button the operator
        // reaches for under pressure, so it keeps the same end of the row everywhere.
        if (onGoLive != null) {
            val goLiveKey = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }
            Tooltip(text = goLiveStr, shortcut = goLiveKey) {
                IconButton(
                    icon = Icons.Default.Tv,
                    contentDescription = goLiveStr,
                    onClick = { entry?.let { onGoLive(it) } },
                    enabled = entry != null,
                    hierarchy = ButtonHierarchy.Primary,
                )
            }
        }
    }
}

/** The entry itself: its number and language, the original word, and what it means. */
@Composable
private fun StrongsEntrySummary(
    entry: StrongsEntry,
    onStrongsClick: ((String) -> Unit)?,
) {
    val numberColor = if (entry.isHebrew) AppTheme.colors.hebrew else AppTheme.colors.greek
    val languageLabel = if (entry.isHebrew)
        stringResource(Res.string.dictionary_filter_hebrew).uppercase()
    else
        stringResource(Res.string.dictionary_filter_greek).uppercase()

    // Header: number + language badge
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Text(
            text = entry.number,
            style = AppTheme.typography.headline,
            fontWeight = FontWeight.Bold,
            color = numberColor,
        )
        Panel(
            shape = AppTheme.shapes.tag,
            color = numberColor.copy(alpha = 0.12f),
        ) {
            Text(
                text = languageLabel,
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.SemiBold,
                color = numberColor,
                modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
            )
        }
    }

    HorizontalDivider()

    // Original word — large display
    Text(
        text = entry.word,
        style = AppTheme.typography.specimen,
        color = AppTheme.colors.onSurface,
    )

    // Transliteration + pronunciation
    Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
        DetailRow(
            label = stringResource(Res.string.dictionary_transliteration),
            value = entry.transliteration,
        )
        DetailRow(
            label = stringResource(Res.string.dictionary_pronunciation),
            value = entry.pronunciation,
        )
    }

    HorizontalDivider()

    DetailSection(
        label = stringResource(Res.string.dictionary_definition),
        body = entry.definition,
        onStrongsClick = onStrongsClick,
    )

    // KJV Usage (only if present)
    if (entry.kjvUsage.isNotBlank()) {
        DetailSection(
            label = stringResource(Res.string.dictionary_kjv_usage),
            body = entry.kjvUsage,
            onStrongsClick = onStrongsClick,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        Text(
            text = "$label:",
            style = AppTheme.typography.captionStrong,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.onSurfaceVariant,
        )
        Text(
            text = value,
            style = AppTheme.typography.body,
            fontStyle = FontStyle.Italic,
            color = AppTheme.colors.onSurface,
        )
    }
}

private val strongsPattern = Regex("[HGhg]\\d+")

// `internal` so the link-splitting can be tested directly: it is a pure function over the text, and
// driving it through the composable would assert on a rendered tree instead of on the ranges.
//
// The two link colours are passed in rather than read here: this is not a composable, so it cannot
// reach the theme, and hard-coding them would put the app's only Hebrew/Greek accent outside it.
internal fun buildStrongsAnnotatedString(
    text: String,
    hebrew: Color,
    greek: Color,
    onClick: (String) -> Unit,
) = buildAnnotatedString {
    var lastEnd = 0
    for (match in strongsPattern.findAll(text)) {
        append(text.substring(lastEnd, match.range.first))
        val upper = match.value.uppercase()
        val linkColor = if (upper.startsWith("H")) hebrew else greek
        withLink(
            LinkAnnotation.Clickable(
                tag = upper,
                styles = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                    ),
                ),
                linkInteractionListener = { onClick(upper) },
            ),
        ) { append(match.value) }
        lastEnd = match.range.last + 1
    }
    append(text.substring(lastEnd))
}

@Composable
private fun DetailSection(
    label: String,
    body: String,
    onStrongsClick: ((String) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing06)) {
        Text(
            text = label,
            style = AppTheme.typography.label,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.onSurfaceVariant,
        )
        if (onStrongsClick != null) {
            val cb = onStrongsClick
            val hebrew = AppTheme.colors.hebrew
            val greek = AppTheme.colors.greek
            val annotated = remember(body, hebrew, greek) { buildStrongsAnnotatedString(body, hebrew, greek, cb) }
            Text(
                text = annotated,
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurface,
                lineHeight = 22.sp,
            )
        } else {
            Text(
                text = body,
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurface,
                lineHeight = 22.sp,
            )
        }
    }
}
