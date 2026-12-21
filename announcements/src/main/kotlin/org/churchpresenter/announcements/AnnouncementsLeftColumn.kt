package org.churchpresenter.announcements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.TextAlignmentButtons
import org.churchpresenter.hosanna.composables.button.TextStyleToggles
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.TextAlignment
import org.churchpresenter.hosanna.composables.model.TextStyleToggle
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.DragHandle
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.composables.HexColorField
import org.churchpresenter.sharedui.composables.NumberSettingsTextField
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.tabMovesFocus
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.align_center
import org.churchpresenter.strings.generated.resources.align_left
import org.churchpresenter.strings.generated.resources.align_right
import org.churchpresenter.strings.generated.resources.announcement_text_hint
import org.churchpresenter.strings.generated.resources.color
import org.churchpresenter.strings.generated.resources.font_size
import org.churchpresenter.strings.generated.resources.font_type
import org.churchpresenter.strings.generated.resources.shadow_opacity
import org.churchpresenter.strings.generated.resources.shadow_size
import org.churchpresenter.strings.generated.resources.text_color
import org.churchpresenter.strings.generated.resources.tooltip_add_to_schedule
import org.churchpresenter.strings.generated.resources.tooltip_bold
import org.churchpresenter.strings.generated.resources.tooltip_go_live
import org.churchpresenter.strings.generated.resources.tooltip_hide_from_stage_monitor
import org.churchpresenter.strings.generated.resources.tooltip_italic
import org.churchpresenter.strings.generated.resources.tooltip_send_to_stage_monitor
import org.churchpresenter.strings.generated.resources.tooltip_shadow
import org.churchpresenter.strings.generated.resources.tooltip_underline
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/*
 * The Announcements tab's left column: the text card, with its actions, input and formatting, and
 * the timer card under it.
 */

@Composable
internal fun AnnouncementsTabScope.AnnouncementsLeftColumn(viewModel: AnnouncementsViewModel) {
    Column(modifier = Modifier.width(with(density) { shownLeftPanelPx.toDp() }).fillMaxHeight()) {
        AnnouncementsTextCard(viewModel)
        // Drag down to give the text box more lines; the settings card below keeps at least
        // ANNOUNCEMENT_MIN_SETTINGS_HEIGHT so the timer stays reachable.
        DragHandle(
            onDragEnd = { saveTextHeight() },
            orientation = Orientation.Vertical,
            modifier = Modifier.testTag(ANNOUNCEMENTS_TEXT_DIVIDER_TAG),
        ) { delta ->
            val start = if (shownTextHeightPx > 0f) shownTextHeightPx else naturalTextHeightPx.toFloat()
            val min = with(density) { ANNOUNCEMENT_MIN_TEXT_HEIGHT.toPx() }
            textHeightPx = (start + delta).coerceIn(min, maxTextHeightPx)
        }
        AnnouncementsSettingsCard(viewModel, Modifier.fillMaxWidth().weight(1f))
    }
}

/**
 * The left column's width as drawn: the width the operator dragged it to, held back so the right
 * column keeps [ANNOUNCEMENT_RIGHT_COLUMN_MIN] in a narrow tab (a small window, with the schedule and
 * preview panels open) rather than being squeezed until its fields collapse; below the room both
 * columns need, the right one gives. The saved width is not
 * changed, so the column opens at it again once there is room.
 */
private val AnnouncementsTabScope.shownLeftPanelPx: Float
    get() {
        if (twoColWidthPx <= 0) return leftPanelPx
        val room = twoColWidthPx - with(density) { ANNOUNCEMENT_RIGHT_COLUMN_MIN.toPx() }
        return leftPanelPx.coerceAtMost(room.coerceAtLeast(with(density) { ANNOUNCEMENT_LEFT_COLUMN_MIN.toPx() }))
    }

/** The least width the right column (preview, position, animation) keeps beside the left one. */
internal val ANNOUNCEMENT_RIGHT_COLUMN_MIN = 260.dp

/** The least width the left column (text and timer) is held back to. */
internal val ANNOUNCEMENT_LEFT_COLUMN_MIN = 240.dp

@Composable
private fun AnnouncementsTabScope.AnnouncementsTextCard(viewModel: AnnouncementsViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing04)
            .bibleListCard()
            .onSizeChanged { textCardHeightPx = it.height },
    ) {
        AnnouncementsTextActions(viewModel)
        AnnouncementsTextInput(viewModel)
        AnnouncementsFormattingBar(viewModel)
        AnimatedVisibility(visible = viewModel.shadow) {
            AnnouncementShadowRow(
                Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing06),
            )
        }
    }
}

