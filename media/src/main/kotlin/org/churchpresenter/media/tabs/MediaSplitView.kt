package org.churchpresenter.media.tabs

import org.churchpresenter.theme.AppTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.media.composables.SharedVideoOutputDisplay
import org.churchpresenter.media.composables.SoftwarePreviewPlayer
import org.churchpresenter.media.composables.SoftwareVideoPlayer
import org.churchpresenter.media.composables.VideoPlayer
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.hosanna.composables.selection.SeekBar
import org.churchpresenter.strings.generated.resources.action_media_seek
import org.churchpresenter.sharedui.composables.ActionIconButton
import org.churchpresenter.sharedui.composables.LiveColumnHeader
import org.churchpresenter.sharedui.composables.ResizableSplitColumn
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.liveColumnCard
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.live_preview_nothing
import org.churchpresenter.strings.generated.resources.live_preview_title
import org.churchpresenter.strings.generated.resources.media_audio_continues
import org.churchpresenter.strings.generated.resources.pause
import org.churchpresenter.strings.generated.resources.play
import org.churchpresenter.strings.generated.resources.split_preview_empty
import org.churchpresenter.strings.generated.resources.split_preview_hint_media
import org.churchpresenter.strings.generated.resources.split_preview_title
import org.churchpresenter.strings.generated.resources.stop
import org.jetbrains.compose.resources.stringResource

private const val SCREEN_ASPECT = 16f / 9f
private const val EMPTY_TEXT_ALPHA = 0.6f

/**
 * The Media tab's split view: the clip picked in the top card plays in a silent preview of its own
 * on the left, and what the outputs are playing stays in the Live column on the right, with its own
 * play, pause and stop. Go Live hands the preview's clip to the live player (see `goLive`).
 *
 * The live player's decoder is composed here, as [MediaPreviewCard] composes it outside split view:
 * on this tab the tab hosts it, off it `MainDesktop` does, and never both.
 */
@Composable
internal fun MediaTabScope.MediaSplitBody(live: MediaViewModel, preview: MediaViewModel, modifier: Modifier) {
    val vlcPlayers = LocalMediaVlcPlayers.current
    Row(modifier.fillMaxWidth()) {
        MediaPreviewSide(preview, vlcPlayers, Modifier.weight(1f).fillMaxHeight())
        ResizableSplitColumn(
            savedWidthDp = appSettings.mediaSplitWidthDp,
            onSave = { w -> onSettingsChange { it.copy(mediaSplitWidthDp = w) } },
        ) { width -> MediaLiveSide(live, vlcPlayers, width) }
    }
}

@Composable
private fun MediaPreviewSide(preview: MediaViewModel, vlcPlayers: Boolean, modifier: Modifier) {
    Column(modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp).bibleListCard()) {
        SideHeader(stringResource(Res.string.split_preview_title), AppTheme.colors.primary)
        if (preview.duration > 0) {
            SeekBar(
                // The player counts in milliseconds; the seek bar in seconds.
                position = preview.currentPosition / MILLIS_PER_SECOND,
                duration = preview.duration / MILLIS_PER_SECOND,
                onSeek = { preview.position.seekTo((it * MILLIS_PER_SECOND).toLong()) },
                contentDescription = stringResource(Res.string.action_media_seek),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Screen {
                when {
                    !preview.isLoaded -> EmptyScreenText(stringResource(Res.string.split_preview_empty))
                    preview.isAudioFile -> EmptyScreenText(preview.mediaTitle)
                    vlcPlayers -> SoftwarePreviewPlayer(preview, Modifier.fillMaxSize())
                }
            }
        }
        Text(
            stringResource(Res.string.split_preview_hint_media),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun MediaTabScope.MediaLiveSide(live: MediaViewModel, vlcPlayers: Boolean, width: Dp) {
    val onAir = presenterManager?.isLive(Presenting.MEDIA) == true
    // The decoder the outputs read, hidden, exactly as the unsplit card hosts it.
    if (live.isLoaded && vlcPlayers) {
        if (live.isAudioFile) {
            VideoPlayer(viewModel = live, modifier = Modifier.size(0.dp))
        } else {
            SoftwareVideoPlayer(viewModel = live, modifier = Modifier.size(0.dp))
        }
    }
    Column(
        Modifier.width(width).fillMaxHeight().padding(end = 4.dp, bottom = 4.dp).liveColumnCard(),
    ) {
        LiveColumnHeader(stringResource(Res.string.live_preview_title), if (onAir) live.mediaTitle else "")
        Box(Modifier.padding(horizontal = 10.dp)) {
            Screen {
                when {
                    !onAir || !live.isLoaded -> EmptyScreenText(stringResource(Res.string.live_preview_nothing))
                    live.isAudioFile -> EmptyScreenText(stringResource(Res.string.media_audio_continues))
                    else -> SharedVideoOutputDisplay(Modifier.fillMaxSize())
                }
            }
        }
        if (onAir && live.duration > 0) {
            SeekBar(
                // The player counts in milliseconds; the seek bar in seconds.
                position = live.currentPosition / MILLIS_PER_SECOND,
                duration = live.duration / MILLIS_PER_SECOND,
                onSeek = { live.position.seekTo((it * MILLIS_PER_SECOND).toLong()) },
                contentDescription = stringResource(Res.string.action_media_seek),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            ActionIconButton(
                onClick = { live.togglePlayPause() },
                tooltipText = stringResource(if (live.isPlaying) Res.string.pause else Res.string.play),
                icon = if (live.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                enabled = onAir && live.isLoaded,
                containerColor = AppTheme.colors.live,
                contentColor = AppTheme.colors.onLive,
            )
            ActionIconButton(
                onClick = { live.stop() },
                tooltipText = stringResource(Res.string.stop),
                icon = Icons.Filled.Stop,
                enabled = onAir && live.isLoaded,
                containerColor = AppTheme.colors.surfaceVariant,
                contentColor = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SideHeader(label: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(accent, CircleShape))
        Text(
            label.uppercase(),
            style = AppTheme.typography.captionSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}

/** A 16:9 black frame, as the output would show. */
@Composable
private fun Screen(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(SCREEN_ASPECT)
            .clip(AppTheme.shapes.s)
            .background(AppTheme.colors.projector),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun EmptyScreenText(text: String) {
    Text(
        text,
        style = AppTheme.typography.caption,
        color = AppTheme.colors.shine.copy(alpha = EMPTY_TEXT_ALPHA),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(12.dp),
    )
}
