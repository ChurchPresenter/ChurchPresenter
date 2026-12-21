package org.churchpresenter.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_add_service
import org.churchpresenter.calendar.generated.resources.calendar_day_no_services
import org.churchpresenter.calendar.generated.resources.calendar_day_services_one
import org.churchpresenter.calendar.generated.resources.calendar_day_services_other
import org.churchpresenter.calendar.generated.resources.calendar_edit_service
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.ServiceKind
import org.churchpresenter.calendar.model.ServiceRepeat
import org.churchpresenter.calendar.model.clockText
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.raised
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The selected day's heading — `Sunday, 20 September 2026`, in the machine's own locale. */
private val DAY_HEADING: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

/**
 * The day's header and its service chips.
 *
 * A day can hold several services — a morning and an evening, a Sunday and a wedding — so the chips
 * are a scrolling row rather than one header. Each is the design's split control: the body selects
 * the service, the 26dp tail edits it.
 */
@Composable
fun DayPane(
    date: LocalDate,
    services: List<PlannedService>,
    selectedServiceId: String?,
    onSelectService: (String) -> Unit,
    onAddService: () -> Unit,
    onEditService: (PlannedService) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = AppTheme.colors
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CalendarMetrics.dayHeaderHeight)
                .background(scheme.surface)
                .padding(horizontal = spacing12, vertical = spacing06),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = date.format(DAY_HEADING.withLocale(Locale.getDefault())),
                    style = AppTheme.typography.subtitle.copy(fontSize = AppTheme.typography.body.fontSize),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dayServicesLabel(services.size),
                    style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AddServiceButton(onClick = onAddService)
        }

        if (services.isEmpty()) return@Column

        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing06),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing12, vertical = spacing08),
        ) {
            services.forEach { service ->
                ServiceChip(
                    service = service,
                    isSelected = service.id == selectedServiceId,
                    onClick = { onSelectService(service.id) },
                    onEdit = { onEditService(service) },
                )
            }
        }
    }
}

@Composable
internal fun AddServiceButton(onClick: () -> Unit) {
    StandardButton(
        text = stringResource(Res.string.calendar_add_service),
        onClick = onClick,
        icon = painterResource(IconRes.drawable.ic_add),
    )
}

@Composable
private fun dayServicesLabel(count: Int): String = when (count) {
    0 -> stringResource(Res.string.calendar_day_no_services)
    1 -> stringResource(Res.string.calendar_day_services_one, count)
    else -> stringResource(Res.string.calendar_day_services_other, count)
}

/**
 * One service, as the design's split chip: an accent bar in its kind's color, the name and its
 * meta, and an edit tail divided from the body by a single rule.
 *
 * **One bordered container, not two.** The obvious build — a bordered body beside a bordered tail —
 * draws three lines where the design has two (a perimeter and one divider), and leaves the body
 * sized to its text while the tail is pinned to the chip height, so the tail hangs below it. The
 * perimeter is drawn once on the outer row and both halves fill its height.
 */
@Composable
private fun ServiceChip(
    service: PlannedService,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
) {
    val scheme = AppTheme.colors
    val kind = ServiceKind.from(service.kind)
    val palette = elevationPalette()
    // A raised key, lit in the selected fill while it is the service being shown.
    val fill = if (isSelected) palette.selected else palette.key
    val ink = fill.ink
    val meta = fill.ink.copy(alpha = META_ALPHA)
    val border = fill.ink.copy(alpha = DIVIDER_ALPHA)
    val shape = AppTheme.shapes.row

    Row(
        modifier = Modifier
            .height(CalendarMetrics.serviceChipHeight)
            .raised(shape, fill, palette, lift = 2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier
                .fillMaxHeight()
                .chipClick(onClick = onClick)
                .padding(start = spacing10, end = spacing08),
        ) {
            Box(
                Modifier
                    .size(width = CalendarMetrics.accentBarWidth, height = CalendarMetrics.chipAccentHeight)
                    .clip(AppTheme.shapes.mark)
                    .background(kindColor(kind)),
            )
            Column {
                // The bold name, drawn clear underneath, holds the chip at its selected width, so
                // picking a service does not shift the chips beside it.
                Box {
                    Text(
                        text = service.name,
                        style = AppTheme.typography.body.copy(fontSize = AppTheme.typography.caption.fontSize),
                        fontWeight = FontWeight.Bold,
                        color = Color.Transparent,
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                    Text(
                        text = service.name,
                        style = AppTheme.typography.body.copy(fontSize = AppTheme.typography.caption.fontSize),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing02),
                ) {
                    Text(
                        text = clockText(service.startTime, LocalUse24HourClock.current) +
                            " \u00b7 " + itemCountLabel(service.contentItems().size),
                        style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.micro.fontSize),
                        color = meta,
                        maxLines = 1,
                    )
                    // A series member says so in its meta line, the way the design marks it, so
                    // one Sunday looks different from the fourteen it was planned with.
                    if (service.isInSeries()) {
                        Icon(
                            Icons.Filled.Repeat,
                            contentDescription = null,
                            tint = meta,
                            modifier = Modifier.size(REPEAT_MARK),
                        )
                        Text(
                            text = repeatLabel(ServiceRepeat.from(service.repeat)),
                            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.micro.fontSize),
                            color = meta,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(border))
        Box(Modifier.fillMaxHeight().padding(horizontal = spacing02), contentAlignment = Alignment.Center) {
            Tooltip(stringResource(Res.string.calendar_edit_service)) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_edit),
                    contentDescription = stringResource(Res.string.calendar_edit_service),
                    onClick = onEdit,
                    size = IconButtonSize.Small,
                    hierarchy = ButtonHierarchy.Tertiary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
    }
}

private const val META_ALPHA = 0.8f
private const val DIVIDER_ALPHA = 0.18f
private val REPEAT_MARK = 9.dp
