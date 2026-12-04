package org.churchpresenter.serverui

import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent

/** A neutral key at the card's button height. */
@Composable
internal fun CompactKey(text: String, onClick: () -> Unit) {
    StandardButton(
        text = text,
        onClick = onClick,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

/** The filled, primary button at the card's button height -- one per group. */
@Composable
internal fun CompactPrimary(text: String, onClick: () -> Unit) {
    StandardButton(text = text, onClick = onClick)
}

/** Secondary words in the muted ink. */
@Composable
internal fun DimText(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    Text(
        text,
        style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
