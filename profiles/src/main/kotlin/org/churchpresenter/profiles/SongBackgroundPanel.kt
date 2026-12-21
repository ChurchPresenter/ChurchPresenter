/*
 * The Background panel itself: the header the design draws — the caption, the Inherit/Custom
 * switch, the close button — over the library column and the look column beside it.
 */
package org.churchpresenter.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongBackgroundType
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.iconClick
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.sharedui.utils.FALLBACK_STAGE_ASPECT
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.song_background_applies_to
import org.churchpresenter.strings.generated.resources.song_background_full_screen
import org.churchpresenter.strings.generated.resources.song_background_inherit
import org.churchpresenter.strings.generated.resources.song_background_lower_third
import org.churchpresenter.strings.generated.resources.song_background_own
import org.churchpresenter.strings.generated.resources.song_background_preset_cinema
import org.churchpresenter.strings.generated.resources.song_background_preset_legible
import org.churchpresenter.strings.generated.resources.song_background_preset_soft
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

internal const val SONG_BACKGROUND_PANEL_TAG = "song_background_panel"

/** The scope selector inside the panel — which of the song's backgrounds is being edited. */
const val SONG_BACKGROUND_SCOPE_TAG = "song_background_scope"

/**
 * The design's panel size, plus the room a third slider needs.
 *
 * The design was drawn with two sliders under the Look presets, and 424 fitted them exactly. A
 * third -- Opacity -- was added afterwards and had nowhere to go: the look column scrolls, so it
 * did not clip visibly, it simply sat below the fold with nothing to say it was there.
 *
 * 560 is 424 plus three slider blocks, each a label row, a 3dp gap, a track and the 6dp above it.
 * One is for Opacity itself; the other two are for the Custom color tile, which inserts a hex
 * field and a recents strip above the sliders and pushed Blur and Opacity out of sight as well.
 * Sized to that worst case rather than to the ordinary one, so no state of the panel scrolls --
 * a named colour simply leaves the slack under its last slider.
 */
internal val SONG_BACKGROUND_PANEL_WIDTH = 660.dp
internal val SONG_BACKGROUND_PANEL_HEIGHT = 560.dp

/**
 * What the scope row adds when it is drawn.
 *
 * Added to the panel's height rather than taken out of it: the library and the look column are
 * sized to the design, and squeezing a row in above them clipped the blur slider off the bottom.
 */
internal val SONG_BACKGROUND_SCOPE_ROW_HEIGHT = 48.dp

/**
 * What the Save/Cancel footer adds when it is drawn.
 *
 * Added to the panel's height for the same reason the scope row is: the library and the look
 * column are sized to fit their own controls, and taking a strip out from under them would put
 * the last slider back below the fold.
 */
internal val SONG_BACKGROUND_FOOTER_HEIGHT = 44.dp

/** Left clear of the window's edges when the panel has to be shrunk to fit. */
private val PANEL_WINDOW_MARGIN = 24.dp

/**
 * [preferred] clamped to what the window can actually show.
 *
 * The panel is a popup of a fixed size, and one taller than its window does not shrink -- it hangs
 * off the bottom, taking the Save row with it, on a small laptop or a short test window. The look
 * column scrolls, so giving back the height it cannot have costs a scroll rather than a control.
 */
@Composable
internal fun songBackgroundPanelHeight(preferred: Dp): Dp {
    val room = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val usable = room - PANEL_WINDOW_MARGIN
    return if (usable > 0.dp) minOf(preferred, usable) else preferred
}

/** Which of a song's two backgrounds the panel is editing. */
internal enum class SongBackgroundTarget { FULL_SCREEN, LOWER_THIRD }

/** One dim/blur combination the Look row offers as a single click. */
internal data class LookPreset(val label: StringResource, val dim: Int, val blur: Int)

internal val SONG_BACKGROUND_LOOKS = listOf(
    LookPreset(Res.string.none, 0, 0),
    LookPreset(Res.string.song_background_preset_soft, 25, 3),
    LookPreset(Res.string.song_background_preset_legible, 45, 6),
    LookPreset(Res.string.song_background_preset_cinema, 65, 12),
)

/**
 * The panel the Background button opens.
 *
 * The Full screen / Lower third switch beside the mode one is the single addition to the design:
 * a song carries a background for each, and the panel edits one at a time.
 */
