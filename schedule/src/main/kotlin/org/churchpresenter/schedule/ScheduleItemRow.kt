package org.churchpresenter.schedule

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.model.RowClock
import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.icons.generated.resources.ic_note
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.sharedui.composables.finalPassCombinedClickable
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.edit_label
import org.churchpresenter.strings.generated.resources.schedule_row_done
import org.churchpresenter.strings.generated.resources.schedule_row_mark_not_done
import org.churchpresenter.strings.generated.resources.tooltip_go_live
import org.churchpresenter.strings.generated.resources.tooltip_move_down
import org.churchpresenter.strings.generated.resources.tooltip_move_up
import org.churchpresenter.strings.generated.resources.tooltip_note
import org.churchpresenter.strings.generated.resources.tooltip_remove
import org.churchpresenter.strings.generated.resources.tooltip_row_actions
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.HOVER_BRIGHTEN
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes
private const val PALETTE_SIZE = 4
private val ACTIONS_FADE = 20.dp
private val ACTIONS_BLEED = 100.dp

internal fun ScheduleDensity.rowPadding(): Dp = when (this) {
    ScheduleDensity.EXTRA_COMPACT -> 2.dp
    ScheduleDensity.COMPACT -> 4.dp
    ScheduleDensity.NORMAL -> 7.dp
    ScheduleDensity.DETAILED -> 9.dp
    ScheduleDensity.EXTRA_DETAILED -> 13.dp
}

internal fun ScheduleDensity.rowMinHeight(): Dp = when (this) {
    ScheduleDensity.EXTRA_COMPACT -> 26.dp
    ScheduleDensity.COMPACT -> 32.dp
    ScheduleDensity.NORMAL -> 42.dp
    ScheduleDensity.DETAILED -> 54.dp
    ScheduleDensity.EXTRA_DETAILED -> 68.dp
}

@Composable
internal fun scheduleChipColors(paletteIndex: Int): Pair<Color, Color> {
    val scheme = AppTheme.colors
    return when (paletteIndex % PALETTE_SIZE) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        2 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.errorContainer to scheme.onErrorContainer
    }
}

const val SCHEDULE_ROW_CARD_TAG = "schedule_row_card"

/** The coloured bar down the left edge of a row — a label's colour, or the selection. */
internal const val SCHEDULE_ROW_ACCENT_TAG = "schedule_row_accent"

/** Where the accent bar sits: [ACCENT_START] in from the card's left edge, [ACCENT_WIDTH] wide. */
internal val ACCENT_START = 3.dp
internal val ACCENT_WIDTH = 3.dp

/** Its inset from the card's top and bottom, keeping it clear of the border's rounded corners. */
internal val ACCENT_INSET = 4.dp

internal const val SCHEDULE_ROW_ACTIONS_TAG = "schedule_row_actions"

/** The type chip at a row's start, the row's `CenterVertically` reference. */
internal const val SCHEDULE_ROW_TYPE_CHIP_TAG = "schedule_row_type_chip"

/** The type icon inside that 26dp chip. */
internal val SCHEDULE_TYPE_ICON_SIZE = 16.dp

/** The ↺ on a done row, before the up arrow, that makes the row not done again. */
internal const val SCHEDULE_ROW_NOT_DONE_TAG = "schedule_row_not_done"

/** The legacy layout's action line — its own tag so a test can tell the two layouts apart. */
internal const val SCHEDULE_ROW_LEGACY_ACTIONS_TAG = "schedule_row_legacy_actions"

/**
 * The card's action buttons, in the one place both layouts take them from: the hover overlay
 * pinned over the title's right-hand end, and the legacy line under the title.
 *
 * [onMarkNotDone] is set on a done row only: a ↺ before the up arrow. The hover overlay is pinned
 * to the right, so it grows leftwards and the other buttons stay where they are.
 *
 * [removeFirst] is what the legacy line asks for — remove alone at the start, everything else
 * pushed to the end, as it sat before the hover overlay replaced it.
 */
