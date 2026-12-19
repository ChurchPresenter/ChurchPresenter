package org.churchpresenter.converter.ui

import org.churchpresenter.hosanna.composables.interaction.tabClick
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.theme.AppRadius
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextDecoration
import org.churchpresenter.theme.DefaultAppShapes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.hosanna.composables.progress.LinearProgress
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing24

internal val CardShape = DefaultAppShapes.card
internal val FieldShape = DefaultAppShapes.control
private val TileShape = DefaultAppShapes.tile

/** A file (or folder) shown inside [SelectedFilesCard]. */
data class SelectedEntry(val name: String, val meta: String)

/** Square tile carrying a format's two-letter initials, as used by the source rail and header. */
@Composable
fun SourceInitialsTile(initials: String, selected: Boolean, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(TileShape)
            .background(
                if (selected) AppTheme.colors.primaryContainer
                else AppTheme.colors.surfaceContainerHighest
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials,
            style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) AppTheme.colors.onPrimaryContainer
            else AppTheme.colors.onSurfaceVariant
        )
    }
}

/** Uppercase section caption with a hairline running to the end of the row. */
@Composable
fun RailGroupLabel(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing04, end = spacing04, top = spacing04, bottom = spacing06,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06)
    ) {
        Text(
            label.uppercase(),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant
        )
        Box(Modifier.weight(1f).height(1.dp).background(AppTheme.colors.outlineVariant))
    }
}

/** One selectable format row in the "Convert from" rail. */
@Composable
fun SourceRailRow(source: SongSource, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(FieldShape)
            .background(if (selected) AppTheme.colors.surfaceContainerHigh else Color.Transparent)
            .border(
                1.dp,
                if (selected) AppTheme.colors.primary else Color.Transparent,
                FieldShape
            )
            .rowClick(onClick = onClick)
            .padding(horizontal = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08)
    ) {
        SourceInitialsTile(source.initials, selected, 25.dp)
        Text(
            source.name,
            style = AppTheme.typography.caption.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = AppTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            source.ext,
            style = AppTheme.typography.captionSmall.copy(fontFamily = AppTheme.typography.code.fontFamily),
            color = AppTheme.colors.onSurfaceVariant
        )
    }
}

/**
 * Compact tab strip: left-aligned text tabs on a 40dp bar, the selected one carrying a 2dp underline
 * that sits on the bar's bottom hairline. Deliberately not Material's `PrimaryTabRow`, which
 * stretches every tab to an equal share of the window and stacks an icon above the label — far too
 * heavy for a four-tab utility.
 */
@Composable
fun ConverterTabRow(tabs: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val indicator = AppTheme.colors.primary
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.surfaceContainerLow)
                .padding(horizontal = spacing06)
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .tabClick { onSelect(index) }
                        // Drawn, not laid out: an indicator child with fillMaxWidth() would expand
                        // to the row's constraints and stretch this tab across the whole window,
                        // pushing the other tabs off-screen.
                        .drawBehind {
                            if (!selected) return@drawBehind
                            val thickness = 2.dp.toPx()
                            drawRect(
                                color = indicator,
                                topLeft = Offset(0f, size.height - thickness),
                                size = Size(size.width, thickness)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        title,
                        style = AppTheme.typography.caption.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) AppTheme.colors.onSurface
                        else AppTheme.colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing16)
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.colors.outlineVariant))
    }
}

/**
 * Foot of the source rail: how to get a format added that isn't listed. The rail only ever shows
 * formats that actually convert, so this is the only place the missing ones are acknowledged.
 */
@Composable
fun RequestFormatNote() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FieldShape)
            .background(AppTheme.colors.surfaceContainerHigh)
            .border(1.dp, AppTheme.colors.outlineVariant, FieldShape)
            .padding(horizontal = spacing10, vertical = spacing10)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing06)) {
            Icon(
                Icons.Default.Info, null, Modifier.size(13.dp),
                tint = AppTheme.colors.primary
            )
            Text(
                Strings.requestFormatTitle,
                style = AppTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            Strings.requestFormatBody,
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant
        )
    }
}

