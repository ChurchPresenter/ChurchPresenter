package org.churchpresenter.hosanna.composables.field

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.hosanna.composables.defaults.FieldDefaults
import org.churchpresenter.hosanna.composables.defaults.MenuDefaults
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.MenuKey
import org.churchpresenter.hosanna.composables.model.MenuPositionProvider
import org.churchpresenter.hosanna.composables.model.MenuSearch
import org.churchpresenter.hosanna.composables.model.filterEntries
import org.churchpresenter.hosanna.composables.model.firstMatch
import org.churchpresenter.hosanna.composables.model.itemCount
import org.churchpresenter.hosanna.composables.model.menuKey
import org.churchpresenter.hosanna.composables.model.menuRowContainer
import org.churchpresenter.hosanna.composables.model.nextPickable
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ElevationLevel
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.theme.asOverline
import org.churchpresenter.theme.elevationShadow
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun DropdownMenu(
    entries: List<MenuEntry>,
    selected: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    width: Dp,
    search: MenuSearch?,
    itemLeading: (@Composable (key: String) -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    val searchable = search != null && itemCount(entries) > MenuDefaults.SEARCH_AFTER
    val shown = if (searchable) filterEntries(entries, query) else entries
    val selectedIndex = shown.indexOfFirst { it is MenuEntry.Item && it.key == selected }
    var keyboard by remember { mutableStateOf(false) }
    var active by remember(shown) {
        mutableIntStateOf(if (selectedIndex >= 0) selectedIndex else nextPickable(shown, -1, 1))
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, selectedIndex))
    LaunchedEffect(active) { if (keyboard) scrollIntoView(listState, active, shown.size) }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val density = LocalDensity.current
    val gap = with(density) { MenuDefaults.Gap.roundToPx() }
    val slide = with(density) { MenuDefaults.OpenSlide.roundToPx() }
    val menuWidth = rememberMenuWidth(entries, width)
    Popup(
        popupPositionProvider = remember(gap) { MenuPositionProvider(gap) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
        onPreviewKeyEvent = { event ->
            when (menuKey(event)) {
                MenuKey.Up -> {
                    keyboard = true
                    active = nextPickable(shown, active, -1)
                }
                MenuKey.Down -> {
                    keyboard = true
                    active = nextPickable(shown, active, 1)
                }
                MenuKey.Pick -> (shown.getOrNull(active) as? MenuEntry.Item)?.takeIf { it.enabled }?.let {
                    onPick(it.key)
                }
                MenuKey.Close -> onDismiss()
                MenuKey.None -> {
                    val typed = event.utf16CodePoint.toChar()
                    if (searchable || event.type != KeyEventType.KeyDown || !typed.isLetterOrDigit()) {
                        return@Popup false
                    }
                    firstMatch(shown, typed).takeIf { it >= 0 }?.let {
                        keyboard = true
                        active = it
                    }
                }
            }
            true
        },
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = menuEnter(slide),
        ) {
            MenuSurface(menuWidth) {
                if (searchable) {
                    SearchField(
                        query,
                        { query = it },
                        search.placeholder,
                        search.clearContentDescription,
                        Modifier.fillMaxWidth().padding(bottom = MenuDefaults.Padding),
                        compact = true,
                    )
                }
                if (shown.isEmpty() && search != null) {
                    BasicText(
                        search.noMatches,
                        Modifier.padding(MenuDefaults.RowPadding),
                        style = AppTheme.typography.body.copy(color = AppTheme.colors.onSurfaceFaint),
                    )
                }
                Box(Modifier.heightIn(max = MenuDefaults.MaxHeight)) {
                    LazyColumn(state = listState) {
                        itemsIndexed(shown) { index, entry ->
                            when (entry) {
                                is MenuEntry.Header -> MenuHeader(entry.title)
                                MenuEntry.Divider -> MenuDivider()
                                is MenuEntry.Item -> MenuRow(
                                    item = entry,
                                    selected = entry.key == selected,
                                    active = keyboard && index == active,
                                    onHover = {
                                        keyboard = false
                                        active = index
                                    },
                                    onClick = { onPick(entry.key) },
                                    leading = leadingFor(itemLeading, entry.key),
                                )
                            }
                        }
                    }
                    if (listState.canScrollForward || listState.canScrollBackward) {
                        VerticalScrollbar(
                            adapter = rememberScrollbarAdapter(listState),
                            modifier = Modifier.align(Alignment.CenterEnd),
                            style = menuScrollbarStyle(),
                        )
                    }
                }
            }
        }
    }
}

private fun menuEnter(slide: Int) = fadeIn(tween(MenuDefaults.OPEN_MILLIS)) +
    slideInVertically(tween(MenuDefaults.OPEN_MILLIS)) { -slide }

