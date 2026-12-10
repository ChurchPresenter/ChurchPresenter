package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import org.churchpresenter.app.churchpresenter.tabs.CustomLayoutTab
import org.churchpresenter.sharedui.models.Tabs

/** The tabs a custom layout can hold: every content tab but itself and the hidden Crossword. */
internal val CUSTOM_LAYOUT_TABS: List<Tabs> = MENU_TABS.filter { it != Tabs.CUSTOM_LAYOUT }

/** The Custom Layout tab, each of its panels the same pane its own tab draws. */
@Composable
internal fun MainDesktopScope.CustomLayoutTabPane() {
    val layout = appSettings.customLayout
    val names = layout.columns.flatten().toSet()
    val placed = CUSTOM_LAYOUT_TABS.filter { it.name in names }
    CustomLayoutTab(
        placed = placed,
        offered = CUSTOM_LAYOUT_TABS - placed.toSet(),
        layout = layout,
        onLayoutChange = { next -> onSettingsChange { s -> s.copy(customLayout = next) } },
        panelContent = { tab -> TabContentPane(tab) },
    )
}
