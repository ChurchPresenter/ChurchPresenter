package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.chip.FavoriteFileChip

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.recent_pin
import org.churchpresenter.strings.generated.resources.recent_unpin
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

private val RECENT_CHIP_HEIGHT = 30.dp

/**
 * One recent file or folder: a file chip, marked while it is the open one, with its pin star inside
 * -- gold when pinned. Shared by the Pictures, Presentation and Media recents.
 */
@Composable
fun RecentChip(
    name: String,
    isActive: Boolean,
    isPinned: Boolean,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    height: Dp = RECENT_CHIP_HEIGHT,
) {
    RecentChipTooltip(name) {
        FavoriteFileChip(
            name = name,
            onClick = onOpen,
            favorite = isPinned,
            onFavoriteChange = { onTogglePin() },
            starContentDescription = stringResource(if (isPinned) Res.string.recent_unpin else Res.string.recent_pin),
            modifier = Modifier.height(height),
            open = isActive,
        )
    }
}

/**
 * The chip's full name on hover, for a name the chip had to cut short.
 *
 * Only for those: a tooltip that repeats what is already fully readable is noise on a row the
 * operator passes the mouse over constantly. The threshold is the same character budget the width
 * cap allows, so the two cannot disagree about which names are cut.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentChipTooltip(name: String, content: @Composable () -> Unit) {
    if (name.length <= RECENT_CHIP_NAME_BUDGET) {
        content()
        return
    }
    ConditionalTooltipArea(
        tooltip = {
            Panel(
                color = AppTheme.colors.inverseSurface,
                shape = AppTheme.shapes.xs,
                tonalElevation = 4.dp,
            ) {
                Text(
                    text = name,
                    color = AppTheme.colors.inverseOnSurface,
                    style = AppTheme.typography.caption,
                    modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
                )
            }
        },
        content = content,
    )
}

/** About as many characters as the chip shows before it is ellipsised; longer names get a tooltip. */
private const val RECENT_CHIP_NAME_BUDGET = 28
