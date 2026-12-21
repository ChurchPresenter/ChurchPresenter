package org.churchpresenter.slides.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import org.churchpresenter.hosanna.composables.button.CircularToggleButton
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_drag_handle
import org.churchpresenter.icons.generated.resources.ic_more_vert
import org.churchpresenter.icons.generated.resources.ic_refresh
import org.churchpresenter.icons.generated.resources.ic_skip_next
import org.churchpresenter.icons.generated.resources.ic_volume_off
import org.churchpresenter.icons.generated.resources.ic_volume_up
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.slides.SoundtrackStatus
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.pictures_audio_add_tracks
import org.churchpresenter.strings.generated.resources.pictures_audio_cannot_remove_playing
import org.churchpresenter.strings.generated.resources.pictures_audio_drag_track
import org.churchpresenter.strings.generated.resources.pictures_audio_fade
import org.churchpresenter.strings.generated.resources.pictures_audio_fade_seconds
import org.churchpresenter.strings.generated.resources.pictures_audio_fade_tooltip
import org.churchpresenter.strings.generated.resources.pictures_audio_hide_tracks
import org.churchpresenter.strings.generated.resources.pictures_audio_loop_follows
import org.churchpresenter.strings.generated.resources.pictures_audio_more
import org.churchpresenter.strings.generated.resources.pictures_audio_mute
import org.churchpresenter.strings.generated.resources.pictures_audio_next_track
import org.churchpresenter.strings.generated.resources.pictures_audio_now_playing
import org.churchpresenter.strings.generated.resources.pictures_audio_remove
import org.churchpresenter.strings.generated.resources.pictures_audio_remove_track
import org.churchpresenter.strings.generated.resources.pictures_audio_replace
import org.churchpresenter.strings.generated.resources.pictures_audio_show_tracks
import org.churchpresenter.strings.generated.resources.pictures_audio_tracks
import org.churchpresenter.strings.generated.resources.pictures_audio_unmute
import org.churchpresenter.strings.generated.resources.pictures_audio_volume
import org.churchpresenter.strings.generated.resources.pictures_loop_audio_off
import org.churchpresenter.strings.generated.resources.pictures_loop_audio_on
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import org.churchpresenter.icons.generated.resources.Res as IconRes

internal const val MILLIS_PER_SECOND = 1000.0
private const val VOLUME_PERCENT = 100.0
private val FADE_CHOICES_SECONDS = listOf(0, 1, 2, 3, 5, 8)
private val TRACK_ROW_HEIGHT = 34.dp
private val VOLUME_SLIDER_WIDTH = 96.dp
private val FADE_FIELD_WIDTH = 104.dp

/** Next track, Loop audio, Mute, volume, Fade, the track list and the ⋮ menu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudioButtons(
    viewModel: PicturesViewModel,
    soundtrack: PictureSoundtrack,
    status: SoundtrackStatus,
    listOpen: Boolean,
    onToggleList: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing04),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val playlist = soundtrack.tracks.size > 1
        if (playlist) {
            val next = stringResource(Res.string.pictures_audio_next_track)
            Tooltip(text = next) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_skip_next),
                    contentDescription = next,
                    onClick = viewModel::nextTrack,
                    size = IconButtonSize.Small,
                    hierarchy = ButtonHierarchy.Tertiary,
                    enabled = status.tracks.isNotEmpty(),
                )
            }
        }
        AudioLoopToggle(viewModel, soundtrack)
        AudioMuteToggle(viewModel, soundtrack)
        Slider(
            value = soundtrack.volume * VOLUME_PERCENT,
            onValueChange = { viewModel.setAudioVolume((it / VOLUME_PERCENT).toFloat()) },
            contentDescription = stringResource(Res.string.pictures_audio_volume),
            modifier = Modifier.width(VOLUME_SLIDER_WIDTH),
        )
        AudioFadeDropdown(viewModel, soundtrack)
        if (playlist) {
            StandardButton(
                text = stringResource(Res.string.pictures_audio_tracks, soundtrack.tracks.size),
                onClick = onToggleList,
                hierarchy = ButtonHierarchy.Tertiary,
                trailingIcon = painterResource(
                    if (listOpen) IconRes.drawable.ic_arrow_up else IconRes.drawable.ic_arrow_down,
                ),
                modifier = Modifier.trackListToggleSemantics(
                    stringResource(
                        if (listOpen) Res.string.pictures_audio_hide_tracks else Res.string.pictures_audio_show_tracks,
                    ),
                ),
            )
        }
        AudioMoreMenu(viewModel)
    }
}

@Composable
private fun AudioLoopToggle(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack) {
    val fit = soundtrack.fitToAudio
    val looping = if (fit) viewModel.isLooping else soundtrack.loopAudio
    val label = when {
        fit -> stringResource(Res.string.pictures_audio_loop_follows)
        looping -> stringResource(Res.string.pictures_loop_audio_on)
        else -> stringResource(Res.string.pictures_loop_audio_off)
    }
    Tooltip(text = label) {
        CircularToggleButton(
            icon = painterResource(IconRes.drawable.ic_refresh),
            contentDescription = label,
            checked = looping,
            onCheckedChange = { viewModel.toggleLoopAudio() },
            modifier = Modifier.size(PICTURES_LOOP_KEY_SIZE),
            size = IconButtonSize.Small,
            enabled = !fit,
        )
    }
}

@Composable
private fun AudioMuteToggle(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack) {
    val label = stringResource(
        if (soundtrack.muted) Res.string.pictures_audio_unmute else Res.string.pictures_audio_mute,
    )
    val key = LocalShortcuts.current.label(ShortcutAction.PICTURES_AUDIO_MUTE).ifEmpty { null }
    Tooltip(text = label, shortcut = key) {
        CircularToggleButton(
            icon = painterResource(
                if (soundtrack.muted) IconRes.drawable.ic_volume_off else IconRes.drawable.ic_volume_up,
            ),
            contentDescription = label,
            checked = soundtrack.muted,
            onCheckedChange = { viewModel.toggleAudioMute() },
            modifier = Modifier.size(PICTURES_LOOP_KEY_SIZE),
            size = IconButtonSize.Small,
        )
    }
}

@Composable
private fun AudioFadeDropdown(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack) {
    val entries = FADE_CHOICES_SECONDS.map { seconds ->
        MenuEntry.Item(seconds.toString(), stringResource(Res.string.pictures_audio_fade_seconds, seconds.toString()))
    }
    Tooltip(text = stringResource(Res.string.pictures_audio_fade_tooltip)) {
        Dropdown(
            entries = entries,
            selectedKey = (soundtrack.fadeMs / MILLIS_PER_SECOND.toInt()).toString(),
            onSelect = { key -> key.toIntOrNull()?.let { viewModel.setAudioFade(it * MILLIS_PER_SECOND.toInt()) } },
            modifier = Modifier.width(FADE_FIELD_WIDTH),
            label = stringResource(Res.string.pictures_audio_fade),
        )
    }
}

/** ⋮: replace the audio, add tracks, or remove it -- never a one-click ✕ on a live strip. */
@Composable
private fun AudioMoreMenu(viewModel: PicturesViewModel) {
    var open by remember { mutableStateOf(false) }
    val replace = rememberAudioChooser(viewModel, multiple = true, onChosen = viewModel::replaceTracks)
    val add = rememberAudioChooser(viewModel, multiple = true, onChosen = viewModel::addTracks)
    val label = stringResource(Res.string.pictures_audio_more)
    Box {
        Tooltip(text = label) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_more_vert),
                contentDescription = label,
                onClick = { open = true },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        Menu(expanded = open, onDismiss = { open = false }, alignEnd = true) {
            MenuItem(
                label = stringResource(Res.string.pictures_audio_replace),
                onClick = {
                    open = false
                    replace()
                },
            )
            MenuItem(
                label = stringResource(Res.string.pictures_audio_add_tracks),
                onClick = {
                    open = false
                    add()
                },
            )
            MenuItem(
                label = stringResource(Res.string.pictures_audio_remove),
                onClick = {
                    open = false
                    viewModel.removeAudio()
                },
            )
        }
    }
}

