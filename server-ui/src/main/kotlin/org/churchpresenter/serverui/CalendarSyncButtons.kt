package org.churchpresenter.serverui

import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.StandardButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A neutral raised key at the card's button height. */
@Composable
internal fun CompactKey(text: String, onClick: () -> Unit) {
    StandardButton(
        text = text,
        onClick = onClick,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

/** The filled, primary key at the card's button height -- one per group. */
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

internal val COMPACT_PADDING = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
private val COMPACT_HEIGHT = 32.dp

/** A button row's height in the card. */
internal fun Modifier.compactButton(): Modifier = this.height(COMPACT_HEIGHT)
