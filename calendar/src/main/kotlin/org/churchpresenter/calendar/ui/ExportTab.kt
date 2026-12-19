package org.churchpresenter.calendar.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_export_church_address
import org.churchpresenter.calendar.generated.resources.calendar_export_church_name
import org.churchpresenter.calendar.generated.resources.calendar_export_logo
import org.churchpresenter.calendar.generated.resources.calendar_export_logo_choose
import org.churchpresenter.calendar.generated.resources.calendar_export_logo_none
import org.churchpresenter.calendar.generated.resources.calendar_export_logo_remove
import org.churchpresenter.calendar.generated.resources.calendar_export_logo_sub
import org.churchpresenter.calendar.generated.resources.calendar_export_note
import org.churchpresenter.calendar.generated.resources.calendar_export_public_heading
import org.churchpresenter.calendar.generated.resources.calendar_export_public_note
import org.churchpresenter.calendar.generated.resources.calendar_export_sections_empty
import org.churchpresenter.calendar.model.PdfExportSettings
import org.churchpresenter.calendar.model.SectionStyle
import org.jetbrains.compose.resources.stringResource
import java.io.File
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_close
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.hosanna.composables.model.SwitchLayout
import org.churchpresenter.hosanna.composables.selection.Switch
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04

private val LOGO_PREVIEW = 44.dp
private val TEXT_FIELD = 300.dp

@Composable
internal fun ExportTab(
    settings: PdfExportSettings,
    sections: List<SectionStyle>,
    onChange: (PdfExportSettings) -> Unit,
    onChooseLogo: () -> Unit,
) {
    Text(
        text = stringResource(Res.string.calendar_export_note),
        style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.captionSmall.fontSize,
            lineHeight = 16.sp),
        color = AppTheme.colors.onSurfaceVariant,
    )
    LogoRow(settings.logoPath, onChooseLogo, onRemove = { onChange(settings.copy(logoPath = "")) })
    TextRow(
        title = stringResource(Res.string.calendar_export_church_name),
        value = settings.churchName,
        onCommit = { onChange(settings.copy(churchName = it.trim())) },
    )
    TextRow(
        title = stringResource(Res.string.calendar_export_church_address),
        value = settings.churchAddress,
        onCommit = { onChange(settings.copy(churchAddress = it.trim())) },
    )

    SheetOverline(stringResource(Res.string.calendar_export_public_heading), Modifier)
    Text(
        text = stringResource(Res.string.calendar_export_public_note),
        style = AppTheme.typography.caption.copy(fontSize = AppTheme.typography.captionSmall.fontSize,
            lineHeight = 16.sp),
        color = AppTheme.colors.onSurfaceVariant,
    )
    if (sections.isEmpty()) {
        SettingCard { CardText(title = stringResource(Res.string.calendar_export_sections_empty), subtitle = null) }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
        sections.forEach { section ->
            SettingCard(verticalPadding = 5.dp) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(AppTheme.shapes.badge)
                        .background(parseHex(section.colorHex))
                )
                Switch(
                    checked = settings.isStaffOnly(section.name),
                    onCheckedChange = { onChange(settings.withStaffOnly(section.name, it)) },
                    label = section.name,
                    modifier = Modifier.weight(1f),
                    layout = SwitchLayout.Row,
                )
            }
        }
    }
}

@Composable
private fun LogoRow(path: String, onChoose: () -> Unit, onRemove: () -> Unit) {
    val scheme = AppTheme.colors
    val preview = rememberThumbnail(path).value
    SettingCard {
        Box(
            Modifier
                .size(LOGO_PREVIEW)
                .clip(AppTheme.shapes.tile)
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant, AppTheme.shapes.tile),
            contentAlignment = Alignment.Center,
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(LOGO_PREVIEW - 6.dp),
                )
            } else {
                Icon(Icons.Filled.Image, contentDescription = null, tint = scheme.onSurfaceVariant)
            }
        }
        CardText(
            title = stringResource(Res.string.calendar_export_logo),
            subtitle = if (path.isBlank()) {
                stringResource(Res.string.calendar_export_logo_none)
            } else {
                File(path).name
            } + " · " + stringResource(Res.string.calendar_export_logo_sub),
        )
        StandardButton(
            text = stringResource(Res.string.calendar_export_logo_choose),
            onClick = onChoose,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Default,
        )
        if (path.isNotBlank()) {
            Tooltip(stringResource(Res.string.calendar_export_logo_remove)) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.calendar_export_logo_remove),
                    onClick = onRemove,
                    size = IconButtonSize.Small,
                    intent = ButtonIntent.Critical,
                )
            }
        }
    }
}

@Composable
private fun TextRow(title: String, value: String, onCommit: (String) -> Unit) {
    var draft by remember(value) { mutableStateOf(value) }
    SettingCard {
        CardText(title = title, subtitle = null)
        key(value) {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier
                    .width(TEXT_FIELD)
                    .commitOnExit(draft != value) { onCommit(draft) },
            )
        }
    }
}
