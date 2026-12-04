package org.churchpresenter.dialogs

import org.churchpresenter.hosanna.composables.field.SearchField as HosannaSearchField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.search_clear
import org.jetbrains.compose.resources.stringResource

/**
 * The app's standard search box: leading magnifier, inline placeholder, trailing clear button.
 *
 * Controlled — the caller owns [value], so it can be cleared, seeded or persisted. That is the one
 * substantive difference from the `SearchTextField` this replaced, which held its own state and so
 * could never be cleared by the screen that used it.
 *
 * **There are three older private copies of this chrome**, in `SongsTab`, `BibleTab`
 * (`BibleSearchField`) and `DictionaryTab` (`DictionarySearchField`), which this is modelled on.
 * They are deliberately left alone: each is embedded in a large tab whose committed screenshots
 * would all be rewritten for no visual change. This is the component to consolidate them onto when
 * that is worth doing on its own.
 *
 * The clear button carries a content description so a test can find it without a tag; the input
 * itself is addressable with `hasSetTextAction()`.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    HosannaSearchField(
        query = value,
        onQueryChange = onValueChange,
        placeholder = placeholder,
        clearContentDescription = stringResource(Res.string.search_clear),
        modifier = modifier,
    )
}
