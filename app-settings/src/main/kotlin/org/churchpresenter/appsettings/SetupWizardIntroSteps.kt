package org.churchpresenter.appsettings

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.interaction.chipClick
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tv
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.search_clear
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.icons.generated.resources.ic_app_icon
import org.churchpresenter.strings.generated.resources.setup_language_none
import org.churchpresenter.strings.generated.resources.setup_language_search
import org.churchpresenter.strings.generated.resources.setup_step0_subtitle
import org.churchpresenter.strings.generated.resources.setup_step0_title
import org.churchpresenter.strings.generated.resources.setup_step1_body
import org.churchpresenter.strings.generated.resources.setup_step1_theme_subtitle
import org.churchpresenter.strings.generated.resources.setup_step1_theme_title
import org.churchpresenter.strings.generated.resources.setup_step1_title
import org.churchpresenter.strings.generated.resources.setup_theme_section_dark
import org.churchpresenter.strings.generated.resources.setup_theme_section_light
import org.churchpresenter.strings.generated.resources.setup_theme_section_system
import org.churchpresenter.strings.generated.resources.setup_welcome_bible_body
import org.churchpresenter.strings.generated.resources.setup_welcome_bible_title
import org.churchpresenter.strings.generated.resources.setup_welcome_card_step
import org.churchpresenter.strings.generated.resources.setup_welcome_projection_body
import org.churchpresenter.strings.generated.resources.setup_welcome_projection_title
import org.churchpresenter.strings.generated.resources.setup_welcome_songs_body
import org.churchpresenter.strings.generated.resources.setup_welcome_songs_title
import org.churchpresenter.sharedui.language.Language
import org.churchpresenter.sharedui.utils.themeDisplayName
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.colorSchemeFor
import org.churchpresenter.theme.isLightTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/**
 * Every interface language as a chip, with a search field above them.
 *
 * The search exists because 35 chips is more than a first-time user reads: typing two letters of
 * their own language beats scanning six rows of scripts they cannot read. The count in the footer
 * moves with the filter, so an empty result is legible rather than looking like a broken list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LanguageStep(selectedLanguage: Language, onLanguageSelected: (Language) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query) {
        if (query.isBlank()) {
            Language.entries.toList()
        } else {
            Language.entries.filter { language ->
                language.nativeName.contains(query, ignoreCase = true) ||
                    language.name.contains(query, ignoreCase = true) ||
                    language.code.equals(query, ignoreCase = true)
            }
        }
    }

    WizardPanelHeader(
        icon = Icons.Filled.Language,
        title = stringResource(Res.string.setup_step0_title),
        subtitle = stringResource(Res.string.setup_step0_subtitle),
    )
    SearchField(
        query = query,
        onQueryChange = { query = it },
        placeholder = stringResource(Res.string.setup_language_search, Language.entries.size),
        clearContentDescription = stringResource(Res.string.search_clear),
        modifier = Modifier.fillMaxWidth(),
    )
    if (matches.isEmpty()) {
        Text(
            text = stringResource(Res.string.setup_language_none, query),
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
        )
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            matches.forEach { language ->
                SelectPill(
                    label = language.nativeName,
                    selected = language == selectedLanguage,
                    onClick = { onLanguageSelected(language) },
                )
            }
        }
    }
}

/** A rounded selectable pill: filled with the accent when selected, subtle outline otherwise. */
@Composable
private fun SelectPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = AppTheme.shapes.row
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) AppTheme.colors.primary
                else AppTheme.colors.surfaceContainerHigh
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else AppTheme.colors.outlineVariant,
                shape = shape
            )
            .chipClick(onClick = onClick)
            .padding(horizontal = spacing16, vertical = spacing08)
    ) {
        Text(
            text = label,
            style = AppTheme.typography.body,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) AppTheme.colors.onPrimary
                    else AppTheme.colors.onSurface
        )
    }
}

// ── Step 2: appearance ───────────────────────────────────────────────────────────────────────

