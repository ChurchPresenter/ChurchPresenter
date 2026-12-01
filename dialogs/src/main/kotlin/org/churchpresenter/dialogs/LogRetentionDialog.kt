package org.churchpresenter.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.churchpresenter.calendar.ui.FieldLabel
import org.churchpresenter.calendar.ui.SheetScaffold
import org.churchpresenter.settings.DEFAULT_LOG_RETENTION_DAYS
import org.churchpresenter.settings.LOG_RETENTION_FOREVER
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.log_retention_days
import org.churchpresenter.strings.generated.resources.log_retention_forever
import org.churchpresenter.strings.generated.resources.log_retention_keep
import org.churchpresenter.strings.generated.resources.log_retention_note
import org.churchpresenter.strings.generated.resources.log_retention_subtitle
import org.churchpresenter.strings.generated.resources.log_retention_title
import org.churchpresenter.strings.generated.resources.log_retention_year
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

private val DIALOG_WIDTH = 360.dp
private const val DAYS_IN_A_YEAR = 365
private const val SELECTED_TINT = 0.14f

/** The retention periods offered, shortest first. */
private val CHOICES = listOf(DEFAULT_LOG_RETENTION_DAYS, 90, 180, DAYS_IN_A_YEAR, LOG_RETENTION_FOREVER)

/** Developer menu → Log Retention: how long this computer keeps its logs. A choice applies at once. */
@Composable
fun LogRetentionDialog(days: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LogRetentionDialogContent(days, onSelect, onDismiss)
    }
}

/** The sheet itself, apart from the dialog so it can be composed without one. */
@Composable
fun LogRetentionDialogContent(days: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    // Takes the keyboard as it opens, so Escape closes the sheet without a click inside it first.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    SheetScaffold(
        modifier = Modifier
            .onKeyEvent { event ->
                val escape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                if (escape) onDismiss()
                escape
            }
            .focusRequester(focus)
            .focusable(),
        title = stringResource(Res.string.log_retention_title),
        subtitle = stringResource(Res.string.log_retention_subtitle),
        icon = Icons.Filled.History,
        width = DIALOG_WIDTH,
        onDismiss = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            FieldLabel(stringResource(Res.string.log_retention_keep))
            Spacer(Modifier.height(6.dp))
            Column(Modifier.selectableGroup()) {
                CHOICES.forEach { choice -> RetentionRow(choice, choice == days) { onSelect(choice) } }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(Res.string.log_retention_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RetentionRow(choice: Int, selected: Boolean, onClick: () -> Unit) {
    val shape = AppShape(6.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_TINT) else Color.Transparent,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = retentionLabel(choice),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun retentionLabel(choice: Int): String = when (choice) {
    LOG_RETENTION_FOREVER -> stringResource(Res.string.log_retention_forever)
    DAYS_IN_A_YEAR -> stringResource(Res.string.log_retention_year)
    else -> stringResource(Res.string.log_retention_days, choice)
}
