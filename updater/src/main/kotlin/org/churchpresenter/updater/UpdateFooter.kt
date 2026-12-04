package org.churchpresenter.updater

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.strings.generated.resources.update_dialog_unverified
import org.churchpresenter.strings.generated.resources.update_dialog_dismiss
import org.churchpresenter.strings.generated.resources.update_dialog_download_install
import org.churchpresenter.strings.generated.resources.update_dialog_downloading
import org.churchpresenter.strings.generated.resources.update_dialog_downloading_of
import org.churchpresenter.strings.generated.resources.update_dialog_install_now
import org.churchpresenter.strings.generated.resources.update_dialog_open_page
import org.churchpresenter.strings.generated.resources.update_dialog_ready_to_install
import org.churchpresenter.strings.generated.resources.update_dialog_skip
import org.churchpresenter.strings.generated.resources.update_dialog_view_on_github
import org.churchpresenter.theme.semantic
import org.jetbrains.compose.resources.stringResource
import java.io.File
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_copy
import org.churchpresenter.strings.generated.resources.tooltip_copy_link
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.progress.LinearProgress

private const val PERCENT = 100

/** What the footer can do while an update is on offer, by how far the download has got. */
internal class UpdateFooterActions(
    val onDownload: () -> Unit,
    val onCancel: () -> Unit,
    val onInstall: (File) -> Unit,
    val onSkip: () -> Unit,
    val onDismiss: () -> Unit,
    val onOpenReleasePage: (String) -> Unit,
)

/**
 * The footer: Skip, Later and Download before anything is fetched; a progress bar and Cancel while it
 * downloads; Ready to install with Later and Install Now once it has; and the release page, with its
 * address to copy, when there is nothing this window can install.
 */
@Composable
internal fun UpdateFooter(
    info: UpdateInfo,
    downloadState: DownloadState,
    actions: UpdateFooterActions,
    copyText: (String) -> Unit,
) {
    FooterRow {
        when {
            downloadState is DownloadState.Downloading -> {
                DownloadBar(downloadState.progress, info.downloadSize, Modifier.weight(1f))
                StandardButton(
                    text = stringResource(Res.string.cancel),
                    onClick = actions.onCancel,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
            }
            downloadState is DownloadState.Done -> {
                ReadyToInstall(Modifier.weight(1f))
                StandardButton(
                    text = stringResource(Res.string.update_dialog_dismiss),
                    onClick = actions.onDismiss,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
                StandardButton(
                    text = stringResource(Res.string.update_dialog_install_now),
                    onClick = { actions.onInstall(downloadState.file) },
                    intent = ButtonIntent.Success,
                )
            }
            downloadState is DownloadState.Error || info.downloadUrl == null -> {
                val error = downloadState as? DownloadState.Error
                Text(
                    if (error?.unverified == true) {
                        stringResource(Res.string.update_dialog_unverified)
                    } else {
                        error?.message.orEmpty()
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                StandardButton(
                    text = stringResource(Res.string.update_dialog_open_page),
                    onClick = {
                        actions.onOpenReleasePage(info.releaseUrl)
                        actions.onDismiss()
                    },
                )
                CopyLinkButton(url = info.releaseUrl, onCopy = copyText)
            }
            else -> {
                StandardButton(
                    text = stringResource(Res.string.update_dialog_skip),
                    onClick = actions.onSkip,
                    hierarchy = ButtonHierarchy.Tertiary,
                    intent = ButtonIntent.Neutral,
                )
                Spacer(Modifier.weight(1f))
                StandardButton(
                    text = stringResource(Res.string.update_dialog_dismiss),
                    onClick = actions.onDismiss,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
                StandardButton(
                    text = stringResource(Res.string.update_dialog_download_install),
                    onClick = actions.onDownload,
                )
            }
        }
    }
}

/** "Downloading 210 of 640 MB" and the percentage over the bar, or just "Downloading..." when unsized. */
@Composable
private fun DownloadBar(progress: Float, downloadSize: Long?, modifier: Modifier) {
    val sized = progress >= 0f
    val label = if (sized && downloadSize != null) {
        val total = megabytes(downloadSize)
        stringResource(Res.string.update_dialog_downloading_of, (total * progress).toInt(), total)
    } else {
        stringResource(Res.string.update_dialog_downloading)
    }
    LinearProgress(
        progress = if (sized) progress else null,
        modifier = modifier,
        label = label,
        detail = if (sized) "${(progress * PERCENT).toInt()}%" else null,
    )
}

@Composable
private fun ReadyToInstall(modifier: Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.semantic.success,
        )
        Text(
            stringResource(Res.string.update_dialog_ready_to_install),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.semantic.success,
        )
    }
}

/** With nothing to install: the releases page, its address to copy, and OK. */
@Composable
internal fun UpToDateFooter(onOpenReleasePage: (String) -> Unit, onDismiss: () -> Unit, copyText: (String) -> Unit) {
    FooterRow {
        StandardButton(
            text = stringResource(Res.string.update_dialog_view_on_github),
            onClick = {
                onOpenReleasePage(UpdateChecker.RELEASES_URL)
                onDismiss()
            },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        CopyLinkButton(url = UpdateChecker.RELEASES_URL, onCopy = copyText)
        Spacer(Modifier.weight(1f))
        StandardButton(
            text = stringResource(Res.string.ok),
            onClick = onDismiss,
        )
    }
}

@Composable
private fun FooterRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 14.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun CopyLinkButton(url: String, onCopy: (String) -> Unit) {
    val copy = stringResource(Res.string.tooltip_copy_link)
    Tooltip(copy) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_copy),
            contentDescription = copy,
            onClick = { onCopy(url) },
            intent = ButtonIntent.Neutral,
        )
    }
}
