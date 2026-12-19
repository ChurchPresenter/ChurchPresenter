package org.churchpresenter.bibletab.catalog

import org.churchpresenter.hosanna.composables.progress.LinearProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_catalog_download
import org.churchpresenter.strings.generated.resources.bible_catalog_installed
import org.churchpresenter.strings.generated.resources.bible_catalog_redownload
import org.churchpresenter.strings.generated.resources.bible_catalog_size_mb
import org.churchpresenter.strings.generated.resources.bible_catalog_testament_full
import org.churchpresenter.strings.generated.resources.bible_catalog_testament_new
import org.churchpresenter.strings.generated.resources.bible_catalog_testament_old
import org.churchpresenter.bibleformats.catalog.BibleModule
import org.churchpresenter.bibleformats.catalog.InstallPhase
import org.churchpresenter.bibleformats.catalog.Testament
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.icons.generated.resources.ic_download
import org.churchpresenter.icons.generated.resources.ic_refresh
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08

private const val BADGE_CHARS = 3

@Composable
internal fun ModuleRow(
    module: BibleModule,
    showDate: Boolean,
    isInstalled: Boolean,
    isInstalling: Boolean,
    phase: InstallPhase?,
    progress: Float,
    anyInstallRunning: Boolean,
    onInstall: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        targetValue = if (hovered) {
            AppTheme.colors.onSurface.copy(alpha = 0.06f)
        } else {
            Color.Transparent
        },
        label = "bibleCatalogRowHover"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .background(rowBackground, AppTheme.shapes.chip)
            .padding(horizontal = spacing08, vertical = spacing08),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModuleAvatar(module)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = module.displayName,
                    style = AppTheme.typography.reading,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isInstalled) {
                    Spacer(Modifier.width(8.dp))
                    InstalledBadge()
                }
            }
            Text(
                text = moduleSubtitle(module, showDate),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (module.copyright.isNotBlank()) {
                Text(
                    text = module.copyright,
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSurface.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(modifier = Modifier.width(ACTION_COLUMN_WIDTH), contentAlignment = Alignment.CenterEnd) {
            ModuleRowAction(isInstalling, isInstalled, phase, progress, anyInstallRunning, onInstall)
        }
    }
    HorizontalDivider(color = AppTheme.colors.outlineVariant.copy(alpha = 0.4f))
}

/** The small inverted "installed" chip beside a Bible's name. */
@Composable
private fun InstalledBadge() {
    Panel(
        shape = AppTheme.shapes.xs,
        color = AppTheme.colors.inverseSurface,
        contentColor = AppTheme.colors.inverseOnSurface
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = spacing06, vertical = spacing02)
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(3.dp))
            Text(
                text = stringResource(Res.string.bible_catalog_installed),
                style = AppTheme.typography.captionSmall.copy(
                    fontSize = AppTheme.typography.micro.fontSize,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

/** The row's right-hand column: install progress while it runs, otherwise Download or Re-download. */
@Composable
private fun ModuleRowAction(
    isInstalling: Boolean,
    isInstalled: Boolean,
    phase: InstallPhase?,
    progress: Float,
    anyInstallRunning: Boolean,
    onInstall: () -> Unit,
) {
    when {
        isInstalling -> Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(phaseStringRes(phase)),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurface.copy(alpha = 0.7f),
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            LinearProgress(progress = progress, modifier = Modifier.fillMaxWidth())
        }
        isInstalled -> StandardButton(
            text = stringResource(Res.string.bible_catalog_redownload),
            onClick = onInstall,
            icon = painterResource(IconRes.drawable.ic_refresh),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
            enabled = !anyInstallRunning,
        )
        else -> StandardButton(
            text = stringResource(Res.string.bible_catalog_download),
            onClick = onInstall,
            icon = painterResource(IconRes.drawable.ic_download),
            enabled = !anyInstallRunning,
        )
    }
}

@Composable
internal fun ModuleAvatar(module: BibleModule) {
    val (container, content) = when (module.testament) {
        Testament.NEW -> AppTheme.colors.secondary to AppTheme.colors.onSecondary
        Testament.OLD -> AppTheme.colors.tertiary to AppTheme.colors.onTertiary
        Testament.FULL -> AppTheme.colors.primary to AppTheme.colors.onPrimary
    }
    val testamentLabel = stringResource(
        when (module.testament) {
            Testament.NEW -> Res.string.bible_catalog_testament_new
            Testament.OLD -> Res.string.bible_catalog_testament_old
            Testament.FULL -> Res.string.bible_catalog_testament_full
        }
    )
    Panel(
        modifier = Modifier.size(44.dp),
        shape = AppTheme.shapes.m,
        color = container,
        contentColor = content
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = module.identifier.take(BADGE_CHARS).uppercase(),
                style = AppTheme.typography.captionSmall.copy(fontSize = AppTheme.typography.overline.fontSize,
                    fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = testamentLabel,
                style = AppTheme.typography.captionSmall.copy(fontSize = AppTheme.typography.micro.fontSize,
                    fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun moduleSubtitle(module: BibleModule, showDate: Boolean): String {
    val parts = mutableListOf<String>()
    if (module.identifier.isNotBlank()) parts.add(module.identifier)
    if (module.language.isNotBlank()) parts.add(module.language)
    if (module.sizeBytes > 0) {
        val megabytes = "%.1f".format(module.sizeBytes / (1024.0 * 1024.0))
        parts.add(stringResource(Res.string.bible_catalog_size_mb, megabytes))
    }

    if (showDate && module.releaseDate.isNotBlank()) parts.add(module.releaseDate)
    return parts.joinToString(" · ")
}

private val ACTION_COLUMN_WIDTH = 160.dp