/** The shadow's color, size and opacity, shown while the shadow is on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnnouncementsTabScope.AnnouncementShadowRow(modifier: Modifier) {
    val settings = appSettings.announcementsSettings
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        verticalArrangement = Arrangement.spacedBy(spacing06),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        HexColorField(
            label = stringResource(Res.string.color).removeSuffix(":"),
            color = settings.shadowColor,
            onColorChange = { c ->
                onSettingsChange { s ->
                    s.copy(announcementsSettings = s.announcementsSettings.copy(shadowColor = c))
                }
            },
        )
        NumberSettingsTextField(
            label = stringResource(Res.string.shadow_size),
            initialText = settings.shadowSize,
            range = SHADOW_SIZE_RANGE,
            onValueChange = { v ->
                onSettingsChange { s ->
                    s.copy(announcementsSettings = s.announcementsSettings.copy(shadowSize = v))
                }
            },
        )
        NumberSettingsTextField(
            label = stringResource(Res.string.shadow_opacity),
            initialText = settings.shadowOpacity,
            range = SHADOW_OPACITY_RANGE,
            onValueChange = { v ->
                onSettingsChange { s ->
                    s.copy(announcementsSettings = s.announcementsSettings.copy(shadowOpacity = v))
                }
            },
        )
    }
}

/** Stage monitor, Save preset, Add to schedule and Go live, for the text. */
@Composable
private fun AnnouncementsTabScope.AnnouncementsTextActions(viewModel: AnnouncementsViewModel) {
    // ── Text actions ──────────────────────────────────────────────
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing16, end = spacing16, top = spacing12, bottom = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing06, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (output != null) {
            if (canSendToStageMonitor) {
                StageMonitorToggle(
                    sent = isSentToStageMonitor,
                    label = stringResource(
                        if (isSentToStageMonitor) {
                            Res.string.tooltip_hide_from_stage_monitor
                        } else {
                            Res.string.tooltip_send_to_stage_monitor
                        },
                    ),
                    onToggle = { toggleStageMonitor(viewModel, viewModel.text, stopTicker = true) },
                    modifier = Modifier.guideTarget(GuideTargets.ANNOUNCEMENT_TO_STAGE),
                    enabled = viewModel.text.isNotBlank() || isSentToStageMonitor,
                )
            }
        }
        if (onSavePreset != null) {
            SavePresetIconButton(
                onClick = {
                    // A saved announcement is the text and its look; the timer fields
                    // belong to a timer preset, not to this one.
                    onSavePreset.invoke(
                        viewModel.buildSettings().copy(
                            timerHours = 0,
                            timerMinutes = 0,
                            timerSeconds = 0,
                            timerTextColor = "#FFFFFF",
                            timerExpiredText = "",
                            timerMode = Constants.TIMER_MODE_DURATION,
                        ),
                    )
                },
                enabled = viewModel.text.isNotBlank(),
            )
        }
        if (onAddToSchedule != null) {
            val addLabel = stringResource(Res.string.tooltip_add_to_schedule)
            Tooltip(text = addLabel) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_playlist_add),
                    contentDescription = stringResource(Res.string.tooltip_add_to_schedule),
                    onClick = {
                        onAddToSchedule.invoke(
                            viewModel.buildSettings().copy(
                                timerHours = 0,
                                timerMinutes = 0,
                                timerSeconds = 0,
                                timerTextColor = "#FFFFFF",
                                timerExpiredText = "",
                                timerMode = Constants.TIMER_MODE_DURATION,
                            ),
                        )
                    },
                    enabled = viewModel.text.isNotBlank(),
                    modifier = Modifier.guideTarget(GuideTargets.ANNOUNCEMENT_ADD_TO_SCHEDULE),
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        if (output != null) {
            Tooltip(text = stringResource(Res.string.tooltip_go_live)) {
                IconButton(
                    icon = Icons.Default.Tv,
                    contentDescription = stringResource(Res.string.tooltip_go_live),
                    onClick = { viewModel.goLive(output, onSettingsChange) },
                    modifier = Modifier.guideTarget(GuideTargets.ANNOUNCEMENT_GO_LIVE),
                    enabled = viewModel.text.isNotBlank(),
                    hierarchy = ButtonHierarchy.Primary,
                )
            }
        }
    }
}

@Composable
private fun AnnouncementsTabScope.AnnouncementsTextInput(viewModel: AnnouncementsViewModel) {
    // ── Text input ────────────────────────────────────────────────
    TextField(
        value = viewModel.text,
        onValueChange = {
            viewModel.text = it
            viewModel.saveToSettings(onSettingsChange)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing16, end = spacing16, bottom = spacing08)
            .onSizeChanged { naturalTextHeightPx = it.height }
            .testTag(ANNOUNCEMENTS_TEXT_BOX_TAG)
            .guideTarget(GuideTargets.ANNOUNCEMENT_TEXT)
            .then(
                if (shownTextHeightPx > 0f) {
                    Modifier.height(with(density) { shownTextHeightPx.toDp() })
                } else {
                    Modifier
                },
            )
            .tabMovesFocus(),
        placeholder = stringResource(Res.string.announcement_text_hint),
        multiline = true,
        fillHeight = shownTextHeightPx > 0f,
    )
}

