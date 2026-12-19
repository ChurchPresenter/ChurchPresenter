package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/** The corner radius every System settings card is drawn with. */
private val SettingsCardShape = DefaultAppShapes.panel

/**
 * A titled card: a header strip carrying a name, an optional one-line explanation and any number of
 * badges, then a hairline, then the card's own content.
 *
 * `SettingsSection` remains the idiom everywhere else. This exists for the panes built around a
 * *list* rather than a form — a header that has to report on what the list below it contains
 * ("5 linked, 1 needs attention") needs room for a subtitle and trailing badges that a 32dp strip
 * with a fixed title has nowhere to put.
 */
@Composable
fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(AppTheme.colors.surfaceContainer)
            .border(1.dp, AppTheme.colors.outlineVariant, SettingsCardShape)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = spacing16, end = spacing16, top = spacing12, bottom = spacing10,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTheme.typography.subtitle,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.colors.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = spacing02),
                    )
                }
            }
            if (headerTrailing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing06),
                    content = headerTrailing,
                )
            }
        }
        HorizontalDivider(color = AppTheme.colors.outlineVariant, thickness = 1.dp)
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** A pill counting something the card's header reports on — how many folders are linked, say. */
@Composable
fun SettingsCardBadge(text: String, container: Color, content: Color) {
    Text(
        text = text,
        style = AppTheme.typography.captionSmall,
        fontWeight = FontWeight.SemiBold,
        color = content,
        modifier = Modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = spacing08, vertical = spacing02),
    )
}
