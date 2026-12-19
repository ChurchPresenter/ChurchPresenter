package org.churchpresenter.dictionary

import org.churchpresenter.hosanna.composables.interaction.linkClick
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ChipSize
import org.churchpresenter.hosanna.composables.chip.FilterChip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.dictionary_filter_all
import org.churchpresenter.strings.generated.resources.dictionary_go_to_verse
import org.churchpresenter.strings.generated.resources.dictionary_in_scripture_count
import org.churchpresenter.strings.generated.resources.dictionary_in_scripture_header
import org.churchpresenter.strings.generated.resources.dictionary_in_scripture_loading
import org.churchpresenter.strings.generated.resources.dictionary_in_scripture_none
import org.churchpresenter.strings.generated.resources.dictionary_in_scripture_show_more
import org.churchpresenter.strings.generated.resources.chapter
import org.churchpresenter.strings.generated.resources.verse
import org.churchpresenter.dictionary.data.InterlinearVerse
import org.churchpresenter.dictionary.data.InterlinearWord
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

private const val DEFINITION_PREVIEW_CHARS = 200

/**
 * Where this entry's word appears in scripture, with the book and chapter filters over that list.
 *
 * Takes [highlightedNumber] rather than the entry: the number is all the verse rows need, and
 * passing it keeps this section independent of the entry it was opened from.
 */

private val BOOK_FILTER_WIDTH = 200.dp
private val CHAPTER_FILTER_WIDTH = 120.dp

