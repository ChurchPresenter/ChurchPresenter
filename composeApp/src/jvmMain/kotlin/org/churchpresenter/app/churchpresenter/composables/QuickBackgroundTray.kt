@file:OptIn(ExperimentalFoundationApi::class)

package org.churchpresenter.app.churchpresenter.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.profiles.QUICK_BACKGROUND_SLOTS
import org.churchpresenter.profiles.SongBackgroundFill
import org.churchpresenter.profiles.SongBackgroundVideoBadge
import org.churchpresenter.profiles.quickBackgroundActionFor
import org.churchpresenter.profiles.quickBackgroundLabel
import org.churchpresenter.settings.QuickBackground
import org.churchpresenter.sharedui.composables.ConditionalTooltipArea
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background_scope_title
import org.churchpresenter.strings.generated.resources.quick_background_hint
import org.churchpresenter.strings.generated.resources.quick_background_reset
import org.churchpresenter.strings.generated.resources.quick_backgrounds
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.stringResource

internal const val QUICK_BACKGROUND_TRAY_TAG = "quick_background_tray"
internal const val QUICK_BACKGROUND_HEADER_TAG = "quick_background_header"
internal const val QUICK_BACKGROUND_RESET_TAG = "quick_background_reset"

/** Tiles per row when the tray is open — the sidebar is narrow, three is what fits legibly. */
private const val TRAY_COLUMNS = 3

/**
 * The quick backgrounds tray, docked under the live preview.
 *
 * **A live control, and only that.** Picking a tile overrides every output's background for the
 * rest of the service and writes nothing; [onPick] with null puts the configured backgrounds back.
 * Which backgrounds are in the tray, what they are called and what order they sit in are all
 * settings, edited in Settings → Background — nothing here adds, edits or removes one.
 *
 * Renders nothing at all when [backgrounds] is empty: an operator who has configured none has
 * nothing to pick, and a permanently empty strip in a sidebar this narrow is noise.
 */
@Composable
internal fun QuickBackgroundTray(
    backgrounds: List<QuickBackground>,
    tileAspect: Float,
    activeId: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPick: (QuickBackground?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (backgrounds.isEmpty()) return
    val slots = backgrounds.take(QUICK_BACKGROUND_SLOTS)
    Column(modifier = modifier.testTag(QUICK_BACKGROUND_TRAY_TAG).fillMaxWidth()) {
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        TrayHeader(
            slots = slots,
            activeId = activeId,
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            onPick = onPick,
        )
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            TrayGrid(tileAspect = tileAspect, slots = slots, activeId = activeId, onPick = onPick)
            Spacer(Modifier.height(8.dp))
            TrayHint()
        }
    }
}

/**
 * The row that is always there: the disclosure caret, the title, and the way back to normal.
 *
 * When the tray is closed the slots come with it, as swatches small enough to sit on one line —
 * shutting the tray to reclaim the sidebar's height must not cost the operator the one-click pick
 * that is the whole point of it.
 */
@Composable
private fun TrayHeader(
    slots: List<QuickBackground>,
    activeId: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPick: (QuickBackground?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        // Weighted, so the swatches and the reset button are measured at their full size first and
        // it is the *title* that gives way in a narrow sidebar — losing the last letters of a word
        // the caret already explains costs nothing; losing a swatch costs a pick.
        Row(
            modifier = Modifier
                .weight(1f)
                .testTag(QUICK_BACKGROUND_HEADER_TAG)
                .clip(AppTheme.shapes.tag)
                .clickable { onExpandedChange(!expanded) }
                .padding(end = spacing04),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing02),
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(14.dp).rotate(if (expanded) 0f else CARET_CLOSED_DEGREES),
                tint = AppTheme.colors.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.quick_backgrounds).uppercase(),
                style = AppTheme.typography.microBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        if (!expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing02)) {
                slots.forEachIndexed { index, entry ->
                    MiniSwatch(
                        entry = entry,
                        slot = index + 1,
                        active = entry.id == activeId,
                        onPick = { onPick(entry) },
                    )
                }
            }
        }
        if (activeId != null) {
            val resetLabel = stringResource(Res.string.quick_background_reset)
            ConditionalTooltipArea(tooltip = { TrayTooltip(resetLabel) }) {
                Box(
                    modifier = Modifier
                        .testTag(QUICK_BACKGROUND_RESET_TAG)
                        .size(18.dp)
                        .clip(AppTheme.shapes.tag)
                        .clickable { onPick(null) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = resetLabel,
                        modifier = Modifier.size(13.dp),
                        tint = AppTheme.colors.primary,
                    )
                }
            }
        }
    }
}

