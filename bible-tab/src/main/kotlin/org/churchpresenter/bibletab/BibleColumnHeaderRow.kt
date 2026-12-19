package org.churchpresenter.bibletab

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import org.churchpresenter.hosanna.composables.model.ChipColor
import org.churchpresenter.hosanna.composables.model.ChipSize
import org.churchpresenter.hosanna.composables.chip.FilterChip
import androidx.compose.foundation.layout.Box
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.guide.GuideTargets
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.bible_translation_order
import org.churchpresenter.strings.generated.resources.bible_verse_selection_hint
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.hold_live
import org.churchpresenter.strings.generated.resources.swap_bibles
import org.churchpresenter.strings.generated.resources.bible_cross_references
import org.churchpresenter.strings.generated.resources.bible_cross_references_title
import org.churchpresenter.strings.generated.resources.hold_live_modifier_hint
import org.churchpresenter.icons.generated.resources.ic_link
import org.churchpresenter.icons.generated.resources.ic_pause
import org.churchpresenter.icons.generated.resources.ic_swap
import org.churchpresenter.strings.generated.resources.stt_connect
import org.churchpresenter.strings.generated.resources.stt_disconnect
import org.churchpresenter.strings.generated.resources.swap_bibles_hint
import org.churchpresenter.strings.generated.resources.verse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.Tv
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.IconToggleButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.sharedui.composables.ConditionalTooltipArea
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.bible.bibleDisplayNames
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing16

/** The narrowest the "Left off" note gets before the buttons wrap below it. */
private val LEFT_OFF_MIN_WIDTH = 220.dp

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun BibleVerseHeader(
    crossRefsVisible: Boolean,
    crossRefsDocked: Boolean,
    holdAvailable: Boolean,
    holdLive: Boolean,
    sttToggleVisible: Boolean,
    sttConnected: Boolean,
    translations: List<BibleTranslationSettings>,
    storageDirectory: String,
    translationSelectionKey: List<String>,
    onCrossReferencesToggle: () -> Unit,
    onHoldLiveToggle: () -> Unit,
    onSttToggle: () -> Unit,
    onSwapTranslations: () -> Unit,
    onMoveTranslation: (index: Int, offset: Int) -> Unit,
    onAddToSchedule: () -> Unit,
    onGoLive: () -> Unit,
    showLabel: Boolean = true,
    leftOff: BibleLeftOffNote? = null,
) {
    val holdLiveStr = stringResource(Res.string.hold_live)
    val verseSelectionHint = stringResource(Res.string.bible_verse_selection_hint)
    val goLiveStr = stringResource(Res.string.go_live)
    val addScheduleStr = stringResource(Res.string.add_to_schedule)
    // Wraps rather than clips: in split mode the verse card is narrow, and a Row squeezed the
    // trailing Go Live button to nothing.
    FlowRow(
        // The same height as the Book and Chapter headings, so the label and the buttons sit on their
        // center line and all three lists start level.
        modifier = Modifier.fillMaxWidth().heightIn(min = BIBLE_HEADER_HEIGHT)
            .guideTarget(GuideTargets.BIBLE_VERSES)
            .padding(start = spacing16, end = spacing10),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(spacing04, Alignment.CenterVertically),
    ) {
        // Without the label the spacer keeps the actions right-aligned, as the label's weight did.
        // Its own vertical padding is lost inside the 48dp row and only shows when a narrow card
        // wraps the buttons below it, where it keeps the label off the card's top edge.
        val verseLabel = stringResource(Res.string.verse)
        if (leftOff != null) {
            // The label and the note wrap together, so the label never ends up alone on a line.
            Row(
                modifier = Modifier.weight(1f).widthIn(min = LEFT_OFF_MIN_WIDTH),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                if (showLabel) BibleListHeaderLabel(verseLabel)
                BibleLeftOffField(leftOff, Modifier.weight(1f).padding(vertical = spacing02))
            }
        } else if (showLabel) {
            BibleListHeaderLabel(verseLabel, Modifier.weight(1f).padding(vertical = spacing06))
        } else Spacer(Modifier.weight(1f))

        if (crossRefsVisible) {
            Box(Modifier.guideTarget(GuideTargets.BIBLE_CROSS_REFS)) {
                CrossRefsPill(crossRefsDocked, onCrossReferencesToggle)
            }
        }

        HoldLivePill(holdAvailable, holdLive, holdLiveStr, verseSelectionHint, onHoldLiveToggle)

        TranslationControls(
            translations, storageDirectory, translationSelectionKey, onSwapTranslations, onMoveTranslation,
        )

        // Beside Add to Schedule rather than out among the translation controls: this is
        // what opens the Bible Lookup Engine, so it belongs with the actions rather than
        // with the things that choose what is being read.
        if (sttToggleVisible) {
            val sttActionStr = if (sttConnected) {
                stringResource(Res.string.stt_disconnect)
            } else {
                stringResource(Res.string.stt_connect)
            }
            Tooltip(text = sttActionStr) {
                IconToggleButton(
                    icon = rememberVectorPainter(Icons.Filled.Mic),
                    contentDescription = sttActionStr,
                    checked = sttConnected,
                    onCheckedChange = { onSttToggle() },
                )
            }
        }

        Tooltip(text = addScheduleStr) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_playlist_add),
                contentDescription = addScheduleStr,
                onClick = onAddToSchedule,
                modifier = Modifier.guideTarget(GuideTargets.BIBLE_ADD_TO_SCHEDULE),
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Neutral,
            )
        }

        Tooltip(text = goLiveStr, shortcut = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }) {
            IconButton(
                icon = Icons.Default.Tv,
                contentDescription = goLiveStr,
                onClick = onGoLive,
                hierarchy = ButtonHierarchy.Primary,
            )
        }
    }
}

