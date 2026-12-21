package org.churchpresenter.announcements

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.TopStart
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.PositionPicker
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.model.ScreenPosition
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.HexColorField
import org.churchpresenter.sharedui.composables.NumberSettingsTextField
import org.churchpresenter.sharedui.composables.OutlinedText
import org.churchpresenter.sharedui.composables.SlideAcross
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.rememberTextBackdropPainter
import org.churchpresenter.sharedui.utils.ANNOUNCEMENT_FADE_MS
import org.churchpresenter.sharedui.utils.PreviewOutput
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.sharedui.utils.announcementSecondsAt
import org.churchpresenter.sharedui.utils.announcementSecondsMs
import org.churchpresenter.sharedui.utils.announcementSliderPosition
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.announcement_animation
import org.churchpresenter.strings.generated.resources.announcement_animation_speed
import org.churchpresenter.strings.generated.resources.announcement_loop_count
import org.churchpresenter.strings.generated.resources.announcement_loop_tooltip
import org.churchpresenter.strings.generated.resources.announcement_show_for
import org.churchpresenter.strings.generated.resources.announcement_show_for_tooltip
import org.churchpresenter.strings.generated.resources.canvas_text_bg_color
import org.churchpresenter.strings.generated.resources.position_on_screen
import org.churchpresenter.strings.generated.resources.preview
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.stringResource

/*
 * The Announcements tab's right column: the preview of what goes on screen, and where it sits,
 * what it sits on and how it moves.
 */

@Composable
internal fun AnnouncementsTabScope.AnnouncementsRightColumn(viewModel: AnnouncementsViewModel, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxHeight().padding(top = spacing04),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        // The preview card: which output it stands for, and what that output would show.
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().bibleListCard().padding(spacing16),
            verticalArrangement = Arrangement.spacedBy(spacing08),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Announcements can be routed to several differently-shaped outputs at once, so the
            // operator says which; the picker draws nothing until there is more than one.
            screens.picker()
            AnnouncementsPreview(viewModel, screens.preview, Modifier.weight(1f).fillMaxWidth())
        }
        // The controls card: where the announcement sits, what it sits on and how it moves.
        // Shared by the text and the timer, so it lives here rather than in either of theirs.
        Column(
            modifier = Modifier.fillMaxWidth().bibleListCard().padding(spacing16),
            verticalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            AnnouncementsPositionCard(viewModel)
            AnnouncementsBackgroundCard(viewModel)
            AnnouncementsAnimationCard(viewModel)
        }
    }
}

@Composable
private fun AnnouncementsTabScope.AnnouncementsPreview(
    viewModel: AnnouncementsViewModel,
    previewOutput: PreviewOutput,
    modifier: Modifier,
) {
    var previewWidthPx by remember { mutableStateOf(0) }
    var previewHeightPx by remember { mutableStateOf(0) }
    // Both the frame and the type inside it are measured against the SAME output.
    // They used to read two different things -- the box took the first non-primary
    // monitor's ratio while the scale divided by that monitor's width -- so on any
    // rig where announcements go somewhere else the preview was wrong twice over.
    val scaleFactor = if (previewWidthPx > 0) {
        (previewWidthPx / density.density) / previewOutput.size.width.toFloat()
    } else {
        0.1f
    }
    val scaledFontSize = (viewModel.fontSize * scaleFactor).coerceAtLeast(4f).sp
    val scaledPadH = (32 * scaleFactor).coerceAtLeast(1f).dp
    val scaledPadV = (16 * scaleFactor).coerceAtLeast(1f).dp
    val previewFontFamily = remember(viewModel.fontType) {
        Utils.systemFontFamilyOrDefault(viewModel.fontType)
    }
    val previewTextStyle = TextStyle(
        fontFamily = previewFontFamily,
        fontWeight = if (viewModel.bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (viewModel.italic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (viewModel.underline) TextDecoration.Underline else TextDecoration.None,
    )
    // The preview fits the output's shape into whatever height the controls below leave, so a
    // portrait output fills the height instead of running off the bottom.
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(previewOutput.size.aspectRatio, matchHeightConstraintsFirst = true)
                .testTag(ANNOUNCEMENTS_PREVIEW_TAG)
                .clip(AppTheme.shapes.tag)
                .background(AppTheme.colors.projector)
                .border(
                    BorderStroke(1.dp, AppTheme.colors.outline.copy(alpha = 0.5f)),
                    AppTheme.shapes.tag,
                )
                .onSizeChanged { size ->
                    previewWidthPx = size.width
                    previewHeightPx = size.height
                },
        ) {
            run {
                val look = AnnouncementPreviewLook(
                    text = viewModel.previewText,
                    textStyle = previewTextStyle,
                    fontSize = scaledFontSize,
                    pad = DpSize(scaledPadH, scaledPadV),
                    scaleFactor = scaleFactor,
                    textAlign = viewModel.previewTextAlign,
                )
                if (viewModel.isDirectional) {
                    DirectionalPreview(viewModel, look, viewModel.isHorizontal, viewModel.slideAlignment)
                } else {
                    StaticPreview(viewModel, look, viewModel.isShowingLiveTimerValue)
                }
            }
        } // end preview Box
    } // end preview area
}

