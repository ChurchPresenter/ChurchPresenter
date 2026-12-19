package org.churchpresenter.appsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import org.churchpresenter.icons.generated.resources.ic_info
import org.churchpresenter.strings.generated.resources.setup_ready_add
import org.churchpresenter.strings.generated.resources.setup_ready_find_again
import org.churchpresenter.strings.generated.resources.setup_ready_guide
import org.churchpresenter.strings.generated.resources.setup_ready_guide_where
import org.churchpresenter.strings.generated.resources.setup_ready_settings
import org.churchpresenter.strings.generated.resources.setup_ready_settings_where
import org.churchpresenter.strings.generated.resources.setup_ready_subtitle
import org.churchpresenter.strings.generated.resources.setup_ready_title
import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.appearance
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.strings.generated.resources.bible
import org.churchpresenter.icons.generated.resources.ic_settings
import org.churchpresenter.strings.generated.resources.loading
import org.churchpresenter.strings.generated.resources.menu_language
import org.churchpresenter.strings.generated.resources.projection
import org.churchpresenter.strings.generated.resources.setup_rail_appearance
import org.churchpresenter.strings.generated.resources.setup_rail_songs
import org.churchpresenter.strings.generated.resources.setup_summary_bible
import org.churchpresenter.strings.generated.resources.setup_summary_bible_value
import org.churchpresenter.strings.generated.resources.setup_summary_songs_value
import org.churchpresenter.strings.generated.resources.shortcut_description_settings
import org.churchpresenter.strings.generated.resources.song
import org.churchpresenter.sharedui.language.Language
import org.churchpresenter.sharedui.utils.themeDisplayName
import org.churchpresenter.theme.ThemeMode
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

@Composable
internal fun InfoCard(title: String, body: String) {
    val shape = AppTheme.shapes.card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .background(AppTheme.colors.surfaceContainer)
            .padding(spacing16),
        verticalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        Text(
            text = title,
            style = AppTheme.typography.reading,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.onSurface,
        )
        Text(
            text = body,
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

// ── Step 8: all set ──────────────────────────────────────────────────────────────────────────

/**
 * What the setup actually produced, read back off disk rather than asserted, with a way back to
 * any step that left something empty.
 *
 * @param onGoToStep called with the step an Add button returns to.
 */
@Composable
internal fun ReadyStep(
    selectedLanguage: Language,
    theme: ThemeMode,
    summary: SetupSummary?,
    onGoToStep: (Int) -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing12)) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(AppTheme.colors.success),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = AppTheme.colors.onSuccess,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.setup_ready_title),
                style = AppTheme.typography.headline,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = stringResource(Res.string.setup_ready_subtitle),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
    val loading = stringResource(Res.string.loading)
    val shape = AppTheme.shapes.card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .background(AppTheme.colors.surfaceContainer),
    ) {
        SummaryRow(stringResource(Res.string.menu_language), selectedLanguage.nativeName)
        SummaryDivider()
        SummaryRow(stringResource(Res.string.setup_rail_appearance), themeDisplayName(theme))
        SummaryDivider()
        SummaryRow(
            label = stringResource(Res.string.setup_summary_bible),
            value = summary?.let { stringResource(Res.string.setup_summary_bible_value, it.bibleTranslations) }
                ?: loading,
            satisfied = summary != null && summary.bibleTranslations > 0,
            onAdd = { onGoToStep(STEP_BIBLE) }.takeIf { summary != null && summary.bibleTranslations == 0 },
        )
        SummaryDivider()
        SummaryRow(
            label = stringResource(Res.string.setup_rail_songs),
            value = summary?.let { stringResource(Res.string.setup_summary_songs_value, it.songBooks, it.songs) }
                ?: loading,
            satisfied = summary != null && summary.songs > 0,
            onAdd = { onGoToStep(STEP_SONGS) }.takeIf { summary != null && summary.songs == 0 },
        )
    }
    Text(
        text = stringResource(Res.string.setup_ready_find_again),
        style = AppTheme.typography.caption,
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(spacing10)) {
        FindAgainCard(
            icon = IconRes.drawable.ic_settings,
            title = stringResource(Res.string.setup_ready_settings),
            where = stringResource(Res.string.setup_ready_settings_where),
            modifier = Modifier.weight(1f),
        )
        FindAgainCard(
            icon = IconRes.drawable.ic_info,
            title = stringResource(Res.string.setup_ready_guide),
            where = stringResource(Res.string.setup_ready_guide_where),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(AppTheme.colors.outlineVariant))
}

