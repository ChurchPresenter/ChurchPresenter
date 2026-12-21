@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.churchpresenter.slides.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.hosanna.composables.button.CircularButton
import org.churchpresenter.hosanna.composables.button.CircularButtonGroup
import org.churchpresenter.hosanna.composables.button.CircularToggleButton
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_pause
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.icons.generated.resources.ic_refresh
import org.churchpresenter.icons.generated.resources.ic_skip_next
import org.churchpresenter.icons.generated.resources.ic_skip_previous
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputScaleMode
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.utils.ScaleButtonContent
import org.churchpresenter.sharedui.utils.icon
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.sharedui.utils.scaleButtonLabel
import org.churchpresenter.sharedui.utils.sharedScaleMode
import org.churchpresenter.sharedui.utils.withPictureScaleEverywhere
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.animation_crossfade
import org.churchpresenter.strings.generated.resources.animation_fade
import org.churchpresenter.strings.generated.resources.animation_none
import org.churchpresenter.strings.generated.resources.animation_slide_left
import org.churchpresenter.strings.generated.resources.animation_slide_right
import org.churchpresenter.strings.generated.resources.animation_type
import org.churchpresenter.strings.generated.resources.image_counter
import org.churchpresenter.strings.generated.resources.image_counter_with_hidden
import org.churchpresenter.strings.generated.resources.loop_off
import org.churchpresenter.strings.generated.resources.loop_on
import org.churchpresenter.strings.generated.resources.next_image
import org.churchpresenter.strings.generated.resources.pause
import org.churchpresenter.strings.generated.resources.pictures_audio_pause_both
import org.churchpresenter.strings.generated.resources.pictures_audio_play_both
import org.churchpresenter.strings.generated.resources.pictures_loop_pictures_off
import org.churchpresenter.strings.generated.resources.pictures_loop_pictures_on
import org.churchpresenter.strings.generated.resources.play
import org.churchpresenter.strings.generated.resources.previous_image
import org.churchpresenter.strings.generated.resources.slide_interval_short
import org.churchpresenter.strings.generated.resources.slide_transition_short
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** Transport, the counter, loop, scale, and the interval, transition and animation settings. */
@Composable
internal fun PicturesTabScope.PicturesControlsBar(viewModel: PicturesViewModel) {
    // ── Playback controls bar ─────────────────────────────────────
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            // The bottom keeps the room the counter hangs into under the transport.
            .padding(start = 16.dp, end = 16.dp, top = 5.dp, bottom = 5.dp + counterBand()),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp + counterBand()),
    ) {
        // The counter sits under the transport, so the settings keep to the same row.
        TransportWithCounter(
            transport = { PicturesTransport(viewModel) },
            counter = { PicturesImageCounter(viewModel) },
        )

        PicturesLoopButton(viewModel)

        PicturesScaleButton()

        PicturesAddAudioButton(viewModel)

        // Divider
        Box(modifier = Modifier.width(1.dp).height(30.dp).background(AppTheme.colors.outlineVariant))

        // Settings display boxes
        if (appSettings != null) {
            if (viewModel.soundtrack?.fitToAudio == true && viewModel.audioAvailable) {
                PicturesAutoIntervalField(viewModel)
            } else {
                PicturesIntervalSetting(viewModel)
            }

            PicturesTransitionSetting(viewModel)

            PicturesAnimationDropdown(viewModel, appSettings)

            PicturesTimingDropdown(viewModel)
        }
    }
}

/** Back, Play/Pause and forward as one transport group, Play the biggest. */
@Composable
private fun PicturesTabScope.PicturesTransport(viewModel: PicturesViewModel) {
    CircularButtonGroup {
        Tooltip(text = stringResource(Res.string.previous_image)) {
            CircularButton(
                icon = painterResource(IconRes.drawable.ic_skip_previous),
                contentDescription = stringResource(Res.string.previous_image),
                onClick = { viewModel.previousImage(onInstanceLinkSendPreviousPicture) },
                enabled = viewModel.images.isNotEmpty() || onInstanceLinkSendPreviousPicture != null,
            )
        }
        PicturesPlayKey(viewModel)
        Tooltip(text = stringResource(Res.string.next_image)) {
            CircularButton(
                icon = painterResource(IconRes.drawable.ic_skip_next),
                contentDescription = stringResource(Res.string.next_image),
                onClick = { viewModel.nextImage(onInstanceLinkSendNextPicture) },
                enabled = viewModel.images.isNotEmpty() || onInstanceLinkSendNextPicture != null,
            )
        }
    }
}

