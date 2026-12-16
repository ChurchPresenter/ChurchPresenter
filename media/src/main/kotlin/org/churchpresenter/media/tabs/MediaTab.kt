@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.churchpresenter.media.tabs

import org.churchpresenter.hosanna.composables.selection.SeekBar
import org.churchpresenter.strings.generated.resources.action_media_seek
import org.churchpresenter.hosanna.composables.progress.LinearProgress
import org.churchpresenter.settings.BackgroundContent
import org.churchpresenter.sharedui.composables.BackgroundTarget
import java.io.File
import androidx.compose.runtime.LaunchedEffect
import org.churchpresenter.sharedui.composables.handleGoLiveKey
import androidx.compose.ui.focus.onFocusChanged
import org.churchpresenter.media.viewmodel.MediaViewModel
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import org.churchpresenter.theme.keyboardFocusRing
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.media_audio_continues
import org.churchpresenter.strings.generated.resources.media_files_filter
import org.churchpresenter.strings.generated.resources.media_local_file
import org.churchpresenter.strings.generated.resources.media_network_url
import org.churchpresenter.strings.generated.resources.media_no_source
import org.churchpresenter.strings.generated.resources.media_now_presenting
import org.churchpresenter.strings.generated.resources.media_select_file
import org.churchpresenter.strings.generated.resources.media_select_to_begin
import org.churchpresenter.strings.generated.resources.media_vlc_arch_mismatch
import org.churchpresenter.strings.generated.resources.media_vlc_install
import org.churchpresenter.strings.generated.resources.media_vlc_load_failed
import org.churchpresenter.strings.generated.resources.media_vlc_required
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import org.churchpresenter.sharedui.composables.LocalWentLive
import org.churchpresenter.sharedui.composables.SegmentedButtonItem
import org.churchpresenter.media.composables.SharedVideoOutputDisplay
import org.churchpresenter.media.composables.SoftwareVideoPlayer
import org.churchpresenter.media.composables.VideoPlayer
import org.churchpresenter.media.composables.isVlcArchMismatch
import org.churchpresenter.media.composables.isVlcAvailable
import org.churchpresenter.media.composables.isVlcLoadFailed
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.FallbackOutputSize
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.PreviewOutput
import org.churchpresenter.sharedui.utils.contentScale
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.media.MediaOutput
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.theme.AppTheme

/** Upper bound of the loop-count field; 0 means repeat forever. */
internal const val MEDIA_MAX_LOOP_COUNT = 99
internal val MEDIA_TRANSPORT_KEY_SIZE = 30.dp
internal val MEDIA_PLAY_KEY_SIZE = 38.dp
internal val MEDIA_VOLUME_SLIDER_WIDTH = 150.dp

/**
 * Whether the tab composes the hidden VLC players behind its preview. Always true in the app.
 *
 * The tab's tests turn it off: on a machine with VLC installed those players really open the test's
 * made-up URL, and VLC's error for it pauses the view model at a moment of its own choosing, partway
 * through a test. The same reason `vlcAvailable` is a parameter, one level further in.
 */
