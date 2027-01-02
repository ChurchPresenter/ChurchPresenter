package org.churchpresenter.media.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.MenuDivider
import org.churchpresenter.hosanna.composables.field.MenuHeader
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.interaction.toggleRow
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.icons.generated.resources.ic_more_vert
import org.churchpresenter.icons.generated.resources.ic_star
import org.churchpresenter.icons.generated.resources.ic_star_filled
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.ContextMenuItem
import org.churchpresenter.sharedui.utils.rememberFileExists
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.media_library_add_favorite
import org.churchpresenter.strings.generated.resources.media_library_category
import org.churchpresenter.strings.generated.resources.media_library_live
import org.churchpresenter.strings.generated.resources.media_library_missing
import org.churchpresenter.strings.generated.resources.media_library_more
import org.churchpresenter.strings.generated.resources.media_library_no_category
import org.churchpresenter.strings.generated.resources.media_library_remove
import org.churchpresenter.strings.generated.resources.media_library_remove_favorite
import org.churchpresenter.strings.generated.resources.media_library_rename
import org.churchpresenter.strings.generated.resources.media_library_stream
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

internal class TileMarks(val selected: Boolean, val live: Boolean)

internal class TileActions(
    val onSelect: () -> Unit,
    val onFavorite: () -> Unit,
    val onCategory: (String?) -> Unit,
    val onRename: () -> Unit,
    val onRemove: () -> Unit,
)

@Composable
internal fun LibraryTile(
    item: LibraryItem,
    marks: TileMarks,
    categories: List<String>,
    actions: TileActions,
    modifier: Modifier = Modifier,
) {
    var menuAt by remember { mutableStateOf<IntOffset?>(null) }
    Box(modifier.onContextClick { menuAt = it }) {
        TileCard(item, marks, categories, actions)
        Box(Modifier.offset { menuAt ?: IntOffset.Zero }) {
            TileMenu(item, categories, actions, open = menuAt != null, alignEnd = false) { menuAt = null }
        }
    }
}

@Composable
private fun TileCard(item: LibraryItem, marks: TileMarks, categories: List<String>, actions: TileActions) {
    val colors = AppTheme.colors
    val shape = AppTheme.shapes.control
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focusInside by remember { mutableStateOf(false) }
    val missing = item.type != Constants.MEDIA_TYPE_URL && rememberFileExists(item.path) == false
    val ring = when {
        marks.live -> colors.live
        marks.selected -> colors.secondary
        else -> null
    }
    Column(
        Modifier.hoverable(interaction).onFocusChanged { focusInside = it.hasFocus }
            .keyboardFocusRing(shape).clip(shape).background(colors.surfaceVariant)
            .then(ring?.let { Modifier.border(2.dp, it, shape) } ?: Modifier)
            .semantics {
                selected = marks.selected
                contentDescription = item.name
            }
            .rowClick(role = Role.Button, onClick = actions.onSelect),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(WIDE).background(colors.projector),
            contentAlignment = Alignment.Center,
        ) {
            TilePicture(item)
            TileOverlay(item, marks, hovered || focusInside, actions)
        }
        Row(
            Modifier.padding(start = AppTheme.spacing.m, top = AppTheme.spacing.xs, bottom = AppTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = AppTheme.typography.captionBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (missing) {
                        stringResource(Res.string.media_library_missing)
                    } else {
                        item.category ?: stringResource(Res.string.media_library_no_category)
                    },
                    style = AppTheme.typography.captionSmall,
                    color = if (missing) colors.onWarningContainer else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (missing) {
                        Modifier.background(colors.warningContainer, AppTheme.shapes.tag)
                            .padding(horizontal = AppTheme.spacing.s)
                    } else {
                        Modifier
                    },
                )
            }
            TileMenuButton(item, categories, actions)
        }
    }
}