/** Small monospace pill used for the source/target extensions in the panel header. */
@Composable
fun ExtensionBadge(text: String, emphasized: Boolean = false) {
    Panel(
        shape = AppTheme.shapes.swatch,
        color = if (emphasized) AppTheme.colors.primaryContainer
        else AppTheme.colors.surfaceContainerHigh,
        border = null
    ) {
        Text(
            text,
            style = AppTheme.typography.captionSmall.copy(fontFamily = AppTheme.typography.code.fontFamily),
            color = if (emphasized) AppTheme.colors.onPrimaryContainer
            else AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = spacing06, vertical = spacing01)
        )
    }
}

/** Numbered step heading; the badge turns into a check once the step is satisfied. */
@Composable
fun StepHeader(index: Int, complete: Boolean, label: String, hint: String = "") {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        modifier = Modifier.padding(bottom = spacing08)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                    if (complete) AppTheme.colors.primary
                    else AppTheme.colors.surfaceContainerHighest
                ),
            contentAlignment = Alignment.Center
        ) {
            if (complete) {
                Icon(
                    Icons.Default.Check, null, Modifier.size(12.dp),
                    tint = AppTheme.colors.onPrimary
                )
            } else {
                Text(
                    index.toString(),
                    style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.Bold),
                    color = AppTheme.colors.onSurfaceVariant
                )
            }
        }
        Text(
            label,
            style = AppTheme.typography.body.copy(fontWeight = FontWeight.SemiBold)
        )
        if (hint.isNotEmpty()) {
            Text(hint, style = AppTheme.typography.caption, color = AppTheme.colors.onSurfaceVariant)
        }
    }
}

private fun Modifier.dashedOutline(color: Color, cornerRadius: Dp) = drawBehind {
    val stroke = Stroke(
        width = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
    )
    val inset = stroke.width / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke.width, size.height - stroke.width),
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = stroke
    )
}

/** Dashed placeholder shown until source files are chosen. */
@Composable
fun FileDropZone(
    prompt: String,
    accepts: String,
    actions: @Composable RowScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.surfaceContainerLow)
            .dashedOutline(AppTheme.colors.outlineVariant, AppRadius.FileDropOutline)
            .padding(vertical = spacing24, horizontal = spacing16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing12)
    ) {
        Icon(
            Icons.Default.Folder, null, Modifier.size(26.dp),
            tint = AppTheme.colors.onSurfaceVariant
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(prompt, style = AppTheme.typography.body)
            Text(
                accepts,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08), content = actions)
    }
}