/** Every theme as a swatch card that actually shows the theme, rather than a pill naming it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceStep(selectedTheme: ThemeMode, onThemeSelected: (ThemeMode) -> Unit) {
    WizardPanelHeader(
        icon = Icons.Filled.Palette,
        title = stringResource(Res.string.setup_step1_theme_title),
        subtitle = stringResource(Res.string.setup_step1_theme_subtitle),
    )
    // System first and on its own: it is not a look, it is a deferral to the machine, and grouping
    // it under either heading would claim it is one of them.
    ThemeSection(
        heading = stringResource(Res.string.setup_theme_section_system),
        themes = listOf(ThemeMode.SYSTEM),
        selectedTheme = selectedTheme,
        onThemeSelected = onThemeSelected,
    )
    ThemeSection(
        heading = stringResource(Res.string.setup_theme_section_light),
        themes = ThemeMode.entries.filter { it.isLightTheme() == true },
        selectedTheme = selectedTheme,
        onThemeSelected = onThemeSelected,
    )
    ThemeSection(
        heading = stringResource(Res.string.setup_theme_section_dark),
        themes = ThemeMode.entries.filter { it.isLightTheme() == false },
        selectedTheme = selectedTheme,
        onThemeSelected = onThemeSelected,
    )
}

/** One labelled block of swatches. Empty sections draw nothing rather than a bare heading. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSection(
    heading: String,
    themes: List<ThemeMode>,
    selectedTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
) {
    if (themes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        Text(
            text = heading,
            style = AppTheme.typography.captionStrong,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.onSurfaceVariant,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing12),
            verticalArrangement = Arrangement.spacedBy(spacing12),
            maxItemsInEachRow = SWATCH_COLUMNS,
        ) {
            themes.forEach { mode ->
                ThemeSwatchCard(
                    mode = mode,
                    label = themeDisplayName(mode),
                    selected = mode == selectedTheme,
                    onClick = { onThemeSelected(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * One theme, painted in its own colours.
 *
 * Drawn from [colorSchemeFor] rather than from a hand-kept table of swatch colours, so a theme whose
 * palette is edited — or a tenth theme added — updates here without anyone remembering to.
 */
@Composable
private fun ThemeSwatchCard(
    mode: ThemeMode,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = remember(mode) { colorSchemeFor(mode) }
    val shape = AppTheme.shapes.card
    Column(
        modifier = modifier
            .clip(shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                shape = shape,
            )
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .background(Brush.verticalGradient(listOf(scheme.surface, scheme.background))),
            contentAlignment = Alignment.BottomStart,
        ) {
            Row(
                modifier = Modifier.padding(start = spacing10, bottom = spacing08),
                horizontalArrangement = Arrangement.spacedBy(spacing04),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 20.dp, height = 5.dp).clip(CircleShape).background(scheme.primary))
                Box(Modifier.size(width = 12.dp, height = 5.dp).clip(CircleShape).background(scheme.surfaceVariant))
                Box(Modifier.size(5.dp).clip(CircleShape).background(scheme.tertiary))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.surfaceContainer)
                .padding(horizontal = spacing10, vertical = spacing08),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = AppTheme.typography.caption,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppTheme.colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape).background(AppTheme.colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(10.dp),
                        tint = AppTheme.colors.onPrimary,
                    )
                }
            }
        }
    }
}

// ── Step 3: welcome ──────────────────────────────────────────────────────────────────────────

/** What the next three steps are for, each card jumping straight to the step it describes. */
@Composable
internal fun WelcomeStep(onGoToStep: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(spacing16), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(AppTheme.shapes.feature)
                .background(AppTheme.colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(IconRes.drawable.ic_app_icon),
                contentDescription = null,
                modifier = Modifier.size(30.dp),
            )
        }
        Column {
            Text(
                text = stringResource(Res.string.setup_step1_title),
                style = AppTheme.typography.headline,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = stringResource(Res.string.setup_step1_body),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
    WelcomeCard(
        icon = Icons.Filled.Book,
        title = stringResource(Res.string.setup_welcome_bible_title),
        body = stringResource(Res.string.setup_welcome_bible_body),
        step = STEP_BIBLE,
        onClick = { onGoToStep(STEP_BIBLE) },
    )
    WelcomeCard(
        icon = Icons.Filled.MusicNote,
        title = stringResource(Res.string.setup_welcome_songs_title),
        body = stringResource(Res.string.setup_welcome_songs_body),
        step = STEP_SONGS,
        onClick = { onGoToStep(STEP_SONGS) },
    )
    WelcomeCard(
        icon = Icons.Filled.Tv,
        title = stringResource(Res.string.setup_welcome_projection_title),
        body = stringResource(Res.string.setup_welcome_projection_body),
        step = STEP_PROJECTION,
        onClick = { onGoToStep(STEP_PROJECTION) },
    )
}

@Composable
private fun WelcomeCard(icon: ImageVector, title: String, body: String, step: Int, onClick: () -> Unit) {
    val shape = AppTheme.shapes.card
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape)
            .background(AppTheme.colors.surfaceContainer)
            .rowClick(onClick = onClick)
            .padding(spacing16),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(AppTheme.shapes.row)
                .background(AppTheme.colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = AppTheme.colors.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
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
        Text(
            text = stringResource(Res.string.setup_welcome_card_step, step + 1),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

// ── Step 4: Bible ────────────────────────────────────────────────────────────────────────────

private const val SWATCH_COLUMNS = 3