@Composable
private fun RowScope.ScheduleRowActionButtons(
    isSection: Boolean,
    removeFirst: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleNote: () -> Unit,
    onRemove: () -> Unit,
    onPresent: () -> Unit,
    onEditLabel: () -> Unit,
    onEditActions: () -> Unit = {},
    onMarkNotDone: (() -> Unit)? = null,
) {
    val actionSize = rowActionSize(isSection)

    @Composable
    fun removeButton() {
        ScheduleRowActionButton(
            painter = painterResource(IconRes.drawable.ic_close),
            text = stringResource(Res.string.tooltip_remove),
            onClick = onRemove,
            size = actionSize,
            tooltipBelow = removeFirst,
        )
    }

    if (removeFirst) {
        removeButton()
        Spacer(modifier = Modifier.weight(1f))
    }
    if (onMarkNotDone != null) {
        ScheduleRowActionButton(
            painter = rememberVectorPainter(Icons.Default.RestartAlt),
            text = stringResource(Res.string.schedule_row_mark_not_done),
            onClick = onMarkNotDone,
            modifier = Modifier.testTag(SCHEDULE_ROW_NOT_DONE_TAG),
            size = actionSize,
            tooltipBelow = removeFirst,
        )
    }
    ScheduleRowActionButton(
        painter = painterResource(IconRes.drawable.ic_arrow_up),
        text = stringResource(Res.string.tooltip_move_up),
        onClick = onMoveUp,
        size = actionSize,
        tooltipBelow = removeFirst,
    )
    ScheduleRowActionButton(
        painter = painterResource(IconRes.drawable.ic_arrow_down),
        text = stringResource(Res.string.tooltip_move_down),
        onClick = onMoveDown,
        size = actionSize,
        tooltipBelow = removeFirst,
    )
    ScheduleRowActionButton(
        painter = painterResource(IconRes.drawable.ic_note),
        text = stringResource(Res.string.tooltip_note),
        onClick = onToggleNote,
        size = actionSize,
        tooltipBelow = removeFirst,
    )
    if (!isSection && LocalShowControlEnabled.current) {
        ScheduleRowActionButton(
            painter = rememberVectorPainter(Icons.Outlined.Bolt),
            text = stringResource(Res.string.tooltip_row_actions),
            onClick = onEditActions,
            modifier = Modifier.testTag(SCHEDULE_ROW_ACTIONS_BUTTON_TAG),
            size = actionSize,
            tooltipBelow = removeFirst,
        )
    }
    if (!removeFirst) removeButton()

    ScheduleRowPrimaryButton(isSection, tooltipBelow = removeFirst, onPresent, onEditLabel)
}

/** The button a row always ends with: Go live, or Edit label on a section. */
@Composable
private fun ScheduleRowPrimaryButton(
    isSection: Boolean,
    tooltipBelow: Boolean,
    onPresent: () -> Unit,
    onEditLabel: () -> Unit,
) {
    ScheduleRowActionButton(
        painter = painterResource(if (isSection) IconRes.drawable.ic_edit else IconRes.drawable.ic_play),
        text = stringResource(if (isSection) Res.string.edit_label else Res.string.tooltip_go_live),
        onClick = if (isSection) onEditLabel else onPresent,
        modifier = Modifier.padding(start = 2.dp),
        size = rowActionSize(isSection),
        tooltipBelow = tooltipBelow,
    )
}

