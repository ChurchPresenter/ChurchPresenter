package org.churchpresenter.liveoutput.preview

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.icons.generated.resources.ic_pause
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.pause
import org.churchpresenter.strings.generated.resources.play
import org.churchpresenter.strings.generated.resources.position
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

// The media transport under a preview showing a video: play, pause, seek and the audio level.

private const val AUDIO_LEVEL_COLOR = 0xFF4CAF50

/** How far one arrow press seeks. */
private const val SEEK_STEP_MS = 1000.0

@Composable
internal fun AnimatedEqualizer() {
    val transition = rememberInfiniteTransition()
    val barHeights = (0..3).map { index ->
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 300 + index * 100,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(14.dp),
    ) {
        barHeights.forEach { heightFraction ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(heightFraction.value)
                    .background(Color(AUDIO_LEVEL_COLOR), AppTheme.shapes.hairline),
            )
        }
    }
}

@Composable
internal fun MediaPreviewControls(
    isPlaying: Boolean,
    duration: Long,
    currentPosition: Long,
    formatTime: (Long) -> String,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(
            icon = painterResource(
                if (isPlaying) IconRes.drawable.ic_pause else IconRes.drawable.ic_play,
            ),
            contentDescription = stringResource(
                if (isPlaying) Res.string.pause else Res.string.play,
            ),
            onClick = onTogglePlayPause,
            hierarchy = ButtonHierarchy.Secondary,
        )

        if (duration > 0) {
            Slider(
                value = currentPosition.toDouble(),
                onValueChange = { onSeekTo(it.toLong()) },
                contentDescription = stringResource(Res.string.position),
                modifier = Modifier.weight(1f),
                range = NumberRange(0.0, duration.toDouble(), step = SEEK_STEP_MS),
                valueText = formatTime(currentPosition),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