@Composable
internal fun SongBackgroundPanel(
    background: SongBackground,
    lowerThirdBackground: SongBackground,
    onBackgroundChange: (SongBackground) -> Unit,
    onLowerThirdBackgroundChange: (SongBackground) -> Unit,
    sampleLine: String,
    onApplyToSongbook: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The shape of the output this background goes out on, for the preview at the top of the look
     * column.
     *
     * Defaulted rather than required because the song editor route reaches here through four
     * dialogs that carry no `AppSettings`; threading it that far to shape one preview is not worth
     * the churn. The settings-side callers, which do have it, pass the real thing.
     */
    stageAspect: Float = FALLBACK_STAGE_ASPECT,
    /**
     * Whether "Inherit" is on offer for the full-screen half. False for a quick background, which
     * exists only to override — an inheriting one would be a tray tile that does nothing.
     */
    allowInherit: Boolean = true,
    /**
     * Whether "Inherit" is on offer for the lower-third half. A quick background passes true here
     * even though it passes false above: its lower-third half inheriting means the tile leaves the
     * output's own lower-third band alone, which is what most tiles want.
     */
    allowInheritLowerThird: Boolean = allowInherit,
    /**
     * An optional row along the bottom of the panel. Null for a song, whose background is edited
     * in place and saved with the song; the quick tray passes its OK/Cancel through here so a
     * tray tile can be edited and then abandoned.
     */
    footer: (@Composable () -> Unit)? = null,
    /**
     * What the panel can be pointed at, as display names — the whole song first, then each of its
     * sections. Empty for a background that has only one scope, such as a quick-tray tile, and then
     * no selector is drawn at all.
     */
    scopes: List<String> = emptyList(),
    scopeIndex: Int = 0,
    onScopeChange: (Int) -> Unit = {},
) {
    var target by remember { mutableStateOf(SongBackgroundTarget.FULL_SCREEN) }
    val current = if (target == SongBackgroundTarget.FULL_SCREEN) background else lowerThirdBackground
    val inheritable = if (target == SongBackgroundTarget.FULL_SCREEN) allowInherit else allowInheritLowerThird
    fun update(next: SongBackground) {
        if (target == SongBackgroundTarget.FULL_SCREEN) {
            onBackgroundChange(next)
        } else {
            onLowerThirdBackgroundChange(next)
        }
    }

    Panel(
        modifier = modifier
            .testTag(SONG_BACKGROUND_PANEL_TAG)
            .width(SONG_BACKGROUND_PANEL_WIDTH)
            .fillMaxHeight()
            // A click inside the panel must not reach the dismiss handler outside it.
            .pointerInput(Unit) { detectTapGestures { } },
        shape = AppTheme.shapes.well,
        color = AppTheme.colors.surfaceContainer,
        border = BorderStroke(1.dp, AppTheme.colors.outlineVariant),
        shadowElevation = 16.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            PanelHeader(
                target = target,
                onTarget = { target = it },
                allowInherit = inheritable,
                custom = current.isCustom,
                onMode = { custom ->
                    update(
                        if (custom) {
                            current.copy(type = current.type.ifBlank { SongBackgroundType.COLOR })
                        } else {
                            current.copy(type = SongBackgroundType.INHERIT)
                        },
                    )
                },
                onDismiss = onDismiss,
            )
            if (scopes.size > 1) {
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                ScopeRow(scopes = scopes, scopeIndex = scopeIndex, onScopeChange = onScopeChange)
            }
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                SongBackgroundLibrary(
                    swatchAspect = stageAspect,
                    background = current,
                    onChange = ::update,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .alpha(if (current.isCustom || !inheritable) 1f else INHERIT_ALPHA),
                )
                VerticalDivider(color = AppTheme.colors.outlineVariant)
                SongBackgroundLookColumn(
                    background = current,
                    sampleLine = sampleLine,
                    stageAspect = stageAspect,
                    onChange = ::update,
                    onApplyToSongbook = onApplyToSongbook,
                    modifier = Modifier.width(LOOK_COLUMN_WIDTH).fillMaxHeight(),
                )
            }
            if (footer != null) {
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                footer()
            }
        }
    }
}

/**
 * Which of the song's backgrounds is being edited: the song's own, or one section's.
 *
 * A row of its own rather than another control in the header, which already carries three. The
 * section names are the operator's own headings, so the row reads as the song does.
 */
@Composable
private fun ScopeRow(scopes: List<String>, scopeIndex: Int, onScopeChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(AppTheme.colors.surfaceContainer)
            .padding(horizontal = spacing12, vertical = spacing06),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Text(
            text = stringResource(Res.string.song_background_applies_to).uppercase(),
            fontSize = AppTheme.typography.overline.fontSize,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            color = AppTheme.colors.onSurfaceVariant,
        )
        Dropdown(
            entries = scopes.mapIndexed { index, name -> index.toString() to name }.map {
                MenuEntry.Item(key = it.first, label = it.second)
            },
            selectedKey = scopeIndex.toString(),
            onSelect = { onScopeChange(it.toIntOrNull() ?: 0) },
            modifier = Modifier.width(SCOPE_SELECTOR_WIDTH).testTag(SONG_BACKGROUND_SCOPE_TAG),
        )
    }
}

@Composable
private fun PanelHeader(
    target: SongBackgroundTarget,
    onTarget: (SongBackgroundTarget) -> Unit,
    allowInherit: Boolean,
    custom: Boolean,
    onMode: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(AppTheme.colors.surfaceContainerHigh)
            .padding(start = spacing12, end = spacing10, top = spacing08, bottom = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Text(
            text = stringResource(Res.string.background).uppercase(),
            fontSize = AppTheme.typography.overline.fontSize,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            color = AppTheme.colors.onSurfaceVariant,
        )
        if (allowInherit) {
            SegmentedRow {
                Segment(stringResource(Res.string.song_background_inherit), !custom) { onMode(false) }
                Segment(stringResource(Res.string.song_background_own), custom) { onMode(true) }
            }
        }
        SegmentedRow {
            Segment(
                stringResource(Res.string.song_background_full_screen),
                target == SongBackgroundTarget.FULL_SCREEN,
            ) { onTarget(SongBackgroundTarget.FULL_SCREEN) }
            Segment(
                stringResource(Res.string.song_background_lower_third),
                target == SongBackgroundTarget.LOWER_THIRD,
            ) { onTarget(SongBackgroundTarget.LOWER_THIRD) }
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(24.dp).clip(AppTheme.shapes.chip).iconClick(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(IconRes.drawable.ic_close),
                contentDescription = stringResource(Res.string.close),
                modifier = Modifier.size(11.dp),
                tint = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

/** The look column's fixed width, as drawn. */
private val LOOK_COLUMN_WIDTH = 212.dp

/** How far the library fades while the song is inheriting. */
private const val INHERIT_ALPHA = 0.4f

/** The scope selector's width — wide enough for a section name without crowding the row. */
private val SCOPE_SELECTOR_WIDTH = 240.dp