/**
 * One line of the summary.
 *
 * [satisfied] drives the tick: a row reporting zero translations is not a success, and colouring it
 * like one is exactly how a mistyped folder path gets past a setup wizard unnoticed. [onAdd], when
 * given, draws Add, which goes back to the step that fills the row.
 */
@Composable
private fun SummaryRow(label: String, value: String, satisfied: Boolean = true, onAdd: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = spacing16, vertical = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .then(
                    if (satisfied) Modifier.background(AppTheme.colors.success)
                    else Modifier.border(1.5.dp, AppTheme.colors.outlineVariant, CircleShape)
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (satisfied) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = AppTheme.colors.onSuccess,
                )
            }
        }
        Text(
            text = label,
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = AppTheme.typography.body,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.onSurface,
        )
        if (onAdd != null) {
            StandardButton(
                text = stringResource(Res.string.setup_ready_add),
                onClick = onAdd,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/** Where something from the wizard can be found again later. */
@Composable
private fun FindAgainCard(icon: DrawableResource, title: String, where: String, modifier: Modifier = Modifier) {
    val shape = AppTheme.shapes.card
    Row(
        modifier = modifier
            .clip(shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .background(AppTheme.colors.surfaceContainer)
            .padding(horizontal = spacing12, vertical = spacing12),
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = AppTheme.colors.onSurfaceVariant,
        )
        Column {
            Text(
                text = title,
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = where,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

// ── Shared step furniture ────────────────────────────────────────────────────────────────────

/**
 * One numbered instruction, with whatever illustrates it underneath.
 *
 * The number sits in its own gutter so the instructions read as an ordered list even when one of
 * them carries a button, a tab strip or a mock panel below it.
 */
@Composable
internal fun InstructionStep(number: Int, text: String, content: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(AppTheme.colors.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$number",
                fontSize = AppTheme.typography.overline.fontSize,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.primary,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing08)) {
            Text(
                text = withoutLeadingNumber(text),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurface.copy(alpha = DIM_ALPHA),
            )
            if (content != null) content()
        }
    }
}

internal fun withoutLeadingNumber(text: String): String = text.replace(LEADING_NUMBER, "")

@Composable
internal fun OpenSettingsButton(onOpenSettings: () -> Unit) {
    StandardButton(
        text = stringResource(Res.string.shortcut_description_settings),
        onClick = onOpenSettings,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
        icon = painterResource(IconRes.drawable.ic_settings),
    )
}

/** The settings dialog's first five tabs, with the one the instruction means picked out. */
@Composable
internal fun SettingsTabHint(highlightedTab: String) {
    val tabs = listOf(
        stringResource(Res.string.appearance),
        stringResource(Res.string.bible),
        stringResource(Res.string.song),
        stringResource(Res.string.background),
        stringResource(Res.string.projection),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.control)
            .background(AppTheme.colors.surfaceContainer)
            .padding(horizontal = spacing08, vertical = spacing06),
        horizontalArrangement = Arrangement.spacedBy(spacing04),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val active = tab == highlightedTab
            Box(
                modifier = Modifier
                    .clip(AppTheme.shapes.chip)
                    .background(if (active) AppTheme.colors.primary else Color.Transparent)
                    .padding(horizontal = spacing10, vertical = spacing04)
            ) {
                Text(
                    text = tab,
                    style = AppTheme.typography.captionSmall,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    // A tab name is a label, not prose: wrapping "Projection" onto two lines makes
                    // the strip read as two tabs.
                    maxLines = 1,
                    softWrap = false,
                    color = if (active) AppTheme.colors.onPrimary
                            else AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
        Text(
            text = "…",
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.4f)
        )
    }
}

@Composable
internal fun TipBox(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.control)
            .background(AppTheme.colors.secondaryContainer)
            .padding(horizontal = spacing12, vertical = spacing10)
    ) {
        Text(
            text = text,
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSecondaryContainer
        )
    }
}

private const val DIM_ALPHA = 0.75f

/**
 * Drops a "1. " that the instruction string already carries.
 *
 * These strings were written for a plain list and number themselves; the step now draws the number
 * in its own gutter, and every locale would otherwise read "(1) 1. Open Settings". Stripping at
 * render time rather than re-cutting the strings keeps all thirty-odd existing translations working
 * — the prefix is digits and a separator in every one of them, and text that does not match is
 * returned untouched.
 */
private val LEADING_NUMBER = Regex("""^\s*\d+[.)]\s*""")
