package org.churchpresenter.bibleeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DontMemoize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.bibleeditor.BibleEditorState
import org.churchpresenter.bibleeditor.ChapterRow
import org.churchpresenter.bibleeditor.bringBackDamaged
import org.churchpresenter.bibleeditor.removeDamaged
import org.churchpresenter.bibleeditor.useDamagedAsVerse
import org.churchpresenter.bibleeditor.verseTextAt
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_arrow_left
import org.churchpresenter.icons.generated.resources.ic_arrow_right
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_bring_back
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_caption
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_earlier
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_existing
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_later
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_number
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_remove
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_removed
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_replace
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_title
import org.churchpresenter.strings.generated.resources.bible_editor_damaged_use
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing32
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

private val DamagedShape = DefaultAppShapes.l
private const val FIRST_VERSE = 1

/**
 * A row of the file whose id is damaged, at the place it says it belongs. It carries its own words,
 * so it can be used as a verse -- under the number it has, or another one, which is the renumber --
 * or taken out. Once taken out it shrinks to a line that can bring it back.
 */
@Composable
internal fun DamagedRowCard(state: BibleEditorState, row: ChapterRow.Damaged) {
    val colors = editorColors()
    val type = AppTheme.typography
    if (row.dismissed) {
        DismissedDamagedRow(state, row)
        return
    }
    var target by remember(row.row.lineNumber) { mutableIntStateOf(row.verse) }
    val present = state.verseTextAt(row.row.book, row.row.chapter, target)
    Row(Modifier.padding(vertical = spacing04)) {
        VerseNumber(row.verse, colors.warn, top = 14)
        Column(
            Modifier.weight(1f).clip(DamagedShape).background(colors.warnBg)
                .border(spacing01, colors.warnLine, DamagedShape).padding(spacing12),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            Text(
                stringResource(Res.string.bible_editor_damaged_title, row.row.verseId),
                fontSize = type.caption.fontSize,
                fontWeight = FontWeight.Bold,
                color = colors.warn,
            )
            Text(
                stringResource(Res.string.bible_editor_damaged_caption),
                fontSize = type.captionSmall.fontSize,
                color = colors.dim,
            )
            Text(
                row.row.text,
                fontFamily = ScriptureFamily,
                fontSize = type.body.fontSize,
                color = colors.ink,
            )
            if (present != null) ExistingVerse(present, target)
            Row(Modifier.heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.bible_editor_damaged_number),
                    fontSize = type.caption.fontSize,
                    color = colors.dim,
                )
                Spacer(Modifier.padding(start = spacing08))
                Row(
                    Modifier.height(spacing32).clip(ButtonShape).background(colors.well).padding(spacing02),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing02),
                ) {
                    EditorIconButton(
                        painterResource(IconRes.drawable.ic_arrow_left),
                        stringResource(Res.string.bible_editor_damaged_earlier),
                        onClick = @DontMemoize { target = (target - 1).coerceAtLeast(FIRST_VERSE) },
                        size = 28.dp,
                        iconSize = 12.dp,
                    )
                    Text(
                        target.toString(),
                        Modifier.padding(horizontal = spacing06),
                        fontSize = type.label.fontSize,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                    )
                    EditorIconButton(
                        painterResource(IconRes.drawable.ic_arrow_right),
                        stringResource(Res.string.bible_editor_damaged_later),
                        onClick = @DontMemoize { target += 1 },
                        size = 28.dp,
                        iconSize = 12.dp,
                    )
                }
                Spacer(Modifier.weight(1f))
                EditorButton(
                    stringResource(Res.string.bible_editor_damaged_remove),
                    @DontMemoize { state.removeDamaged(row.row) },
                    tone = ButtonTone.QUIET,
                    height = 30.dp,
                )
                Spacer(Modifier.padding(start = spacing08))
                EditorButton(
                    stringResource(
                        if (present != null) {
                            Res.string.bible_editor_damaged_replace
                        } else {
                            Res.string.bible_editor_damaged_use
                        },
                        target,
                    ),
                    @DontMemoize { state.useDamagedAsVerse(row.row, target) },
                    tone = ButtonTone.PRIMARY,
                    height = 30.dp,
                )
            }
        }
    }
}

/** A damaged row that was taken out: one line, with the way to bring it back. */
@Composable
private fun DismissedDamagedRow(state: BibleEditorState, row: ChapterRow.Damaged) {
    val colors = editorColors()
    val type = AppTheme.typography
    Row(Modifier.padding(vertical = spacing02), verticalAlignment = Alignment.CenterVertically) {
        VerseNumber(row.verse, colors.faint, top = 0)
        Text(
            stringResource(Res.string.bible_editor_damaged_removed, row.row.verseId),
            Modifier.weight(1f),
            fontSize = type.caption.fontSize,
            color = colors.faint,
        )
        EditorButton(
            stringResource(Res.string.bible_editor_damaged_bring_back),
            @DontMemoize { state.bringBackDamaged(row.row) },
            tone = ButtonTone.QUIET,
            height = 28.dp,
            fontSize = type.caption.fontSize,
        )
    }
}

/** What the file already has under the number the damaged row would take. */
@Composable
private fun ExistingVerse(present: String, target: Int) {
    val colors = editorColors()
    val type = AppTheme.typography
    Column(
        Modifier.fillMaxWidth().clip(DefaultAppShapes.m).background(colors.well)
            .padding(horizontal = spacing10, vertical = spacing08),
    ) {
        Caption(
            stringResource(Res.string.bible_editor_damaged_existing, target),
            Modifier.padding(bottom = spacing02),
            fontSize = type.micro.fontSize,
        )
        Text(
            present,
            fontFamily = ScriptureFamily,
            fontSize = type.label.fontSize,
            color = colors.dim,
        )
    }
}
