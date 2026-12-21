package org.churchpresenter.songlibrary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.churchpresenter.core.models.songs.SongField
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.songlibrary.generated.resources.Res
import org.churchpresenter.songlibrary.generated.resources.batch_edit
import org.churchpresenter.songlibrary.generated.resources.batch_edit_apply
import org.churchpresenter.songlibrary.generated.resources.batch_edit_hint
import org.churchpresenter.songlibrary.generated.resources.batch_edit_nothing
import org.churchpresenter.songlibrary.generated.resources.batch_edit_subhead
import org.churchpresenter.songlibrary.generated.resources.cancel
import org.churchpresenter.songlibrary.generated.resources.close
import org.churchpresenter.songlibrary.generated.resources.column_author
import org.churchpresenter.songlibrary.generated.resources.column_ccli
import org.churchpresenter.songlibrary.generated.resources.column_composer
import org.churchpresenter.songlibrary.generated.resources.column_song_book
import org.churchpresenter.songlibrary.generated.resources.column_title
import org.churchpresenter.songlibrary.generated.resources.column_tune
import org.churchpresenter.songlibrary.generated.resources.create
import org.churchpresenter.songlibrary.generated.resources.delete_confirm_action
import org.churchpresenter.songlibrary.generated.resources.delete_confirm_body
import org.churchpresenter.songlibrary.generated.resources.delete_confirm_one
import org.churchpresenter.songlibrary.generated.resources.delete_confirm_title
import org.churchpresenter.songlibrary.generated.resources.name
import org.churchpresenter.songlibrary.generated.resources.new_song_book
import org.churchpresenter.songlibrary.generated.resources.new_song_book_assign
import org.churchpresenter.songlibrary.generated.resources.new_song_book_exists
import org.churchpresenter.songlibrary.generated.resources.new_song_book_invalid
import org.churchpresenter.songlibrary.generated.resources.new_song_book_placeholder
import org.churchpresenter.songlibrary.generated.resources.new_song_book_subhead
import org.churchpresenter.songlibrary.generated.resources.song_count
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * The panel every dialog in this window is: an icon, a title and a line under it, a body, and a
 * footer holding the one action it is for.
 */
@Composable
fun LibraryDialog(
    icon: ImageVector,
    title: String,
    subtitle: String,
    width: Dp = 420.dp,
    onDismiss: () -> Unit,
    footer: @Composable RowScopeFooter.() -> Unit,
    body: @Composable () -> Unit,
) {
    val scheme = AppTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.width(width)
                .clip(AppTheme.shapes.feature)
                .background(scheme.surfaceContainer)
                .border(1.dp, scheme.outlineVariant, AppTheme.shapes.feature),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing10),
            ) {
                Box(
                    Modifier.size(30.dp)
                        .clip(AppTheme.shapes.control)
                        .background(scheme.primary.copy(alpha = ACCENT_SURFACE_ALPHA)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = LibraryType.bodyStrong, color = scheme.onSurface)
                    Text(subtitle, style = LibraryType.small, color = scheme.onSurfaceVariant)
                }
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.close),
                    onClick = onDismiss,
                    size = IconButtonSize.Small,
                    intent = ButtonIntent.Neutral,
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
            Column(Modifier.padding(horizontal = spacing16, vertical = spacing16)) { body() }
            Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
            Row(
                Modifier.fillMaxWidth().background(scheme.background).padding(
                    horizontal = spacing16,
                    vertical = spacing12,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                Spacer(Modifier.weight(1f))
                RowScopeFooter.footer()
            }
        }
    }
}

/** Marker for the footer slot, so a dialog's buttons cannot be written anywhere else. */
object RowScopeFooter

/**
 * Making a song book, which is making a folder.
 *
 * It is offered from three places — the filter, a song book cell and the batch editor — because in
 * each of them the moment a person wants a new one is the moment they went looking for it and it
 * was not there.
 */