/** Colour, style, alignment, font and size — wraps to the column's width. */
@Composable
private fun AnnouncementsTabScope.AnnouncementsFormattingBar(viewModel: AnnouncementsViewModel) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing16, end = spacing16, bottom = spacing12),
        horizontalArrangement = Arrangement.spacedBy(spacing04),
        verticalArrangement = Arrangement.spacedBy(spacing06),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        HexColorField(
            label = stringResource(Res.string.text_color),
            color = viewModel.textColor,
            onColorChange = {
                viewModel.textColor = it
                viewModel.saveToSettings(onSettingsChange)
            },
        )
        val styleNames = mapOf(
            TextStyleToggle.Bold to stringResource(Res.string.tooltip_bold),
            TextStyleToggle.Italic to stringResource(Res.string.tooltip_italic),
            TextStyleToggle.Underline to stringResource(Res.string.tooltip_underline),
            TextStyleToggle.Shadow to stringResource(Res.string.tooltip_shadow),
        )
        TextStyleToggles(
            states = mapOf(
                TextStyleToggle.Bold to ToggleableState(viewModel.bold),
                TextStyleToggle.Italic to ToggleableState(viewModel.italic),
                TextStyleToggle.Underline to ToggleableState(viewModel.underline),
                TextStyleToggle.Shadow to ToggleableState(viewModel.shadow),
            ),
            onToggle = { style ->
                when (style) {
                    TextStyleToggle.Bold -> viewModel.bold = !viewModel.bold
                    TextStyleToggle.Italic -> viewModel.italic = !viewModel.italic
                    TextStyleToggle.Shadow -> viewModel.shadow = !viewModel.shadow
                    else -> viewModel.underline = !viewModel.underline
                }
                viewModel.saveToSettings(onSettingsChange)
            },
            contentDescription = { styleNames[it].orEmpty() },
            shown = ANNOUNCEMENT_TEXT_STYLES,
        )
        AnnouncementOutlineToggle(
            outline = viewModel.outline,
            onOutlineChange = { updated ->
                viewModel.outline = updated
                viewModel.saveToSettings(onSettingsChange)
            },
        )
        AnnouncementBackingToggle(
            backdrop = viewModel.backdrop,
            onBackdropChange = { updated ->
                viewModel.backdrop = updated
                viewModel.saveToSettings(onSettingsChange)
            },
        )
        val alignmentNames = mapOf(
            TextAlignment.Left to stringResource(Res.string.align_left),
            TextAlignment.Center to stringResource(Res.string.align_center),
            TextAlignment.Right to stringResource(Res.string.align_right),
        )
        TextAlignmentButtons(
            horizontal = ANNOUNCEMENT_ALIGNMENTS.entries.firstOrNull { it.value == viewModel.horizontalAlignment }?.key,
            vertical = null,
            onAlignmentChange = { picked ->
                ANNOUNCEMENT_ALIGNMENTS[picked]?.let {
                    viewModel.horizontalAlignment = it
                    viewModel.saveToSettings(onSettingsChange)
                }
            },
            contentDescription = { alignmentNames[it].orEmpty() },
            shown = ANNOUNCEMENT_ALIGNMENTS.keys,
        )
        FontSettingsDropdown(
            label = stringResource(Res.string.font_type),
            value = viewModel.fontType,
            fonts = availableFonts,
            onValueChange = {
                viewModel.fontType = it
                viewModel.saveToSettings(onSettingsChange)
            },
        )
        NumberSettingsTextField(
            label = stringResource(Res.string.font_size),
            initialText = viewModel.fontSize,
            range = 8..200,
            onValueChange = {
                viewModel.fontSize = it
                viewModel.saveToSettings(onSettingsChange)
            },
        )
    }
}

@Composable
private fun AnnouncementsTabScope.AnnouncementsSettingsCard(viewModel: AnnouncementsViewModel, modifier: Modifier) {
    val settingsScroll = rememberScrollState()
    Box(modifier = modifier.bibleListCard().testTag(ANNOUNCEMENTS_TIMER_CARD_TAG)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(settingsScroll)
                .padding(
                    start = spacing16,
                    top = spacing16,
                    bottom = spacing16,
                    end = spacing16 + SettingsScrollbarGutter,
                ),
            verticalArrangement = Arrangement.spacedBy(spacing10),
        ) {
            AnnouncementsTimerSection(viewModel)
        } // end settings column
        SettingsScrollbar(settingsScroll)
    }
}

/** The alignments an announcement offers, and the setting each one saves: no justify, no vertical. */
private val ANNOUNCEMENT_ALIGNMENTS = mapOf(
    TextAlignment.Left to Constants.LEFT,
    TextAlignment.Center to Constants.CENTER,
    TextAlignment.Right to Constants.RIGHT,
)

/** What the shadow's size and opacity fields accept, as the shared shadow row did. */
private val SHADOW_SIZE_RANGE = 10..500
private val SHADOW_OPACITY_RANGE = 10..100

/** The styles an announcement's text can switch: no strikethrough. */
private val ANNOUNCEMENT_TEXT_STYLES = setOf(
    TextStyleToggle.Bold,
    TextStyleToggle.Italic,
    TextStyleToggle.Underline,
    TextStyleToggle.Shadow,
)
