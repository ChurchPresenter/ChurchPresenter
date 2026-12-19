package org.churchpresenter.bibletab.catalog

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.strings.generated.resources.search_clear
import org.churchpresenter.hosanna.composables.field.SearchField as HosannaSearchField
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Language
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_catalog_installed_count
import org.churchpresenter.strings.generated.resources.bible_catalog_language_all
import org.churchpresenter.strings.generated.resources.bible_catalog_language_count
import org.churchpresenter.strings.generated.resources.bible_catalog_language_named
import org.churchpresenter.strings.generated.resources.bible_catalog_language_named_native
import org.churchpresenter.strings.generated.resources.bible_catalog_retry
import org.churchpresenter.strings.generated.resources.bible_catalog_search_placeholder
import org.churchpresenter.strings.generated.resources.bible_catalog_stale_notice
import org.churchpresenter.strings.generated.resources.bible_catalog_subtitle
import org.churchpresenter.strings.generated.resources.bible_catalog_title
import org.churchpresenter.sharedui.composables.PaneTab
import org.churchpresenter.sharedui.composables.PaneTabRow
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing10

@Composable
internal fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = AppTheme.colors.primaryContainer,
    content: Color = AppTheme.colors.onPrimaryContainer,
    size: Dp = 40.dp
) {
    Panel(
        modifier = modifier.size(size),
        shape = AppTheme.shapes.m,
        color = container,
        contentColor = content
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size / 2))
        }
    }
}

@Composable
internal fun Header(installedCount: Int) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        IconBadge(icon = Icons.Filled.Book)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.bible_catalog_title),
                style = AppTheme.typography.headline,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface
            )
            Text(
                text = stringResource(Res.string.bible_catalog_subtitle),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Panel(
            shape = AppTheme.shapes.m,
            color = AppTheme.colors.inverseSurface,
            contentColor = AppTheme.colors.inverseOnSurface
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = spacing10, vertical = spacing06)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(AppTheme.colors.inverseOnSurface, CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.bible_catalog_installed_count, installedCount),
                    style = AppTheme.typography.captionStrong,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * The catalogue source picker — the same recessed-track tab strip the song editor uses for its
 * lyric panes, so the two read as one control rather than two dialogs' takes on the same idea.
 */
@Composable
internal fun SourceSegmentedControl(
    tabLabels: List<String>,
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    PaneTabRow {
        tabLabels.forEachIndexed { index, label ->
            PaneTab(label = label, selected = index == selectedTab) { onSelect(index) }
        }
    }
}

@Composable
internal fun LanguageDropdown(
    languages: List<BibleCatalogViewModel.LanguageOption>,
    selectedLanguage: String?,
    onLanguageChange: (String?) -> Unit,
) {
    val allLanguagesLabel = stringResource(Res.string.bible_catalog_language_all)

    // The templates are read once and filled per language inside remember: a thousand-odd
    // stringResource calls on every recomposition stalled the dialog.
    val countTemplate = stringResource(Res.string.bible_catalog_language_count)
    val namedTemplate = stringResource(Res.string.bible_catalog_language_named)
    val nativeTemplate = stringResource(Res.string.bible_catalog_language_named_native)
    val languageLabels = remember(languages, countTemplate, namedTemplate, nativeTemplate) {
        languages.associate { option ->
            val names = listOf(option.name, option.nativeName)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
            val label = when (names.size) {
                0 -> fillTemplate(countTemplate, option.code, option.count)
                1 -> fillTemplate(namedTemplate, names[0], option.code, option.count)
                else -> fillTemplate(nativeTemplate, names[0], names[1], option.code, option.count)
            }
            label to option.code
        }
    }
    val options = remember(languageLabels, allLanguagesLabel) { listOf(allLanguagesLabel) + languageLabels.keys }
    val selectedLabel = languageLabels.entries
        .firstOrNull { it.value == selectedLanguage }?.key
        ?: allLanguagesLabel

    SearchableDropdownField(
        value = selectedLabel,
        options = options,
        onValueChange = { label -> onLanguageChange(languageLabels[label]) },
        leadingIcon = rememberVectorPainter(Icons.Default.Language),
        menuWidth = 340.dp,
        onClear = { onLanguageChange(null) }.takeIf { selectedLanguage != null },
        modifier = Modifier.width(220.dp)
    )
}

private val TEMPLATE_ARG = Regex("%(\\d+)\\$[ds]")

/** [template]'s `%1$s`/`%2$d` placeholders filled from [args], as `stringResource(id, args)` fills them. */
internal fun fillTemplate(template: String, vararg args: Any): String =
    TEMPLATE_ARG.replace(template) { match ->
        args.getOrNull(match.groupValues[1].toInt() - 1)?.toString() ?: match.value
    }

@Composable
internal fun SearchField(viewModel: BibleCatalogViewModel) {
    HosannaSearchField(
        query = viewModel.query,
        onQueryChange = { viewModel.query = it },
        placeholder = stringResource(Res.string.bible_catalog_search_placeholder),
        clearContentDescription = stringResource(Res.string.search_clear),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun Messages(viewModel: BibleCatalogViewModel, onRetryInstall: () -> Unit) {
    if (viewModel.isStale) {
        Text(
            text = stringResource(Res.string.bible_catalog_stale_notice),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(8.dp))
    }
    viewModel.catalogError?.let { error ->
        Text(
            text = stringResource(catalogErrorStringRes(error)),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.error
        )
        Spacer(Modifier.height(8.dp))
    }
    viewModel.installError?.let { error ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(installErrorStringRes(error)),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.error
            )

            if (error == BibleDownloadError.DOWNLOAD_STALLED) {
                StandardButton(
                    text = stringResource(Res.string.bible_catalog_retry),
                    onClick = onRetryInstall,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
