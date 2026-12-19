package org.churchpresenter.profiles

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_undo
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.book_names_book
import org.churchpresenter.strings.generated.resources.book_names_new_testament
import org.churchpresenter.strings.generated.resources.book_names_no_match
import org.churchpresenter.strings.generated.resources.book_names_old_testament
import org.churchpresenter.strings.generated.resources.book_names_show_as
import org.churchpresenter.strings.generated.resources.book_names_use_default
import org.churchpresenter.strings.generated.resources.book_names_use_file_name
import org.churchpresenter.theme.DefaultAppShapes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing24

private val BUTTON_SHAPE = DefaultAppShapes.chip
private val NUMBER_WIDTH = 34.dp
private val RESET_SIZE = 24.dp
private val COLUMN_GAP = spacing10
private const val SOURCE_WEIGHT = 1f
private const val FIELD_WEIGHT = 1.25f
private const val OVERRIDDEN_ROW_ALPHA = 0.06f

@Composable
internal fun SunkenField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        name = placeholder,
        compact = true,
    )
}

@Composable
internal fun ColumnHeaders() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainer)
            .border(1.dp, AppTheme.colors.outlineVariant)
            .padding(start = spacing24, end = spacing24, top = spacing06, bottom = spacing06),
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
    ) {
        ColumnCaption("#", Modifier.width(NUMBER_WIDTH))
        ColumnCaption(stringResource(Res.string.book_names_book), Modifier.weight(SOURCE_WEIGHT))
        ColumnCaption(stringResource(Res.string.book_names_show_as), Modifier.weight(FIELD_WEIGHT))
        Spacer(Modifier.width(RESET_SIZE))
    }
}

@Composable
internal fun ColumnCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        fontSize = AppTheme.typography.overline.fontSize,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = AppTheme.colors.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun BookList(
    ids: List<Int>,
    fileNames: Map<Int, String>,
    titles: BookTitles,
    draft: Map<Int, String>,
    onEdit: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (ids.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(Res.string.book_names_no_match),
                fontSize = AppTheme.typography.label.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        return
    }
    val (oldTestament, newTestament) = ids.partition { it <= OLD_TESTAMENT_BOOKS }
    val oldTitle = stringResource(Res.string.book_names_old_testament)
    val newTitle = stringResource(Res.string.book_names_new_testament)
    val listState = rememberLazyListState()
    Box(modifier.fillMaxWidth()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = spacing16)) {
            listOf(oldTitle to oldTestament, newTitle to newTestament).forEach { (title, books) ->
                if (books.isNotEmpty()) {
                    item(key = title) {
                        ColumnCaption(title, Modifier.padding(start = spacing08, top = spacing10, bottom = spacing04))
                    }
                    items(books, key = { it }) { id ->
                        BookRow(
                            id = id,
                            fileName = fileNames[id],
                            englishName = titles.englishOf(id),
                            localizedName = titles.localizedOf(id),
                            override = draft[id],
                            onEdit = { typed -> onEdit(id, typed) },
                        )
                    }
                }
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = spacing04),
            adapter = rememberScrollbarAdapter(listState),
        )
    }
}

@Composable
private fun BookRow(
    id: Int,
    fileName: String?,
    englishName: String,
    localizedName: String,
    override: String?,
    onEdit: (String) -> Unit,
) {
    val overridden = override != null
    val accent = AppTheme.colors.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (overridden) accent.copy(alpha = OVERRIDDEN_ROW_ALPHA) else Color.Transparent, BUTTON_SHAPE)
            .padding(horizontal = spacing08, vertical = spacing02),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
    ) {
        Text(
            id.toString(),
            modifier = Modifier.width(NUMBER_WIDTH),
            fontSize = AppTheme.typography.caption.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
        )
        BookTitle(localizedName, englishName, Modifier.weight(SOURCE_WEIGHT))
        SunkenField(
            value = override.orEmpty(),
            onValueChange = onEdit,
            placeholder = fileName ?: englishName,
            modifier = Modifier.weight(FIELD_WEIGHT),
        )
        if (overridden) {
            TooltipIconButton(
                painter = painterResource(IconRes.drawable.ic_undo),
                text = stringResource(
                    if (fileName != null) Res.string.book_names_use_file_name else Res.string.book_names_use_default,
                ),
                onClick = { onEdit("") },
                size = FlatIconButtonSize.Tiny,
            )
        } else {
            Spacer(Modifier.size(RESET_SIZE))
        }
    }
}

@Composable
private fun BookTitle(localizedName: String, englishName: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            localizedName,
            fontSize = AppTheme.typography.label.fontSize,
            lineHeight = 16.sp,
            color = AppTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (englishName != localizedName) {
            Text(
                englishName,
                fontSize = AppTheme.typography.captionSmall.fontSize,
                lineHeight = 13.sp,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
