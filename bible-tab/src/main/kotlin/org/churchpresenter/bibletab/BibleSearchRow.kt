package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.icons.generated.resources.ic_search
import org.churchpresenter.sharedui.composables.SearchFieldFocus
import org.churchpresenter.sharedui.composables.searchBarCard
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_search_mode_auto
import org.churchpresenter.strings.generated.resources.bible_search_mode_text
import org.churchpresenter.strings.generated.resources.bible_search_mode_tooltip
import org.churchpresenter.strings.generated.resources.customize_group_reference
import org.churchpresenter.strings.generated.resources.mode
import org.churchpresenter.strings.generated.resources.scope
import org.churchpresenter.strings.generated.resources.search
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * The smart search box, its scope and mode selectors, and the search button.
 *
 * Below 440dp the four cannot share a row, so it stacks into a column — which is why this measures
 * itself rather than being told how wide it is.
 */
/** The square search button that ends the row, in both of its layouts. */
@Composable
private fun SearchSubmitButton(onSubmit: () -> Unit) {
    val searchStr = stringResource(Res.string.search)
    Tooltip(text = searchStr) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_search),
            contentDescription = searchStr,
            onClick = onSubmit,
            // As tall as the search field and the labeled dropdowns beside it.
            modifier = Modifier.size(SEARCH_FIELD_HEIGHT),
            size = IconButtonSize.Large,
            hierarchy = ButtonHierarchy.Primary,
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
    /** The Search in picker, given the size it takes in the row; null when there is nothing to pick. */
    searchIn: (@Composable (Modifier) -> Unit)? = null,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().searchBarCard()) {
        val searchIsNarrow = maxWidth < 440.dp

        if (searchIsNarrow) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing04)) {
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
                    horizontalArrangement = Arrangement.spacedBy(spacing06),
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
                    searchIn?.invoke(Modifier.weight(1f))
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
                horizontalArrangement = Arrangement.spacedBy(spacing06),
                modifier = Modifier.fillMaxWidth(),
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
                searchIn?.invoke(Modifier.width(170.dp))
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

/** The search mode, pressed to cycle Auto, Reference and Text; each mode keeps its own color. */
@Composable
private fun SearchModeChip(searchMode: BibleSearchMode, onCycle: () -> Unit, modifier: Modifier = Modifier) {
    val (label, intent) = when (searchMode) {
        BibleSearchMode.AUTO -> Res.string.bible_search_mode_auto to ButtonIntent.Default
        BibleSearchMode.REFERENCE -> Res.string.customize_group_reference to ButtonIntent.Neutral
        BibleSearchMode.TEXT -> Res.string.bible_search_mode_text to ButtonIntent.Warning
    }
    Tooltip(text = stringResource(Res.string.bible_search_mode_tooltip)) {
        StandardButton(
            text = stringResource(label),
            onClick = onCycle,
            // About the size of the chip it replaced, to sit inside the search field.
            modifier = modifier.height(SEARCH_MODE_HEIGHT),
            hierarchy = ButtonHierarchy.Primary,
            intent = intent,
        )
    }
}

private val SEARCH_MODE_HEIGHT = 26.dp