/** The biggest key, Play/Pause. */
@Composable
private fun PicturesTabScope.PicturesPlayKey(viewModel: PicturesViewModel) {
    // With audio the big key drives both, and says so.
    val withAudio = viewModel.soundtrack != null && viewModel.audioAvailable
    val label = stringResource(
        when {
            withAudio && viewModel.isPlaying -> Res.string.pictures_audio_pause_both
            withAudio -> Res.string.pictures_audio_play_both
            viewModel.isPlaying -> Res.string.pause
            else -> Res.string.play
        },
    )
    Tooltip(text = label) {
        CircularButton(
            icon = painterResource(if (viewModel.isPlaying) IconRes.drawable.ic_pause else IconRes.drawable.ic_play),
            // Written out in the call, not as `label`: the helper's catalog reads a tagged
            // control's names from the call's own arguments.
            // Plain Pause first: the catalog names the control by the first key written.
            contentDescription = stringResource(
                when {
                    !withAudio && viewModel.isPlaying -> Res.string.pause
                    !withAudio -> Res.string.play
                    viewModel.isPlaying -> Res.string.pictures_audio_pause_both
                    else -> Res.string.pictures_audio_play_both
                },
            ),
            onClick = { viewModel.togglePlayPause() },
            modifier = Modifier.guideTarget(GuideTargets.PICTURES_PLAY),
            size = IconButtonSize.Large,
            hierarchy = ButtonHierarchy.Primary,
            intent = ButtonIntent.Default,
            enabled = viewModel.images.isNotEmpty(),
        )
    }
}

@Composable
private fun PicturesTabScope.PicturesImageCounter(viewModel: PicturesViewModel) {
    if (viewModel.images.isNotEmpty()) {
        val hiddenCount = viewModel.imagesSnapshot().count { viewModel.isHidden(it) }
        Text(
            text = if (hiddenCount == 0) {
                stringResource(
                    Res.string.image_counter,
                    viewModel.selectedImageIndex + 1,
                    viewModel.images.size,
                )
            } else {
                stringResource(
                    Res.string.image_counter_with_hidden,
                    viewModel.selectedImageIndex + 1,
                    viewModel.images.size,
                    hiddenCount,
                )
            },
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.widthIn(min = 60.dp),
        )
    }
}

@Composable
private fun PicturesTabScope.PicturesLoopButton(
    viewModel: PicturesViewModel,
) {
    // With audio there are two loops, so this one says it is the pictures'.
    val withAudio = viewModel.soundtrack != null && viewModel.audioAvailable
    val loopLabel = stringResource(
        when {
            withAudio && viewModel.isLooping -> Res.string.pictures_loop_pictures_on
            withAudio -> Res.string.pictures_loop_pictures_off
            viewModel.isLooping -> Res.string.loop_on
            else -> Res.string.loop_off
        },
    )
    Tooltip(text = loopLabel) {
        CircularToggleButton(
            icon = painterResource(IconRes.drawable.ic_refresh),
            // Same text the tooltip shows: Tooltip is a hover popup and contributes no
            // semantics, so without this the button has no name at all.
            contentDescription = loopLabel,
            checked = viewModel.isLooping,
            modifier = Modifier.size(PICTURES_LOOP_KEY_SIZE),
            size = IconButtonSize.Small,
            onCheckedChange = {
                viewModel.isLooping = !viewModel.isLooping
                onSettingsChange { s ->
                    s.copy(
                        pictureSettings = s.pictureSettings.copy(isLooping = viewModel.isLooping),
                    )
                }
            },
        )
    }
}

/**
 * Each click moves Fit → Fill → Stretch on every profile at once -- the scaling is per profile, and
 * this is the shortcut over all of them. Lit whenever it is not Fit, or while the profiles disagree,
 * which it says rather than naming one of them.
 */
