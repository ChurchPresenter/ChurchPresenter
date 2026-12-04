package org.churchpresenter.hosanna.composables.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import org.churchpresenter.hosanna.composables.defaults.NavigationDefaults
import org.churchpresenter.hosanna.composables.foundation.buttonState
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
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEachIndexed { index, label ->
                TextTab(label, index == selectedIndex, { onSelect(index) }, Modifier.weight(1f))
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun TextTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val colors = AppTheme.colors.tabColors(selected, buttonState(true, false, hovered, pressed, focused))
    val ring = colors.ring
    Box(
        modifier
            .height(NavigationDefaults.BarHeight)
            .background(colors.layer)
            .then(
                if (ring != null) Modifier.border(AppTheme.focusRingWidth, ring) else Modifier
            )
            .selectable(selected, interaction, null, role = Role.Tab, onClick = onClick),
    ) {
        BasicText(
            label,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = NavigationDefaults.TabPadding),
            style = AppTheme.typography.bodyStrong.copy(color = colors.content),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(NavigationDefaults.Indicator)
                .background(colors.indicator)
        )
    }
}