@Composable
fun NewSongBookDialog(
    existing: List<String>,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onCreate: (name: String, assignSelected: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var assign by remember { mutableStateOf(selectedCount > 0) }
    val trimmed = name.trim().trim('/')
    val clash = trimmed.isNotEmpty() && existing.any { it.equals(trimmed, ignoreCase = true) }
    val invalid = trimmed.contains("..")
    val valid = trimmed.isNotEmpty() && !clash && !invalid

    LibraryDialog(
        icon = Icons.AutoMirrored.Filled.LibraryBooks,
        title = stringResource(Res.string.new_song_book),
        subtitle = stringResource(Res.string.new_song_book_subhead),
        onDismiss = onDismiss,
        footer = {
            CancelButton(onDismiss)
            StandardButton(
                text = stringResource(Res.string.create),
                onClick = { onCreate(trimmed, assign) },
                enabled = valid,
            )
        },
    ) {
        TextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.name),
            placeholder = stringResource(Res.string.new_song_book_placeholder),
            error = when {
                clash -> stringResource(Res.string.new_song_book_exists)
                invalid -> stringResource(Res.string.new_song_book_invalid)
                else -> null
            },
        )
        if (selectedCount > 0) {
            Spacer(Modifier.height(10.dp))
            Checkbox(
                checked = assign,
                onCheckedChange = { assign = it },
                label = stringResource(Res.string.new_song_book_assign, selectedCount),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Overwriting one field on every selected song.
 *
 * Each field is ticked before it applies, and an unticked one is left alone — so a blank in a box
 * nobody ticked cannot quietly clear the composer on two hundred songs, while a blank in one that
 * *was* ticked clears it deliberately, which is a thing people mean to do.
 */
@Composable
fun BatchEditDialog(
    count: Int,
    songbooks: List<String>,
    onDismiss: () -> Unit,
    onApply: (Map<SongField, String>) -> Unit,
) {
    val scheme = AppTheme.colors
    val ticked = remember { mutableStateMapOf<SongField, Boolean>() }
    val values = remember { mutableStateMapOf<SongField, String>() }
    val fields = listOf(
        SongField.SONGBOOK,
        SongField.AUTHOR,
        SongField.COMPOSER,
        SongField.TUNE,
        SongField.CCLI,
    )
    val chosen = fields.filter { ticked[it] == true }.associateWith { values[it].orEmpty() }

    LibraryDialog(
        icon = Icons.Default.Edit,
        title = stringResource(Res.string.batch_edit),
        subtitle = stringResource(Res.string.batch_edit_subhead, count),
        width = 520.dp,
        onDismiss = onDismiss,
        footer = {
            Text(
                if (chosen.isEmpty()) stringResource(Res.string.batch_edit_nothing) else "",
                style = LibraryType.small,
                color = scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA),
            )
            CancelButton(onDismiss)
            StandardButton(
                text = stringResource(Res.string.batch_edit_apply, count),
                onClick = { onApply(chosen) },
                enabled = chosen.isNotEmpty(),
            )
        },
    ) {
        Text(
            stringResource(Res.string.batch_edit_hint),
            style = LibraryType.small,
            color = scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA),
        )
        Spacer(Modifier.height(4.dp))
        fields.forEach { field ->
            val on = ticked[field] == true
            Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.onSurface.copy(alpha = HAIRLINE_ALPHA)))
            Row(
                Modifier.fillMaxWidth().padding(vertical = spacing06),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing10),
            ) {
                Checkbox(
                    checked = on,
                    onCheckedChange = { ticked[field] = it },
                    label = batchLabel(field),
                    modifier = Modifier.width(126.dp),
                )
                if (field == SongField.SONGBOOK) {
                    SongbookDropdown(
                        value = values[field].orEmpty(),
                        songbooks = songbooks,
                        onPick = { values[field] = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = on,
                    )
                } else {
                    TextField(
                        value = values[field].orEmpty(),
                        onValueChange = { values[field] = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = on,
                    )
                }
            }
        }
    }
}

/**
 * Asking before a delete, which is the one thing here that a Revert cannot undo.
 *
 * Every other change in this window waits for Save; a delete takes the file straight away, so it is
 * the only one that asks first.
 */
@Composable
fun DeleteConfirmDialog(songs: List<SongItem>, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val scheme = AppTheme.colors
    LibraryDialog(
        icon = Icons.Default.Delete,
        title = if (songs.size == 1) {
            stringResource(Res.string.delete_confirm_one, songs.single().title)
        } else {
            stringResource(Res.string.delete_confirm_title, stringResource(Res.string.song_count, songs.size))
        },
        subtitle = stringResource(Res.string.delete_confirm_body),
        onDismiss = onDismiss,
        footer = {
            CancelButton(onDismiss)
            StandardButton(
                text = stringResource(Res.string.delete_confirm_action),
                onClick = onConfirm,
                intent = ButtonIntent.Critical,
            )
        },
    ) {
        songs.take(DELETE_PREVIEW).forEach { song ->
            Text(
                song.title,
                style = LibraryType.body,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (songs.size > DELETE_PREVIEW) {
            Text(
                stringResource(Res.string.song_count, songs.size - DELETE_PREVIEW),
                style = LibraryType.small,
                color = scheme.onSurfaceVariant.copy(alpha = FAINT_TEXT_ALPHA),
            )
        }
    }
}

@Composable
private fun CancelButton(onDismiss: () -> Unit) {
    StandardButton(
        text = stringResource(Res.string.cancel),
        onClick = onDismiss,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

private const val DELETE_PREVIEW = 6

@Composable
private fun batchLabel(field: SongField): String = when (field) {
    SongField.SONGBOOK -> stringResource(Res.string.column_song_book)
    SongField.AUTHOR -> stringResource(Res.string.column_author)
    SongField.COMPOSER -> stringResource(Res.string.column_composer)
    SongField.TUNE -> stringResource(Res.string.column_tune)
    SongField.CCLI -> stringResource(Res.string.column_ccli)
    else -> stringResource(Res.string.column_title)
}
