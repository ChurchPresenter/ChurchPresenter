package org.churchpresenter.media.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.media_library_import_category_for
import org.churchpresenter.strings.generated.resources.media_library_import_facts
import org.churchpresenter.strings.generated.resources.media_library_import_no_sound
import org.churchpresenter.strings.generated.resources.media_library_import_suggested
import org.churchpresenter.strings.generated.resources.media_library_no_category
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ImportRows(import: MediaImport, categories: List<String>, modifier: Modifier) {
    val list = rememberLazyListState()
    Box(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize().padding(end = AppTheme.spacing.l), state = list) {
            items(import.entries, key = { it.item.path }) { entry ->
                ImportRow(entry, categories) { import.setCategory(entry.item.path, it) }
                HorizontalDivider()
            }
        }
        VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

@Composable
private fun ImportRow(entry: ImportEntry, categories: List<String>, onCategory: (String?) -> Unit) {
    val item = entry.item
    Row(
        Modifier.fillMaxWidth().padding(vertical = AppTheme.spacing.m),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(80.dp, 45.dp).clip(AppTheme.shapes.chip).background(AppTheme.colors.projector),
            contentAlignment = Alignment.Center,
        ) {
            val still = rememberLibraryStill(item)
            if (still != null) {
                Image(still, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                LibraryGlyph(item)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(item.name, style = AppTheme.typography.captionBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                importFacts(entry),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        if (entry.suggested) {
            Text(
                stringResource(Res.string.media_library_import_suggested),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.primary,
            )
        }
        val label = stringResource(Res.string.media_library_import_category_for, item.name)
        Dropdown(
            entries = categoryEntries(categories),
            selectedKey = item.category ?: NO_CATEGORY_KEY,
            onSelect = { onCategory(categoryOfKey(it)) },
            modifier = Modifier.width(160.dp).semantics { contentDescription = label },
        )
    }
}

@Composable
private fun importFacts(entry: ImportEntry): String {
    val type = mediaTypeLabel(entry.item.type)
    val timed = entry.item.seconds?.let {
        stringResource(Res.string.media_library_import_facts, type, clockText(it))
    } ?: type
    val silent = entry.hasSound == false && entry.item.type == Constants.MEDIA_TYPE_LOCAL
    return if (silent) stringResource(Res.string.media_library_import_no_sound, timed) else timed
}

@Composable
internal fun categoryEntries(categories: List<String>): List<MenuEntry> =
    categories.map { MenuEntry.Item(it, it) } +
        MenuEntry.Item(NO_CATEGORY_KEY, stringResource(Res.string.media_library_no_category))

internal fun categoryOfKey(key: String): String? = key.takeIf { it != NO_CATEGORY_KEY }

// A category name is never blank, so this cannot be one.
private const val NO_CATEGORY_KEY = ""