@Composable
internal fun ScheduleItemRow(
    item: ScheduleItem,
    timing: RowTiming = RowTiming.DEFAULT,
    /** When this row is expected to go live, reckoned across the schedule -- see `scheduleClocks`. */
    clock: RowClock? = null,
    dragHandleModifier: Modifier = Modifier,
    density: ScheduleDensity,
    /** Which buttons the row shows, and where. */
    rowButtons: ScheduleRowButtons = ScheduleRowButtons.OVER_TITLE,
    /** A picture of the item in place of its type chip, where the app has one (#1050). */
    showThumbnail: Boolean,
    /** This row is on screen (#1049): red accent and border, and a LIVE badge. */
    isLive: Boolean,
    isSelected: Boolean,
    note: String,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onPresent: () -> Unit,
    onEditLabel: () -> Unit = {},
    onNoteChanged: (String) -> Unit = {},
    /** What this row does when it goes live -- see `docs/SHOW_CONTROL.md`, Cue actions. */
    actions: List<Action> = emptyList(),
    /** Every row of the schedule, for the actions that name one. */
    rows: List<ScheduleItem> = emptyList(),
    onActionsChanged: (List<Action>) -> Unit = {},
    /** This row has been on screen and gone again: greyed until the pointer is on it. */
    isDone: Boolean = false,
    /** The ↺ on a done row was pressed: the row is to be not done again. */
    onMarkNotDone: () -> Unit = {},
) {
    var editingActions by remember(item.id) { mutableStateOf(false) }
    val menu = remember(item.id) { RowMenuState() }
    val underTitle = rowButtons == ScheduleRowButtons.UNDER_TITLE
    val interactionSource = remember(item.id) { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val showActions = hovered || menu.anchor != null
    val actionsAlpha by animateFloatAsState(if (showActions) 1f else 0f, label = "scheduleRowActionsAlpha")

    var noteExpanded by remember(item.id) { mutableStateOf(false) }
    var noteText by remember(item.id) { mutableStateOf(note) }
    LaunchedEffect(note) { if (noteText != note) noteText = note }

    val isSection = item is ScheduleItem.LabelItem
    val markNotDone = onMarkNotDone.takeIf { isDone && !isSection }
    val colors = scheduleRowColors(item, isSelected, isLive)
    // The selected gray is already as light as its secondary text can take.
    val brightened = hovered && !isSelected
    val cardBg = if (brightened) lerp(colors.card, AppTheme.colors.shine, HOVER_BRIGHTEN) else colors.card
    val menuActions = RowMenuActions(
        onPresent = onPresent,
        onEditLabel = onEditLabel,
        onMoveUp = onMoveUp,
        onMoveDown = onMoveDown,
        onToggleNote = { noteExpanded = !noteExpanded },
        onEditActions = { editingActions = true },
        onMarkNotDone = markNotDone,
        onRemove = onRemove,
    )
    Box(modifier = Modifier.fillMaxWidth().doneRow(isDone, hovered)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(SCHEDULE_ROW_CARD_TAG)
                .hoverable(interactionSource)
                .scheduleRowCard(colors, brightened, isSelected),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { menu.titleRowHeight = it.height }
                    .rowContextClick(menu::openAt)
                    .clipToBounds()
                    .scheduleTitleLine(isSection, density),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val thumbnail by rememberScheduleThumbnail(item, showThumbnail && !isSection)
                ScheduleRowDragHandle(item, isSection, dragHandleModifier, thumbnail, density, showThumbnail)

                ScheduleRowTitle(
                    item = item,
                    look = ScheduleRowTitleLook(density, isSelected, timing, clock, colors.sectionText, isLive),
                    legacyRowActions = underTitle,
                    actionsAlpha = actionsAlpha,
                    cardBg = cardBg,
                    onSelect = onSelect,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onToggleNote = { noteExpanded = !noteExpanded },
                    onRemove = onRemove,
                    onPresent = onPresent,
                    onEditLabel = onEditLabel,
                    modifier = Modifier.weight(1f),
                    onEditActions = { editingActions = true },
                    onMarkNotDone = markNotDone,
                    moreButton = rowMoreButton(item, menu, menuActions)
                        .takeIf { rowButtons == ScheduleRowButtons.PLAY_AND_MENU },
                )
            }

            if (underTitle) {
                ScheduleRowLegacyActions(
                    isSection = isSection,
                    onSelect = onSelect,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onToggleNote = { noteExpanded = !noteExpanded },
                    onRemove = onRemove,
                    onPresent = onPresent,
                    onEditLabel = onEditLabel,
                    onEditActions = { editingActions = true },
                    onMarkNotDone = markNotDone,
                    modifier = Modifier.rowContextClick(menu::openBelowTitle).rowButtonInk(cardBg),
                )
            }

            ScheduleRowFooter(
                RowNote(note, noteExpanded, noteText),
                { noteText = it },
                onNoteChanged,
                { noteExpanded = it },
                if (LocalShowControlEnabled.current) actions else emptyList(),
                rows,
                onEditActions = { editingActions = true },
            )
        }

        ScheduleRowAccent(colors.accent)

        ScheduleRowPointerMenu(item, menu, menuActions)
    }
    if (editingActions) {
        RowActionsDialog(item, actions, rows, onSave = onActionsChanged, onDismiss = { editingActions = false })
    }
}