/** How the preview's text is drawn, at the preview's own scale. */
internal class AnnouncementPreviewLook(
    val text: String,
    val textStyle: TextStyle,
    val fontSize: TextUnit,
    val pad: DpSize,
    val scaleFactor: Float,
    val textAlign: TextAlign,
)

/** The text sliding across the preview, repeating, as the configured animation moves it on screen. */
@Composable
private fun AnnouncementsTabScope.DirectionalPreview(
    viewModel: AnnouncementsViewModel,
    look: AnnouncementPreviewLook,
    isHorizontal: Boolean,
    slideAlignment: Alignment,
) {
    val previewText = look.text
    val previewTextStyle = look.textStyle
    val scaledFontSize = look.fontSize
    val scaledPadH = look.pad.width
    val scaledPadV = look.pad.height
    val scaleFactor = look.scaleFactor
    val previewTextAlign = look.textAlign
    val textComposable: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .then(if (isHorizontal) Modifier.wrapContentWidth(unbounded = true) else Modifier)
                .wrapContentHeight()
                .background(
                    previewTextBackground(viewModel.backgroundColor),
                    AppTheme.shapes.mark,
                )
                .padding(horizontal = scaledPadH, vertical = scaledPadV),
            contentAlignment = Alignment.Center,
        ) {
            // The preview draws the presenter's text at `scaleFactor` of
            // its output size, so the backdrop is drawn at that factor
            // too — otherwise an outline configured against a 1080p
            // screen is painted full size around thumbnail type.
            val previewBackdrop =
                rememberTextBackdropPainter(viewModel.backdrop, scaleFactor)
            OutlinedText(
                text = AnnotatedString(previewText.ifBlank { stringResource(Res.string.preview) }),
                outline = viewModel.outline,
                scaleFactor = scaleFactor,
                style = previewTextStyle,
                fontSize = scaledFontSize,
                color = Utils.parseHexColor(viewModel.textColor),
                textAlign = previewTextAlign,
                softWrap = !isHorizontal,
                fillWidth = false,
                modifier = previewBackdrop.modifier,
                onTextLayout = previewBackdrop::onTextLayout,
            )
        }
    }
    // The output's own slide over the preview's size, so the preview moves at the output's speed.
    SlideAcross(
        crossingMs = announcementSecondsMs(viewModel.durationMs),
        horizontal = isHorizontal,
        movesPositive = viewModel.movesPositive,
        alignment = slideAlignment,
        modifier = Modifier.clipToBounds(),
    ) { textComposable() }
}

