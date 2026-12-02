package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_export_pdf
import org.churchpresenter.calendar.generated.resources.calendar_export_public
import org.churchpresenter.calendar.generated.resources.calendar_export_public_sub
import org.churchpresenter.calendar.generated.resources.calendar_export_staff
import org.churchpresenter.calendar.generated.resources.calendar_export_staff_sub
import org.churchpresenter.calendar.model.PdfAudience
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.MenuEntry

/**
 * Export: the copy to export, picked from the public and the staff copy -- picking one exports it
 * -- and the button that exports the copy last chosen.
 */
@Composable
internal fun ExportSplitButton(
    audience: PdfAudience,
    onExport: (PdfAudience) -> Unit,
) {
    val entries = PdfAudience.entries.map { entry ->
        MenuEntry.Item(
            key = entry.name,
            label = audienceLabel(entry),
            supporting = stringResource(
                if (entry == PdfAudience.PUBLIC) {
                    Res.string.calendar_export_public_sub
                } else {
                    Res.string.calendar_export_staff_sub
                }
            ),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Dropdown(
            entries = entries,
            selectedKey = audience.name,
            onSelect = { key -> onExport(PdfAudience.valueOf(key)) },
            modifier = Modifier.width(AUDIENCE_WIDTH),
        )
        StandardButton(
            text = stringResource(Res.string.calendar_export_pdf),
            onClick = { onExport(audience) },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
            icon = rememberVectorPainter(Icons.Filled.PictureAsPdf),
        )
    }
}

@Composable
private fun audienceLabel(audience: PdfAudience): String = stringResource(
    if (audience == PdfAudience.PUBLIC) Res.string.calendar_export_public else Res.string.calendar_export_staff
)

private val AUDIENCE_WIDTH = 120.dp
