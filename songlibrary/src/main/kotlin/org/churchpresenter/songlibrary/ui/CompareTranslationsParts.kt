package org.churchpresenter.songlibrary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.list.ListRow
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.SwitchLayout
import org.churchpresenter.hosanna.composables.selection.Switch
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.songlibrary.SectionStatus
import org.churchpresenter.songlibrary.generated.resources.Res
import org.churchpresenter.songlibrary.generated.resources.cancel
import org.churchpresenter.songlibrary.generated.resources.compare_footer_hint
import org.churchpresenter.songlibrary.generated.resources.compare_legend_mismatch
import org.churchpresenter.songlibrary.generated.resources.compare_legend_missing
import org.churchpresenter.songlibrary.generated.resources.compare_legend_ok
import org.churchpresenter.songlibrary.generated.resources.compare_only_problems
import org.churchpresenter.songlibrary.generated.resources.compare_reference
import org.churchpresenter.songlibrary.generated.resources.compare_sections
import org.churchpresenter.songlibrary.generated.resources.compare_show
import org.churchpresenter.songlibrary.generated.resources.compare_subhead
import org.churchpresenter.songlibrary.generated.resources.compare_summary_ok
import org.churchpresenter.songlibrary.generated.resources.compare_summary_problems
import org.churchpresenter.songlibrary.generated.resources.done
import org.churchpresenter.songlibrary.generated.resources.no_song_book
import org.churchpresenter.songlibrary.generated.resources.save_changes
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.stringResource

// The chrome around the comparison's cards: the header, the section rail, the footer, and the
// small controls they are built from.

@Composable
internal fun CompareHeader(
    song: SongItem,
    languages: List<CompareLanguage>,
    shown: List<Int>,
    onlyProblems: Boolean,
    onToggleLanguage: (Int) -> Unit,
    onToggleOnlyProblems: () -> Unit,
) {
    val scheme = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                style = LibraryType.bodyStrong.copy(
                    fontSize = AppTheme.typography.title.fontSize,
                    fontWeight = FontWeight.Bold,
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(
                    Res.string.compare_subhead,
                    song.songbook.ifBlank { stringResource(Res.string.no_song_book) },
                    languages.size,
                ),
                style = LibraryType.small,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Text(stringResource(Res.string.compare_show), style = LibraryType.small, color = scheme.onSurfaceVariant)
        languages.forEach { language ->
            FilterChip(
                label = language.name,
                selected = language.index in shown,
                onSelectedChange = { onToggleLanguage(language.index) },
            )
        }
        Spacer(Modifier.width(4.dp))
        Switch(
            checked = onlyProblems,
            onCheckedChange = { onToggleOnlyProblems() },
            label = stringResource(Res.string.compare_only_problems),
            layout = SwitchLayout.Inline,
            compact = true,
        )
    }
}

@Composable
internal fun CompareFooter(changed: Boolean, onDismiss: () -> Unit, onSave: () -> Unit) {
    val scheme = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().height(58.dp).background(scheme.surfaceContainer).padding(horizontal = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Text(
            stringResource(Res.string.compare_footer_hint),
            style = LibraryType.small,
            color = scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        if (changed) {
            StandardButton(text = stringResource(Res.string.save_changes), onClick = onSave)
        } else {
            StandardButton(text = stringResource(Res.string.done), onClick = onDismiss)
        }
    }
}

@Composable
internal fun SectionRail(rows: List<CompareRow>, onJump: (Int) -> Unit) {
    val scheme = AppTheme.colors
    val problems = rows.count { it.status != SectionStatus.OK }
    Column(Modifier.width(188.dp).fillMaxHeight().background(scheme.surfaceContainerLow)) {
        Column(Modifier.padding(start = spacing12, end = spacing12, top = spacing12, bottom = spacing08)) {
            Text(
                stringResource(Res.string.compare_sections).uppercase(),
                style = LibraryType.columnHead,
                color = scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA),
            )
            Text(
                if (problems == 0) {
                    stringResource(Res.string.compare_summary_ok)
                } else {
                    stringResource(Res.string.compare_summary_problems, problems, rows.size)
                },
                style = LibraryType.small,
                color = if (problems == 0) AppTheme.colors.success else AppTheme.colors.warning,
                modifier = Modifier.padding(top = spacing04),
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = spacing08),
            verticalArrangement = Arrangement.spacedBy(spacing02),
        ) {
            rows.forEach { row ->
                ListRow(
                    headline = row.label,
                    onClick = { onJump(row.index) },
                    modifier = Modifier.fillMaxWidth(),
                    leading = { StatusDot(statusColor(row.status), 8.dp) },
                )
            }
        }
        Hairline()
        Column(
            Modifier.padding(start = spacing12, end = spacing12, top = spacing10, bottom = spacing12),
            verticalArrangement = Arrangement.spacedBy(spacing06),
        ) {
            LegendRow(SectionStatus.OK, stringResource(Res.string.compare_legend_ok))
            LegendRow(SectionStatus.MISMATCH, stringResource(Res.string.compare_legend_mismatch))
            LegendRow(SectionStatus.MISSING, stringResource(Res.string.compare_legend_missing))
        }
    }
}

@Composable
internal fun ColumnHead(language: CompareLanguage, isReference: Boolean, modifier: Modifier) {
    val scheme = AppTheme.colors
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        LanguageTag(language)
        Text(
            language.name,
            style = LibraryType.bodyStrong,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isReference) {
            Text(
                stringResource(Res.string.compare_reference),
                style = LibraryType.small.copy(
                    fontSize = AppTheme.typography.overline.fontSize,
                    fontWeight = FontWeight.Bold,
                ),
                color = scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA),
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun StatusDot(color: Color, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
private fun LegendRow(status: SectionStatus, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        StatusDot(statusColor(status), 7.dp)
        Text(label, style = LibraryType.small, color = AppTheme.colors.onSurfaceVariant)
    }
}

@Composable
private fun LanguageTag(language: CompareLanguage) {
    Box(
        Modifier.height(20.dp)
            .clip(AppTheme.shapes.swatch)
            .background(language.accent.copy(alpha = TAG_ALPHA))
            .padding(horizontal = spacing06),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            language.code,
            style = LibraryType.columnHead.copy(fontSize = AppTheme.typography.overline.fontSize),
            color = language.accent,
        )
    }
}
