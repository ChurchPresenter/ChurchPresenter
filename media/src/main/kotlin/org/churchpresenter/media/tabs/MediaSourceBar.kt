@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.churchpresenter.media.tabs

import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.Icons
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.settings.BackgroundContent
import java.io.File
import org.churchpresenter.sharedui.composables.ContextMenu
import org.churchpresenter.sharedui.composables.SetAsBackgroundItems
import org.churchpresenter.strings.generated.resources.set_as_background
import org.churchpresenter.icons.generated.resources.ic_layer_image
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.media.MediaOutput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.save_preset
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.strings.generated.resources.clear_recents
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.strings.generated.resources.media_load
import org.churchpresenter.strings.generated.resources.media_no_source
import org.churchpresenter.strings.generated.resources.media_now_playing
import org.churchpresenter.strings.generated.resources.media_select_file
import org.churchpresenter.strings.generated.resources.media_url_placeholder
import org.churchpresenter.strings.generated.resources.play
import org.churchpresenter.strings.generated.resources.recent
import org.churchpresenter.sharedui.composables.GoLiveButton
import org.churchpresenter.sharedui.composables.SplitBrowseChip
import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.settings.utils.Constants
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.extension
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.composables.RecentChip
import org.churchpresenter.sharedui.composables.topBarCard
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.theme.AppTheme

/** The top card: the source bar, the recent files, and the playback controls. */
@Composable
internal fun MediaTabScope.MediaTopCard(viewModel: MediaViewModel) {
    Column(modifier = Modifier.fillMaxWidth().topBarCard()) {
        MediaSourceBar(viewModel)

        MediaRecentBar(viewModel)

        MediaControlsBar(viewModel)
    }
}

@Composable
private fun MediaTabScope.MediaSourceBar(viewModel: MediaViewModel) {
    // ── Source bar ────────────────────────────────────────────────
    // FlowRow rather than Row: Media carries a source-type SegmentedButton that neither the
    // Pictures nor the Presentation bar has, so at a narrow panel width the fixed content
    // overruns 48.dp of a single line and the action buttons would be clipped off the right
    // edge. Wrapping degrades instead. At any ordinary width this renders exactly the 48.dp
    // single-line bar those two tabs use.
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        // The centre alignment matters: a bare spacedBy anchors the lines to the top of the
        // heightIn box, so the controls sat high in the bar instead of centred in it.
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        val sourceOptions = remember(sourceTypeItems) { sourceTypeItems.map { SegmentedOption(it.label) } }
        SegmentedButton(
            options = sourceOptions,
            selectedIndex = sourceTypeItems.indexOfFirst { it.value == selectedSourceType }.coerceAtLeast(0),
            onSelectionChange = { selectedSourceType = sourceTypeItems[it].value },
        )

        when (selectedSourceType) {
            Constants.MEDIA_TYPE_LOCAL -> {
                MediaLocalSource(viewModel, Modifier.weight(1f))
            }
            Constants.MEDIA_TYPE_URL -> {
                MediaUrlSource(viewModel, Modifier.weight(1f))
            }
        }
        // The "now playing" label travels with the two action buttons as one group, so the
        // status and the controls it describes wrap together rather than splitting across
        // lines at a narrow width.
        MediaSourceActions(viewModel)
    }
}

