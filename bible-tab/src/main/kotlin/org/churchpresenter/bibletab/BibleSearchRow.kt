package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.composables.SearchFieldFocus
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import org.churchpresenter.theme.AppShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_search_mode_auto
import org.churchpresenter.strings.generated.resources.customize_group_reference
import org.churchpresenter.strings.generated.resources.bible_search_mode_text
import org.churchpresenter.strings.generated.resources.bible_search_mode_tooltip
import org.churchpresenter.icons.generated.resources.ic_search
import org.churchpresenter.strings.generated.resources.mode
import org.churchpresenter.strings.generated.resources.scope
import org.churchpresenter.strings.generated.resources.search
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.ExperimentalFoundationApi
import org.churchpresenter.theme.elevationPalette
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.Role
import org.churchpresenter.theme.raisedHover
import org.churchpresenter.sharedui.composables.searchBarCard

/**
 * The smart search box, its scope and mode selectors, and the search button.
 *
 * Below 440dp the four cannot share a row, so it stacks into a column — which is why this measures
 * itself rather than being told how wide it is.
 */
/** The square search button that ends the row, in both of its layouts. */
@Composable
private fun SearchSubmitButton(onSubmit: () -> Unit) {
    Box(
        modifier = Modifier.size(42.dp)
            .raisedHover(AppShape(10.dp), elevationPalette().accent, elevationPalette())
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                onSubmit()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_search),
            contentDescription = stringResource(Res.string.search),
            modifier = Modifier.size(16.dp),
            tint = elevationPalette().accent.ink
        )
    }
}

@Composable
internal fun BibleSearchRow(
    searchQuery: String,
    searchPlaceholder: String,
    searchMode: BibleSearchMode,
    scopeOptions: List<String>,
    selectedScope: String,
    modeOptions: List<String>,
    selectedMode: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onCycleSearchMode: () -> Unit,
    onScopeSelected: (Int) -> Unit,
    onModeSelected: (Int) -> Unit,
    searchFocus: SearchFieldFocus = remember { SearchFieldFocus() },
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().searchBarCard()) {
        val searchIsNarrow = maxWidth < 440.dp

        if (searchIsNarrow) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BibleSearchField(
                    value = searchQuery,
                    placeholder = searchPlaceholder,
                    onValueChange = onQueryChange,
                    onClear = onClear,
                    onSubmit = onSubmit,
                    onFocusChanged = onFocusChanged,
                    modeChip = {
                        SearchModeChip(
                            searchMode,
                            onCycleSearchMode,
                            modifier = Modifier.guideTarget(GuideTargets.BIBLE_SEARCH_MODE),
                        )
                    },
                    modifier = Modifier.fillMaxWidth().guideTarget(GuideTargets.BIBLE_SEARCH),
                    focus = searchFocus,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Dropdown(
                        entries = scopeOptions.map { MenuEntry.Item(key = it, label = it) },
                        selectedKey = selectedScope,
                        onSelect = { newValue ->
                            onScopeSelected(scopeOptions.indexOf(newValue).coerceAtLeast(0))
                        },
                        modifier = Modifier.weight(1f),
                        label = stringResource(Res.string.scope),
                    )
                    Dropdown(
                        entries = modeOptions.map { MenuEntry.Item(key = it, label = it) },
                        selectedKey = selectedMode,
                        onSelect = { newValue ->
                            onModeSelected(modeOptions.indexOf(newValue).coerceAtLeast(0))
                        },
                        modifier = Modifier.weight(1f),
                        label = stringResource(Res.string.mode),
                    )
                    SearchSubmitButton(onSubmit)
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                BibleSearchField(
                    value = searchQuery,
                    placeholder = searchPlaceholder,
                    onValueChange = onQueryChange,
                    onClear = onClear,
                    onSubmit = onSubmit,
                    onFocusChanged = onFocusChanged,
                    modeChip = {
                        SearchModeChip(
                            searchMode,
                            onCycleSearchMode,
                            modifier = Modifier.guideTarget(GuideTargets.BIBLE_SEARCH_MODE),
                        )
                    },
                    modifier = Modifier.weight(1f).guideTarget(GuideTargets.BIBLE_SEARCH),
                    focus = searchFocus,
                )
                Dropdown(
                    entries = scopeOptions.map { MenuEntry.Item(key = it, label = it) },
                    selectedKey = selectedScope,
                    onSelect = { newValue ->
                        onScopeSelected(scopeOptions.indexOf(newValue).coerceAtLeast(0))
                    },
                    modifier = Modifier.width(140.dp),
                    label = stringResource(Res.string.scope),
                )
                Dropdown(
                    entries = modeOptions.map { MenuEntry.Item(key = it, label = it) },
                    selectedKey = selectedMode,
                    onSelect = { newValue ->
                        onModeSelected(modeOptions.indexOf(newValue).coerceAtLeast(0))
                    },
                    modifier = Modifier.width(175.dp),
                    label = stringResource(Res.string.mode),
                )
                SearchSubmitButton(onSubmit)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchModeChip(searchMode: BibleSearchMode, onCycle: () -> Unit, modifier: Modifier = Modifier) {
    val (label, container, content) = when (searchMode) {
        BibleSearchMode.AUTO -> Triple(
            Res.string.bible_search_mode_auto,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary
        )
        BibleSearchMode.REFERENCE -> Triple(
            Res.string.customize_group_reference,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.onSecondary
        )
        BibleSearchMode.TEXT -> Triple(
            Res.string.bible_search_mode_text,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.onTertiary
        )
    }
    TooltipArea(
        tooltip = {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = MaterialTheme.shapes.extraSmall,
                tonalElevation = 4.dp
            ) {
                Text(
                    text = stringResource(Res.string.bible_search_mode_tooltip),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.BottomCenter,
            offset = DpOffset(0.dp, 4.dp)
        )
    ) {
        val palette = elevationPalette()
        val fill = if (searchMode == BibleSearchMode.AUTO) palette.accent else palette.tinted(container, content)
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        Box(
            modifier = modifier
                .raisedHover(AppShape(8.dp), fill, palette, pressed = pressed, lift = 2.dp)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onCycle),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.05.sp
                ),
                color = fill.ink,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}
