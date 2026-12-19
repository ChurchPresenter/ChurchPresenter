package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.defaults.MenuDefaults
import org.churchpresenter.theme.AppTheme

/** What a searched menu says when nothing matches. */
@Composable
internal fun NoMatches(text: String) {
    BasicText(
        text,
        Modifier.padding(MenuDefaults.RowPadding),
        style = AppTheme.typography.body.copy(color = AppTheme.colors.onSurfaceFaint),
    )
}