@Composable
private fun PicturesTabScope.PicturesScaleButton() {
    val shared = appSettings?.let { s ->
        sharedScaleMode(s.projectionSettings.outputProfiles) { it.pictureScaleMode }
    }
    val scaleMode = shared ?: OutputScaleMode.FIT
    val scaleLabel = scaleButtonLabel(shared, scaleMode, ScaleButtonContent.PICTURES)
    Tooltip(text = scaleLabel) {
        IconButton(
            icon = scaleMode.icon,
            contentDescription = scaleLabel,
            onClick = {
                val next = if (shared == null) scaleMode else scaleMode.next()
                onSettingsChange { s -> s.withPictureScaleEverywhere(next) }
            },
            hierarchy = ButtonHierarchy.Secondary,
        )
    }
}

/** The auto-scroll interval, typed or stepped in seconds. */
@Composable
private fun PicturesTabScope.PicturesIntervalSetting(viewModel: PicturesViewModel) {
    val label = stringResource(Res.string.slide_interval_short)
    NumberField(
        // The view model's value, which every step updates at once; the stored settings follow later.
        value = viewModel.autoScrollInterval.toInt().toDouble(),
        onValueChange = { v ->
            viewModel.autoScrollInterval = v.toFloat()
            onSettingsChange { s -> s.copy(pictureSettings = s.pictureSettings.copy(autoScrollInterval = v.toFloat())) }
        },
        label = label,
        range = NumberRange(1.0, PICTURES_MAX_AUTO_SCROLL_SECONDS.toDouble()),
        actions = stepActions(label),
        modifier = Modifier.width(PICTURES_SETTING_BOX_WIDTH),
    )
}

/** The transition duration, typed or stepped in milliseconds. */
@Composable
private fun PicturesTabScope.PicturesTransitionSetting(viewModel: PicturesViewModel) {
    val label = stringResource(Res.string.slide_transition_short)
    NumberField(
        value = viewModel.transitionDuration.toInt().toDouble(),
        onValueChange = { v ->
            viewModel.transitionDuration = v.toFloat()
            onSettingsChange { s -> s.copy(pictureSettings = s.pictureSettings.copy(transitionDuration = v.toFloat())) }
        },
        label = label,
        range = NumberRange(
            PICTURES_MIN_TRANSITION_MS.toDouble(),
            PICTURES_MAX_TRANSITION_MS.toDouble(),
            step = TRANSITION_STEP_MS.toDouble(),
        ),
        actions = stepActions(label),
        modifier = Modifier.width(PICTURES_SETTING_BOX_WIDTH),
    )
}

@Composable
private fun PicturesTabScope.PicturesAnimationDropdown(viewModel: PicturesViewModel, appSettings: AppSettings) {
    val crossfadeText = stringResource(Res.string.animation_crossfade)
    val fadeText = stringResource(Res.string.animation_fade)
    val slideLeftText = stringResource(Res.string.animation_slide_left)
    val slideRightText = stringResource(Res.string.animation_slide_right)
    val noneText = stringResource(Res.string.animation_none)
    val currentAnimationLabel = when (appSettings.pictureSettings.animationType) {
        Constants.ANIMATION_FADE -> fadeText
        Constants.ANIMATION_SLIDE_LEFT -> slideLeftText
        Constants.ANIMATION_SLIDE_RIGHT -> slideRightText
        Constants.ANIMATION_NONE -> noneText
        else -> crossfadeText
    }
    Dropdown(
        entries = listOf(crossfadeText, fadeText, slideLeftText, slideRightText, noneText).map {
            MenuEntry.Item(key = it, label = it)
        },
        selectedKey = currentAnimationLabel,
        onSelect = { selected ->
            viewModel.animationType = when (selected) {
                fadeText -> AnimationType.FADE
                slideLeftText -> AnimationType.SLIDE_LEFT
                slideRightText -> AnimationType.SLIDE_RIGHT
                noneText -> AnimationType.NONE
                else -> AnimationType.CROSSFADE
            }
            onSettingsChange { s ->
                val newType = when (selected) {
                    fadeText -> Constants.ANIMATION_FADE
                    slideLeftText -> Constants.ANIMATION_SLIDE_LEFT
                    slideRightText -> Constants.ANIMATION_SLIDE_RIGHT
                    noneText -> Constants.ANIMATION_NONE
                    else -> Constants.ANIMATION_CROSSFADE
                }
                s.copy(pictureSettings = s.pictureSettings.copy(animationType = newType))
            }
        },
        modifier = Modifier.width(150.dp),
        label = stringResource(Res.string.animation_type),
    )
}
