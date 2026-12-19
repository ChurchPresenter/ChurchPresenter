package org.churchpresenter.converter.ui

import org.churchpresenter.converter.viewmodel.SongAliasViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Folder
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.converter.library.DuplicateFinder
import org.churchpresenter.converter.library.SongAliases
import java.io.File
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing20

/**
 * Sets every song's alias in a folder from one pattern, `{n}` standing for each song's number.
 *
 * The folder is read once when it is picked; typing the pattern only recomputes the new aliases,
 * so the preview keeps up with every keystroke on a large library.
 */
@Composable
fun SongAliasTab() {
    val pickers = LocalConverterPickers.current
    val scope = rememberCoroutineScope()
    val model = remember { SongAliasViewModel(scope) }
    val directory = model.directory
    val pattern = model.pattern
    val working = model.working
    val result = model.result
    val entries = model.entries
    val changing = model.changing

    Column(
        modifier = Modifier.fillMaxHeight().widthIn(max = CONTENT_MAX_WIDTH).padding(spacing20),
        verticalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Text(Strings.aliasTitle, style = AppTheme.typography.title.copy(fontWeight = FontWeight.Bold))
        Text(
            Strings.aliasDesc,
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            StandardButton(
                text = Strings.selectFolder,
                icon = rememberVectorPainter(Icons.Default.Folder),
                onClick = {
                pickers.directory()?.let { model.chooseFolder(it) }
            },
                enabled = !working,
            )
            directory?.let {
                Text(
                    it.absolutePath,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
            Text(
                Strings.aliasPattern,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
            TextField(
                value = pattern,
                onValueChange = { model.updatePattern(it) },
                placeholder = Strings.aliasPatternHint,
                modifier = Modifier.width(240.dp),
            )
            Text(
                Strings.aliasPatternHelp,
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            StandardButton(
                text = if (pattern.isBlank()) Strings.aliasClearN(changing.size) else Strings.aliasApplyN(changing.size),
                onClick = {
                    model.apply { written, failed -> Strings.aliasDone(written, failed) }
                },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
                enabled = !working && changing.isNotEmpty(),
            )
            if (working) ProgressSpinner()
            result?.let { Text(it, style = AppTheme.typography.caption) }
        }

        if (directory != null && !working) {
            AliasPreview(entries, changing, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun AliasPreview(
    entries: List<SongAliases.Entry>,
    changing: List<SongAliases.Entry>,
    modifier: Modifier,
) {
    val noNumber = entries.count { it.newAlias == null }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing08)) {
        Text(
            Strings.aliasSummary(changing.size, entries.size - changing.size - noNumber, noNumber),
            style = AppTheme.typography.subtitle,
        )
        Panel(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = AppTheme.shapes.m,
            color = AppTheme.colors.surfaceContainerHigh,
        ) {
            LazyColumn(modifier = Modifier.padding(spacing08)) {
                items(changing) { entry -> AliasRow(entry) }
            }
        }
    }
}

@Composable
private fun AliasRow(entry: SongAliases.Entry) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing04, horizontal = spacing04),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(entry.file.name, style = AppTheme.typography.caption, modifier = Modifier.weight(1f))
        Text(
            entry.oldAlias.ifEmpty { Strings.aliasNone },
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.width(120.dp),
        )
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            null,
            Modifier.size(14.dp).padding(horizontal = spacing04),
            tint = AppTheme.colors.primary,
        )
        Text(
            entry.newAlias.orEmpty().ifEmpty { Strings.aliasNone },
            style = AppTheme.typography.caption,
            color = AppTheme.colors.primary,
            modifier = Modifier.width(120.dp),
        )
    }
}
