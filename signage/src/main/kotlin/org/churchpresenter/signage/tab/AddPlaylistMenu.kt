package org.churchpresenter.signage.tab

import org.jetbrains.compose.resources.StringResource
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.field.Menu
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.signage_add_file
import org.churchpresenter.strings.generated.resources.signage_add_file_desc
import org.churchpresenter.strings.generated.resources.signage_add_folder
import org.churchpresenter.strings.generated.resources.signage_add_folder_desc
import org.churchpresenter.strings.generated.resources.signage_add_link
import org.churchpresenter.strings.generated.resources.signage_add_link_desc
import org.churchpresenter.strings.generated.resources.signage_add_playlist
import org.churchpresenter.strings.generated.resources.signage_add_rotation
import org.churchpresenter.strings.generated.resources.signage_add_rotation_desc
import org.churchpresenter.strings.generated.resources.signage_add_smugmug
import org.churchpresenter.strings.generated.resources.signage_add_smugmug_desc
import org.churchpresenter.strings.generated.resources.signage_choose_file
import org.churchpresenter.strings.generated.resources.signage_choose_playlist_folder
import org.churchpresenter.strings.generated.resources.signage_pictures_and_videos
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton

private val ADD_MENU_WIDTH = 340.dp
private val ADD_MENU_MAX_HEIGHT = 560.dp
private const val DESCRIPTION_LINES = 3

/** Add a link, a single picture or video, a rotation, or a folder, the file and folder from anywhere. */
@Composable
internal fun AddPlaylistMenu(state: SignageFolderState, actions: FolderActions) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var addingLink by remember { mutableStateOf(false) }
    var addingRotation by remember { mutableStateOf(false) }
    var addingSmugMug by remember { mutableStateOf(false) }
    val chooseTitle = stringResource(Res.string.signage_choose_file)
    val chooseFolderTitle = stringResource(Res.string.signage_choose_playlist_folder)
    val filterName = stringResource(Res.string.signage_pictures_and_videos)
    Box {
        StandardButton(
            text = stringResource(Res.string.signage_add_playlist),
            onClick = { open = true },
            icon = rememberVectorPainter(Icons.Filled.Add),
        )
        Menu(expanded = open, onDismiss = { open = false }, width = ADD_MENU_WIDTH, maxHeight = ADD_MENU_MAX_HEIGHT) {
            AddItem(
                label = Res.string.signage_add_link,
                description = Res.string.signage_add_link_desc,
                kind = TileKind.WEB,
                onClick = {
                    open = false
                    addingLink = true
                },
            )
            AddItem(
                label = Res.string.signage_add_file,
                description = Res.string.signage_add_file_desc,
                kind = TileKind.PICTURE,
                onClick = {
                    open = false
                    scope.launch {
                        val filters = listOf(picturesAndVideosFilter(filterName))
                        actions.desktop.fileChooser
                            .chooseSingle(null, filters, chooseTitle, selectDirectory = false)
                            ?.let(actions.onAddFile)
                    }
                },
            )
            AddItem(
                label = Res.string.signage_add_rotation,
                description = Res.string.signage_add_rotation_desc,
                kind = TileKind.ROTATION,
                onClick = {
                    open = false
                    addingRotation = true
                },
            )
            AddItem(
                label = Res.string.signage_add_smugmug,
                description = Res.string.signage_add_smugmug_desc,
                kind = TileKind.SMUGMUG,
                onClick = {
                    open = false
                    addingSmugMug = true
                },
            )
            AddItem(
                label = Res.string.signage_add_folder,
                description = Res.string.signage_add_folder_desc,
                kind = TileKind.FOLDER,
                onClick = {
                    open = false
                    scope.launch {
                        actions.desktop.fileChooser
                            .chooseSingle(null, emptyList(), chooseFolderTitle, selectDirectory = true)
                            ?.let(actions.onAddFolder)
                    }
                },
            )
        }
    }
    if (addingLink) {
        LinkDialog(
            onAdd = actions.onAddLink,
            onDismiss = { addingLink = false },
            idlePlaylists = idlePlaylists(state, editing = null),
        )
    }
    if (addingRotation) {
        RotationDialog(
            entries = state.playlists.filter { it.kind != SourceKind.ROTATION },
            initial = null,
            onSave = actions.onAddRotation,
            onDismiss = { addingRotation = false },
        )
    }
    if (addingSmugMug) {
        SmugMugDialog(
            initial = null,
            apiKey = actions.smugMug.apiKey,
            onApiKey = actions.smugMug.onApiKey,
            lookUp = actions.smugMug.lookUp,
            onSave = actions.onSaveSmugMug,
            onDismiss = { addingSmugMug = false },
            openUrl = actions.smugMug.openUrl,
        )
    }
}

/** One kind of playlist the menu adds: its tile, its name and what it plays. */
@Composable
private fun AddItem(label: StringResource, description: StringResource, kind: TileKind, onClick: () -> Unit) {
    MenuItem(
        label = stringResource(label),
        supporting = stringResource(description),
        supportingLines = DESCRIPTION_LINES,
        leading = { KindTile(kind, size = 32.dp) },
        onClick = onClick,
    )
}
