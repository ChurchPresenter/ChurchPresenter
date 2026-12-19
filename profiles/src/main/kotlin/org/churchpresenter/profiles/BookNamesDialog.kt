package org.churchpresenter.profiles

import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.chip.FilterChip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.churchpresenter.bibletab.BibleBookNames
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.book_names
import org.churchpresenter.strings.generated.resources.book_names_clear
import org.churchpresenter.strings.generated.resources.book_names_failed_text
import org.churchpresenter.strings.generated.resources.book_names_failed_title
import org.churchpresenter.strings.generated.resources.book_names_some_text
import org.churchpresenter.strings.generated.resources.book_names_some_title
import org.churchpresenter.strings.generated.resources.book_names_file_text
import org.churchpresenter.strings.generated.resources.book_names_file_title
import org.churchpresenter.strings.generated.resources.book_names_filter_all
import org.churchpresenter.strings.generated.resources.book_names_find
import org.churchpresenter.strings.generated.resources.book_names_new_testament
import org.churchpresenter.strings.generated.resources.book_names_no_file_text
import org.churchpresenter.strings.generated.resources.book_names_no_file_title
import org.churchpresenter.strings.generated.resources.book_names_no_names_set
import org.churchpresenter.strings.generated.resources.book_names_no_overrides
import org.churchpresenter.strings.generated.resources.book_names_old_testament
import org.churchpresenter.strings.generated.resources.book_names_one_override
import org.churchpresenter.strings.generated.resources.book_names_overridden
import org.churchpresenter.strings.generated.resources.book_names_overrides
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.theme.DefaultAppShapes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

private val DIALOG_SHAPE = DefaultAppShapes.panel
private const val BANNER_FILL_ALPHA = 0.08f
private const val BANNER_RIM_ALPHA = 0.28f

@Composable
internal fun BookNamesDialog(
    translationName: String,
    abbreviation: String,
    module: ModuleBookNames,
    overrides: Map<Int, String>,
    onSave: (Map<Int, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val titles by produceState(BookTitles(emptyList(), emptyList())) {
        val english = BibleBookNames.getEnglishBookNames()
        val localized = BibleBookNames.getBookNameMapping()
        value = BookTitles(english, english.map { localized[it.lowercase()] ?: it })
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BookNamesContent(
            title = "$translationName · $abbreviation",
            module = module,
            titles = titles,
            overrides = overrides,
            onSave = onSave,
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun BookNamesContent(
    title: String,
    module: ModuleBookNames,
    titles: BookTitles,
    overrides: Map<Int, String>,
    onSave: (Map<Int, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(overrides) }
    var filter by remember { mutableStateOf(BookNameFilter.ALL) }
    var query by remember { mutableStateOf("") }
    val fileNames = module.names
    val hasFileNames = fileNames.isNotEmpty()
    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .heightIn(max = 780.dp)
            .fillMaxHeight()
            .shadow(24.dp, DIALOG_SHAPE)
            .clip(DIALOG_SHAPE)
            .background(AppTheme.colors.surfaceContainerHigh)
            .border(1.dp, AppTheme.colors.outlineVariant, DIALOG_SHAPE)
            .onPreviewKeyEvent { event ->
                val escape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                if (escape) onDismiss()
                escape
            },
    ) {
        DialogHeader(title, onDismiss)
        SourceBanner(module)
        FilterBar(filter, draft.size, query, onFilter = { filter = it }, onQuery = { query = it })
        ColumnHeaders()
        BookList(
            ids = bookIdsShown(filter, query, draft, fileNames, titles),
            fileNames = fileNames,
            titles = titles,
            draft = draft,
            onEdit = { id, typed -> draft = if (typed.isEmpty()) draft - id else draft + (id to typed) },
            modifier = Modifier.weight(1f),
        )
        DialogFooter(
            overrideCount = draft.size,
            hasFileNames = hasFileNames,
            onClear = { draft = emptyMap() },
            onCancel = onDismiss,
            onSave = { onSave(savedBookOverrides(draft, fileNames)) },
        )
    }
}

@Composable
private fun DialogHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing16, end = spacing16, top = spacing16, bottom = spacing12,
        ),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.book_names),
                fontSize = AppTheme.typography.title.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                title,
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TooltipIconButton(
            painter = painterResource(IconRes.drawable.ic_close),
            text = stringResource(Res.string.close),
            onClick = onClose,
            size = FlatIconButtonSize.Header,
        )
    }
}