/** A done row, faded and said to be done; at full strength while the pointer is on it. */
@Composable
private fun Modifier.doneRow(isDone: Boolean, hovered: Boolean): Modifier {
    if (!isDone) return this
    val description = stringResource(Res.string.schedule_row_done)
    return alpha(if (hovered) 1f else DONE_ROW_ALPHA).semantics { stateDescription = description }
}

private const val DONE_ROW_ALPHA = 0.4f

/**
 * The buttons that fade in over the right-hand end of a row while the pointer is on it.
 *
 * [alpha] is the hover animation, and the row is still clickable underneath at any alpha — the
 * overlay only draws; it does not take the pointer.
 */
@Composable
internal fun BoxScope.ScheduleRowHoverActions(
    isSection: Boolean,
    alpha: Float,
    cardBg: Color,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleNote: () -> Unit,
    onRemove: () -> Unit,
    onPresent: () -> Unit,
    onEditLabel: () -> Unit,
    onEditActions: () -> Unit = {},
    onMarkNotDone: (() -> Unit)? = null,
    /** Set for Play and menu: it stands in for every button but Go live or Edit label. */
    moreButton: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .testTag(SCHEDULE_ROW_ACTIONS_TAG)
            .fillMaxHeight()
            .drawBehind {
                // Past its own bounds to the card's edges; the title row clips it.
                val bleed = ACTIONS_BLEED.toPx()
                val fadeEnd = (ACTIONS_FADE.toPx() / size.width).coerceAtMost(1f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to cardBg.copy(alpha = 0f),
                        fadeEnd to cardBg.copy(alpha = alpha),
                        1f to cardBg.copy(alpha = alpha),
                        endX = size.width,
                    ),
                    topLeft = Offset(0f, -bleed),
                    size = Size(size.width + bleed, size.height + bleed * 2),
                )
            }
            .rowButtonInk(cardBg, alpha)
            .padding(start = ACTIONS_FADE)
            .finalPassCombinedClickable(
                onClick = { onSelect() },
                onDoubleClick = if (!isSection) { { onPresent() } } else null,
            ),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (moreButton != null) {
            ScheduleRowPrimaryButton(isSection, tooltipBelow = false, onPresent, onEditLabel)
            moreButton()
        } else {
            ScheduleRowActionButtons(
                isSection = isSection,
                removeFirst = false,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onToggleNote = onToggleNote,
                onRemove = onRemove,
                onPresent = onPresent,
                onEditLabel = onEditLabel,
                onEditActions = onEditActions,
                onMarkNotDone = onMarkNotDone,
            )
        }
    }
}

@Composable
private fun ScheduleRowLegacyActions(
    isSection: Boolean,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleNote: () -> Unit,
    onRemove: () -> Unit,
    onPresent: () -> Unit,
    onEditLabel: () -> Unit,
    onEditActions: () -> Unit = {},
    onMarkNotDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SCHEDULE_ROW_LEGACY_ACTIONS_TAG)
            .padding(start = 12.dp, end = 6.dp, bottom = 2.dp)
            .finalPassCombinedClickable(
                onClick = { onSelect() },
                onDoubleClick = if (!isSection) { { onPresent() } } else null,
            ),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScheduleRowActionButtons(
            isSection = isSection,
            removeFirst = true,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onToggleNote = onToggleNote,
            onRemove = onRemove,
            onPresent = onPresent,
            onEditLabel = onEditLabel,
            onEditActions = onEditActions,
            onMarkNotDone = onMarkNotDone,
        )
    }
}

@Composable
internal fun ScheduleItemContent(
    item: ScheduleItem,
    density: ScheduleDensity,
    isSelected: Boolean,
    /** How the row runs on its own, from the plan it was loaded from; the default says nothing. */
    timing: RowTiming = RowTiming.DEFAULT,
    /** When this row is expected to go live, reckoned across the schedule -- see `scheduleClocks`. */
    clock: RowClock? = null,
    isLive: Boolean,
) {
    ScheduleRowTitleLine(item = item, isSelected = isSelected, timing = timing, clock = clock, isLive = isLive)

    if (!scheduleShowDetailLine(density.percent)) return

    ScheduleRowTimingLine(timing)
    ScheduleRowDetailLine(item = item, density = density)
    ScheduleRowKindChips(item = item, density = density)
}