/** Summary strip plus a scrollable list of what is currently selected. */
@Composable
fun SelectedFilesCard(
    summary: String,
    entries: List<SelectedEntry>,
    onChange: () -> Unit,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.surfaceContainer)
            .border(1.dp, AppTheme.colors.outlineVariant, CardShape)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing08),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08)
        ) {
            Box(
                Modifier.size(7.dp).clip(CircleShape).background(AppTheme.colors.primary)
            )
            Text(
                summary,
                style = AppTheme.typography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            StandardButton(
                text = Strings.change,
                onClick = onChange,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
            StandardButton(
                text = Strings.clear,
                onClick = onClear,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.colors.outlineVariant))
        LazyColumn(modifier = Modifier.heightIn(max = 118.dp).padding(spacing06)) {
            items(entries.size) { index ->
                val entry = entries[index]
                Row(
                    modifier = Modifier.fillMaxWidth().height(26.dp).padding(horizontal = spacing06),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing08)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.InsertDriveFile, null, Modifier.size(11.dp),
                        tint = AppTheme.colors.onSurfaceVariant
                    )
                    Text(
                        entry.name,
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        entry.meta,
                        style = AppTheme.typography.captionSmall,
                        color = AppTheme.colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Read-only destination path with a Browse button, and an optional "pick a folder" warning. */
@Composable
fun DestinationRow(
    path: String,
    chosen: Boolean,
    warning: String?,
    onBrowse: () -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(FieldShape)
                    .background(AppTheme.colors.surfaceContainerHigh)
                    .border(
                        1.dp,
                        if (warning != null) AppTheme.colors.error
                        else AppTheme.colors.outlineVariant,
                        FieldShape
                    )
                    .padding(horizontal = spacing10),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08)
            ) {
                Icon(
                    Icons.Default.Folder, null, Modifier.size(14.dp),
                    tint = if (chosen) AppTheme.colors.primary
                    else AppTheme.colors.onSurfaceVariant
                )
                Text(
                    path,
                    style = AppTheme.typography.caption,
                    color = if (chosen) AppTheme.colors.onSurface
                    else AppTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StandardButton(
                text = Strings.browse,
                onClick = onBrowse,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
        if (warning != null) {
            Row(
                modifier = Modifier.padding(top = spacing06),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing06)
            ) {
                Icon(
                    Icons.Default.Warning, null, Modifier.size(12.dp),
                    tint = AppTheme.colors.error
                )
                Text(warning, style = AppTheme.typography.caption, color = AppTheme.colors.error)
            }
        }
    }
}

/** Titled card with an accented header strip, used for the standalone tools. */
@Composable
fun SectionCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.surfaceContainerLow)
            .border(1.dp, AppTheme.colors.outlineVariant, CardShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(AppTheme.colors.surfaceContainerHigh),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flush against the card edge, as a left border rather than an inset stripe.
            Box(Modifier.width(3.dp).fillMaxHeight().background(AppTheme.colors.primary))
            Row(
                modifier = Modifier.weight(1f).padding(horizontal = spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08)
            ) {
                Text(
                    title,
                    style = AppTheme.typography.body.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Takes the slack so the title keeps its natural width instead of stretching.
                Text(
                    subtitle,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.colors.outlineVariant))
        Column(
            modifier = Modifier.padding(spacing12),
            verticalArrangement = Arrangement.spacedBy(spacing10),
            content = content
        )
    }
}

/** Bordered checkbox row — the mockup's tappable option tile. */
@Composable
fun OptionToggleRow(
    checked: Boolean,
    label: String,
    enabled: Boolean = true,
    onToggle: () -> Unit
) {
    Checkbox(
        checked = checked,
        onCheckedChange = { onToggle() },
        label = label,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
    )
}

/** Progress label plus bar; a null [fraction] renders an indeterminate bar. */
@Composable
fun ConversionProgressRow(label: String, fraction: Float?) {
    LinearProgress(
        progress = fraction,
        modifier = Modifier.fillMaxWidth(),
        label = label,
        detail = fraction?.let { "${(it * 100).toInt()}%" },
    )
}

/** Rounded "n converted" confirmation pill. */
@Composable
fun DoneChip(label: String) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(AppTheme.colors.primaryContainer)
            .padding(horizontal = spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06)
    ) {
        Icon(
            Icons.Default.CheckCircle, null, Modifier.size(13.dp),
            tint = AppTheme.colors.onPrimaryContainer
        )
        Text(
            label,
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onPrimaryContainer
        )
    }
}

/** Centered icon-and-message placeholder for a results pane with nothing in it yet. */
@Composable
fun EmptyStatePanel(icon: ImageVector, message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing10)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(AppTheme.shapes.well)
                    .background(AppTheme.colors.surfaceContainerHigh)
                    .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.well),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, null, Modifier.size(22.dp),
                    tint = AppTheme.colors.onSurfaceVariant
                )
            }
            Text(
                message,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant
            )
        }
    }
}

/** Struck-through original next to the resulting name, as shown on the Rename tab. */
@Composable
fun RenameExampleCard(before: String, after: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.surfaceContainerLow)
            .border(1.dp, AppTheme.colors.outlineVariant, CardShape)
            .padding(horizontal = spacing12, vertical = spacing12)
    ) {
        Text(
            Strings.exampleLabel.uppercase(),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant
        )
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing10)) {
            Text(
                before,
                style = AppTheme.typography.caption.copy(
                    fontFamily = AppTheme.typography.code.fontFamily,
                    textDecoration = TextDecoration.LineThrough
                ),
                color = AppTheme.colors.onSurfaceVariant
            )
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(12.dp),
                tint = AppTheme.colors.onSurfaceVariant
            )
            Text(
                after,
                style = AppTheme.typography.caption.copy(fontFamily = AppTheme.typography.code.fontFamily),
                color = AppTheme.colors.primary
            )
        }
    }
}