/** The open tray: every slot as a tile, [TRAY_COLUMNS] to a row. */
@Composable
private fun TrayGrid(
    tileAspect: Float,
    slots: List<QuickBackground>,
    activeId: String?,
    onPick: (QuickBackground?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing06)) {
        slots.chunked(TRAY_COLUMNS).forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing06),
            ) {
                row.forEachIndexed { columnIndex, entry ->
                    QuickBackgroundTile(
                        entry = entry,
                        tileAspect = tileAspect,
                        slot = rowIndex * TRAY_COLUMNS + columnIndex + 1,
                        active = entry.id == activeId,
                        onPick = { onPick(entry) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keeps a short last row's tiles the same width as a full one's, rather than
                // letting two tiles share the space three were sized for.
                repeat(TRAY_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The shortcut range the slots answer to, and where to go to change what they hold. */
@Composable
private fun TrayHint() {
    val shortcuts = LocalShortcuts.current
    // The range of slots that actually have a key, rather than a hardcoded 1–8: the last slot
    // ships unbound, and every one of them can be rebound or cleared in the shortcuts dialog.
    val bound = (1..QUICK_BACKGROUND_SLOTS).mapNotNull { slot ->
        quickBackgroundActionFor(slot)?.let { shortcuts.chordsFor(it).firstOrNull() }
    }
    val first = bound.firstOrNull()
    val last = bound.lastOrNull()
    if (first == null || last == null || first == last) return
    Text(
        text = stringResource(Res.string.quick_background_hint, first.label(), last.label()),
        fontSize = AppTheme.typography.micro.fontSize,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
    )
}

/** One tile: the background as it will look, its slot number, and what it is called. */
@Composable
private fun QuickBackgroundTile(
    entry: QuickBackground,
    tileAspect: Float,
    slot: Int,
    active: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = quickBackgroundLabel(entry)
    ConditionalTooltipArea(tooltip = { TrayTooltip(slotTooltip(entry, slot)) }, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing02)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(tileAspect)
                    .clip(AppTheme.shapes.tile)
                    .clickable(onClick = onPick)
                    .border(
                        width = 2.dp,
                        color = if (active) {
                            AppTheme.colors.primary
                        } else {
                            AppTheme.colors.outlineVariant
                        },
                        shape = AppTheme.shapes.tile,
                    ),
            ) {
                SongBackgroundFill(entry.background, Modifier.fillMaxSize(), stills = true)
                SlotBadge(slot, Modifier.align(Alignment.TopStart).padding(spacing02))
                SongBackgroundVideoBadge(entry.background, Modifier.align(Alignment.BottomEnd).padding(spacing02))
            }
            Text(
                text = name,
                fontSize = AppTheme.typography.micro.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) {
                    AppTheme.colors.onSurface
                } else {
                    AppTheme.colors.onSurfaceVariant
                },
            )
        }
    }
}

/** The header's stand-in for a tile while the tray is closed. */
@Composable
private fun MiniSwatch(entry: QuickBackground, slot: Int, active: Boolean, onPick: () -> Unit) {
    ConditionalTooltipArea(tooltip = { TrayTooltip(slotTooltip(entry, slot)) }) {
        Box(
            modifier = Modifier
                .size(15.dp)
                .clip(AppTheme.shapes.tag)
                .clickable(onClick = onPick)
                .border(
                    width = 1.5.dp,
                    color = if (active) AppTheme.colors.primary else Color.Transparent,
                    shape = AppTheme.shapes.tag,
                ),
        ) {
            SongBackgroundFill(entry.background, Modifier.fillMaxSize())
        }
    }
}

/**
 * The slot number, on a scrim of its own.
 *
 * White ink alone is unreadable over a white background and black ink over a black one, and the
 * tiles are whatever the operator has configured — so the number carries its own contrast.
 */
@Composable
private fun SlotBadge(slot: Int, modifier: Modifier = Modifier) {
    if (slot > QUICK_BACKGROUND_SLOTS) return
    Box(
        modifier = modifier
            .clip(AppTheme.shapes.badge)
            .background(AppTheme.colors.scrim.copy(alpha = SLOT_SCRIM_ALPHA))
            .padding(horizontal = spacing02, vertical = spacing01),
    ) {
        Text(
            text = slot.toString(),
            style = AppTheme.typography.microBold,
            color = AppTheme.colors.shine.copy(alpha = SLOT_INK_ALPHA),
        )
    }
}

/** A tile's tooltip: what it is called, and the key that reaches it. */
@Composable
private fun slotTooltip(entry: QuickBackground, slot: Int): String {
    val name = quickBackgroundLabel(entry)
    val chord = quickBackgroundActionFor(slot)?.let { LocalShortcuts.current.chordsFor(it).firstOrNull() }
    return if (chord == null) {
        name
    } else {
        stringResource(Res.string.background_scope_title, name, chord.label())
    }
}

@Composable
private fun TrayTooltip(text: String) {
    Box(
        modifier = Modifier
            .clip(AppTheme.shapes.xs)
            .background(AppTheme.colors.inverseSurface)
            .padding(horizontal = spacing08, vertical = spacing04),
    ) {
        Text(
            text = text,
            color = AppTheme.colors.inverseOnSurface,
            style = AppTheme.typography.caption,
        )
    }
}

private const val CARET_CLOSED_DEGREES = -90f
private const val SLOT_INK_ALPHA = 0.85f
private const val SLOT_SCRIM_ALPHA = 0.4f
