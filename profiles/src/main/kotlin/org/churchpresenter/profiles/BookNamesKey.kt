package org.churchpresenter.profiles

import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.StandardButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.composables.SCANNING_ROW_TAG
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.book_names
import org.churchpresenter.strings.generated.resources.book_names_custom
import org.churchpresenter.strings.generated.resources.book_names_edited
import org.churchpresenter.strings.generated.resources.book_names_from_file
import org.churchpresenter.strings.generated.resources.book_names_not_set
import org.churchpresenter.strings.generated.resources.book_names_partly_set
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/** The Book names key of a translation's row, and the dialog it opens. */
@Composable
internal fun BookNamesButton(
    translationName: String,
    abbreviation: String,
    storageDirectory: String,
    fileName: String,
    overrides: Map<Int, String>,
    onSave: (Map<Int, String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val module = rememberModuleBookNames(storageDirectory, fileName)
    var open by remember(fileName) { mutableStateOf(false) }
    BookNamesKey(
        status = module?.let { bookNamesStatus(it.names.isNotEmpty(), overrides.size) },
        onClick = { open = true },
        modifier = modifier,
    )
    if (open && module != null) {
        BookNamesDialog(
            translationName = translationName,
            abbreviation = abbreviation,
            module = module,
            overrides = overrides,
            onSave = { saved ->
                onSave(saved)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

@Composable
internal fun BookNamesKey(status: BookNamesStatus?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val needsNames = status is BookNamesStatus.NotSet || status is BookNamesStatus.PartlySet
    val scanning = if (status == null) Modifier.testTag(SCANNING_ROW_TAG) else Modifier
    Row(
        modifier = modifier.then(scanning),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        StandardButton(
            text = stringResource(Res.string.book_names),
            onClick = onClick,
            hierarchy = ButtonHierarchy.Secondary,
            intent = if (needsNames) ButtonIntent.Warning else ButtonIntent.Neutral,
            enabled = status != null,
        )
        status?.let { StatusLine(it) }
    }
}

@Composable
private fun StatusLine(status: BookNamesStatus) {
    val color = when (status) {
        BookNamesStatus.FromFile -> AppTheme.colors.success
        is BookNamesStatus.Edited, BookNamesStatus.Custom -> AppTheme.colors.primary
        BookNamesStatus.NotSet, is BookNamesStatus.PartlySet -> AppTheme.colors.warning
    }
    val text = when (status) {
        BookNamesStatus.FromFile -> stringResource(Res.string.book_names_from_file)
        is BookNamesStatus.Edited -> stringResource(Res.string.book_names_edited, status.count)
        BookNamesStatus.NotSet -> stringResource(Res.string.book_names_not_set)
        is BookNamesStatus.PartlySet -> stringResource(Res.string.book_names_partly_set, status.count)
        BookNamesStatus.Custom -> stringResource(Res.string.book_names_custom)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(
            text = text,
            color = color,
            fontSize = AppTheme.typography.caption.fontSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
