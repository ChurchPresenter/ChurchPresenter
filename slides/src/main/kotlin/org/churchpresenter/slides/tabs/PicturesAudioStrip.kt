package org.churchpresenter.slides.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.selection.SeekBar
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_graphic_eq
import org.churchpresenter.icons.generated.resources.ic_music_note
import org.churchpresenter.icons.generated.resources.ic_pause
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.slides.SoundtrackStatus
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.pictures_audio_fading_chip
import org.churchpresenter.strings.generated.resources.pictures_audio_loops_apart
import org.churchpresenter.strings.generated.resources.pictures_audio_loops_audio_only
import org.churchpresenter.strings.generated.resources.pictures_audio_loops_none
import org.churchpresenter.strings.generated.resources.pictures_audio_loops_pictures_only
import org.churchpresenter.strings.generated.resources.pictures_audio_loops_together
import org.churchpresenter.strings.generated.resources.pictures_audio_muted_chip
import org.churchpresenter.strings.generated.resources.pictures_audio_pause_only
import org.churchpresenter.strings.generated.resources.pictures_audio_play_only
import org.churchpresenter.strings.generated.resources.pictures_audio_position
import org.churchpresenter.strings.generated.resources.pictures_audio_sub_fade
import org.churchpresenter.strings.generated.resources.pictures_audio_sub_muted
import org.churchpresenter.strings.generated.resources.pictures_audio_sub_stopping
import org.churchpresenter.strings.generated.resources.pictures_audio_sub_track
import org.churchpresenter.strings.generated.resources.pictures_audio_summary_fit
import org.churchpresenter.strings.generated.resources.pictures_audio_summary_fixed
import org.churchpresenter.strings.generated.resources.pictures_audio_summary_unknown
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.tabular
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The audio under the controls (#1175): the strip, and the band when a file is missing. Only with audio. */
@Composable
internal fun PicturesAudioPanel(viewModel: PicturesViewModel) {
    val soundtrack = viewModel.soundtrack ?: return
    if (!viewModel.audioAvailable) return
    PicturesMissingAudioBand(viewModel)
    if (soundtrack.tracks.any { it !in viewModel.missingTracks }) PicturesAudioStrip(viewModel, soundtrack)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PicturesAudioStrip(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack) {
    val status = viewModel.soundtrackStatus
    var listOpen by remember { mutableStateOf(false) }
    val shape = AppTheme.shapes.m
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing16, vertical = spacing04)
            .clip(shape)
            .background(AppTheme.colors.surfaceContainerHigh)
            .border(1.dp, AppTheme.colors.outlineVariant, shape),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing10, vertical = spacing06),
            horizontalArrangement = Arrangement.spacedBy(spacing10),
            verticalArrangement = Arrangement.spacedBy(spacing06),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            AudioNowPlaying(viewModel, soundtrack, status)
            AudioSeek(viewModel, soundtrack, status)
            AudioButtons(viewModel, soundtrack, status, listOpen) { listOpen = !listOpen }
        }
        if (listOpen && soundtrack.tracks.size > 1) {
            HorizontalDivider()
            AudioTrackList(viewModel, soundtrack, status)
        }
        HorizontalDivider()
        AudioSummary(viewModel, soundtrack)
    }
}

/**
 * The seek bar with its two times drawn here in the muted text colour, so they read the same before the
 * track is loaded (when the bar is disabled) as while it plays. Before loading, the length is the file's.
 */
