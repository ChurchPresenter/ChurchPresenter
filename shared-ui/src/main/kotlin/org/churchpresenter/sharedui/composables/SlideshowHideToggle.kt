package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.hide_from_slideshow
import org.churchpresenter.strings.generated.resources.show_in_slideshow
import org.churchpresenter.strings.generated.resources.slideshow_hidden
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.jetbrains.compose.resources.stringResource

/** Test handle for a tile's hide/show button: this plus the tile's position. */
const val SLIDESHOW_HIDE_TOGGLE_TAG = "slideshow_hide_toggle_"

/** How faint a hidden picture or slide's thumbnail is drawn. */
const val HIDDEN_TILE_ALPHA = 0.3f

/**
 * The label over a hidden tile's thumbnail, so a skipped picture or slide reads as hidden at a
 * glance rather than only as a faint one.
 */
@Composable
fun HiddenBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(AppTheme.colors.errorContainer, AppTheme.shapes.xs)
            .padding(horizontal = spacing06, vertical = spacing02),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        Icon(
            Icons.Filled.VisibilityOff,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = AppTheme.colors.onErrorContainer,
        )
        Text(
            stringResource(Res.string.slideshow_hidden),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onErrorContainer,
        )
    }
}

/**
 * The eye on a picture or slide tile (#676): open while it is part of the slideshow, crossed out
 * while it is hidden and skipped by Next, Previous and auto-advance.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SlideshowHideToggle(
    hidden: Boolean,
    position: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(if (hidden) Res.string.show_in_slideshow else Res.string.hide_from_slideshow)
    Tooltip(text = label, modifier = modifier) {
        IconButton(
            icon = if (hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = label,
            onClick = onToggle,
            modifier = Modifier.testTag(SLIDESHOW_HIDE_TOGGLE_TAG + position),
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}