@Composable
internal fun BibleListHeaderLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = AppTheme.typography.captionSmall,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CrossRefsPill(crossRefsDocked: Boolean, onCrossReferencesToggle: () -> Unit) {
    // The chip says "Refs"; its accessible name is the whole thing.
    val crossReferencesName = stringResource(Res.string.bible_cross_references)
    TooltipArea(
        tooltip = { HeaderTooltip(stringResource(Res.string.bible_cross_references)) },
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.BottomCenter,
            offset = DpOffset(0.dp, 4.dp)
        ),
    ) {
        FilterChip(
            label = stringResource(Res.string.bible_cross_references_title),
            selected = crossRefsDocked,
            modifier = Modifier.semantics { contentDescription = crossReferencesName },
            onSelectedChange = { onCrossReferencesToggle() },
            icon = painterResource(IconRes.drawable.ic_link),
            size = ChipSize.Small,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HoldLivePill(
    holdAvailable: Boolean,
    holdLive: Boolean,
    holdLiveStr: String,
    verseSelectionHint: String,
    onHoldLiveToggle: () -> Unit,
) {
    TooltipArea(
        tooltip = { HeaderTooltip(if (holdAvailable) holdLiveStr else verseSelectionHint) },
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.BottomCenter,
            offset = DpOffset(0.dp, 4.dp)
        ),
    ) {
        // Red while the hold is live. Where it cannot apply it is shown but not pressable -- its
        // tooltip then explains Ctrl/Shift selection instead.
        FilterChip(
            label = stringResource(Res.string.hold_live_modifier_hint),
            selected = holdLive,
            onSelectedChange = { onHoldLiveToggle() },
            icon = painterResource(IconRes.drawable.ic_pause),
            size = ChipSize.Small,
            color = if (holdLive) ChipColor.Live else ChipColor.Neutral,
            enabled = holdAvailable,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TranslationControls(
    translations: List<BibleTranslationSettings>,
    storageDirectory: String,
    translationSelectionKey: List<String>,
    onSwapTranslations: () -> Unit,
    onMoveTranslation: (index: Int, offset: Int) -> Unit,
) {
    val swapBiblesStr = stringResource(Res.string.swap_bibles)
    val translationOrderStr = stringResource(Res.string.bible_translation_order)
    if (translations.size == 2) {
        ConditionalTooltipArea(
            tooltip = {
                Panel(color = AppTheme.colors.inverseSurface, shape = AppTheme.shapes.xs, tonalElevation = 4.dp) {
                    SwapBiblesTooltip(translations)
                }
            },
        ) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_swap),
                contentDescription = swapBiblesStr,
                onClick = onSwapTranslations,
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Warning,
            )
        }
    } else if (translations.size > 2) {
        // The renames come in on `translations` -- each entry carries its own --
        // so this reads them without a parameter of its own.
        val customNames = translations
            .associate { it.fileName to it.customName.trim() }
            .filterValues { it.isNotBlank() }
        val translationDisplayNames by produceState(
            initialValue = emptyMap<String, String>(),
            storageDirectory,
            customNames,
            translationSelectionKey,
        ) {
            value = withContext(Dispatchers.IO) {
                bibleDisplayNames(
                    storageDirectory,
                    translations.map { it.fileName },
                    customNames,
                )
            }
        }
        TranslationOrderSelector(
            label = translationOrderStr,
            translations = translations,
            displayNames = translationDisplayNames,
            onMove = { index, offset ->
                onMoveTranslation(index, offset)
            },
            // Wide enough for the whole "Translation order" label; as tall as the 34dp
            // Add to Schedule and Go Live buttons beside it.
            modifier = Modifier
                .widthIn(min = 127.dp, max = 210.dp)
                .height(34.dp),
        )
    }
}

@Composable
private fun HeaderTooltip(text: String) {
    Panel(color = AppTheme.colors.inverseSurface, shape = AppTheme.shapes.xs) {
        Text(
            text,
            color = AppTheme.colors.inverseOnSurface,
            modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
            style = AppTheme.typography.caption,
        )
    }
}

/** The height of every Bible list card's heading row: the buttons' touch target. */
internal val BIBLE_HEADER_HEIGHT = 48.dp

/** The swap button's tooltip: the hint, then the two Bibles in their current order. */
@Composable
private fun SwapBiblesTooltip(translations: List<BibleTranslationSettings>) {
    Column(modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04)) {
        Text(
            stringResource(Res.string.swap_bibles_hint),
            color = AppTheme.colors.inverseOnSurface,
            style = AppTheme.typography.caption,
            fontWeight = FontWeight.Bold
        )
        translations.forEachIndexed { position, item ->
            Text(
                "${position + 1}. ${item.fileName.substringBeforeLast('.').ifEmpty { "-" }}",
                color = AppTheme.colors.inverseOnSurface,
                style = AppTheme.typography.caption,
            )
        }
    }
}