/** Choose a file, and the name of the one loaded. */
@Composable
private fun MediaTabScope.MediaLocalSource(viewModel: MediaViewModel, modifier: Modifier) {
    StandardButton(
        text = stringResource(Res.string.media_select_file),
        icon = painterResource(IconRes.drawable.ic_folder),
        modifier = Modifier.guideTarget(GuideTargets.MEDIA_SELECT_FILE),
        onClick = {
            scope.launch {
                val f = fileChooser.chooseSingle(
                    path = Path(appSettings.mediaStorageDirectory),
                    title = selectFileLabel,
                    filters = listOf(FileNameExtensionFilter(
                        mediaFilesLabel,
                        "mp4",
                        "mov",
                        "avi",
                        "mkv",
                        "wmv",
                        "flv",
                        "webm",
                        "m4v",
                        "mp3",
                        "wav",
                        "flac",
                        "aac",
                        "ogg",
                        "wma",
                        "m4a",
                        "aiff",
                        "opus",
                    )),
                    selectDirectory = false
                )
                if (f != null) {
                    val ext = f.extension.lowercase()
                    val type = if (ext in Constants.AUDIO_EXTENSIONS) {
                        Constants.MEDIA_TYPE_AUDIO
                    } else {
                        Constants.MEDIA_TYPE_LOCAL
                    }
                    if (presenterManager?.isLive(Presenting.MEDIA) == true && picksReplaceLive(viewModel)) {
                        presenterManager.requestClearDisplay()
                    }
                    viewModel.loadMedia(f.absolutePathString(), type)
                    RecentMediaFiles.add(f.absolutePathString())
                }
            }
        },
    )
    Text(
        text = if (viewModel.isLoaded && viewModel.mediaType != Constants.MEDIA_TYPE_URL) viewModel.mediaTitle
               else stringResource(Res.string.media_no_source),
        style = AppTheme.typography.caption,
        color = if (viewModel.isLoaded && viewModel.mediaType != Constants.MEDIA_TYPE_URL)
                    AppTheme.colors.onSurface.copy(alpha = 0.75f)
                else AppTheme.colors.onSurface.copy(alpha = 0.4f),
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** The address field and Load. */
@Composable
private fun MediaTabScope.MediaUrlSource(viewModel: MediaViewModel, modifier: Modifier) {
    TextField(
        value = urlInput,
        onValueChange = { urlInput = it },
        modifier = modifier,
        placeholder = stringResource(Res.string.media_url_placeholder),
    )
    StandardButton(
        text = stringResource(Res.string.media_load),
        onClick = {
            if (urlInput.isNotBlank()) {
                if (presenterManager?.isLive(Presenting.MEDIA) == true && picksReplaceLive(viewModel)) {
                    presenterManager.requestClearDisplay()
                }
                val url = urlInput.trim()
                viewModel.loadMedia(url, Constants.MEDIA_TYPE_URL)
                RecentMediaFiles.add(url)
            }
        },
        enabled = urlInput.isNotBlank(),
    )
}

/** "Now playing", Save preset, Add to Schedule and Go Live, which wrap together. */
@Composable
private fun MediaTabScope.MediaSourceActions(viewModel: MediaViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Not in split view, where what is loaded here is only the preview; the Live column names
        // what is playing.
        if (viewModel.isLoaded && picksReplaceLive(viewModel)) {
            Text(
                text = stringResource(Res.string.media_now_playing),
                style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colors.primary
            )
        }
        if (onSavePreset != null) {
            val savePresetStr = stringResource(Res.string.save_preset)
            Tooltip(text = savePresetStr) {
                IconButton(
                    icon = Icons.Filled.BookmarkAdd,
                    contentDescription = savePresetStr,
                    onClick = { onSavePreset(viewModel.mediaUrl, viewModel.mediaTitle, viewModel.mediaType) },
                    enabled = viewModel.isLoaded,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Warning,
                )
            }
        }
        onSetAsBackground?.let { set -> SetAsBackgroundButton(viewModel, set) }
        if (onAddToSchedule != null) {
            val addScheduleStr = stringResource(Res.string.add_to_schedule)
            Tooltip(text = addScheduleStr) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_playlist_add),
                    contentDescription = stringResource(Res.string.add_to_schedule),
                    onClick = {
                        onAddToSchedule(
                            viewModel.mediaUrl, viewModel.mediaTitle, viewModel.mediaType, viewModel.subtitleUrl
                        )
                    },
                    modifier = Modifier.guideTarget(GuideTargets.MEDIA_ADD_TO_SCHEDULE),
                    enabled = viewModel.isLoaded,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        if (presenterManager != null) {
            SplitBrowseChip(appSettings.mediaSplitBrowse) {
                onSettingsChange { s -> s.copy(mediaSplitBrowse = !s.mediaSplitBrowse) }
            }
            GoLiveButton(
                modifier = Modifier.guideTarget(GuideTargets.MEDIA_GO_LIVE),
                onClick = { goLive(viewModel, presenterManager) },
                enabled = viewModel.isLoaded,
                tooltipText = stringResource(Res.string.go_live),
                showsShortcut = true,
            )
        }
    }
}

/**
 * Set as Background, beside Add to Schedule: for a clip on this computer, not a stream or a sound,
 * since neither can be drawn behind the text.
 */
@Composable
private fun MediaTabScope.SetAsBackgroundButton(
    viewModel: MediaViewModel,
    set: (file: File, profileId: String?, content: BackgroundContent) -> Unit,
) {
    val canBeBackground = viewModel.isLoaded && viewModel.mediaType == Constants.MEDIA_TYPE_LOCAL &&
        File(viewModel.mediaUrl).extension.lowercase() !in Constants.AUDIO_EXTENSIONS
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        val setBackgroundStr = stringResource(Res.string.set_as_background)
        Tooltip(text = setBackgroundStr) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_layer_image),
                contentDescription = setBackgroundStr,
                onClick = { menuOpen = true },
                modifier = Modifier.testTag(MEDIA_SET_AS_BACKGROUND_TAG),
                enabled = canBeBackground,
                hierarchy = ButtonHierarchy.Primary,
                // The theme's tertiary, as the button was before.
                intent = ButtonIntent.Warning,
            )
        }
        ContextMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            SetAsBackgroundItems(
                backgroundTargets,
                startOpen = true,
                isCurrent = { profileId, content -> isBackground(File(viewModel.mediaUrl), profileId, content) },
            ) { profileId, content ->
                menuOpen = false
                set(File(viewModel.mediaUrl), profileId, content)
            }
        }
    }
}

