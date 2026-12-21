package org.churchpresenter.bibleeditor.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.churchpresenter.bibleeditor.BibleEditorState
import org.churchpresenter.bibleeditor.ChapterRow
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_editor_care_body
import org.churchpresenter.strings.generated.resources.bible_editor_care_title
import org.churchpresenter.strings.generated.resources.bible_editor_chapter_changes_one
import org.churchpresenter.strings.generated.resources.bible_editor_chapter_changes_other
import org.churchpresenter.strings.generated.resources.bible_editor_checking
import org.churchpresenter.strings.generated.resources.bible_editor_double_click_hint
import org.churchpresenter.strings.generated.resources.bible_editor_hide_note
import org.churchpresenter.strings.generated.resources.bible_editor_matches
import org.churchpresenter.strings.generated.resources.bible_editor_missing_one
import org.churchpresenter.strings.generated.resources.bible_editor_missing_other
import org.churchpresenter.strings.generated.resources.bible_editor_numbering_caution
import org.churchpresenter.strings.generated.resources.bible_editor_verses_present
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import org.churchpresenter.theme.spacing24
import org.churchpresenter.theme.spacing28
import org.churchpresenter.theme.spacing48
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** Rows before the first verse in the list: the title and the care note. */
private const val LEADING_ITEMS = 2

/** The open chapter: its title and status, the care note, and every verse or gap in order. */
@Composable
internal fun ChapterView(state: BibleEditorState, rows: List<ChapterRow>, now: Long, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    LaunchedEffect(state.flash, state.addingAt, rows.size) {
        val target = state.flash ?: state.addingAt ?: return@LaunchedEffect
        val index = rows.indexOfFirst { it.verse == target }
        if (index >= 0) list.animateScrollToItem(index + LEADING_ITEMS)
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = list,
            modifier = Modifier.widthIn(max = 780.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = spacing12, end = spacing28, top = spacing24, bottom = spacing28),
            verticalArrangement = Arrangement.spacedBy(spacing01),
        ) {
            item(key = "title") { ChapterTitle(state, rows) }
            item(key = "note") { if (!state.noteHidden) CareNote { state.noteHidden = true } }
            items(rows, key = { it.key }) { row -> ChapterRowView(state, row, now) }
            item(key = "hint") {
                Text(
                    stringResource(Res.string.bible_editor_double_click_hint),
                    Modifier.padding(start = spacing48, top = spacing20),
                    fontSize = AppTheme.typography.caption.fontSize,
                    color = editorColors().faint,
                )
            }
        }
        VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

@Composable
private fun ChapterTitle(state: BibleEditorState, rows: List<ChapterRow>) {
    val colors = editorColors()
    val book = state.bookName
    val gaps = rows.count { it is ChapterRow.Gap }
    val verseRows = rows.count { it !is ChapterRow.Damaged }
    val present = rows.count { it is ChapterRow.Verse && !it.removed }
    val here = rows.count { it is ChapterRow.Verse && it.change != null }
    Column(Modifier.padding(start = spacing48, bottom = spacing16)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing12)) {
            Text(
                "$book ${state.chapter}",
                color = colors.ink,
                fontFamily = ScriptureFamily,
                style = AppTheme.typography.displaySemiBold,
            )
            Text(
                "${state.selected?.abbreviation.orEmpty()} · " +
                    stringResource(Res.string.bible_editor_verses_present, present, verseRows),
                Modifier.padding(bottom = spacing06),
                fontSize = AppTheme.typography.caption.fontSize,
                color = colors.dim,
            )
        }
        Row(Modifier.padding(top = spacing10), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            // A match only once the check has run: until then a verse missing at a chapter's end is not known.
            val matched = state.numberingHere
            when {
                gaps > 0 -> StatusChip(
                    countString(gaps, Res.string.bible_editor_missing_one, Res.string.bible_editor_missing_other),
                    colors.warnBg,
                    colors.warn,
                    dot = true,
                )
                matched == null -> StatusChip(
                    stringResource(Res.string.bible_editor_checking),
                    colors.accentBg,
                    colors.accent,
                    dot = true,
                )
                else -> StatusChip(
                    stringResource(Res.string.bible_editor_matches, numberingName(matched)),
                    colors.goodBg,
                    colors.good,
                    dot = true,
                )
            }
            if (here > 0) {
                StatusChip(
                    countString(
                        here,
                        Res.string.bible_editor_chapter_changes_one,
                        Res.string.bible_editor_chapter_changes_other,
                    ),
                    colors.accentBg,
                    colors.accent,
                    dot = false,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, background: Color, ink: Color, dot: Boolean) {
    Row(
        Modifier.height(spacing24).clip(AppTheme.shapes.s).background(background).padding(horizontal = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        if (dot) Dot(ink)
        Text(text, color = ink, style = AppTheme.typography.captionBold)
    }
}

@Composable
private fun CareNote(onHide: () -> Unit) {
    val colors = editorColors()
    val shape = AppTheme.shapes.l
    Row(
        Modifier.padding(start = spacing48, bottom = spacing16).fillMaxWidth().clip(shape).background(colors.warnBg)
            .border(1.dp, colors.warnLine, shape).padding(
                start = spacing12,
                end = spacing10,
                top = spacing10,
                bottom = spacing10,
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = colors.warn, fontWeight = FontWeight.Bold)) {
                    append(stringResource(Res.string.bible_editor_care_title))
                }
                append(" ")
                append(stringResource(Res.string.bible_editor_care_body))
                append("\n\n")
                append(stringResource(Res.string.bible_editor_numbering_caution))
            },
            Modifier.weight(1f),
            fontSize = AppTheme.typography.caption.fontSize,
            color = colors.dim,
        )
        EditorIconButton(
            painterResource(IconRes.drawable.ic_close),
            stringResource(Res.string.bible_editor_hide_note),
            onHide,
            tint = colors.faint,
            size = 24.dp,
            iconSize = 10.dp,
        )
    }
}

@Composable
private fun ChapterRowView(state: BibleEditorState, row: ChapterRow, now: Long) {
    val typing = row !is ChapterRow.Damaged && (state.editing == row.verse || state.addingAt == row.verse)
    when {
        typing -> VerseEditorCard(state, row)
        row is ChapterRow.Damaged -> DamagedRowCard(state, row)
        row is ChapterRow.Gap -> GapRow(row.verse, row.joinedTo) {
            state.clearEditing()
            state.addingAt = row.verse
        }
        row is ChapterRow.Verse -> VerseLine(state, row, now)
    }
}

/** The fixed column the verse numbers sit in, so text lines up down the page. */
@Composable
internal fun VerseNumber(number: Int, color: Color, top: Int = 4) {
    Box(Modifier.width(44.dp).padding(top = top.dp, end = spacing12), contentAlignment = Alignment.TopEnd) {
        Text(
            number.toString(),
            color = color,
            style = AppTheme.typography.captionBold,
        )
    }
}
