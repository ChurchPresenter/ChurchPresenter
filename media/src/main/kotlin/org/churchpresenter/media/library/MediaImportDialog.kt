package org.churchpresenter.media.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.media.tabs.MediaTabScope
import org.churchpresenter.media.tabs.mediaFilesFilter
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.media_library_import
import org.churchpresenter.strings.generated.resources.media_library_import_all_category
import org.churchpresenter.strings.generated.resources.media_library_import_choose
import org.churchpresenter.strings.generated.resources.media_library_import_count
import org.churchpresenter.strings.generated.resources.media_library_import_empty
import org.churchpresenter.strings.generated.resources.media_library_import_folder
import org.churchpresenter.strings.generated.resources.media_library_import_more
import org.churchpresenter.strings.generated.resources.media_library_import_title
import org.churchpresenter.strings.generated.resources.media_library_import_url
import org.churchpresenter.strings.generated.resources.media_library_import_url_add
import org.churchpresenter.strings.generated.resources.media_url_placeholder
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.stringResource
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString

@Composable
internal fun MediaImportDialog(
    import: MediaImport,
    categories: List<String>,
    onChoose: (folder: Boolean) -> Unit,
    onAddAddress: (String) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(LocalMainWindowState.current, 720.dp, 600.dp),
        title = stringResource(Res.string.media_library_import_title),
        resizable = true,
    ) {
        ProvideUiScale { MediaImportContent(import, categories, onChoose, onAddAddress, onImport, onDismiss) }
    }
}

@Composable
internal fun MediaImportContent(
    import: MediaImport,
    categories: List<String>,
    onChoose: (folder: Boolean) -> Unit,
    onAddAddress: (String) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    Panel(Modifier.fillMaxSize(), color = AppTheme.colors.surface) {
        Column(
            Modifier.fillMaxSize().padding(AppTheme.spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.xl),
        ) {
            ImportHeader(import.entries.size, onChoose, onAddAddress)
            ImportAllRow(import, categories)
            if (import.entries.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(Res.string.media_library_import_empty),
                        style = AppTheme.typography.body,
                        color = AppTheme.colors.onSurfaceVariant,
                    )
                }
            } else {
                ImportRows(import, categories, Modifier.weight(1f))
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m, Alignment.End),
            ) {
                StandardButton(
                    stringResource(Res.string.cancel),
                    onClick = onDismiss,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Subtle,
                )
                StandardButton(
                    stringResource(Res.string.media_library_import),
                    onClick = onImport,
                    enabled = import.entries.isNotEmpty(),
                )
            }
        }
    }
}

@Composable
private fun ImportHeader(count: Int, onChoose: (Boolean) -> Unit, onAddAddress: (String) -> Unit) {
    var addingAddress by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.media_library_import_count, count),
            style = AppTheme.typography.titleBold,
            modifier = Modifier.weight(1f),
        )
        HeaderButton(stringResource(Res.string.media_library_import_more)) { onChoose(false) }
        HeaderButton(stringResource(Res.string.media_library_import_folder)) { onChoose(true) }
        HeaderButton(stringResource(Res.string.media_library_import_url)) { addingAddress = !addingAddress }
    }
    if (addingAddress) {
        var address by remember { mutableStateOf("") }
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                value = address,
                onValueChange = { address = it },
                placeholder = stringResource(Res.string.media_url_placeholder),
                name = stringResource(Res.string.media_library_import_url),
                modifier = Modifier.weight(1f),
            )
            StandardButton(
                stringResource(Res.string.media_library_import_url_add),
                enabled = isNetworkAddress(address.trim()),
                onClick = {
                    onAddAddress(address.trim())
                    addingAddress = false
                },
            )
        }
    }
}

@Composable
private fun HeaderButton(text: String, onClick: () -> Unit) =
    StandardButton(text, onClick, hierarchy = ButtonHierarchy.Secondary, intent = ButtonIntent.Subtle)

@Composable
private fun ImportAllRow(import: MediaImport, categories: List<String>) {
    Row(
        Modifier.fillMaxWidth().background(AppTheme.colors.surfaceContainerHigh, AppTheme.shapes.control)
            .padding(horizontal = AppTheme.spacing.l, vertical = AppTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.media_library_import_all_category),
            style = AppTheme.typography.bodySemiBold,
            modifier = Modifier.weight(1f),
        )
        Dropdown(
            entries = categoryEntries(categories),
            selectedKey = null,
            onSelect = { import.setAllCategories(categoryOfKey(it)) },
            placeholder = stringResource(Res.string.media_library_import_choose),
            enabled = import.entries.isNotEmpty(),
            modifier = Modifier.width(190.dp),
        )
    }
}

internal suspend fun MediaTabScope.chooseMedia(folder: Boolean): List<String>? = fileChooser.chooseMultiple(
    path = Path(appSettings.mediaStorageDirectory),
    filters = if (folder) emptyList() else listOf(mediaFilesFilter(mediaFilesLabel)),
    title = selectFileLabel,
    selectDirectory = folder,
)?.map { it.absolutePathString() }
