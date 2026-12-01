package org.churchpresenter.media.tabs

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import org.churchpresenter.media.viewmodel.formatMediaTime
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
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.liveColor
import org.churchpresenter.theme.onLiveColor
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
        SideHeader(stringResource(Res.string.split_preview_title), MaterialTheme.colorScheme.primary)
        if (preview.duration > 0) {
            MediaSeekBar(
                position = preview.currentPosition,
                duration = preview.duration,
                bufferedPosition = preview.currentPosition,
                onSeek = { preview.position.seekTo(it) },
                formatTime = { formatMediaTime(it) },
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
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            MediaSeekBar(
                position = live.currentPosition,
                duration = live.duration,
                bufferedPosition = live.currentPosition,
                onSeek = { live.position.seekTo(it) },
                formatTime = { formatMediaTime(it) },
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
                containerColor = MaterialTheme.liveColor,
                contentColor = MaterialTheme.onLiveColor,
            )
            ActionIconButton(
                onClick = { live.stop() },
                tooltipText = stringResource(Res.string.stop),
                icon = Icons.Filled.Stop,
                enabled = onAir && live.isLoaded,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
            style = MaterialTheme.typography.labelSmall,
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
            .clip(AppShape(6.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun EmptyScreenText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = EMPTY_TEXT_ALPHA),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(12.dp),
    )
}
