package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.profile_nav_no_matches
import org.churchpresenter.strings.generated.resources.profile_search_settings
import org.churchpresenter.strings.generated.resources.search_clear
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.field.SearchField as HosannaSearchField

/** The section list is this wide: the longest page name and a count beside it. */
private val SECTION_NAV_WIDTH = 200.dp

private const val HIDDEN_PAGE_ALPHA = 0.5f

/**
 * The second column: a search over every setting's name, then the profile's pages in two groups.
 *
 * While the search holds text, only the pages with a matching setting are listed -- [pageMatches]
 * says which -- and each page then shows only its matching rows ([LocalSettingsQuery]).
 *
 * [badge] draws after a page's name (the linked-profile change count, from Phase 4 on).
 */
@Composable
internal fun ProfileSectionNav(
    profile: OutputProfile,
    selected: ProfilePage,
    onSelect: (ProfilePage) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    pageMatches: (ProfilePage) -> Boolean,
    modifier: Modifier = Modifier,
    badge: @Composable (ProfilePage) -> Unit = {},
) {
    val palette = profilesPalette()
    Column(
        modifier = modifier
            .width(SECTION_NAV_WIDTH)
            .fillMaxHeight()
            .background(palette.sections),
    ) {
        SearchField(
            query,
            onQueryChange,
            Modifier.padding(
                start = spacing10,
                end = spacing10,
                top = spacing12,
                bottom = spacing06,
            ),
        )
        val scroll = rememberScrollState()
        Box(Modifier.weight(1f)) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = spacing08),
                verticalArrangement = Arrangement.spacedBy(spacing02),
            ) {
                var any = false
                profileNavSections(profile).forEach { section ->
                    val pages = section.pages.filter { query.isBlank() || pageMatches(it) }
                    if (pages.isEmpty()) return@forEach
                    any = true
                    GroupCaption(
                        section.title,
                        Modifier.padding(start = spacing10, top = spacing12, bottom = spacing06),
                    )
                    pages.forEach { page ->
                        NavItem(
                            page = page,
                            selected = page == selected,
                            dimmed = !page.isShownBy(profile),
                            onClick = { onSelect(page) },
                            badge = { badge(page) },
                        )
                    }
                }
                if (!any) {
                    Text(
                        text = stringResource(Res.string.profile_nav_no_matches),
                        fontSize = AppTheme.typography.caption.fontSize,
                        color = palette.faintText,
                        modifier = Modifier.padding(spacing12),
                    )
                }
            }
            SettingsScrollbar(scroll)
        }
    }
}

@Composable
private fun NavItem(
    page: ProfilePage,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    badge: @Composable () -> Unit,
) {
    val scheme = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(AppTheme.shapes.control)
            .background(if (selected) scheme.primaryContainer else scheme.primaryContainer.copy(alpha = 0f))
            .rowClick(onClick = onClick)
            .testTag(page.navTag())
            .then(page.guideTarget()?.let { Modifier.guideTarget(it) } ?: Modifier)
            .padding(horizontal = spacing10),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Icon(
            imageVector = page.icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp).alpha(if (dimmed) HIDDEN_PAGE_ALPHA else 1f),
        )
        Text(
            text = page.label(),
            fontSize = AppTheme.typography.label.fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).alpha(if (dimmed) HIDDEN_PAGE_ALPHA else 1f),
        )
        badge()
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    HosannaSearchField(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = stringResource(Res.string.profile_search_settings),
        clearContentDescription = stringResource(Res.string.search_clear),
        modifier = modifier.fillMaxWidth(),
        inputModifier = Modifier.testTag(PROFILE_SEARCH_TAG),
        compact = true,
    )
}

/** Test handle for the settings search. */
internal const val PROFILE_SEARCH_TAG = "profile_settings_search"
