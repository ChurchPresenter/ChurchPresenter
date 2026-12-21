package org.churchpresenter.hosanna.composables.navigation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import org.churchpresenter.hosanna.composables.defaults.NavigationDefaults
import org.churchpresenter.hosanna.composables.foundation.ButtonState
import org.churchpresenter.hosanna.composables.foundation.tabColors
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.theme.AppTheme

/**
 * Text tabs of equal width that switch what is under them, inside a panel or a dialog. The window's
 * own tabs are [TopNavigationBar].
 *
 * @param labels the tabs' names, in order.
 * @param selectedIndex the open tab.
 * @param onSelect called with the index of the tab picked.
 * @param modifier applied to the row.
 */
@Composable
fun TabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth()) {
        // Over the row's bottom edge, under the open tab's indicator.
        HorizontalDivider(Modifier.align(Alignment.BottomStart))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEachIndexed { index, label ->
                TextTab(label, index == selectedIndex, { onSelect(index) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TextTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val colors = AppTheme.colors.tabColors(selected, ButtonState.Rest)
    Box(
        modifier
            .height(NavigationDefaults.BarHeight)
            .selectable(selected, interaction, LocalIndication.current, role = Role.Tab, onClick = onClick),
    ) {
        BasicText(
            label,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = NavigationDefaults.TabPadding),
            style = AppTheme.typography.bodySemiBold.copy(color = colors.content),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(NavigationDefaults.Indicator)
                .background(colors.indicator),
        )
    }
}
