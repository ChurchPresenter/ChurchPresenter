package org.churchpresenter.calendar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.calendar.generated.resources.calendar_close
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.calendar.generated.resources.Res
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_close
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/**
 * The window's dialog shell, and the small parts its dialogs are assembled from.
 *
 * One file because the three dialogs have to agree: the design draws them all with the same header
 * (an icon badge, a title and a subtitle, a square close button), the same row card, the same tab
 * strip and the same footer rule. Building each dialog out of whatever Material 3 offered is what
 * made them drift apart in the first place. Their sizes are [SheetMetrics].
 *
 * A dialog laid out the way the design draws them: header, optional tab strip, scrolling body,
 * footer.
 *
 * The body is given as a [ColumnScope] block rather than a list so each dialog keeps its own
 * content; everything around it is fixed here so it cannot vary between them.
 */
@Composable
fun SheetScaffold(
    title: String,
    onDismiss: () -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tabs: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
    /** The header's square close button. Off for a dialog whose footer already has Done. */
    showClose: Boolean = true,
    body: @Composable ColumnScope.() -> Unit,
) {
    val scheme = AppTheme.colors
    Panel(
        shape = SheetMetrics.radius,
        color = scheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.width(width),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing10),
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing12),
            ) {
                if (icon != null) {
                    Box(
                        Modifier
                            .size(SheetMetrics.headerIcon)
                            .clip(AppTheme.shapes.control)
                            .background(scheme.primary.copy(alpha = ICON_TINT)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = AppTheme.typography.subtitle.copy(fontSize = AppTheme.typography.body.fontSize),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (showClose) {
                    IconButton(
                        icon = painterResource(IconRes.drawable.ic_close),
                        contentDescription = stringResource(Res.string.calendar_close),
                        onClick = onDismiss,
                        size = IconButtonSize.Small,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
            HorizontalDivider()

            if (tabs != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing02),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing08),
                    content = tabs,
                )
                HorizontalDivider()
            }

            Column(content = body)

            if (footer != null) {
                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing08),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing10),
                    content = footer,
                )
            }
        }
    }
}

/** The bordered row card every settings list is made of. */
@Composable
fun SettingCard(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 11.dp,
    verticalPadding: Dp = 9.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetMetrics.cardRadius)
            .background(scheme.surfaceVariant.copy(alpha = CARD_TINT))
            .border(1.dp, scheme.outlineVariant.copy(alpha = CARD_BORDER), SheetMetrics.cardRadius)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        content = content,
    )
}

/** A card's two lines of text — 12sp title over a 10sp explanation. */
@Composable
fun RowScope.CardText(title: String, subtitle: String?) {
    Column(Modifier.weight(1f)) {
        Text(
            text = title,
            style = AppTheme.typography.body.copy(fontSize = AppTheme.typography.caption.fontSize),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                color = AppTheme.colors.onSurfaceVariant,
                // An explanation is allowed a second line; the title stays on one.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The uppercase micro-heading above a list inside a sheet. */
@Composable
fun SheetOverline(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = AppTheme.typography.captionSmall.copy(
            fontSize = AppTheme.typography.micro.fontSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.85.sp,
        ),
        color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.75f),
        modifier = modifier,
    )
}

private const val ICON_TINT = 0.16f

private const val CARD_TINT = 0.4f
private const val CARD_BORDER = 0.6f
