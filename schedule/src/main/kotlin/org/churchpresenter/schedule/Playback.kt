package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_animation
import org.churchpresenter.strings.generated.resources.action_field_loop
import org.churchpresenter.strings.generated.resources.action_field_transition
import org.churchpresenter.strings.generated.resources.action_keep_setting
import org.churchpresenter.strings.generated.resources.animation_crossfade
import org.churchpresenter.strings.generated.resources.animation_fade
import org.churchpresenter.strings.generated.resources.animation_none
import org.churchpresenter.strings.generated.resources.animation_slide_left
import org.churchpresenter.strings.generated.resources.animation_slide_right
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** How a slideshow or a deck plays: each value null keeps what its tab has. */
internal data class Playback(
    val loop: Boolean? = null,
    val interval: Double? = null,
    val transitionMs: Int? = null,
    val animation: String? = null,
)

/**
 * How a Play step plays: loop, seconds a picture or a slide ([intervalLabel]), transition and
 * animation. Each starts at As set in the tab -- blank, for the two typed ones.
 */
@Composable
internal fun PlaybackFields(playback: Playback, intervalLabel: StringResource, onChange: (Playback) -> Unit) {
    val keep = stringResource(Res.string.action_keep_setting)
    Picker(
        stringResource(Res.string.action_field_loop),
        playback.loop.toString(),
        listOf("null" to keep) + listOf(true, false).map { it.toString() to switchLabel(it) },
    ) { onChange(playback.copy(loop = it.toBooleanStrictOrNull())) }
    TextField(stringResource(intervalLabel), playback.interval?.secondsText().orEmpty(), MEDIUM) {
        onChange(playback.copy(interval = it.toDoubleOrNull()?.takeIf { seconds -> seconds > 0 }))
    }
    TextField(stringResource(Res.string.action_field_transition), playback.transitionMs?.toString().orEmpty(), MEDIUM) {
        onChange(playback.copy(transitionMs = it.filter(Char::isDigit).toIntOrNull()))
    }
    Picker(
        stringResource(Res.string.action_field_animation),
        playback.animation.orEmpty(),
        listOf("" to keep) + PLAYBACK_ANIMATIONS.map { (type, label) -> type.name to stringResource(label) },
    ) { onChange(playback.copy(animation = it.ifBlank { null })) }
}

/** What a Play step sets, as one line: `5 s · 500 ms · Fade · Loop on`. */
@Composable
internal fun playbackSummary(playback: Playback): String = listOfNotNull(
    playback.interval?.let { "${it.secondsText()} s" },
    playback.transitionMs?.let { "$it ms" },
    playback.animation?.let { name -> PLAYBACK_ANIMATIONS.firstOrNull { it.first.name == name }?.second }
        ?.let { stringResource(it) },
    playback.loop?.let { "${stringResource(Res.string.action_field_loop)} ${switchLabel(it).lowercase()}" },
).joinToString(" · ")

/** The animations the Pictures and Presentation tabs offer, with their own names for them. */
private val PLAYBACK_ANIMATIONS: List<Pair<AnimationType, StringResource>> = listOf(
    AnimationType.CROSSFADE to Res.string.animation_crossfade,
    AnimationType.FADE to Res.string.animation_fade,
    AnimationType.SLIDE_LEFT to Res.string.animation_slide_left,
    AnimationType.SLIDE_RIGHT to Res.string.animation_slide_right,
    AnimationType.NONE to Res.string.animation_none,
)