@Composable
private fun SourceBanner(module: ModuleBookNames) {
    val tone = if (module.read == BookNamesRead.ALL) AppTheme.colors.success else AppTheme.colors.warning
    val title = when (module.read) {
        BookNamesRead.ALL -> Res.string.book_names_file_title
        BookNamesRead.SOME -> Res.string.book_names_some_title
        BookNamesRead.NONE -> Res.string.book_names_no_file_title
        BookNamesRead.FAILED -> Res.string.book_names_failed_title
    }
    val text = when (module.read) {
        BookNamesRead.ALL -> stringResource(Res.string.book_names_file_text)
        BookNamesRead.SOME -> stringResource(Res.string.book_names_some_text, module.names.size)
        BookNamesRead.NONE -> stringResource(Res.string.book_names_no_file_text)
        BookNamesRead.FAILED -> stringResource(Res.string.book_names_failed_text)
    }
    val shape = AppTheme.shapes.control
    Row(
        modifier = Modifier
            .padding(start = spacing16, end = spacing16, bottom = spacing12)
            .fillMaxWidth()
            .background(tone.copy(alpha = BANNER_FILL_ALPHA), shape)
            .border(1.dp, tone.copy(alpha = BANNER_RIM_ALPHA), shape)
            .padding(horizontal = spacing12, vertical = spacing10),
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Box(Modifier.padding(top = spacing04).size(8.dp).background(tone, CircleShape))
        Column {
            Text(
                stringResource(title),
                fontSize = AppTheme.typography.caption.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text,
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FilterBar(
    filter: BookNameFilter,
    overrideCount: Int,
    query: String,
    onFilter: (BookNameFilter) -> Unit,
    onQuery: (String) -> Unit,
) {
    Column(
        modifier = Modifier.padding(start = spacing16, end = spacing16, bottom = spacing10),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing06)) {
            FilterKey(stringResource(Res.string.book_names_filter_all), BOOK_COUNT, filter == BookNameFilter.ALL) {
                onFilter(BookNameFilter.ALL)
            }
            FilterKey(
                stringResource(Res.string.book_names_old_testament),
                OLD_TESTAMENT_BOOKS,
                filter == BookNameFilter.OLD_TESTAMENT,
            ) { onFilter(BookNameFilter.OLD_TESTAMENT) }
            FilterKey(
                stringResource(Res.string.book_names_new_testament),
                BOOK_COUNT - OLD_TESTAMENT_BOOKS,
                filter == BookNameFilter.NEW_TESTAMENT,
            ) { onFilter(BookNameFilter.NEW_TESTAMENT) }
            FilterKey(
                stringResource(Res.string.book_names_overridden),
                overrideCount,
                filter == BookNameFilter.OVERRIDDEN,
            ) { onFilter(BookNameFilter.OVERRIDDEN) }
        }
        SearchField(
            query = query,
            onQueryChange = onQuery,
            placeholder = stringResource(Res.string.book_names_find),
            clearContentDescription = stringResource(Res.string.clear),
            modifier = Modifier.fillMaxWidth(),
            compact = true,
        )
    }
}

@Composable
private fun FilterKey(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        label = "$label  $count",
        selected = selected,
        onSelectedChange = { onClick() },
    )
}

@Composable
private fun DialogFooter(
    overrideCount: Int,
    hasFileNames: Boolean,
    onClear: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val summary = when {
        overrideCount == 1 -> stringResource(Res.string.book_names_one_override)
        overrideCount > 1 -> stringResource(Res.string.book_names_overrides, overrideCount)
        hasFileNames -> stringResource(Res.string.book_names_no_overrides)
        else -> stringResource(Res.string.book_names_no_names_set)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AppTheme.colors.outlineVariant)
            .padding(horizontal = spacing16, vertical = spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Text(summary, fontSize = AppTheme.typography.caption.fontSize, color = AppTheme.colors.onSurfaceVariant)
        if (overrideCount > 0) {
            StandardButton(
                text = stringResource(Res.string.book_names_clear),
                onClick = onClear,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        Spacer(Modifier.weight(1f))
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onCancel,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(text = stringResource(Res.string.save), onClick = onSave)
    }
}
