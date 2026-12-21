package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_cancel
import org.churchpresenter.calendar.generated.resources.calendar_copy_include_cues
import org.churchpresenter.calendar.generated.resources.calendar_include
import org.churchpresenter.calendar.generated.resources.calendar_save_template_sub
import org.churchpresenter.calendar.generated.resources.calendar_save_template_title
import org.churchpresenter.calendar.generated.resources.calendar_template_footer
import org.churchpresenter.calendar.generated.resources.calendar_template_include_cues_sub
import org.churchpresenter.calendar.generated.resources.calendar_template_include_items
import org.churchpresenter.calendar.generated.resources.calendar_template_include_items_sub
import org.churchpresenter.calendar.generated.resources.calendar_template_include_sections
import org.churchpresenter.calendar.generated.resources.calendar_template_include_sections_sub
import org.churchpresenter.calendar.generated.resources.calendar_template_name
import org.churchpresenter.calendar.generated.resources.calendar_template_replace_note
import org.churchpresenter.calendar.generated.resources.calendar_template_save
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.calendar.model.SavedTemplate
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate

private val SHEET_WIDTH = 410.dp

/**
 * Names the template **Template** is about to save from [service], and picks what goes in it.
 *
 * Laid out to the design: the name, pre-filled with the service's so accepting it is one click,
 * a warning when that name is already taken, and an `Include` list.
 */
@Composable
fun TemplateSheet(
    service: PlannedService,
    date: LocalDate,
    existing: List<SavedTemplate>,
    onSave: (name: String, includeSections: Boolean, includeItems: Boolean, includeCues: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(service) { mutableStateOf(service.name) }
    var sections by remember(service) { mutableStateOf(true) }
    var items by remember(service) { mutableStateOf(true) }
    var cues by remember(service) { mutableStateOf(true) }
    val trimmed = name.trim()
    val replaces = existing.any { it.name.equals(trimmed, ignoreCase = true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SheetScaffold(
            title = stringResource(Res.string.calendar_save_template_title),
            subtitle = stringResource(Res.string.calendar_save_template_sub, service.name, shortDate(date)),
            icon = Icons.Filled.Dashboard,
            width = SHEET_WIDTH,
            onDismiss = onDismiss,
            footer = {
                Text(
                    text = stringResource(Res.string.calendar_template_footer),
                    style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                    color = AppTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StandardButton(
                    text = stringResource(Res.string.calendar_cancel),
                    onClick = onDismiss,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
                StandardButton(
                    text = stringResource(Res.string.calendar_template_save),
                    onClick = { onSave(trimmed, sections, items, cues) },
                    enabled = trimmed.isNotEmpty() && (sections || items || cues),
                )
            },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing12),
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing12),
            ) {
                Column {
                    FieldLabel(stringResource(Res.string.calendar_template_name))
                    Spacer(Modifier.height(5.dp))
                    TextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth())
                    if (replaces) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = stringResource(Res.string.calendar_template_replace_note),
                            style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.overline.fontSize),
                            color = AppTheme.colors.tertiary,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
                    FieldLabel(stringResource(Res.string.calendar_include))
                    Spacer(Modifier.height(2.dp))
                    IncludeRow(
                        label = stringResource(Res.string.calendar_template_include_sections),
                        sub = stringResource(Res.string.calendar_template_include_sections_sub),
                        on = sections,
                        onToggle = { sections = !sections },
                    )
                    IncludeRow(
                        label = stringResource(Res.string.calendar_template_include_items),
                        sub = stringResource(Res.string.calendar_template_include_items_sub),
                        on = items,
                        onToggle = { items = !items },
                    )
                    IncludeRow(
                        label = stringResource(Res.string.calendar_copy_include_cues),
                        sub = stringResource(Res.string.calendar_template_include_cues_sub),
                        on = cues,
                        onToggle = { cues = !cues },
                    )
                }
            }
        }
    }
}
