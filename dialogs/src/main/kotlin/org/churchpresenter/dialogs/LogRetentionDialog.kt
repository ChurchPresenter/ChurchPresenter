package org.churchpresenter.dialogs

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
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
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.list.ListRow
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_check
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing16

private val DIALOG_WIDTH = 360.dp
private const val DAYS_IN_A_YEAR = 365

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
        Column(Modifier.fillMaxWidth().padding(spacing16)) {
            FieldLabel(stringResource(Res.string.log_retention_keep))
            Spacer(Modifier.height(6.dp))
            Column(Modifier.selectableGroup()) {
                CHOICES.forEach { choice -> RetentionRow(choice, choice == days) { onSelect(choice) } }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(Res.string.log_retention_note),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RetentionRow(choice: Int, selected: Boolean, onClick: () -> Unit) {
    ListRow(
        headline = retentionLabel(choice),
        onClick = onClick,
        // A choice among five, read as one: the row is a radio button to a screen reader.
        modifier = Modifier.fillMaxWidth().semantics {
            role = Role.RadioButton
            this.selected = selected
        },
        trailing = if (selected) {
            {
                Icon(
                    painterResource(IconRes.drawable.ic_check),
                    contentDescription = null,
                    tint = AppTheme.colors.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        } else {
            null
        },
        selected = selected,
    )
}

@Composable
private fun retentionLabel(choice: Int): String = when (choice) {
    LOG_RETENTION_FOREVER -> stringResource(Res.string.log_retention_forever)
    DAYS_IN_A_YEAR -> stringResource(Res.string.log_retention_year)
    else -> stringResource(Res.string.log_retention_days, choice)
}
