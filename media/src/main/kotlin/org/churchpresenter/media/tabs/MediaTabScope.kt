package org.churchpresenter.media.tabs

import org.churchpresenter.settings.BackgroundContent
import org.churchpresenter.sharedui.composables.BackgroundTarget
import java.io.File
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import org.churchpresenter.strings.generated.resources.pause
import org.churchpresenter.sharedui.composables.SegmentedButtonItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.media.utils.followerMediaUrl
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.media.MediaOutput
import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.media.viewmodel.MediaViewModel
import androidx.compose.ui.input.key.KeyEvent
import org.churchpresenter.sharedui.filechooser.FileChooser

/** Which kind of source the tab is choosing, and the address typed for a network one. */
@Stable
internal class MediaTabState {
    var selectedSourceType by mutableStateOf(Constants.MEDIA_TYPE_LOCAL)
    var urlInput by mutableStateOf("")
}

/** Everything the Media tab's pieces read, for one composition, and its key handler. */
@Suppress("LongParameterList")
internal class MediaTabScope(
    val appSettings: AppSettings,
    val onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    val onAddToSchedule: ((mediaUrl: String, mediaTitle: String, mediaType: String, subtitleUrl: String) -> Unit)?,
    val onSavePreset: ((mediaUrl: String, mediaTitle: String, mediaType: String) -> Unit)?,
    val backgroundTargets: List<BackgroundTarget> = emptyList(),
    val onSetAsBackground: ((file: File, profileId: String?, content: BackgroundContent) -> Unit)? = null,
    val isBackground: (file: File, profileId: String?, content: BackgroundContent) -> Boolean = { _, _, _ -> false },
    val presenterManager: MediaOutput?,
    val onInstanceLinkSendProject: ((ScheduleItem) -> Unit)?,
    val state: MediaTabState,
    val scope: CoroutineScope,
    val sourceTypeItems: List<SegmentedButtonItem<String>>,
    val selectFileLabel: String,
    val mediaFilesLabel: String,
    val shortcuts: ShortcutMap,
    val wentLive: (ScheduleItem) -> Unit,
    val fileChooser: FileChooser,
) {
    var selectedSourceType by state::selectedSourceType
    var urlInput by state::urlInput

    /**
     * In split view, the view model the outputs play -- the top card then works a preview of its
     * own, and Go Live hands what is previewed over to this one. Null outside split view.
     */
    var splitLive: MediaViewModel? = null

    /** Clear Output, play/pause and mute. */
    fun handleKey(viewModel: MediaViewModel, keyEvent: KeyEvent): Boolean {
        return if (keyEvent.type == KeyEventType.KeyDown) {
            when {
                // Clear Output is a global action, but it is claimed here too so the media
                // is paused before the display clears — the root handler pauses via a
                // nullable ViewModel reference that this tab already holds directly.
                shortcuts.matches(ShortcutAction.CLEAR_OUTPUT, keyEvent) && presenterManager != null -> {
                    viewModel.pause(); presenterManager.requestClearDisplay(); true
                }
                viewModel.isLoaded && shortcuts.matches(ShortcutAction.MEDIA_PLAY_PAUSE, keyEvent) -> {
                    viewModel.togglePlayPause()
                    true
                }
                viewModel.isLoaded && shortcuts.matches(ShortcutAction.MEDIA_MUTE, keyEvent) -> {
                    viewModel.audio.toggleMute()
                    true
                }
                else -> false
            }
        } else false
    }
}

/** Loads what the Schedule hands the tab, blanking the output while a live file changes. */
@Composable
internal fun MediaTabScope.MediaTabEffects(
    live: MediaViewModel,
    /** Split view's preview player, where a schedule click that is not a go-live loads; null otherwise. */
    preview: MediaViewModel?,
    scheduleItem: ScheduleMediaHandOver,
    instanceLinkMediaStreamUrl: ((itemId: String) -> String)?,
    focusRequester: FocusRequester,
) {
    val selectedMediaItem = scheduleItem.item
    LaunchedEffect(selectedMediaItem, scheduleItem.version) {
        // Only a go-live touches the live player. A click previews it in split view's preview
        // player, or, with no split view, loads it only while no media is on screen.
        val onAir = presenterManager?.isLive(Presenting.MEDIA) == true
        val viewModel = when {
            scheduleItem.goLive -> live
            preview != null -> preview
            onAir -> return@LaunchedEffect
            else -> live
        }
        selectedMediaItem?.let {
            // Blanked while the new file loads, so the output does not sit on the last frame of the
            // old one — and put back at the end of this block. Both halves matter: `setPresentingMode`
            // is the only thing that resets the clear flag, and it is not called again here because
            // the mode is already MEDIA. Presenting a media row from the schedule sets the mode in
            // the same handler that sets the item, so this effect always found itself "already
            // live", always blanked, and nothing ever turned it back on. (#602)
            val wasLive = viewModel === live && onAir
            if (wasLive) presenterManager.requestClearDisplay()
            when (it.mediaType) {
                Constants.MEDIA_TYPE_URL -> { selectedSourceType = Constants.MEDIA_TYPE_URL; urlInput = it.mediaUrl }
                else -> selectedSourceType = Constants.MEDIA_TYPE_LOCAL
            }
            // Local file when it resolves here, the primary's stream when it doesn't — see
            // followerMediaUrl.
            val effectiveUrl = followerMediaUrl(
                mediaType = it.mediaType,
                localUrl = it.mediaUrl,
                remoteStreamUrl = instanceLinkMediaStreamUrl?.invoke(it.id)
            )
            viewModel.loadMediaFromSchedule(
                url = effectiveUrl,
                title = it.mediaTitle,
                type = it.mediaType,
                subtitleUrl = it.subtitleUrl
            )
            // The other half of the blanking above: the new file is loaded, so show it.
            if (wasLive) presenterManager.setPresentingMode(Presenting.MEDIA)
            focusRequester.requestFocus()
        }
    }
}

/** A media row the Schedule handed over: which, the click it came from ([version]), and whether it went live. */
internal data class ScheduleMediaHandOver(
    val item: ScheduleItem.MediaItem?,
    val version: Int,
    val goLive: Boolean,
)
