package org.churchpresenter.slides.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.hosanna.composables.button.CircularButton
import org.churchpresenter.hosanna.composables.button.CircularButtonGroup
import org.churchpresenter.hosanna.composables.button.CircularToggleButton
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
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.sharedui.utils.pairLabel
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.animation_crossfade
import org.churchpresenter.strings.generated.resources.animation_fade
import org.churchpresenter.strings.generated.resources.animation_none
import org.churchpresenter.strings.generated.resources.animation_slide_left
import org.churchpresenter.strings.generated.resources.animation_slide_right
import org.churchpresenter.strings.generated.resources.animation_type
import org.churchpresenter.strings.generated.resources.loop_off
import org.churchpresenter.strings.generated.resources.loop_on
import org.churchpresenter.strings.generated.resources.next_image
import org.churchpresenter.strings.generated.resources.pause
import org.churchpresenter.strings.generated.resources.play
import org.churchpresenter.strings.generated.resources.presentation_arrow_key_hint
import org.churchpresenter.strings.generated.resources.presentation_builds_counter
import org.churchpresenter.strings.generated.resources.previous_image
import org.churchpresenter.strings.generated.resources.slide_counter
import org.churchpresenter.strings.generated.resources.slide_counter_with_hidden
import org.churchpresenter.strings.generated.resources.slide_interval_short
import org.churchpresenter.strings.generated.resources.slide_transition_short
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/* The Presentation tab's playback controls: transport, counter, loop, timings, animation and the key hint. */

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresentationTabScope.PresentationControlsBar(viewModel: PresentationViewModel) {
    // ── Playback controls bar ─────────────────────────────────────
    // Adaptive shortcut hint: inline at the end of the controls bar when it fits on one
    // line there, otherwise on its own full-width row below the bar — never ellipsized.
    // Built from the live bindings so a rebind is reflected here. Empty when the user has
    // unbound all three, which both render sites below treat as "draw no hint at all" —
    // a hint whose keys do nothing is worse than none.
    val slideLabel = shortcuts.pairLabel(ShortcutAction.PRESENTATION_PREVIOUS, ShortcutAction.PRESENTATION_NEXT)
    val playLabel = shortcuts.label(ShortcutAction.PRESENTATION_PLAY_PAUSE)
    val blankLabel = shortcuts.label(ShortcutAction.PRESENTATION_BLANK)
    val hintText = if (slideLabel.isEmpty() && playLabel.isEmpty() && blankLabel.isEmpty()) {
        ""
    } else {
        stringResource(Res.string.presentation_arrow_key_hint, slideLabel, playLabel, blankLabel)
    }
    val hintStyle = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.captionSmall.fontSize)
    val hintColor = AppTheme.colors.onSurface.copy(alpha = 0.38f)
    var hintOnOwnRow by remember { mutableStateOf(false) }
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
            transport = { PresentationTransport(viewModel) },
            counter = { PresentationSlideCounter(viewModel) },
        )
        PresentationLoopButton(viewModel)

        // Divider
        Box(modifier = Modifier.width(1.dp).height(22.dp).background(AppTheme.colors.outlineVariant))

        AutoScrollIntervalBox(viewModel)
        TransitionDurationBox(viewModel)
        PresentationAnimationDropdown(viewModel)

        // Measuring slot: takes the leftover width of the bar's last flow line and only
        // renders the hint here when the whole text fits it on a single line. The Box
        // stays in the flow either way, so the width measurement can't oscillate.
        // (Deliberately NOT BoxWithConstraints — FlowRow needs children's intrinsic
        // widths for line breaking, which SubcomposeLayout-based components can't give.)
        val textMeasurer = rememberTextMeasurer()
        var hintSlotWidthPx by remember { mutableStateOf(-1) }
        val fitsInline = remember(hintText, hintStyle, hintSlotWidthPx) {
            hintSlotWidthPx >= 0 && !textMeasurer.measure(
                text = hintText,
                style = hintStyle,
                softWrap = false,
                maxLines = 1,
                constraints = Constraints(maxWidth = hintSlotWidthPx),
            ).didOverflowWidth
        }
        LaunchedEffect(fitsInline, hintSlotWidthPx) {
            if (hintSlotWidthPx >= 0) hintOnOwnRow = !fitsInline
        }
        Box(modifier = Modifier.weight(1f).onSizeChanged { hintSlotWidthPx = it.width }) {
            if (fitsInline && hintText.isNotEmpty()) {
                Text(text = hintText, style = hintStyle, color = hintColor, maxLines = 1)
            }
        }
    }
    if (hintOnOwnRow && hintText.isNotEmpty()) {
        Text(
            text = hintText,
            style = hintStyle,
            color = hintColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
        )
    }
}

/** Back, Play/Pause and forward as one transport group, as on the Pictures tab. */
@Composable
private fun PresentationTabScope.PresentationTransport(viewModel: PresentationViewModel) {
    val playStr = stringResource(if (viewModel.isPlaying) Res.string.pause else Res.string.play)
    CircularButtonGroup {
        Tooltip(text = stringResource(Res.string.previous_image)) {
            CircularButton(
                icon = painterResource(IconRes.drawable.ic_skip_previous),
                contentDescription = stringResource(Res.string.previous_image),
                onClick = { goPrevious(viewModel) },
            )
        }
        Tooltip(text = playStr) {
            CircularButton(
                icon = painterResource(
                    if (viewModel.isPlaying) IconRes.drawable.ic_pause else IconRes.drawable.ic_play,
                ),
                contentDescription = playStr,
                onClick = { viewModel.togglePlayPause() },
                size = IconButtonSize.Large,
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Default,
                enabled = viewModel.slideFiles.isNotEmpty(),
            )
        }
        Tooltip(text = stringResource(Res.string.next_image)) {
            CircularButton(
                icon = painterResource(IconRes.drawable.ic_skip_next),
                contentDescription = stringResource(Res.string.next_image),
                onClick = { goNext(viewModel) },
            )
        }
    }
}