/** The tracks in playing order: drag a handle to reorder, ✕ to take one out, and Add tracks. */
@Composable
internal fun AudioTrackList(
    viewModel: PicturesViewModel,
    soundtrack: PictureSoundtrack,
    status: SoundtrackStatus,
) {
    val add = rememberAudioChooser(viewModel, multiple = true, onChosen = viewModel::addTracks)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = spacing06, vertical = spacing04)) {
        soundtrack.tracks.forEachIndexed { index, path ->
            AudioTrackRow(viewModel, index, path, current = status.currentTrack == path, playing = status.playing)
        }
        StandardButton(
            text = stringResource(Res.string.pictures_audio_add_tracks),
            onClick = add,
            hierarchy = ButtonHierarchy.Tertiary,
            icon = painterResource(IconRes.drawable.ic_add),
        )
    }
}

@Composable
private fun AudioTrackRow(
    viewModel: PicturesViewModel,
    index: Int,
    path: String,
    current: Boolean,
    playing: Boolean,
) {
    val name = File(path).name
    val rowHeightPx = with(LocalDensity.current) { TRACK_ROW_HEIGHT.toPx() }
    var dragged by remember(path) { mutableFloatStateOf(0f) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TRACK_ROW_HEIGHT)
            .clip(AppTheme.shapes.m)
            .background(if (current) AppTheme.colors.surfaceContainer else AppTheme.colors.surfaceContainerHigh)
            .padding(horizontal = spacing06),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_drag_handle),
            contentDescription = stringResource(Res.string.pictures_audio_drag_track, name),
            tint = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(16.dp).pointerInput(index) {
                detectVerticalDragGestures(onDragEnd = { dragged = 0f }) { _, dy ->
                    dragged += dy
                    val steps = (dragged / rowHeightPx).toInt()
                    if (steps != 0) {
                        viewModel.moveTrack(index, index + steps)
                        dragged = 0f
                    }
                }
            },
        )
        Text(text = "${index + 1}", style = AppTheme.typography.caption, color = AppTheme.colors.onSurfaceVariant)
        Text(
            text = name,
            style = if (current) AppTheme.typography.bodySemiBold else AppTheme.typography.body,
            color = if (current) AppTheme.colors.primary else AppTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (current) {
            Text(
                text = stringResource(Res.string.pictures_audio_now_playing),
                style = AppTheme.typography.captionSemiBold,
                color = AppTheme.colors.primary,
            )
        }
        viewModel.trackSeconds[path]?.let {
            Text(
                text = audioClock(it.toLong()),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        val locked = current && playing
        val removeLabel = if (locked) {
            stringResource(Res.string.pictures_audio_cannot_remove_playing)
        } else {
            stringResource(Res.string.pictures_audio_remove_track, name)
        }
        Tooltip(text = removeLabel) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_close),
                contentDescription = removeLabel,
                onClick = { viewModel.removeTrack(path) },
                size = IconButtonSize.Compact,
                hierarchy = ButtonHierarchy.Tertiary,
                enabled = !locked,
            )
        }
    }
}

/** Says whether the track list is open, beside the button's own "Tracks N". */
private fun Modifier.trackListToggleSemantics(state: String): Modifier = semantics { stateDescription = state }
