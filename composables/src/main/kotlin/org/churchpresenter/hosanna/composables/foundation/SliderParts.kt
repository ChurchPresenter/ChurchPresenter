package org.churchpresenter.hosanna.composables.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.hosanna.composables.defaults.SliderDefaults
import org.churchpresenter.hosanna.composables.model.BubblePositionProvider
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ElevationLevel
import org.churchpresenter.theme.elevationShadow
import org.churchpresenter.theme.tabular

@Composable
internal fun SliderThumb(
    x: Dp,
    size: Dp,
    colors: SliderColors,
    state: ButtonState,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val halo = if (state == ButtonState.Pressed) SliderDefaults.DragHalo else SliderDefaults.HoverHalo
    Box(
        Modifier
            .offset(x = x - size / 2 - halo)
            .size(size + halo * 2)
            .background(colors.halo, CircleShape),
    )
    Box(
        Modifier
            .offset(x = x - size / 2)
            .then(modifier)
            .size(size)
            .then(colors.ring?.let { Modifier.focusRing(it, null) } ?: Modifier)
            .then(if (enabled) Modifier.thumbShadow() else Modifier)
            .background(colors.thumb, CircleShape)
            .border(if (enabled) SliderDefaults.ThumbRing else SliderDefaults.ThumbEdge, colors.thumbRing, CircleShape),
    )
}

@Composable
private fun Modifier.thumbShadow(): Modifier =
    elevationShadow(ElevationLevel.Level1, CircleShape, AppTheme.elevation)

@Composable
internal fun SliderBubble(x: Dp, above: Dp, text: String, colors: SliderColors) {
    // A popup, not a child drawn past the track's edge: a card that clips the track (the Media tab's
    // video card does) would otherwise cut the bubble off.
    val density = LocalDensity.current
    val position = with(density) {
        BubblePositionProvider(x.roundToPx(), above.roundToPx(), SliderDefaults.BubbleGap.roundToPx())
    }
    Popup(popupPositionProvider = position, properties = PopupProperties(focusable = false)) {
        BasicText(
            text,
            modifier = Modifier
                .background(colors.bubble, RoundedCornerShape(SliderDefaults.BubbleRadius))
                .padding(horizontal = SliderDefaults.BubblePaddingX, vertical = SliderDefaults.BubblePaddingY),
            style = AppTheme.typography.captionSemiBold.tabular().copy(color = colors.bubbleInk),
        )
    }
}