@Composable
private fun AudioSeek(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack, status: SoundtrackStatus) {
    val track = status.currentTrack ?: soundtrack.tracks.first()
    val lengthMs = status.durationMs.takeIf { it > 0 }
        ?: viewModel.trackSeconds[track]?.let { (it * MILLIS_PER_SECOND).toLong() }
        ?: 0L
    val timeStyle = AppTheme.typography.captionSemiBold.tabular()
    Row(
        modifier = Modifier.widthIn(min = 200.dp, max = 400.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Text(
            text = audioClock(status.positionMs / MILLIS_PER_SECOND.toLong()),
            style = timeStyle,
            color = AppTheme.colors.onSurfaceVariant,
        )
        SeekBar(
            position = status.positionMs / MILLIS_PER_SECOND,
            duration = status.durationMs / MILLIS_PER_SECOND,
            onSeek = { viewModel.seekAudio((it * MILLIS_PER_SECOND).toLong()) },
            contentDescription = stringResource(Res.string.pictures_audio_position),
            modifier = Modifier.weight(1f),
            showTimes = false,
            enabled = status.durationMs > 0,
        )
        Text(
            text = audioClock(lengthMs / MILLIS_PER_SECOND.toLong()),
            style = timeStyle,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

private val NOW_PLAYING_WIDTH = 380.dp

/** Audio-only play, the track's name with a line under it, and the Muted or Fading chip. */
@Composable
private fun AudioNowPlaying(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack, status: SoundtrackStatus) {
    Row(
        // One width whatever the track is called, or whether a chip shows, so the seek bar beside it
        // never moves; a narrower panel gets what it has.
        modifier = Modifier.widthIn(max = NOW_PLAYING_WIDTH).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        val playing = status.playing && !status.fading
        val label = stringResource(
            if (playing) Res.string.pictures_audio_pause_only else Res.string.pictures_audio_play_only,
        )
        val key = LocalShortcuts.current.label(ShortcutAction.PICTURES_AUDIO_PLAY_PAUSE).ifEmpty { null }
        Tooltip(text = label, shortcut = key) {
            IconButton(
                icon = painterResource(if (playing) IconRes.drawable.ic_pause else IconRes.drawable.ic_play),
                contentDescription = label,
                onClick = viewModel::toggleAudioOnly,
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Secondary,
            )
        }
        Icon(
            painter = painterResource(
                if (playing && !soundtrack.muted) IconRes.drawable.ic_graphic_eq else IconRes.drawable.ic_music_note,
            ),
            contentDescription = null,
            tint = AppTheme.colors.primary,
            modifier = Modifier.size(18.dp),
        )
        val track = File(status.currentTrack ?: soundtrack.tracks.first())
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.name,
                style = AppTheme.typography.bodySemiBold,
                color = AppTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = trackSubtitle(viewModel, soundtrack, status, track),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val chip = when {
            status.fading -> stringResource(Res.string.pictures_audio_fading_chip)
            soundtrack.muted -> stringResource(Res.string.pictures_audio_muted_chip)
            else -> null
        }
        if (chip != null) AudioChip(chip)
    }
}

@Composable
private fun trackSubtitle(
    viewModel: PicturesViewModel,
    soundtrack: PictureSoundtrack,
    status: SoundtrackStatus,
    track: File,
): String = when {
    status.fading -> stringResource(Res.string.pictures_audio_sub_stopping)
    soundtrack.muted -> stringResource(Res.string.pictures_audio_sub_muted)
    soundtrack.tracks.size > 1 -> stringResource(
        Res.string.pictures_audio_sub_track,
        status.trackIndex + 1,
        soundtrack.tracks.size,
        viewModel.audioSeconds?.let { audioClock(it.toLong()) } ?: "…",
    )
    else -> stringResource(
        Res.string.pictures_audio_sub_fade,
        track.extension.uppercase(),
        secondsText(soundtrack.fadeMs / MILLIS_PER_SECOND.toFloat()),
    )
}

@Composable
private fun AudioChip(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.captionSemiBold,
        color = AppTheme.colors.primary,
        modifier = Modifier
            .border(1.dp, AppTheme.colors.primary, AppTheme.shapes.full)
            .padding(horizontal = spacing08, vertical = spacing02),
    )
}

/** What plays for how long, and what loops. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioSummary(viewModel: PicturesViewModel, soundtrack: PictureSoundtrack) {
    val count = viewModel.visiblePictureCount()
    val audio = viewModel.audioSeconds
    val interval = viewModel.autoScrollInterval
    val picturesRun = audioClock((count * interval).toLong())
    val summary = when {
        audio == null -> stringResource(Res.string.pictures_audio_summary_unknown)
        soundtrack.fitToAudio -> stringResource(
            Res.string.pictures_audio_summary_fit,
            count,
            audioClock(audio.toLong()),
            secondsText(viewModel.effectiveInterval),
        )
        else -> stringResource(
            Res.string.pictures_audio_summary_fixed,
            count,
            secondsText(interval),
            picturesRun,
            audioClock(audio.toLong()),
        )
    }
    val loops = when {
        soundtrack.fitToAudio && viewModel.isLooping -> stringResource(Res.string.pictures_audio_loops_together)
        soundtrack.fitToAudio -> stringResource(Res.string.pictures_audio_loops_none)
        viewModel.isLooping && soundtrack.loopAudio ->
            stringResource(Res.string.pictures_audio_loops_apart, picturesRun)
        viewModel.isLooping ->
            stringResource(Res.string.pictures_audio_loops_pictures_only, picturesRun)
        soundtrack.loopAudio -> stringResource(Res.string.pictures_audio_loops_audio_only)
        else -> stringResource(Res.string.pictures_audio_loops_none)
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing04),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Text(text = summary, style = AppTheme.typography.captionSmall, color = AppTheme.colors.onSurfaceVariant)
        Text(text = loops, style = AppTheme.typography.captionSmall, color = AppTheme.colors.onSurfaceVariant)
    }
}
