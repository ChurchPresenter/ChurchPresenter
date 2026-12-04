package org.churchpresenter.bibletab.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.field.ComboBox
import org.churchpresenter.hosanna.composables.model.ComboBoxLabels
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.strings.generated.resources.dropdown_show_list
import org.churchpresenter.strings.generated.resources.no_results_found
import org.jetbrains.compose.resources.stringResource

/**
 * [ComboBox] with the app's own words, for the download browser's thousand-odd languages.
 *
 * @param onClear when given, shows a button that discards the pick. Pass null where there is nothing to
 *   clear, which is what keeps the button from offering to undo a choice nobody has made.
 */
@Composable
fun SearchableDropdownField(
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: Painter? = null,
    menuWidth: Dp = 200.dp,
    onClear: (() -> Unit)? = null,
) {
    val clear = stringResource(Res.string.clear)
    val showList = stringResource(Res.string.dropdown_show_list)
    val noResults = stringResource(Res.string.no_results_found, QUERY_SLOT)
    val labels = remember(clear, showList, noResults) {
        ComboBoxLabels(clear, showList) { query -> noResults.replace(QUERY_SLOT, query) }
    }
    ComboBox(
        value = value,
        options = options,
        onValueChange = onValueChange,
        labels = labels,
        modifier = modifier,
        leadingIcon = leadingIcon,
        menuWidth = menuWidth,
        onClear = onClear,
    )
}

/** Stands in the "no results" line for what was typed, until it is typed. */
private const val QUERY_SLOT = "\u0000"