/** The text in its place on the preview, faded in and out where the animation fades. */
@Composable
private fun AnnouncementsTabScope.StaticPreview(
    viewModel: AnnouncementsViewModel,
    look: AnnouncementPreviewLook,
    isShowingLiveTimerValue: Boolean,
) {
    val previewText = look.text
    val previewTextStyle = look.textStyle
    val scaledFontSize = look.fontSize
    val scaledPadH = look.pad.width
    val scaledPadV = look.pad.height
    val scaleFactor = look.scaleFactor
    val previewTextAlign = look.textAlign
    val previewAlignment = when (viewModel.position) {
        Constants.TOP_LEFT -> Alignment.TopStart
        Constants.TOP_CENTER -> Alignment.TopCenter
        Constants.TOP_RIGHT -> Alignment.TopEnd
        Constants.CENTER_LEFT -> Alignment.CenterStart
        Constants.CENTER -> Alignment.Center
        Constants.CENTER_RIGHT -> Alignment.CenterEnd
        Constants.BOTTOM_LEFT -> Alignment.BottomStart
        Constants.BOTTOM_CENTER -> Alignment.BottomCenter
        Constants.BOTTOM_RIGHT -> Alignment.BottomEnd
        else -> Alignment.Center
    }
    val previewDuration = ANNOUNCEMENT_FADE_MS
    val previewKey = Triple(previewText, viewModel.animationType, viewModel.position)
    AnimatedContent(
        targetState = previewKey,
        transitionSpec = {
            if (!isShowingLiveTimerValue && viewModel.animationType == Constants.ANIMATION_FADE) {
                fadeIn(tween(previewDuration)) togetherWith
                    fadeOut(tween(previewDuration))
            } else {
                EnterTransition.None togetherWith ExitTransition.None
            }
        },
        modifier = Modifier.fillMaxSize(),
        label = "AnnouncementPreview",
    ) { (text, _, _) ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = previewAlignment,
        ) {
            Box(
                modifier = Modifier
                    .wrapContentHeight()
                    .background(
                        previewTextBackground(viewModel.backgroundColor),
                        AppTheme.shapes.mark,
                    )
                    .padding(horizontal = scaledPadH, vertical = scaledPadV),
                contentAlignment = Alignment.Center,
            ) {
                val previewBackdrop =
                    rememberTextBackdropPainter(viewModel.backdrop, scaleFactor)
                OutlinedText(
                    text = AnnotatedString(text.ifBlank { stringResource(Res.string.preview) }),
                    outline = viewModel.outline,
                    scaleFactor = scaleFactor,
                    style = previewTextStyle,
                    fontSize = scaledFontSize,
                    color = Utils.parseHexColor(viewModel.textColor),
                    textAlign = previewTextAlign,
                    fillWidth = false,
                    modifier = previewBackdrop.modifier,
                    onTextLayout = previewBackdrop::onTextLayout,
                )
            }
        }
    }
}

@Composable
private fun AnnouncementsTabScope.AnnouncementsPositionCard(viewModel: AnnouncementsViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        // Position on screen; the kit's nine spots are in the same order as [positions].
        val index = positions.indexOfFirst { it.first == viewModel.position }.coerceAtLeast(0)
        PositionPicker(
            position = ScreenPosition.entries[index],
            onPositionChange = { picked ->
                viewModel.position = positions[picked.ordinal].first
                viewModel.saveToSettings(onSettingsChange)
            },
            label = stringResource(Res.string.position_on_screen),
            positionName = { positions[it.ordinal].second },
        )
    }
}