@Composable
private fun PresentationTabScope.PresentationSlideCounter(viewModel: PresentationViewModel) {
    if (viewModel.slideFiles.isEmpty()) return
    val hiddenCount = viewModel.hiddenSlides.count { it in viewModel.slideFiles.indices }
    // Build progress of the live animated slide, only when it has builds.
    val liveFrame = presenterManager?.presentationFrame?.value
    val builds = liveFrame?.takeIf { it.stepCount > 0 && it.slideIndex == viewModel.selectedSlideIndex }
    // The build count sits under the slide count, its line always kept: coming and going with the
    // slide, it would otherwise change the bar's width and make the whole row jump or wrap.
    Column(modifier = Modifier.widthIn(min = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (hiddenCount == 0) {
                stringResource(Res.string.slide_counter, viewModel.selectedSlideIndex + 1, viewModel.slideFiles.size)
            } else {
                stringResource(
                    Res.string.slide_counter_with_hidden,
                    viewModel.selectedSlideIndex + 1,
                    viewModel.slideFiles.size,
                    hiddenCount,
                )
            },
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.55f),
            maxLines = 1,
        )
        Text(
            text = builds?.let {
                stringResource(Res.string.presentation_builds_counter, it.completedSteps, it.stepCount)
            }.orEmpty(),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.primary.copy(alpha = 0.8f),
            maxLines = 1,
        )
    }
}

@Composable
private fun PresentationTabScope.PresentationLoopButton(viewModel: PresentationViewModel) {
    val loopStr = stringResource(if (viewModel.isLooping) Res.string.loop_on else Res.string.loop_off)
    Tooltip(text = loopStr) {
        CircularToggleButton(
            icon = painterResource(IconRes.drawable.ic_refresh),
            contentDescription = loopStr,
            checked = viewModel.isLooping,
            onCheckedChange = {
                viewModel.isLooping = !viewModel.isLooping
                onSettingsChange { s ->
                    s.copy(
                        presentationSettings = s.presentationSettings.copy(isLooping = viewModel.isLooping),
                    )
                }
            },
            size = IconButtonSize.Small,
        )
    }
}

/** The auto-scroll interval, typed or stepped in seconds. */
@Composable
private fun PresentationTabScope.AutoScrollIntervalBox(viewModel: PresentationViewModel) {
    val label = stringResource(Res.string.slide_interval_short)
    NumberField(
        // The view model's value, which every step updates at once; the stored settings follow later.
        value = viewModel.autoScrollInterval.toInt().toDouble(),
        onValueChange = { v ->
            viewModel.autoScrollInterval = v.toFloat()
            onSettingsChange { s ->
                s.copy(presentationSettings = s.presentationSettings.copy(autoScrollInterval = v.toFloat()))
            }
        },
        label = label,
        range = NumberRange(1.0, PRESENTATION_MAX_AUTO_SCROLL_SECONDS.toDouble()),
        actions = stepActions(label),
        modifier = Modifier.width(PRESENTATION_SETTING_BOX_WIDTH),
    )
}

/** The transition duration, typed or stepped in milliseconds. */
@Composable
private fun PresentationTabScope.TransitionDurationBox(viewModel: PresentationViewModel) {
    val label = stringResource(Res.string.slide_transition_short)
    NumberField(
        value = viewModel.transitionDuration.toInt().toDouble(),
        onValueChange = { v ->
            viewModel.transitionDuration = v.toFloat()
            onSettingsChange { s ->
                s.copy(presentationSettings = s.presentationSettings.copy(transitionDuration = v.toFloat()))
            }
        },
        label = label,
        range = NumberRange(
            PRESENTATION_MIN_TRANSITION_MS.toDouble(),
            PRESENTATION_MAX_TRANSITION_MS.toDouble(),
            step = TRANSITION_STEP_MS.toDouble(),
        ),
        actions = stepActions(label),
        modifier = Modifier.width(PRESENTATION_SETTING_BOX_WIDTH),
    )
}

private val PRESENTATION_SETTING_BOX_WIDTH = 150.dp

@Composable
private fun PresentationTabScope.PresentationAnimationDropdown(viewModel: PresentationViewModel) {
    val crossfadeText = stringResource(Res.string.animation_crossfade)
    val fadeText = stringResource(Res.string.animation_fade)
    val slideLeftText = stringResource(Res.string.animation_slide_left)
    val slideRightText = stringResource(Res.string.animation_slide_right)
    val noneText = stringResource(Res.string.animation_none)
    val currentAnimationLabel = when (appSettings.presentationSettings.animationType) {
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
                s.copy(
                    presentationSettings = s.presentationSettings.copy(
                        animationType = when (selected) {
                            fadeText -> Constants.ANIMATION_FADE
                            slideLeftText -> Constants.ANIMATION_SLIDE_LEFT
                            slideRightText -> Constants.ANIMATION_SLIDE_RIGHT
                            noneText -> Constants.ANIMATION_NONE
                            else -> Constants.ANIMATION_CROSSFADE
                        },
                    ),
                )
            }
        },
        modifier = Modifier.width(150.dp),
        label = stringResource(Res.string.animation_type),
    )
}
