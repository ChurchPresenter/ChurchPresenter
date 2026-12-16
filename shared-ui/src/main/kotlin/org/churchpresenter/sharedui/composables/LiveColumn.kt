package org.churchpresenter.sharedui.composables

import org.churchpresenter.theme.AppTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val LIVE_COLUMN_FILL_ALPHA = 0.07f
private const val LIVE_COLUMN_EDGE_ALPHA = 0.6f

/**
 * The card a split browser's live column sits in: a list card washed and edged in the theme's live
 * colour, so what is on screen reads as a different place from what is being browsed beside it --
 * in every tab that splits, and in a colour of the operator's theme rather than one fixed red.
 */
fun Modifier.liveColumnCard(): Modifier = composed {
    val live = AppTheme.colors.live
    this
        .bibleListCard()
        .background(live.copy(alpha = LIVE_COLUMN_FILL_ALPHA), BibleListCardShape)
        .border(1.5.dp, live.copy(alpha = LIVE_COLUMN_EDGE_ALPHA), BibleListCardShape)
}

/** The live column's heading: a dot and its label in the live colour, then what is live, if named. */
@Composable
fun LiveColumnHeader(label: String, detail: String = "", modifier: Modifier = Modifier) {
    val live = AppTheme.colors.live
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(live, CircleShape))
        Text(
            label.uppercase(),
            style = AppTheme.typography.captionSmall,
            fontWeight = FontWeight.Bold,
            color = live,
        )
        if (detail.isNotEmpty()) {
            Text(
                detail,
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