@Composable
private fun AnnouncementsTabScope.AnnouncementsBackgroundCard(viewModel: AnnouncementsViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        // Background color; at no opacity the text sits on nothing.
        HexColorField(
            label = stringResource(Res.string.canvas_text_bg_color),
            color = viewModel.backgroundColor,
            onColorChange = {
                viewModel.backgroundColor = it
                viewModel.saveToSettings(onSettingsChange)
            },
            modifier = Modifier.fillMaxWidth(),
            allowOpacity = true,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnnouncementsTabScope.AnnouncementsAnimationCard(viewModel: AnnouncementsViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        // Animation and loop count, with the speed slider under them
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            // Wraps the loop count under the animation when the card is too narrow
            // for both, rather than squeezing it until its label is cut off.
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing04),
                verticalArrangement = Arrangement.spacedBy(spacing08),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Dropdown(
                    entries = animItems.map { MenuEntry.Item(key = it, label = it) },
                    selectedKey = viewModel.selectedAnim,
                    onSelect = { sel ->
                        val key = when (sel) {
                            slideFromLeftText -> Constants.ANIMATION_SLIDE_FROM_LEFT
                            slideFromRightText -> Constants.ANIMATION_SLIDE_FROM_RIGHT
                            slideFromTopText -> Constants.ANIMATION_SLIDE_FROM_TOP
                            slideFromBottomText -> Constants.ANIMATION_SLIDE_FROM_BOTTOM
                            fadeText -> Constants.ANIMATION_FADE
                            else -> Constants.ANIMATION_NONE
                        }
                        viewModel.animationType = key
                        viewModel.saveToSettings(onSettingsChange)
                    },
                    modifier = Modifier.width(150.dp),
                    label = stringResource(Res.string.announcement_animation),
                )
                HintedNumberField(
                    label = stringResource(Res.string.announcement_loop_count),
                    hint = stringResource(Res.string.announcement_loop_tooltip),
                    value = viewModel.loopCount,
                    range = 0..99,
                    tag = ANNOUNCEMENT_LOOP_COUNT_TAG,
                ) { v ->
                    viewModel.loopCount = v
                    viewModel.saveToSettings(onSettingsChange)
                }
                HintedNumberField(
                    label = stringResource(Res.string.announcement_show_for),
                    hint = stringResource(Res.string.announcement_show_for_tooltip),
                    value = viewModel.showForSeconds,
                    range = 0..ANNOUNCEMENT_MAX_SHOW_FOR_SECONDS,
                    tag = ANNOUNCEMENT_SHOW_FOR_TAG,
                ) { v ->
                    viewModel.showForSeconds = v
                    viewModel.saveToSettings(onSettingsChange)
                }
            } // end inner Row (animation, loop count, show for)
            val speedLabel = stringResource(Res.string.announcement_animation_speed)
            SectionLabel(speedLabel)
            // Seconds across the screen (or up, for a still or fading one): longer, and slower, to
            // the right, spaced so each bit of travel changes the speed by about the same amount.
            val seconds = announcementSecondsMs(viewModel.durationMs)
            Slider(
                value = announcementSliderPosition(seconds).toDouble(),
                onValueChange = { v ->
                    val picked = announcementSecondsAt(v.toFloat())
                    if (picked != viewModel.animationDuration) {
                        viewModel.animationDuration = picked
                        viewModel.saveToSettings(onSettingsChange)
                    }
                },
                contentDescription = speedLabel,
                range = ANNOUNCEMENT_SPEED_RANGE,
                valueText = "${"%.1f".format(seconds / ANNOUNCEMENT_MILLIS_PER_SECOND_F)}s",
                modifier = Modifier.fillMaxWidth().testTag(ANNOUNCEMENT_SPEED_TAG),
            )
        }
    }
}

/** The Speed slider's travel, 0 to 1, fine enough that every speed it maps to can be reached. */
private val ANNOUNCEMENT_SPEED_RANGE = NumberRange(0.0, 1.0, step = 0.001, decimals = 3)

/** The Speed slider. */
const val ANNOUNCEMENT_SPEED_TAG = "announcement_speed"

/** The Loop Count field. */
const val ANNOUNCEMENT_LOOP_COUNT_TAG = "announcement_loop_count"

/** The Show For field. */
const val ANNOUNCEMENT_SHOW_FOR_TAG = "announcement_show_for"

/** The longest an announcement can be set to stay up: a day, in seconds. */
private const val ANNOUNCEMENT_MAX_SHOW_FOR_SECONDS = 86_400

/** A number field with its meaning in a tooltip under it -- what "0" means, say. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HintedNumberField(
    label: String,
    hint: String,
    value: Int,
    range: IntRange,
    tag: String,
    onValueChange: (Int) -> Unit,
) {
    Tooltip(text = hint) {
        NumberSettingsTextField(
            modifier = Modifier.widthIn(min = 60.dp).width(IntrinsicSize.Max).testTag(tag),
            label = label,
            initialText = value,
            range = range,
            onValueChange = onValueChange,
        )
    }
}