/** [draw] bound to one item, or nothing where a menu draws no pictures. */
private fun leadingFor(draw: (@Composable (key: String) -> Unit)?, key: String): (@Composable () -> Unit)? =
    draw?.let { { it(key) } }

@Composable
internal fun menuScrollbarStyle(): ScrollbarStyle {
    val thumb = AppTheme.colors.onSurfaceFaint
    return ScrollbarStyle(
        minimalHeight = MenuDefaults.RowHeight,
        thickness = MenuDefaults.ScrollbarThickness,
        shape = AppTheme.shapes.s,
        hoverDurationMillis = MenuDefaults.OPEN_MILLIS,
        unhoverColor = thumb,
        hoverColor = thumb,
    )
}

@Composable
internal fun MenuSurface(width: Dp?, padding: Dp = MenuDefaults.Padding, content: @Composable () -> Unit) {
    val shape = AppTheme.shapes.l
    Column(
        modifier = Modifier
            .then(width?.let { Modifier.width(it) } ?: Modifier.width(IntrinsicSize.Max))
            .elevationShadow(ElevationLevel.Level3, shape, AppTheme.elevation)
            .background(AppTheme.colors.surfaceContainerHigh, shape)
            .padding(padding),
    ) {
        content()
    }
}

/** A small title over a group of [MenuItem]s in a [Menu]. */
@Composable
fun MenuHeader(title: String) {
    BasicText(
        title.asOverline(),
        Modifier.padding(
            start = MenuDefaults.RowPadding,
            end = MenuDefaults.RowPadding,
            top = MenuDefaults.HeaderTop,
            bottom = MenuDefaults.HeaderBottom,
        ),
        style = AppTheme.typography.overline.copy(color = AppTheme.colors.onSurfaceFaint),
    )
}

/** A line between groups of [MenuItem]s in a [Menu]. */
@Composable
fun MenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = MenuDefaults.Padding, vertical = MenuDefaults.DividerMargin)
            .height(FieldDefaults.Border)
            .background(AppTheme.colors.outlineVariant),
    )
}

@Composable
internal fun MenuRow(
    item: MenuEntry.Item,
    selected: Boolean,
    active: Boolean,
    onHover: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: Painter? = null,
    supportingLines: Int = 1,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val typography = AppTheme.typography
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (hovered && item.enabled) onHover() }
    val shape = AppTheme.shapes.m
    val ink = when {
        !item.enabled -> colors.onSurface.copy(alpha = StateAlpha.DISABLED_CONTENT)
        selected -> colors.primary
        else -> colors.onSurface
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    item.supporting == null && leading == null -> Modifier.height(MenuDefaults.RowHeight)
                    item.supporting == null -> Modifier.heightIn(min = MenuDefaults.RowHeight)
                    supportingLines == 1 -> Modifier.height(MenuDefaults.TwoLineRowHeight)
                    else -> Modifier.heightIn(min = MenuDefaults.TwoLineRowHeight)
                },
            )
            .background(colors.menuRowContainer(selected, item.enabled && (hovered || active)), shape)
            .then(if (active && item.enabled) Modifier.keyboardRing(colors.primary, shape) else Modifier)
            .clickable(source, null, item.enabled, role = Role.DropdownList, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(
                horizontal = MenuDefaults.RowPadding,
                vertical = if (supportingLines > 1) MenuDefaults.Padding else 0.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(MenuDefaults.Gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.let { FieldGlyph(it, ink, MenuDefaults.Check) }
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            BasicText(
                item.label,
                style = (if (selected) typography.bodyStrong else typography.body).copy(color = ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.supporting?.let {
                BasicText(
                    it,
                    style = typography.caption.copy(color = colors.onSurfaceFaint),
                    maxLines = supportingLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        item.count?.let { CountBadge(it, selected) }
        trailing?.invoke()
        if (selected) FieldGlyph(painterResource(Res.drawable.ic_check), colors.primary, MenuDefaults.Check)
    }
}

@Composable
private fun CountBadge(text: String, selected: Boolean) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .height(MenuDefaults.BadgeHeight)
            .background(
                if (selected) {
                    colors.primary.copy(alpha = StateAlpha.CONTENT_TYPE_CONTAINER)
                } else {
                    colors.background
                },
                AppTheme.shapes.s,
            )
            .padding(horizontal = MenuDefaults.BadgePadding),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text,
            style = AppTheme.typography.captionStrong.copy(
                color = if (selected) colors.primary else colors.onSurfaceFaint,
            ),
        )
    }
}

private fun Modifier.keyboardRing(color: Color, shape: Shape): Modifier =
    border(MenuDefaults.KeyboardRing, color, shape)