internal val LocalMediaVlcPlayers = staticCompositionLocalOf { true }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaTab(
    modifier: Modifier = Modifier,
    appSettings: AppSettings = AppSettings(),
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit = {},
    onAddToSchedule: ((mediaUrl: String, mediaTitle: String, mediaType: String, subtitleUrl: String) -> Unit)? = null,
    /** Save preset, to the left of Add to Schedule: the same media, kept for the Calendar Manager. */
    onSavePreset: ((mediaUrl: String, mediaTitle: String, mediaType: String) -> Unit)? = null,
    /** Where Set as Background can put the loaded clip, besides every output. */
    backgroundTargets: List<BackgroundTarget> = emptyList(),
    /** Saves the loaded clip as a background: on the profile named, or every output for null. */
    onSetAsBackground: ((file: File, profileId: String?, content: BackgroundContent) -> Unit)? = null,
    /** Whether [file] is that background already, so its button in the menu is outlined. */
    isBackground: (file: File, profileId: String?, content: BackgroundContent) -> Boolean = { _, _, _ -> false },
    selectedMediaItem: ScheduleItem.MediaItem? = null,
    /**
     * Bumped by the caller on every schedule click, so clicking the *same* item twice re-runs the
     * effect below. Keyed on the item alone, an unchanged item is an unchanged key and the second
     * click does nothing.
     */
    selectedMediaItemVersion: Int = 0,
    /**
     * Whether [selectedMediaItem] was sent live -- a double-click or Go Live on its schedule row --
     * rather than only clicked. A click previews it and leaves what is on screen alone.
     */
    selectedMediaItemGoLive: Boolean = false,
    presenterManager: MediaOutput? = null,
    /** Non-null while connected via Instance Link — builds the primary's /api/media/stream URL for
     *  a given schedule item id, used in place of a schedule item's local file path since that path
     *  only exists on the primary's disk. */
    instanceLinkMediaStreamUrl: ((itemId: String) -> String)? = null,
    /** Instance Link Controller mode — non-null only when connected and controlling. Sends via
     *  PROJECT; only remote URLs (youtube/vimeo) will actually play on the primary — a "local" file
     *  path only exists on this machine's disk, not the primary's, a known limitation. */
    onInstanceLinkSendProject: ((ScheduleItem) -> Unit)? = null,
    /**
     * Whether VLC is usable, and if not, why.
     *
     * Parameters rather than reads of the globals in `VideoPlayer.kt`, which cache their answer in a
     * process-wide field: what this tab renders would otherwise depend on whether the machine running
     * it happens to have VLC installed, so neither branch could be tested deterministically. Same seam
     * `WebTab` uses for `cefInitialized`. The defaults are the real checks, so callers see no change.
     */
    vlcAvailable: Boolean = isVlcAvailable,
    vlcArchMismatch: Boolean = isVlcArchMismatch,
    vlcLoadFailed: Boolean = isVlcLoadFailed,
    fileChooser: FileChooser = FileChooser.platformInstance,
    /** Draws the picker for which output the preview stands for, and returns the one picked. */
    previewOutputPicker: @Composable (Modifier) -> PreviewOutput = { fallbackPreviewOutput() },
) {
    val scope = rememberCoroutineScope()

    if (!vlcAvailable) {
        MediaVlcUnavailable(modifier, vlcArchMismatch, vlcLoadFailed)
        return
    }

    val viewModel = LocalMediaViewModel.current ?: return
    val focusRequester = remember { FocusRequester() }

    val localFileLabel = stringResource(Res.string.media_local_file)
    val networkUrlLabel = stringResource(Res.string.media_network_url)
    val sourceTypeItems = remember(localFileLabel, networkUrlLabel) {
        listOf(
            SegmentedButtonItem(Constants.MEDIA_TYPE_LOCAL, localFileLabel),
            SegmentedButtonItem(Constants.MEDIA_TYPE_URL, networkUrlLabel)
        )
    }
    val state = remember { MediaTabState() }
    val selectFileLabel = stringResource(Res.string.media_select_file)
    val mediaFilesLabel = stringResource(Res.string.media_files_filter)

    val shortcuts = LocalShortcuts.current
    val wentLive = LocalWentLive.current
    // Remembered, keyed on everything it holds: a new scope on every recomposition would hand the
    // pieces new lambdas each time, and a click handler keyed on its lambda would restart.
    val tab = remember(
        appSettings, onSettingsChange, onAddToSchedule, onSavePreset, backgroundTargets, onSetAsBackground,
        isBackground, presenterManager, onInstanceLinkSendProject, state, scope, sourceTypeItems, selectFileLabel,
        mediaFilesLabel,
        shortcuts, wentLive, fileChooser,
    ) {
        MediaTabScope(
            appSettings = appSettings,
            onSettingsChange = onSettingsChange,
            onAddToSchedule = onAddToSchedule,
            onSavePreset = onSavePreset,
            backgroundTargets = backgroundTargets,
            onSetAsBackground = onSetAsBackground,
            isBackground = isBackground,
            presenterManager = presenterManager,
            onInstanceLinkSendProject = onInstanceLinkSendProject,
            state = state,
            scope = scope,
            sourceTypeItems = sourceTypeItems,
            selectFileLabel = selectFileLabel,
            mediaFilesLabel = mediaFilesLabel,
            shortcuts = shortcuts,
            wentLive = wentLive,
            fileChooser = fileChooser,
        )
    }

    // The Go Live key acts only while the tab root itself has the keyboard, so the root takes it
    // when the tab opens and whenever media finishes loading -- the Load button or the file picker
    // would otherwise keep it, and Enter would press Load again.
    var rootFocused by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel.mediaUrl, viewModel.isLoaded) { focusRequester.requestFocus() }
    // Split view: the top card works a preview player of its own, and Go Live hands it over.
    val split = appSettings.mediaSplitBrowse && presenterManager != null
    val preview = remember { MediaViewModel() }
    tab.MediaTabEffects(
        live = viewModel,
        preview = preview.takeIf { split },
        scheduleItem = ScheduleMediaHandOver(selectedMediaItem, selectedMediaItemVersion, selectedMediaItemGoLive),
        instanceLinkMediaStreamUrl = instanceLinkMediaStreamUrl,
        focusRequester = focusRequester,
    )
    tab.splitLive = if (split) viewModel else null
    val picked = if (split) preview else viewModel
    // Not for the media already on air: going live again would start it over.
    val canGoLive = presenterManager != null && picked.isLoaded &&
        !(presenterManager.isLive(Presenting.MEDIA) && presenterManager.mediaOnAir == picked.mediaUrl)
    Column(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .onFocusChanged { rootFocused = it.isFocused }
            // The whole tab takes the arrow keys; Tab landing on it is shown by a ring just inside it.
            .keyboardFocusRing(RectangleShape, inset = true)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                tab.shortcuts.handleGoLiveKey(keyEvent, rootFocused, canGoLive) {
                    presenterManager?.let { tab.goLive(picked, it) }
                } || tab.handleKey(viewModel, keyEvent)
            }
    ) {
        tab.MediaTopCard(picked)
        if (split) {
            tab.MediaSplitBody(live = viewModel, preview = preview, modifier = Modifier.weight(1f))
        } else {
            // Seek bar and preview share one card.
            tab.MediaPreviewCard(viewModel, previewOutputPicker, Modifier.weight(1f))
        }
    }
}