/** Test handle for the Media tab's Set as Background button. */
internal const val MEDIA_SET_AS_BACKGROUND_TAG = "media_set_as_background"

@Composable
private fun MediaTabScope.MediaRecentBar(viewModel: MediaViewModel) {
    // ── Recent files bar ──────────────────────────────────────────
    val recentOrdered = RecentMediaFiles.pinned +
        RecentMediaFiles.paths.filter { it !in RecentMediaFiles.pinned }
    if (recentOrdered.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(Res.string.recent),
                style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.Medium),
                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Tooltip(text = stringResource(Res.string.clear_recents)) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.clear),
                    onClick = { RecentMediaFiles.clear() },
                    size = IconButtonSize.Compact,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                lazyItems(recentOrdered) { path ->
                    val isPinned = path in RecentMediaFiles.pinned
                    val isActive = viewModel.isLoaded && viewModel.mediaUrl == path
                    val displayName = if (path.startsWith("http://") ||
                        path.startsWith("https://") ||
                        path.startsWith("rtsp://")) path else java.io.File(path).name
                    RecentChip(
                        name = displayName,
                        isActive = isActive,
                        isPinned = isPinned,
                        onOpen = {
                            val ext = java.io.File(path).extension.lowercase()
                            val type = when {
                                path.startsWith("http://") || path.startsWith("https://") ||
                                    path.startsWith("rtsp://") -> Constants.MEDIA_TYPE_URL
                                ext in Constants.AUDIO_EXTENSIONS -> Constants.MEDIA_TYPE_AUDIO
                                else -> Constants.MEDIA_TYPE_LOCAL
                            }
                            if (presenterManager?.isLive(Presenting.MEDIA) == true && picksReplaceLive(viewModel)) {
                                presenterManager.requestClearDisplay()
                            }
                            viewModel.loadMedia(path, type)
                            RecentMediaFiles.add(path)
                        },
                        onTogglePin = { RecentMediaFiles.togglePin(path) },
                    )
                }
            }
        }
    }
}

/** Puts the loaded media on screen and starts it. */
/**
 * Whether loading a clip into [viewModel] replaces what is on screen -- so the screen is cleared
 * first. Not in split view, where a pick only loads the preview and the live clip plays on.
 */
internal fun MediaTabScope.picksReplaceLive(viewModel: MediaViewModel): Boolean =
    splitLive == null || splitLive === viewModel

internal fun MediaTabScope.goLive(picked: MediaViewModel, output: MediaOutput) {
    // In split view [picked] is the preview: what it holds is loaded into the view model the
    // outputs play, and the preview pauses so the two are not running side by side.
    val viewModel = splitLive?.takeIf { it !== picked }?.also { live ->
        live.loadMediaFromSchedule(picked.mediaUrl, picked.mediaTitle, picked.mediaType, picked.subtitleUrl)
        picked.pause()
    } ?: picked
    output.setPresentingMode(Presenting.MEDIA)
    output.setShowPresenterWindow(true)
    output.setCurrentMedia(viewModel.mediaUrl, viewModel.mediaType)
    viewModel.play()
    wentLive(
        ScheduleItem.MediaItem(
            id = java.util.UUID.randomUUID().toString(),
            mediaUrl = viewModel.mediaUrl,
            mediaTitle = viewModel.mediaTitle,
            mediaType = viewModel.mediaType,
            subtitleUrl = viewModel.subtitleUrl,
        )
    )
    onInstanceLinkSendProject?.invoke(
        ScheduleItem.MediaItem(
            id = java.util.UUID.randomUUID().toString(),
            mediaUrl = viewModel.mediaUrl,
            mediaTitle = viewModel.mediaTitle,
            mediaType = viewModel.mediaType,
            subtitleUrl = viewModel.subtitleUrl
        )
    )
}
