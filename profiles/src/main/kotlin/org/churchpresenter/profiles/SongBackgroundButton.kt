/*
 * The Background button as the design draws it — a tinted chip carrying a 26x18 preview of what the
 * song is currently set to, the word Background, and a caret that turns when its panel is open —
 * and the panel anchored under it.
 */
package org.churchpresenter.profiles

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource

const val SONG_BACKGROUND_BUTTON_TAG = "song_background_button"

/** The panel footer's two buttons. Tagged because the dialog behind the panel has a Save of its own. */
const val SONG_BACKGROUND_SAVE_TAG = "song_background_save"
internal const val SONG_BACKGROUND_CANCEL_TAG = "song_background_cancel"

/**
 * The chip and its panel together. [expanded] is held by the caller so the editor decides when the
 * panel closes — saving the song closes it too.
 */
@Composable
@Suppress("LongParameterList")
fun SongBackgroundButton(
    background: SongBackground,
    lowerThirdBackground: SongBackground,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onBackgroundChange: (SongBackground) -> Unit,
    onLowerThirdBackgroundChange: (SongBackground) -> Unit,
    sampleLine: String,
    onApplyToSongbook: (() -> Unit)?,
    /** Passed through to [SongBackgroundPanel]; empty leaves the panel song-wide as it was. */
    scopes: List<String> = emptyList(),
    scopeIndex: Int = 0,
    onScopeChange: (Int) -> Unit = {},
) {
    val custom = background.isCustom || lowerThirdBackground.isCustom
    val shown = if (background.isCustom || !lowerThirdBackground.isCustom) background else lowerThirdBackground
    val tint = when {
        expanded -> AppTheme.colors.primary
        custom -> AppTheme.colors.primary.copy(alpha = QUIET_TINT_ALPHA)
        else -> AppTheme.colors.outlineVariant
    }
    val ink = if (custom || expanded) {
        AppTheme.colors.primary
    } else {
        AppTheme.colors.onSurfaceVariant
    }
    val caret by animateFloatAsState(if (expanded) CARET_OPEN_DEGREES else 0f, label = "bgCaret")

    Box {
        Row(
            modifier = Modifier
                .testTag(SONG_BACKGROUND_BUTTON_TAG)
                .height(28.dp)
                .clip(AppTheme.shapes.control)
                .background(
                    if (expanded || custom) {
                        AppTheme.colors.primary.copy(alpha = CHIP_FILL_ALPHA)
                    } else {
                        AppTheme.colors.surfaceContainerHigh
                    },
                )
                .border(1.dp, tint, AppTheme.shapes.control)
                .chipClick { onExpandedChange(!expanded) }
                .padding(start = spacing04, end = spacing08),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing06),
        ) {
            BackgroundChipSwatch(shown)
            Text(
                text = stringResource(Res.string.background),
                style = AppTheme.typography.captionSemiBold,
                maxLines = 1,
                color = ink,
            )
            Text(
                text = "⌄",
                fontSize = AppTheme.typography.captionSmall.fontSize,
                color = ink,
                modifier = Modifier.rotate(caret),
            )
        }
        if (expanded) {
            Popup(
                popupPositionProvider = remember { SongBackgroundPanelPosition },
                onDismissRequest = { onExpandedChange(false) },
                properties = PopupProperties(focusable = true),
            ) {
                val panelHeight = songBackgroundPanelHeight(
                    SONG_BACKGROUND_PANEL_HEIGHT + SONG_BACKGROUND_FOOTER_HEIGHT +
                        if (scopes.size > 1) SONG_BACKGROUND_SCOPE_ROW_HEIGHT else 0.dp,
                )
                // What the panel was opened on, so Cancel can put it back.
                //
                // The edits themselves stay live rather than being held in a draft: the preview
                // behind the panel follows them, and "Apply to song book" reads the song's own
                // values, which a draft would leave a frame behind. Re-captured when the scope
                // changes, because the two change callbacks are bound by the caller to whichever
                // scope is selected -- so a revert can only undo the scope being edited, and
                // moving to another section keeps what was done to the last one.
                val opened = remember(scopeIndex) { background to lowerThirdBackground }
                fun revert() {
                    if (background != opened.first) onBackgroundChange(opened.first)
                    if (lowerThirdBackground != opened.second) {
                        onLowerThirdBackgroundChange(opened.second)
                    }
                }
                Box(Modifier.size(SONG_BACKGROUND_PANEL_WIDTH, panelHeight)) {
                    SongBackgroundPanel(
                        background = background,
                        lowerThirdBackground = lowerThirdBackground,
                        onBackgroundChange = onBackgroundChange,
                        onLowerThirdBackgroundChange = onLowerThirdBackgroundChange,
                        sampleLine = sampleLine,
                        onApplyToSongbook = onApplyToSongbook,
                        // Closing by the X or by clicking away is a cancel, as it is for a quick
                        // tray tile: Save is the only route that keeps an edit.
                        onDismiss = {
                            revert()
                            onExpandedChange(false)
                        },
                        scopes = scopes,
                        scopeIndex = scopeIndex,
                        onScopeChange = onScopeChange,
                        footer = {
                            SongBackgroundPanelFooter(
                                onCancel = {
                                    revert()
                                    onExpandedChange(false)
                                },
                                onSave = { onExpandedChange(false) },
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * Save and Cancel for a song's background panel.
 *
 * The same pair the quick tray's tiles carry, and for the same reason: the panel writes into the
 * song as you go, so without a way to abandon an edit the only route back was cancelling the whole
 * Edit Song dialog. Save merely closes -- the change is already in the song being edited, and the
 * song itself is still saved or dropped by the dialog's own buttons.
 */
@Composable
private fun SongBackgroundPanelFooter(onCancel: () -> Unit, onSave: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing08),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onCancel,
            modifier = Modifier.testTag(SONG_BACKGROUND_CANCEL_TAG),
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
        )
        Spacer(Modifier.width(8.dp))
        StandardButton(
            text = stringResource(Res.string.save),
            onClick = onSave,
            modifier = Modifier.testTag(SONG_BACKGROUND_SAVE_TAG),
        )
    }
}

/** The chip's own 26x18 preview; an inheriting song gets the design's diagonal stroke instead. */
@Composable
private fun BackgroundChipSwatch(background: SongBackground) {
    Box(
        modifier = Modifier.size(width = 26.dp, height = 18.dp)
            .clip(AppTheme.shapes.swatch)
            .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.swatch),
    ) {
        SongBackgroundFill(background, Modifier.fillMaxSize())
        if (!background.isCustom) {
            val stroke = AppTheme.colors.outline
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawLine(
                        color = stroke,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                },
            )
        }
    }
}

/**
 * Where the panel sits: under the chip and right-aligned to it, pulled back on screen when there is
 * not room, and lifted to sit above the chip when there is no room below — the same rules the
 * design's own positioning code applies.
 */
internal object SongBackgroundPanelPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val gap = GAP_PX
        val pad = EDGE_PAD_PX
        val x = (anchorBounds.right - popupContentSize.width)
            .coerceIn(pad, (windowSize.width - popupContentSize.width - pad).coerceAtLeast(pad))
        val below = anchorBounds.bottom + gap
        val y = if (below + popupContentSize.height + pad <= windowSize.height) {
            below
        } else {
            (anchorBounds.top - gap - popupContentSize.height)
                .coerceAtLeast((windowSize.height - popupContentSize.height - pad).coerceAtLeast(pad))
        }
        return IntOffset(x, y)
    }
}

private const val GAP_PX = 6
private const val EDGE_PAD_PX = 12
private const val CARET_OPEN_DEGREES = 180f
private const val CHIP_FILL_ALPHA = 0.14f
private const val QUIET_TINT_ALPHA = 0.55f
