package org.churchpresenter.hosanna.composables.navigation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.first
import org.churchpresenter.hosanna.composables.defaults.NavigationDefaults
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.LocalContentColor
import org.churchpresenter.theme.AppTheme

/**
 * A row of [ScrollTab]s that scrolls when they do not fit. The caller holds [scrollState], so it can
 * put its own arrows beside the strip.
 *
 * @param scrollState how far the strip is scrolled.
 * @param modifier applied to the strip.
 * @param divider draws a line along the strip's bottom edge.
 * @param tabs the tabs, in order.
 */
@Composable
fun ScrollableTabStrip(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
    tabs: @Composable () -> Unit,
) {
    Box(modifier.background(AppTheme.colors.surface)) {
        // Over the strip's bottom edge, so a strip with a line is no taller than one without.
        if (divider) HorizontalDivider(Modifier.align(Alignment.BottomStart))
        CompositionLocalProvider(
            LocalStripScroll provides scrollState,
            LocalContentColor provides AppTheme.colors.onSurface,
            LocalTextStyle provides AppTheme.typography.subtitle.copy(textAlign = TextAlign.Center),
        ) {
            Row(Modifier.horizontalScroll(scrollState).selectableGroup()) { tabs() }
        }
    }
}

/** The scroll of the strip a [ScrollTab] sits in, which it needs to bring itself to the middle. */
private val LocalStripScroll = staticCompositionLocalOf<ScrollState?> { null }

/**
 * One tab of a [ScrollableTabStrip], holding whatever names it. It scrolls itself into view when it
 * is picked.
 *
 * @param selected whether it is the open tab.
 * @param onClick called when picked.
 * @param modifier applied to the tab.
 * @param interactionSource drives the hover, pressed and focus looks.
 * @param content the tab's icon, name or both.
 */
@Composable
fun ScrollTab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable () -> Unit,
) {
    val reveal = remember { BringIntoViewRequester() }
    var tabSize by remember { mutableStateOf(IntSize.Zero) }
    val strip = LocalStripScroll.current
    // Once per pick, when the sizes are first known. Following later changes of width would chase
    // a caller's own scroll arrows, which narrow and widen the strip as it scrolls.
    LaunchedEffect(selected) {
        if (!selected || strip == null) return@LaunchedEffect
        val (width, viewport) = snapshotFlow { tabSize.width to strip.viewportSize }
            .first { (width, viewport) -> width > 0 && viewport > 0 }
        // Asking for a strip's width of room with the tab in its middle centres it.
        val spare = ((viewport - width) / 2f).coerceAtLeast(0f)
        reveal.bringIntoView(Rect(-spare, 0f, width + spare, tabSize.height.toFloat()))
    }
    val indicator = AppTheme.colors.primary
    Box(
        modifier = modifier
            .height(NavigationDefaults.BarHeight)
            .bringIntoViewRequester(reveal)
            .onSizeChanged { tabSize = it }
            .selectable(selected, interactionSource, LocalIndication.current, role = Role.Tab, onClick = onClick)
            .drawWithContent {
                drawContent()
                if (selected) {
                    val bar = NavigationDefaults.Indicator.toPx()
                    val corner = NavigationDefaults.IndicatorRadius.toPx()
                    drawRoundRect(indicator, Offset(0f, size.height - bar), Size(size.width, bar), CornerRadius(corner))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
