package org.churchpresenter.appsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_info
import org.churchpresenter.profiles.FileManager
import org.churchpresenter.profiles.SettingsCardBadge
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.browse_directory
import org.churchpresenter.strings.generated.resources.detected_files_label
import org.churchpresenter.strings.generated.resources.setup_folder_linked
import org.churchpresenter.strings.generated.resources.setup_folder_linked_count
import org.churchpresenter.strings.generated.resources.setup_open_converter
import org.churchpresenter.strings.generated.resources.shortcut_unbound
import org.churchpresenter.strings.generated.resources.system_storage_status_not_found
import org.churchpresenter.strings.generated.resources.system_storage_status_read_only
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** A bordered block on a step: the wizard's one card look. */
@Composable
internal fun WizardCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = AppTheme.shapes.card
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .background(AppTheme.colors.surfaceContainer)
            .padding(horizontal = spacing16, vertical = spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing10),
        content = content,
    )
}

/**
 * A content folder as steps 4 and 5 show it: its name and state, the path with Browse…, then
 * whatever the step puts under it.
 *
 * @param linkedDetail what a usable folder holds, added to the Linked chip; null says only Linked.
 * @param onPathChange called with the folder the person picked.
 */
@Composable
internal fun WizardFolderCard(
    title: String,
    icon: DrawableResource,
    tint: Color,
    path: String,
    status: DirStatus,
    linkedDetail: String?,
    fileManager: FileManager,
    onPathChange: (String) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    WizardCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing10),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(AppTheme.shapes.control)
                    .background(tint.copy(alpha = FOLDER_TILE_ALPHA)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = tint,
                )
            }
            Text(
                text = title,
                style = AppTheme.typography.reading,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            FolderStatusChip(status, linkedDetail)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            StoragePathField(path, status, modifier = Modifier.weight(1f))
            StandardButton(
                text = stringResource(Res.string.browse_directory),
                onClick = {
                    scope.launch { fileManager.chooseDirectory(currentDirectory = path)?.let(onPathChange) }
                },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
        content()
    }
}

/** The pill in a folder card's corner: Linked, Not set, or what is wrong with the folder. */
@Composable
internal fun FolderStatusChip(status: DirStatus, linkedDetail: String?) {
    val colors = AppTheme.colors
    when (status) {
        DirStatus.WRITABLE -> SettingsCardBadge(
            text = linkedDetail?.let { stringResource(Res.string.setup_folder_linked_count, it) }
                ?: stringResource(Res.string.setup_folder_linked),
            container = colors.successContainer,
            content = colors.onSuccessContainer,
        )
        DirStatus.NOT_SET -> SettingsCardBadge(
            stringResource(Res.string.shortcut_unbound),
            colors.warningContainer,
            colors.onWarningContainer,
        )
        DirStatus.READ_ONLY -> SettingsCardBadge(
            stringResource(Res.string.system_storage_status_read_only),
            colors.warningContainer,
            colors.onWarningContainer,
        )
        DirStatus.NOT_FOUND, DirStatus.INVALID -> SettingsCardBadge(
            stringResource(Res.string.system_storage_status_not_found),
            colors.errorContainer,
            colors.onErrorContainer,
        )
        DirStatus.CHECKING -> Unit
    }
}

/** What a folder card found: "Detected:" then the files or books, folded to one line. */
@Composable
internal fun WizardDetected(chips: List<String>, resetKey: Any?) {
    CollapsibleChipRow(
        chips = chips,
        resetKey = resetKey,
        lead = {
            Text(
                text = stringResource(Res.string.detected_files_label),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant,
            )
        },
    )
}

/** A thin rule between the parts of one card. */
@Composable
internal fun WizardCardRule() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppTheme.colors.outlineVariant),
    )
}

/** Muted body text inside a card. */
@Composable
internal fun WizardCardText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = modifier,
    )
}

/**
 * The card that sends someone with files in another format to the Converter.
 *
 * @param below what follows the body, such as the apps it reads.
 */
@Composable
internal fun ConverterCard(
    title: String,
    body: String,
    onOpenConverter: () -> Unit,
    below: (@Composable () -> Unit)? = null,
) {
    WizardCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing02)) {
                Text(
                    text = title,
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.onSurface,
                )
                WizardCardText(body)
            }
            StandardButton(
                text = stringResource(Res.string.setup_open_converter),
                onClick = onOpenConverter,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
        below?.invoke()
    }
}

/**
 * The closing line of a step that says where its settings live afterwards.
 *
 * @param template the sentence, with `%1$s`, `%2$s`… where each of [places] goes.
 * @param places the Settings paths, drawn in bold.
 */
@Composable
internal fun LaterNote(template: String, vararg places: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_info),
            contentDescription = null,
            modifier = Modifier.padding(top = spacing01).size(15.dp),
            tint = AppTheme.colors.onSurfaceVariant,
        )
        Text(
            text = withBoldPlaces(template, places.toList(), AppTheme.colors.onSurface),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

/** [template] with each `%n$s` replaced by the matching entry of [places], in bold. */
internal fun withBoldPlaces(template: String, places: List<String>, boldColor: Color): AnnotatedString =
    buildAnnotatedString {
        var last = 0
        PLACEHOLDER.findAll(template).forEach { match ->
            append(template.substring(last, match.range.first))
            val place = places.getOrNull(match.groupValues[1].toInt() - 1).orEmpty()
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor)) { append(place) }
            last = match.range.last + 1
        }
        append(template.substring(last))
    }

private val PLACEHOLDER = Regex("%(\\d)\\\$s")

private const val FOLDER_TILE_ALPHA = 0.16f