@Composable
private fun TilePicture(item: LibraryItem) {
    val still = rememberLibraryStill(item)
    if (still != null) {
        Image(still, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        LibraryGlyph(item)
    }
}

@Composable
private fun BoxScope.TileOverlay(item: LibraryItem, marks: TileMarks, active: Boolean, actions: TileActions) {
    val colors = AppTheme.colors
    val plate = Modifier.clip(AppTheme.shapes.chip).background(colors.screen.copy(alpha = StateAlpha.OVERLAY))
    if (active || item.favorite) {
        val label = stringResource(
            if (item.favorite) Res.string.media_library_remove_favorite else Res.string.media_library_add_favorite,
            item.name,
        )
        Box(
            Modifier.align(Alignment.TopEnd).padding(AppTheme.spacing.s)
                .keyboardFocusRing(AppTheme.shapes.chip).then(plate)
                .toggleRow(item.favorite, role = Role.Checkbox) { actions.onFavorite() }
                .semantics { contentDescription = label }
                .padding(AppTheme.spacing.s),
        ) {
            Icon(
                painterResource(if (item.favorite) IconRes.drawable.ic_star_filled else IconRes.drawable.ic_star),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (item.favorite) colors.star else colors.onScreen,
            )
        }
    }
    if (marks.live) {
        Text(
            text = stringResource(Res.string.media_library_live),
            style = AppTheme.typography.captionSmallBold,
            color = colors.onLive,
            modifier = Modifier.align(Alignment.BottomStart).padding(AppTheme.spacing.s)
                .background(colors.live, AppTheme.shapes.tag)
                .padding(horizontal = AppTheme.spacing.s, vertical = AppTheme.spacing.xxs),
        )
    }
    val length = if (item.type == Constants.MEDIA_TYPE_URL) {
        stringResource(Res.string.media_library_stream)
    } else {
        item.seconds?.let(::clockText)
    }
    if (length != null) {
        Text(
            text = length,
            style = AppTheme.typography.captionSmallBold,
            color = colors.onScreen,
            modifier = Modifier.align(Alignment.BottomEnd).padding(AppTheme.spacing.s)
                .background(colors.screen.copy(alpha = StateAlpha.OVERLAY_CHIP), AppTheme.shapes.tag)
                .padding(horizontal = AppTheme.spacing.s, vertical = AppTheme.spacing.xxs),
        )
    }
}

@Composable
private fun TileMenuButton(item: LibraryItem, categories: List<String>, actions: TileActions) {
    var open by remember { mutableStateOf(false) }
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_more_vert),
            contentDescription = stringResource(Res.string.media_library_more, item.name),
            onClick = { open = true },
            size = IconButtonSize.Small,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        TileMenu(item, categories, actions, open, alignEnd = true) { open = false }
    }
}

@Composable
private fun TileMenu(
    item: LibraryItem,
    categories: List<String>,
    actions: TileActions,
    open: Boolean,
    alignEnd: Boolean,
    onClose: () -> Unit,
) {
    val close = { act: () -> Unit ->
        onClose()
        act()
    }
    Menu(expanded = open, onDismiss = onClose, alignEnd = alignEnd) {
        MenuHeader(stringResource(Res.string.media_library_category))
        categories.forEach { name ->
            MenuItem(name, onClick = { close { actions.onCategory(name) } }, selected = item.category == name)
        }
        MenuItem(
            label = stringResource(Res.string.media_library_no_category),
            onClick = { close { actions.onCategory(null) } },
            selected = item.category == null,
        )
        MenuDivider()
        ContextMenuItem(
            label = stringResource(Res.string.media_library_rename),
            icon = painterResource(IconRes.drawable.ic_edit),
            accent = AppTheme.colors.primary,
            onClick = { close(actions.onRename) },
        )
        ContextMenuItem(
            label = stringResource(Res.string.media_library_remove),
            icon = painterResource(IconRes.drawable.ic_delete),
            accent = AppTheme.colors.primary,
            onClick = { close(actions.onRemove) },
            danger = true,
        )
    }
}

private const val WIDE = 16f / 9f
