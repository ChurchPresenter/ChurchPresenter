package org.churchpresenter.presenter

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import org.churchpresenter.settings.ContentRegion
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.rememberFileExists

/**
 * A presenter's fade-in on its first appearance: 0 to 1 over [durationMs] when [fadeIn] is on,
 * otherwise 1 from the start. Content and its background each hold one, started together.
 */
@Composable
internal fun rememberEnterAlpha(fadeIn: Boolean, durationMs: Int): State<Float> {
    val enterAlpha = remember { mutableFloatStateOf(if (fadeIn) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (fadeIn && enterAlpha.floatValue < 1f) {
            val anim = Animatable(0f)
            anim.animateTo(1f, tween(durationMillis = durationMs)) { enterAlpha.floatValue = value }
            enterAlpha.floatValue = 1f
        }
    }
    return enterAlpha
}

/**
 * The full-screen box a Bible or song slide draws in: [backdrop] painted on it when [drawsBackground]
 * (as a modifier, or as its own layers when blurred), at [alpha], with [content] on top.
 *
 * The same box draws the slide on the slide layer, with [drawsBackground] off, and the background
 * alone on the background layer, with no content -- so the two line up exactly.
 */
@Composable
internal fun FullScreenBackdropBox(
    modifier: Modifier,
    alpha: () -> Float,
    backdrop: PresenterBackdrop,
    isLowerThird: Boolean,
    drawsBackground: Boolean,
    content: @Composable BoxWithConstraintsScope.(blurRadius: Dp) -> Unit = {},
) {
    val paintsModifier = drawsBackground && !isLowerThird && !backdrop.blurred
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha() }
            .then(if (paintsModifier) backdrop.bgModifier else Modifier),
    ) {
        // The stored radius is in the 1920x1080 reference space the rest of the presenter measures in.
        val blurRadius = backgroundBlurRadius(backdrop.bgBlurReferencePx, maxWidth)
        if (drawsBackground) {
            PresenterBackgroundLayers(
                background = backdrop.resolvedBg,
                backgroundModifier = backdrop.bgModifier,
                isLowerThird = isLowerThird,
                blurRadius = blurRadius,
            )
        }
        content(blurRadius)
    }
}

/**
 * The background an output draws below its content, as the content on air asks for it.
 *
 * [region] is the part of the output it fills, null for all of it. [fadeInMs] is its fade when nothing
 * was behind the content before, 0 for none; [changeMs] the crossfade into it from another.
 */
data class OutputBackdrop(
    val background: ResolvedBackground,
    val region: ContentRegion? = null,
    val alpha: Float = 1f,
    val fadeInMs: Int = 0,
    val changeMs: Int = 0,
)

/** A background as it is drawn: resolved, placed, and its picture decoded when it has one. */
private data class ShownBackground(
    val background: ResolvedBackground,
    val region: ContentRegion?,
    val bitmap: ImageBitmap?,
)

/**
 * [backdrop] on a layer of its own, which stays put while its background does not change -- whatever
 * else about the content does. That is what keeps a clip playing from a song into a slide.
 *
 * A new background crossfades in -- over [modeChangeMs] when the content changed kind with it (0 cuts),
 * else over its own [OutputBackdrop.changeMs] -- but only once it can be drawn: a picture is decoded
 * off the UI thread, and crossfading into it before that would fade through black. Until then the old
 * one stays up. A picture that no longer exists is drawn as [backgroundModifier] draws one, black,
 * rather than waited for. [contentKind] is what tells a change of kind from a change within one.
 */
@Composable
fun OutputBackground(backdrop: OutputBackdrop?, contentKind: Any? = null, modeChangeMs: Int = 0) {
    val lastKind = remember { arrayOf(contentKind) }
    val kindChanged = lastKind[0] != contentKind
    lastKind[0] = contentKind
    val target = shownBackground(backdrop)
    val changeMs = if (kindChanged) modeChangeMs else backdrop?.changeMs ?: 0
    val enterAlpha = rememberAppearAlpha(backdrop != null, backdrop?.fadeInMs ?: 0)
    // One on its way out keeps the alpha it had: after a faded clear that is 0, and starting again
    // from 1 would flash it back for a frame.
    val lastAlpha = remember { floatArrayOf(1f) }
    if (backdrop != null) lastAlpha[0] = backdrop.alpha
    val alpha = lastAlpha[0]
    Crossfade(
        targetState = target,
        animationSpec = if (changeMs > 0) tween(changeMs) else snap(),
    ) { shown ->
        if (shown != null) {
            FullScreenBackdropBox(
                modifier = shown.region?.let { Modifier.contentRegion(it) } ?: Modifier,
                alpha = { alpha * enterAlpha.value },
                backdrop = PresenterBackdrop(shown.background, shown.bitmap),
                isLowerThird = false,
                drawsBackground = true,
            )
        }
    }
}

/** What to draw for [backdrop] now: itself once it is ready, and until then the last that was. */
@Composable
private fun shownBackground(backdrop: OutputBackdrop?): ShownBackground? {
    // The last background that was ready, held in a plain box rather than state: it only ever
    // changes on a composition that is already happening, and reading it must not schedule another.
    val lastReady = remember { arrayOfNulls<ShownBackground>(1) }
    if (backdrop == null) {
        lastReady[0] = null
        return null
    }
    val background = backdrop.background
    val bitmap = rememberBackgroundBitmap(background, isLowerThird = false)
    // The disk is asked in the background, so the picture is not ready until that has answered.
    val isPicture = background.type == Constants.BACKGROUND_IMAGE
    val pictureExists = rememberFileExists(background.imagePath.takeIf { isPicture })
    val pictureMissing = isPicture && pictureExists == false
    val target = ShownBackground(background, backdrop.region, bitmap)
    return if (!isPicture || bitmap != null || pictureMissing) {
        target.also { lastReady[0] = it }
    } else {
        lastReady[0] ?: target
    }
}

/**
 * The fade-in of a background that comes up where there was none: 0 to 1 over [fadeInMs] each time
 * [visible] turns true, and 1 otherwise.
 */
@Composable
private fun rememberAppearAlpha(visible: Boolean, fadeInMs: Int): State<Float> {
    val fades = visible && fadeInMs > 0
    val enterAlpha = remember(visible) { mutableFloatStateOf(if (fades) 0f else 1f) }
    LaunchedEffect(visible) {
        if (fades) {
            Animatable(0f).animateTo(1f, tween(durationMillis = fadeInMs)) { enterAlpha.floatValue = value }
            enterAlpha.floatValue = 1f
        }
    }
    return enterAlpha
}
