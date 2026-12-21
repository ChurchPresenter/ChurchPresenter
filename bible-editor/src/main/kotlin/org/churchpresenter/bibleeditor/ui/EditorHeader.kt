package org.churchpresenter.bibleeditor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DontMemoize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.bibleeditor.BibleEditorState
import org.churchpresenter.bibleeditor.IssueStep
import org.churchpresenter.bibleeditor.goToIssue
import org.churchpresenter.bibleeditor.openIssues
import org.churchpresenter.bibleeditor.openMissing
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_editor_book_flag
import org.churchpresenter.strings.generated.resources.bible_editor_changes_one
import org.churchpresenter.strings.generated.resources.bible_editor_changes_other
import org.churchpresenter.strings.generated.resources.bible_editor_history
import org.churchpresenter.strings.generated.resources.bible_editor_next_issue
import org.churchpresenter.strings.generated.resources.bible_editor_previous_issue
import org.churchpresenter.strings.generated.resources.bible_editor_title
import org.churchpresenter.strings.generated.resources.bible_editor_validate
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The top bar: the title, the Bible, book and chapter pickers, Validate and History. */
@Composable
internal fun EditorHeader(state: BibleEditorState, openMissing: Int) {
    val colors = editorColors()
    Row(
        Modifier.fillMaxWidth().padding(start = spacing20, end = spacing16, top = spacing12, bottom = spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Text(
            stringResource(Res.string.bible_editor_title),
            color = colors.ink,
            style = AppTheme.typography.titleBold,
        )
        Spacer(Modifier.weight(1f))
        BiblePicker(state)
        BookPicker(state)
        ChapterStepper(state)
        Box(Modifier.width(1.dp).height(22.dp).background(colors.line))
        EditorButton(
            stringResource(Res.string.bible_editor_validate),
            onClick = { state.missingOpen = true },
            leading = {
                Icon(
                    painterResource(IconRes.drawable.ic_check),
                    null,
                    tint = colors.good,
                    modifier = Modifier.size(14.dp),
                )
            },
            trailing = if (openMissing > 0) {
                { CountBadge(openMissing) }
            } else {
                null
            },
        )
        IssueButtons(state)
        HistoryToggle(state)
    }
}

/**
 * Previous and Next issue, the chapter stepper's twin: jump to the verse still missing before or after
 * this one without opening the Validate dialog. Greyed while the Bible has no open issue.
 */
@Composable
private fun IssueButtons(state: BibleEditorState) {
    val colors = editorColors()
    val any = state.openIssues.isNotEmpty()
    Row(
        Modifier.height(34.dp).clip(ButtonShape).background(colors.well).padding(spacing02),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing02),
    ) {
        EditorIconButton(
            painterResource(IconRes.drawable.ic_arrow_up),
            stringResource(Res.string.bible_editor_previous_issue),
            onClick = @DontMemoize { state.goToIssue(IssueStep.PREVIOUS) },
            size = 28.dp,
            iconSize = 12.dp,
            enabled = any,
        )
        EditorIconButton(
            painterResource(IconRes.drawable.ic_arrow_down),
            stringResource(Res.string.bible_editor_next_issue),
            onClick = @DontMemoize { state.goToIssue(IssueStep.NEXT) },
            size = 28.dp,
            iconSize = 12.dp,
            enabled = any,
        )
    }
}

@Composable
private fun CountBadge(count: Int) {
    val colors = editorColors()
    Box(
        Modifier.heightIn(min = 18.dp).widthIn(min = 19.dp).clip(AppTheme.shapes.m).background(colors.warn)
            .padding(horizontal = spacing04),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            count.toString(),
            color = colors.shell,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun HistoryToggle(state: BibleEditorState) {
    val colors = editorColors()
    val on = state.historyOpen
    EditorButton(
        stringResource(Res.string.bible_editor_history),
        onClick = { state.historyOpen = !on },
        tone = if (on) ButtonTone.QUIET else ButtonTone.KEY,
        modifier = if (on) {
            Modifier.border(1.dp, colors.accentLine, ButtonShape).background(
                colors.accentBg,
                ButtonShape,
            )
        } else {
            Modifier
        },
        leading = {
            Icon(
                Icons.Filled.History,
                null,
                tint = if (on) colors.accent else colors.ink,
                modifier = Modifier.size(15.dp),
            )
        },
    )
}

@Composable
private fun BiblePicker(state: BibleEditorState) {
    val changes = state.history.changes
    val entries = state.shelf.map { entry ->
        val count = changes.keys.count { it.bible == entry.key }
        MenuEntry.Item(
            key = entry.key,
            label = entry.title,
            supporting = entry.abbreviation,
            count = if (count > 0) {
                countString(count, Res.string.bible_editor_changes_one, Res.string.bible_editor_changes_other)
            } else {
                null
            },
        )
    }
    Dropdown(
        entries = entries,
        selectedKey = state.selected?.key,
        onSelect = { key -> state.shelf.firstOrNull { it.key == key }?.let(state::selectBible) },
        modifier = Modifier.widthIn(min = 200.dp, max = 250.dp),
    )
}

@Composable
private fun BookPicker(state: BibleEditorState) {
    val books = state.bible?.getBooks().orEmpty()
    val openMissingBooks = state.openMissing.map { it.book }.toSet()
    val flag = stringResource(Res.string.bible_editor_book_flag)
    val entries = books.mapIndexed { index, name ->
        val missing = state.bible?.getBookId(index) in openMissingBooks
        MenuEntry.Item(key = index.toString(), label = name, supporting = if (missing) flag else null)
    }
    Dropdown(
        entries = entries,
        selectedKey = state.bookIndex.toString(),
        onSelect = { key -> state.selectBook(key.toInt()) },
        modifier = Modifier.width(190.dp),
    )
}