/** What the tab shows instead when VLC is missing, the wrong architecture, or failed to load. */
@Composable
private fun MediaVlcUnavailable(modifier: Modifier, vlcArchMismatch: Boolean, vlcLoadFailed: Boolean) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (vlcArchMismatch || vlcLoadFailed) Icons.Default.Warning else Icons.Default.Videocam,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = if (vlcArchMismatch || vlcLoadFailed) {
                    AppTheme.colors.error
                } else {
                    AppTheme.colors.onSurface.copy(alpha = 0.4f)
                }
            )
            Text(stringResource(Res.string.media_vlc_required), style = AppTheme.typography.title)
            Text(
                text = when {
                    vlcArchMismatch -> stringResource(Res.string.media_vlc_arch_mismatch)
                    vlcLoadFailed -> stringResource(Res.string.media_vlc_load_failed)
                    else -> stringResource(Res.string.media_vlc_install)
                },
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MediaTabScope.MediaPreviewCard(
    viewModel: MediaViewModel,
    previewOutputPicker: @Composable (Modifier) -> PreviewOutput,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
            .bibleListCard()
    ) {
        // ── Seek bar ──────────────────────────────────────────────────
        if (viewModel.duration > 0) {
            // The player counts in milliseconds; the seek bar in seconds.
            SeekBar(
                position = viewModel.currentPosition / MILLIS_PER_SECOND,
                duration = viewModel.duration / MILLIS_PER_SECOND,
                onSeek = { viewModel.position.seekTo((it * MILLIS_PER_SECOND).toLong()) },
                contentDescription = stringResource(Res.string.action_media_seek),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            )
        } else if (viewModel.isLoaded && viewModel.isPlaying) {
            LinearProgress(progress = null, modifier = Modifier.fillMaxWidth(), thin = true)
        }

        // ── Content area ──────────────────────────────────────────────
        val isPresenting =
            presenterManager?.isLive(Presenting.MEDIA) == true && presenterManager.showPresenterWindow.value

        val vlcPlayers = LocalMediaVlcPlayers.current
        if (viewModel.isLoaded && viewModel.isAudioFile) {
            if (vlcPlayers) VideoPlayer(viewModel = viewModel, modifier = Modifier.size(0.dp))
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(Res.string.media_audio_continues),
                    style = AppTheme.typography.body,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        } else {
            if (viewModel.isLoaded && vlcPlayers) {
                SoftwareVideoPlayer(viewModel = viewModel, modifier = Modifier.size(0.dp))
            }

            // The shape of the output this media actually goes out on. Media can be routed to
            // several differently-shaped outputs at once, so which one the preview stands for is
            // the operator's to say -- the picker draws nothing until there is more than one.
            MediaOutputPreview(viewModel, isPresenting, previewOutputPicker, Modifier.weight(1f))
        }
    }
}

/** The output picker and the preview of what goes out, in the output's own shape. */
@Composable
private fun MediaTabScope.MediaOutputPreview(
    viewModel: MediaViewModel,
    isPresenting: Boolean,
    previewOutputPicker: @Composable (Modifier) -> PreviewOutput,
    modifier: Modifier,
) {
    val previewOutput = previewOutputPicker(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
    Box(
        modifier = modifier.fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(previewOutput.size.aspectRatio)
                .background(AppTheme.colors.projector, AppTheme.shapes.control)
                .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.control),
            contentAlignment = Alignment.Center
        ) {
            when {
                isPresenting -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Default.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = AppTheme.colors.onScreen.copy(alpha = 0.6f),
                    )
                    Text(
                        stringResource(Res.string.media_now_presenting),
                        style = AppTheme.typography.reading,
                        color = AppTheme.colors.onScreen.copy(alpha = 0.8f),
                    )
                    Text(
                        viewModel.mediaTitle,
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onScreen.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                viewModel.isLoaded -> SharedVideoOutputDisplay(
                    modifier = Modifier.fillMaxSize(),
                    contentScale = appSettings.mediaScaleMode.contentScale,
                )
                else -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Default.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = AppTheme.colors.onScreen.copy(alpha = 0.4f),
                    )
                    Text(
                        stringResource(Res.string.media_no_source),
                        style = AppTheme.typography.reading,
                        color = AppTheme.colors.onScreen.copy(alpha = 0.6f),
                    )
                    Text(
                        stringResource(Res.string.media_select_to_begin),
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onScreen.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}

private fun fallbackPreviewOutput() = PreviewOutput(
    key = "",
    label = "",
    size = FallbackOutputSize,
    showsMode = true,
    assignment = ScreenAssignment(),
)

internal const val MILLIS_PER_SECOND = 1000.0
