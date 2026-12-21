package org.churchpresenter.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.FiredCue
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_cue_fired_title
import org.churchpresenter.calendar.generated.resources.calendar_cue_loops
import org.churchpresenter.calendar.generated.resources.calendar_cue_skipped_reason
import org.churchpresenter.calendar.generated.resources.calendar_cue_skipped_title
import org.churchpresenter.calendar.generated.resources.calendar_cue_times
import org.churchpresenter.calendar.generated.resources.calendar_cue_toast_close
import org.churchpresenter.calendar.model.canPlayRepeatedly
import org.churchpresenter.calendar.model.clockText
import org.churchpresenter.core.models.schedule.LOOP_FOREVER
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

private val TOAST_WIDTH = 310.dp
private val TOAST_ICON = 24.dp
private val TOAST_ACCENT = 3.dp
private const val TOAST_TINT = 0.14f
private const val TOAST_BORDER = 0.55f
private const val SUB_ALPHA = 0.8f

/**
 * The card that says a cue went off: `CUE FIRED 9:45 AM`, the cue, and -- when it put something
 * on screen -- what, with its play count. Drawn in the window's corner over whatever is there.
 *
 * It stays until dismissed. A cue firing is something the operator planned and may want to check
 * happened; a card that fades on its own is one they have to have been looking at.
 */
@Composable
fun CueToast(event: FiredCue, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = AppTheme.colors
    val row = event.row
    val cue = row as? ScheduleItem.CueItem
    val payload = cue?.payload
    // A skipped cue is a warning, not a report: the plan said go and the engine stood aside.
    val tone = if (event.skipped) scheme.error else scheme.tertiary
    Row(
        modifier = modifier
            .width(TOAST_WIDTH)
            // Min intrinsic height, so the accent bar can fill whatever height the text makes.
            .height(IntrinsicSize.Min)
            .clip(AppTheme.shapes.section)
            .background(scheme.surfaceContainerHigh)
            .border(1.dp, tone.copy(alpha = TOAST_BORDER), AppTheme.shapes.section),
    ) {
        Box(Modifier.width(TOAST_ACCENT).fillMaxHeight().background(tone))
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier.weight(1f).padding(
                start = spacing10,
                end = spacing08,
                top = spacing08,
                bottom = spacing08,
            ),
        ) {
            Box(
                Modifier
                    .size(TOAST_ICON)
                    .clip(AppTheme.shapes.tile)
                    .background(tone.copy(alpha = TOAST_TINT)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = tone,
                    modifier = Modifier.size(13.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing02)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing06),
                ) {
                    Text(
                        text = stringResource(
                            if (event.skipped) {
                                Res.string.calendar_cue_skipped_title
                            } else {
                                Res.string.calendar_cue_fired_title
                            },
                        ).uppercase(),
                        style = overlineStyle().copy(fontSize = AppTheme.typography.micro.fontSize),
                        color = tone,
                        maxLines = 1,
                    )
                    Text(
                        text = clockText(event.at, LocalUse24HourClock.current),
                        style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = if (cue != null) cue.label.ifBlank { cueActionLabel(cue.action) } else row.displayText,
                    style = AppTheme.typography.body.copy(fontSize = AppTheme.typography.caption.fontSize),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (payload != null) ToastTarget(payload, cue.plays)
                if (event.skipped) {
                    Text(
                        text = stringResource(Res.string.calendar_cue_skipped_reason),
                        style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                icon = painterResource(IconRes.drawable.ic_close),
                contentDescription = stringResource(Res.string.calendar_cue_toast_close),
                onClick = onDismiss,
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/** `loops` or `×3` for a payload with a run to play; nothing for a single play or an item without one. */
@Composable
private fun playsLabel(plays: Int, canRepeat: Boolean): String? = when {
    !canRepeat || plays == 1 -> null
    plays == LOOP_FOREVER -> stringResource(Res.string.calendar_cue_loops)
    else -> stringResource(Res.string.calendar_cue_times, plays)
}

/** `→ Sunday announcements · loops`: what the cue put on screen, and how many times it plays. */
@Composable
private fun ToastTarget(payload: ScheduleItem, plays: Int) {
    val scheme = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(9.dp),
        )
        Text(
            text = payload.displayText,
            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
            color = scheme.onSurfaceVariant.copy(alpha = SUB_ALPHA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        playsLabel(plays, payload.canPlayRepeatedly())?.let { label ->
            Text(
                text = label,
                style = AppTheme.typography.captionSmall.copy(fontSize = AppTheme.typography.micro.fontSize),
                fontWeight = FontWeight.Bold,
                color = scheme.tertiary,
                maxLines = 1,
                modifier = Modifier
                    .clip(AppTheme.shapes.tag)
                    .background(scheme.tertiary.copy(alpha = TOAST_TINT))
                    .padding(horizontal = spacing04, vertical = spacing01),
            )
        }
    }
}