@Composable
internal fun InScriptureSection(
    highlightedNumber: String,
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
) {
    HorizontalDivider()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(Res.string.dictionary_in_scripture_header),
            style = AppTheme.typography.label,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.onSurfaceVariant,
        )
        if (!isInterlinearLoading && cardAvailableBooks.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing08),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InScriptureBookDropdown(
                    allBooksLabel = stringResource(Res.string.dictionary_filter_all),
                    selectedBookId = cardBookFilter,
                    availableBooks = cardAvailableBooks,
                    getBookName = getBookName,
                    onSelect = onFilterCardsByBook,
                    modifier = Modifier.width(BOOK_FILTER_WIDTH),
                )
                if (cardBookFilter != null && cardAvailableChapters.size > 1) {
                    InScriptureChapterDropdown(
                        allChaptersLabel = stringResource(Res.string.dictionary_filter_all),
                        selectedChapter = cardChapterFilter,
                        availableChapters = cardAvailableChapters,
                        onSelect = onFilterCardsByChapter,
                        modifier = Modifier.width(CHAPTER_FILTER_WIDTH),
                    )
                }
            }
        }
    }

    if (isInterlinearLoading) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            ProgressSpinner(size = ProgressSpinnerSize.Small)
            Text(
                text = stringResource(Res.string.dictionary_in_scripture_loading),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    } else if (interlinearVerses.isEmpty()) {
        Text(
            text = stringResource(Res.string.dictionary_in_scripture_none),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
        )
    } else {
        Text(
            text = stringResource(Res.string.dictionary_in_scripture_count, totalInterlinearCount),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )

        Column(verticalArrangement = Arrangement.spacedBy(spacing12)) {
            interlinearVerses.take(interlinearDisplayLimit).forEach { verse ->
                InterlinearVerseRow(
                    interlinearVerse = verse,
                    highlightedNumber = highlightedNumber,
                    getVerseText = getVerseText,
                    getBookName = getBookName,
                    onWordClick = onWordClick,
                    onVerseClick = onVerseClick,
                    getEntry = getEntry,
                )
            }
        }
        if (interlinearVerses.size > interlinearDisplayLimit) {
            val remaining = interlinearVerses.size - interlinearDisplayLimit
            StandardButton(
                text = stringResource(Res.string.dictionary_in_scripture_show_more, remaining),
                onClick = onShowMore,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun InterlinearVerseRow(
    interlinearVerse: InterlinearVerse,
    highlightedNumber: String,
    getVerseText: ((bookId: Int, chapter: Int, verse: Int) -> String?)?,
    getBookName: ((bookId: Int) -> String?)?,
    onWordClick: ((String) -> Unit)?,
    onVerseClick: ((bookId: Int, chapter: Int, verse: Int) -> Unit)?,
    getEntry: ((strongsNumber: String) -> StrongsEntry?)?,
) {
    val verseText = getVerseText?.invoke(
        interlinearVerse.bookId,
        interlinearVerse.chapter,
        interlinearVerse.verseNumber
    )
    val bookName = getBookName?.invoke(interlinearVerse.bookId) ?: "Book ${interlinearVerse.bookId}"
    val refLabel = "$bookName ${interlinearVerse.chapter}:${interlinearVerse.verseNumber}"
    val goToVerseStr = stringResource(Res.string.dictionary_go_to_verse)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = AppTheme.colors.surfaceVariant.copy(alpha = 0.4f),
                shape = AppTheme.shapes.control,
            )
            .padding(spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        if (onVerseClick != null) {
            Tooltip(text = goToVerseStr) {
                Text(
                    text = refLabel,
                    style = AppTheme.typography.captionSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.linkClick {
                        onVerseClick(interlinearVerse.bookId, interlinearVerse.chapter, interlinearVerse.verseNumber)
                    },
                )
            }
        } else {
            Text(
                text = refLabel,
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        if (verseText != null) {
            Text(
                text = verseText,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurface,
                lineHeight = 18.sp,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing04),
            verticalArrangement = Arrangement.spacedBy(spacing04),
        ) {
            interlinearVerse.words.forEach { word ->
                InterlinearWordChip(
                    word = word,
                    isHighlighted = word.strongsNumber == highlightedNumber,
                    onClick = if (word.strongsNumber != highlightedNumber && onWordClick != null) {
                        { onWordClick(word.strongsNumber) }
                    } else null,
                    entry = getEntry?.invoke(word.strongsNumber),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InterlinearWordChip(
    word: InterlinearWord,
    isHighlighted: Boolean,
    onClick: (() -> Unit)?,
    entry: StrongsEntry?,
) {
    val chip = @Composable {
        FilterChip(
            label = word.text,
            selected = isHighlighted,
            onSelectedChange = { onClick?.invoke() },
            size = ChipSize.Small,
            enabled = isHighlighted || onClick != null,
        )
    }
    if (entry != null) {
        TooltipArea(
            tooltip = {
                Panel(
                    color = AppTheme.colors.inverseSurface,
                    shape = AppTheme.shapes.m,
                    tonalElevation = 4.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = spacing10, vertical = spacing08).widthIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing02),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing06)) {
                            Text(
                                text = entry.number,
                                style = AppTheme.typography.captionSmall,
                                color = AppTheme.colors.inverseOnSurface.copy(alpha = 0.6f),
                            )
                            Text(
                                text = entry.word,
                                style = AppTheme.typography.captionSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppTheme.colors.inverseOnSurface,
                            )
                            Text(
                                text = entry.transliteration,
                                style = AppTheme.typography.captionSmall,
                                fontStyle = FontStyle.Italic,
                                color = AppTheme.colors.inverseOnSurface.copy(alpha = 0.8f),
                            )
                        }
                        Text(
                            text = entry.definition.take(DEFINITION_PREVIEW_CHARS).let {
                                if (entry.definition.length > DEFINITION_PREVIEW_CHARS) "$it…" else it
                            },
                            style = AppTheme.typography.caption,
                            color = AppTheme.colors.inverseOnSurface,
                        )
                    }
                }
            },
            tooltipPlacement = TooltipPlacement.ComponentRect(
                anchor = Alignment.BottomCenter,
                offset = DpOffset(0.dp, 4.dp)
            ),
        ) { chip() }
    } else {
        chip()
    }
}
