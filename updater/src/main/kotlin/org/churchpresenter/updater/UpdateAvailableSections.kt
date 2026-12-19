package org.churchpresenter.updater

import org.churchpresenter.hosanna.composables.interaction.linkClick
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.update_already_latest
import org.churchpresenter.strings.generated.resources.update_dialog_beta_hint
import org.churchpresenter.strings.generated.resources.update_dialog_beta_title
import org.churchpresenter.strings.generated.resources.update_dialog_channel_prerelease
import org.churchpresenter.strings.generated.resources.update_dialog_channel_stable
import org.churchpresenter.strings.generated.resources.update_dialog_full_notes
import org.churchpresenter.strings.generated.resources.update_dialog_ready_title
import org.churchpresenter.strings.generated.resources.update_dialog_released
import org.churchpresenter.strings.generated.resources.update_dialog_size_mb
import org.churchpresenter.strings.generated.resources.update_dialog_up_to_date_title
import org.churchpresenter.strings.generated.resources.update_dialog_whats_new
import org.churchpresenter.theme.DefaultAppShapes
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import org.churchpresenter.hosanna.composables.model.SwitchLayout
import org.churchpresenter.hosanna.composables.selection.Switch
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing24
import org.churchpresenter.theme.spacing28

private val HeroTileShape = DefaultAppShapes.hero
private val PillShape = DefaultAppShapes.full

private const val BYTES_PER_MB = 1_000_000L
private const val TILE_GRADIENT_DARKEN = 0.72f
private const val BADGE_ALPHA = 0.16f

/** The square tile at the top left: [icon] in white on a top-lit [accent] gradient. */
@Composable
internal fun HeroTile(icon: ImageVector, accent: Color) {
    val deep = Color(
        red = accent.red * TILE_GRADIENT_DARKEN,
        green = accent.green * TILE_GRADIENT_DARKEN,
        blue = accent.blue * TILE_GRADIENT_DARKEN,
    )
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(HeroTileShape)
            .background(Brush.verticalGradient(listOf(accent, deep))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = AppTheme.colors.onScreen, modifier = Modifier.size(32.dp))
    }
}

/** The tile, the headline, the jump from the running version to the new one, and when and how big. */
@Composable
internal fun UpdateHero(info: UpdateInfo) {
    HeroRow(icon = Icons.Default.Download, accent = AppTheme.colors.primary) {
        Text(
            stringResource(Res.string.update_dialog_ready_title),
            style = AppTheme.typography.headline,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.onSurface,
        )
        Row(
            modifier = Modifier.padding(top = spacing08),
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (info.currentVersion.isNotEmpty()) {
                Text(
                    info.currentVersion,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = AppTheme.colors.outline,
                )
            }
            Text(
                info.latestVersion,
                style = AppTheme.typography.body,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )
            ChannelBadge(info.isPrerelease)
        }
        releaseFacts(info)?.let { facts ->
            Text(
                facts,
                modifier = Modifier.padding(top = spacing06),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.outline,
            )
        }
    }
}

/** The tick tile and the words saying this is already the newest version. */
@Composable
internal fun UpToDateHero() {
    HeroRow(icon = Icons.Default.Check, accent = AppTheme.colors.success) {
        Text(
            stringResource(Res.string.update_dialog_up_to_date_title),
            style = AppTheme.typography.headline,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.onSurface,
        )
        Text(
            stringResource(Res.string.update_already_latest),
            modifier = Modifier.padding(top = spacing06),
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun HeroRow(icon: ImageVector, accent: Color, text: @Composable ColumnScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing28, end = spacing28, top = spacing24, bottom = spacing16,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeroTile(icon, accent)
        Column(modifier = Modifier.weight(1f), content = text)
    }
}

/** "Released October 8, 2026 · 640 MB", or as much of it as the release said, or null for neither. */
@Composable
private fun releaseFacts(info: UpdateInfo): String? {
    val released = info.publishedAt?.let { stringResource(Res.string.update_dialog_released, releaseDate(it)) }
    val size = info.downloadSize?.let { stringResource(Res.string.update_dialog_size_mb, megabytes(it)) }
    return listOfNotNull(released, size).joinToString(" · ").ifEmpty { null }
}

/** [instant] as a long date in [locale], read on the UTC calendar so every machine names the same day. */
internal fun releaseDate(instant: Instant, locale: Locale = Locale.getDefault()): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).format(instant.atZone(ZoneOffset.UTC))

/** [bytes] in whole megabytes, as the OS reports a file's size: decimal, rounded. */
internal fun megabytes(bytes: Long): Int = ((bytes + BYTES_PER_MB / 2) / BYTES_PER_MB).toInt()

/** Whether the offered version is a stable release or a prerelease, as a small pill beside it. */
@Composable
internal fun ChannelBadge(isPrerelease: Boolean) {
    val tint = if (isPrerelease) AppTheme.colors.warning else AppTheme.colors.success
    Text(
        text = stringResource(
            if (isPrerelease) Res.string.update_dialog_channel_prerelease else Res.string.update_dialog_channel_stable,
        ),
        modifier = Modifier
            .clip(PillShape)
            .background(tint.copy(alpha = BADGE_ALPHA))
            .padding(horizontal = spacing08, vertical = spacing02),
        style = AppTheme.typography.captionSmall,
        fontWeight = FontWeight.ExtraBold,
        color = tint,
    )
}

/**
 * "What's new" over the release notes, with the full notes on GitHub a click away. The panel takes
 * the window's spare height and scrolls inside it.
 */
@Composable
internal fun ColumnScope.WhatsNew(info: UpdateInfo, onOpenUrl: (String) -> Unit) {
    val groups = parseReleaseNotes(info.releaseNotes)
    if (groups.isEmpty()) {
        // Nothing to read: the footer drops to the bottom rather than a heading over an empty panel.
        Spacer(modifier = Modifier.weight(1f))
        return
    }
    Column(modifier = Modifier.weight(1f).padding(horizontal = spacing28)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = spacing04, bottom = spacing08),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.update_dialog_whats_new).uppercase(),
                modifier = Modifier.weight(1f),
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.11.em,
                color = AppTheme.colors.outline,
            )
            Row(
                modifier = Modifier.clip(AppTheme.shapes.chip).linkClick { onOpenUrl(info.releaseUrl) }
                    .padding(horizontal = spacing04, vertical = spacing02),
                horizontalArrangement = Arrangement.spacedBy(spacing04),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.update_dialog_full_notes),
                    style = AppTheme.typography.captionStrong,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.primary,
                )
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = AppTheme.colors.primary,
                )
            }
        }
        ReleaseNotesPanel(groups, onOpenUrl, modifier = Modifier.weight(1f))
    }
}

/** Beta updates as one row: what it is, what it costs, and a switch. The whole row toggles. */
@Composable
internal fun BetaRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = stringResource(Res.string.update_dialog_beta_title),
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing28, vertical = spacing06),
        description = stringResource(Res.string.update_dialog_beta_hint),
        layout = SwitchLayout.Row,
    )
}
