package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.feedback.Tooltip
import androidx.compose.runtime.Composable

/** The panel's own tooltip, for a control that is present but cannot be used. */
@Composable
fun HintTooltip(hint: String, content: @Composable () -> Unit) {
    Tooltip(text = hint) {
        content()
    }
}
