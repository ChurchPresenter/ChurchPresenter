package org.churchpresenter.app.churchpresenter

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import org.churchpresenter.app.churchpresenter.tabs.TabSection
import org.churchpresenter.app.churchpresenter.tabs.getStringName
import org.churchpresenter.hosanna.composables.button.FlatIconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.icons.generated.resources.ic_settings
import org.churchpresenter.settings.TabLabelMargin
import org.churchpresenter.settings.TabLabelStyle
import org.churchpresenter.sharedui.composables.ContextMenu
import org.churchpresenter.sharedui.composables.ToggleMenuHeader
import org.churchpresenter.sharedui.composables.ToggleMenuItem
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.strings.generated.resources.tab_visibility
import org.churchpresenter.strings.generated.resources.tab_visibility_tabs
import org.churchpresenter.strings.generated.resources.tooltip_settings
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.theme.bottom
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

private const val CONTENT_CROSSFADE_MS = 120
private val TOOLBAR_KEY_SIZE = 40.dp
private val TAB_MENU_WIDTH = 220.dp

/** The tab bar's bottom corners, matching the cards below it; the divider under it stops where they start. */
private val TAB_BAR_CORNER_RADIUS = 14.dp
private val TAB_BAR_SHAPE = DefaultAppShapes.feature.bottom()

/** What the tab bar shows: the tabs, which one is showing, how they are labelled and which are hidden. */
internal class TabBarState(
    val visibleTabs: List<Tabs>,
    val selectedTabIndex: Int,
    val labelStyle: TabLabelStyle,
    val labelMargin: TabLabelMargin,
    val hiddenTabs: Set<String>,
)

/** What the tab bar's controls do. */
internal class TabBarActions(
    val onTabSelected: (Int) -> Unit,
    /** Shows a hidden tab or hides a shown one; never offered for the last tab showing. */
    val onToggleTabHidden: (Tabs) -> Unit,
    val onShowBackgroundSettings: () -> Unit,
    val onShowSettings: () -> Unit,
)

/**
 * The middle of the main screen: the tab bar above the showing tab. [currentTab] is crossfaded in,
 * drawn by [tabContent].
 */
@Composable
internal fun MainTabArea(
    modifier: Modifier,
    tabBar: TabBarState,
    actions: TabBarActions,
    currentTab: Tabs,
    tabContent: @Composable (Tabs) -> Unit,
    /** What sits along the bottom, under the showing tab -- the Macros strip, when it is on. */
    bottomBar: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier) {
        TabBar(tabBar, actions)
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = TAB_BAR_CORNER_RADIUS),
            color = AppTheme.colors.outlineVariant,
            thickness = 1.dp,
        )
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                fadeIn(tween(CONTENT_CROSSFADE_MS)) togetherWith fadeOut(tween(CONTENT_CROSSFADE_MS))
            },
            modifier = Modifier.fillMaxWidth().weight(1f),
            label = "tab_content",
        ) { tab ->
            tabContent(tab)
        }
        bottomBar?.invoke()
    }
}

@Composable
private fun TabBar(tabBar: TabBarState, actions: TabBarActions) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(TAB_BAR_SHAPE)
            .background(AppTheme.colors.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabSection(
            modifier = Modifier.weight(1f),
            visibleTabs = tabBar.visibleTabs,
            selectedTabIndex = tabBar.selectedTabIndex,
            labelStyle = tabBar.labelStyle,
            labelMargin = tabBar.labelMargin,
            onTabSelected = actions.onTabSelected,
        )
        TabVisibilityMenu(tabBar.hiddenTabs, actions.onToggleTabHidden)
        Tooltip(text = stringResource(Res.string.background)) {
            FlatIconButton(
                icon = rememberVectorPainter(Icons.Default.Wallpaper),
                // Written out: Wick's catalog reads a tagged control's label from its own call.
                contentDescription = stringResource(Res.string.background),
                onClick = actions.onShowBackgroundSettings,
                modifier = Modifier.size(TOOLBAR_KEY_SIZE).guideTarget(GuideTargets.BACKGROUND_BUTTON),
            )
        }
        Tooltip(text = stringResource(Res.string.tooltip_settings)) {
            FlatIconButton(
                icon = painterResource(IconRes.drawable.ic_settings),
                contentDescription = stringResource(Res.string.tooltip_settings),
                onClick = actions.onShowSettings,
                modifier = Modifier.size(TOOLBAR_KEY_SIZE).guideTarget(GuideTargets.SETTINGS_BUTTON),
            )
        }
    }
}

/** The tab bar's show/hide menu: every tab but the crossword, never letting the last one go. */
@Composable
private fun TabVisibilityMenu(hiddenTabs: Set<String>, onToggleTabHidden: (Tabs) -> Unit) {
    var showTabVisibilityMenu by remember { mutableStateOf(false) }
    Box {
        val name = stringResource(Res.string.tab_visibility)
        Tooltip(text = name) {
            FlatIconButton(
                icon = rememberVectorPainter(Icons.Default.Tune),
                contentDescription = name,
                onClick = { showTabVisibilityMenu = true },
                modifier = Modifier.size(TOOLBAR_KEY_SIZE),
                // Accent while its menu is open, so the open one can still be told apart.
                tone = if (showTabVisibilityMenu) IconTone.Accent else IconTone.Plain,
            )
        }
        ContextMenu(
            expanded = showTabVisibilityMenu,
            onDismissRequest = { showTabVisibilityMenu = false },
            width = TAB_MENU_WIDTH,
        ) {
            val menuTabs = MENU_TABS
            val visibleCount = visibleTabCount(hiddenTabs)
            ToggleMenuHeader(
                title = stringResource(Res.string.tab_visibility_tabs),
                shown = visibleCount,
                total = menuTabs.size,
                onShowAll = { menuTabs.filter { it.name in hiddenTabs }.forEach(onToggleTabHidden) },
            )
            menuTabs.forEach { tab ->
                val isOnlyVisible = isOnlyVisibleTab(tab, hiddenTabs, visibleCount)
                ToggleMenuItem(
                    label = getStringName(tab),
                    checked = tab.name !in hiddenTabs,
                    onCheckedChange = { onToggleTabHidden(tab) },
                    enabled = !isOnlyVisible,
                )
            }
        }
    }
}
