package org.churchpresenter.slides.tabs

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundContent
import org.churchpresenter.sharedui.composables.BackgroundTarget
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.slides.SlidesOutput
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import java.io.File

/** Everything the Pictures tab's pieces read, for one composition, and its key handler. */
@Suppress("LongParameterList")
internal class PicturesTabScope(
    val appSettings: AppSettings?,
    val onAddToSchedule: ((folderPath: String, folderName: String, imageCount: Int) -> Unit)?,
    val onAddPictureToSchedule: ((image: File, folderImageCount: Int) -> Unit)?,
    val backgroundTargets: List<BackgroundTarget>,
    val onSetAsBackground: ((image: File, profileId: String?, content: BackgroundContent) -> Unit)?,
    val isBackground: (image: File, profileId: String?, content: BackgroundContent) -> Boolean,
    val onSavePreset: ((folderPath: String, folderName: String, imageCount: Int) -> Unit)?,
    val onInstanceLinkSendProject: ((ScheduleItem) -> Unit)?,
    val onInstanceLinkSendNextPicture: (() -> Unit)?,
    val onInstanceLinkSendPreviousPicture: (() -> Unit)?,
    val presenterManager: SlidesOutput?,
    val onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    val folderDialogTitle: String,
    val gridState: LazyGridState,
    val shortcuts: ShortcutMap,
    val wentLive: (ScheduleItem) -> Unit,
) {
    /** Opens the folder chooser; a folder chosen there becomes the saved and most recent one. */
    fun chooseFolder(viewModel: PicturesViewModel) = viewModel.openFolderChooser(folderDialogTitle, ::keepFolder)

    /** Opens a folder or picture dropped on the tab, kept as [chooseFolder] keeps its choice. */
    fun openDropped(viewModel: PicturesViewModel, files: List<File>) = viewModel.openDropped(files, ::keepFolder)

    private fun keepFolder(folderPath: String) {
        onSettingsChange { s -> s.copy(pictureSettings = s.pictureSettings.copy(storageDirectory = folderPath)) }
        RecentPictureFolders.add(folderPath)
    }

    /** Previous/next, row up/down and play/pause; Instance Link next/previous with an empty folder. */
    fun handleKey(viewModel: PicturesViewModel, keyEvent: KeyEvent): Boolean {
        if (keyEvent.type != KeyEventType.KeyDown) return false
        if (viewModel.images.isEmpty()) {
            // Instance Link Controller mode: next/prev must still reach the primary's own
            // live folder even though this Controller's own list is empty — the normal case,
            // since Controller mode doesn't mirror the primary's content.
            val hasInstanceLinkNav = onInstanceLinkSendNextPicture != null || onInstanceLinkSendPreviousPicture != null
            return if (hasInstanceLinkNav) {
                when {
                    shortcuts.matches(ShortcutAction.PICTURES_PREVIOUS, keyEvent) -> {
                        viewModel.previousImage(onInstanceLinkSendPreviousPicture)
                        true
                    }
                    shortcuts.matches(ShortcutAction.PICTURES_NEXT, keyEvent) -> {
                        viewModel.nextImage(onInstanceLinkSendNextPicture)
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        }
        // Before plain Space: Shift+Space is the audio's own play/pause.
        if (handleAudioKey(viewModel, keyEvent)) return true
        val columnCount = (gridState.layoutInfo.visibleItemsInfo.maxOfOrNull { it.column } ?: 0) + 1
        return when {
            shortcuts.matches(ShortcutAction.PICTURES_PREVIOUS, keyEvent) -> {
                viewModel.previousImage(onInstanceLinkSendPreviousPicture)
                true
            }
            shortcuts.matches(ShortcutAction.PICTURES_NEXT, keyEvent) -> {
                viewModel.nextImage(onInstanceLinkSendNextPicture)
                true
            }
            shortcuts.matches(ShortcutAction.PICTURES_ROW_UP, keyEvent) -> {
                val target = viewModel.selectedImageIndex - columnCount
                if (target >= 0) viewModel.selectImage(target)
                true
            }
            shortcuts.matches(ShortcutAction.PICTURES_ROW_DOWN, keyEvent) -> {
                val target = viewModel.selectedImageIndex + columnCount
                if (target < viewModel.images.size) viewModel.selectImage(target)
                true
            }
            shortcuts.matches(ShortcutAction.PICTURES_PLAY_PAUSE, keyEvent) -> {
                viewModel.togglePlayPause()
                true
            }
            else -> false
        }
    }
}

/** The audio's own keys (#1175): Shift+Space plays or pauses it alone, M mutes it. Only with audio. */
private fun PicturesTabScope.handleAudioKey(viewModel: PicturesViewModel, keyEvent: KeyEvent): Boolean {
    if (viewModel.soundtrack == null || !viewModel.audioAvailable) return false
    return when {
        shortcuts.matches(ShortcutAction.PICTURES_AUDIO_PLAY_PAUSE, keyEvent) -> {
            viewModel.toggleAudioOnly()
            true
        }
        shortcuts.matches(ShortcutAction.PICTURES_AUDIO_MUTE, keyEvent) -> {
            viewModel.toggleAudioMute()
            true
        }
        else -> false
    }
}

/** Shift+click+drag reorder state: a ghost follows the cursor, with no real-time swaps. */
@Stable
internal class PictureDragState {
    var draggingFile by mutableStateOf<File?>(null)
    var draggingFromIndex by mutableStateOf(-1)
    var dropTargetIndex by mutableStateOf<Int?>(null)
    var isDragActive by mutableStateOf(false)
    var dragCursorInGrid by mutableStateOf(Offset.Zero)
}
