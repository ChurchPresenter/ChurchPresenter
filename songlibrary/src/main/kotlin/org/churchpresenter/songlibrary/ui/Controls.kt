package org.churchpresenter.songlibrary.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.songlibrary.menuMaxHeight
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06

/**
 * A box that works out how tall a menu opened under it may be, and hands that to [content].
 *
 * Both halves of the sum are read **here and not inside the `Popup`**. A popup is its own
 * composition layer, so `LocalWindowInfo` read from within it is not dependably the app's window —
 * and a cap computed from the wrong number does not bind at all, which leaves the menu cut off in
 * exactly the way the cap exists to prevent. Out here the window is the window and the box's own
 * bounds are the button's, so the only thing the popup is told is a height.
 */
@Composable
fun MenuAnchorBox(modifier: Modifier = Modifier, content: @Composable (menuMaxHeight: Dp) -> Unit) {
    val density = LocalDensity.current
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    var anchorBottom by remember { mutableStateOf(0.dp) }
    Box(
        modifier.onGloballyPositioned { coordinates ->
            anchorBottom = with(density) { (coordinates.positionInWindow().y + coordinates.size.height).toDp() }
        },
    ) {
        content(menuMaxHeight(windowHeight, anchorBottom))
    }
}

/**
 * The panel every menu in this window drops down: one surface, one border, one radius.
 *
 * [maxHeight] comes from [MenuAnchorBox], which measures it outside this popup; past it the panel
 * scrolls. Without that, a library with more song books than fit on screen dropped a list whose
 * bottom rows were never drawn, and nothing said they were there.
 */
@Composable
fun LibraryPopup(width: Dp, maxHeight: Dp, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val scheme = AppTheme.colors
    val scroll = rememberScrollState()
    Popup(
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Box(Modifier.padding(top = spacing04).width(width).heightIn(max = maxHeight)) {
            Column(
                Modifier.clip(AppTheme.shapes.card)
                    .background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.outlineVariant, AppTheme.shapes.card)
                    .padding(spacing04)
                    .verticalScroll(scroll),
            ) {
                content()
            }
            // Only once there is something to scroll to: a bar standing in an eight-row menu reads
            // as a list that has been cut off, which is the thing this is here to disprove.
            if (scroll.maxValue > 0) {
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scroll),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = spacing04),
                )
            }
        }
    }
}

@Composable
fun MenuDivider() {
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = spacing06, vertical = spacing04)
            .height(1.dp)
            .background(AppTheme.colors.outlineVariant),
    )
}

/** The alphas the recessive chrome is built from, over whatever the scheme's own text colour is. */
internal const val HAIRLINE_ALPHA = 0.07f
internal const val FAINT_TEXT_ALPHA = 0.55f
internal const val ACCENT_SURFACE_ALPHA = 0.10f

/** The tint over the row under the pointer, so the row its buttons act on stands out from its neighbours. */
internal const val HOVER_ALPHA = 0.06f
internal const val ACCENT_BORDER_ALPHA = 0.28f
internal const val SKELETON_ALPHA = 0.09f
internal const val SKELETON_HIGHLIGHT_ALPHA = 0.20f

/** The type scale of the design: small, tight, and even down the table. */
object LibraryType {
    val title: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(
            AppTheme.typography.reading.fontSize,
            FontWeight.ExtraBold,
            tracking = (-0.3).sp,
        )
    val body: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(AppTheme.typography.caption.fontSize)
    val bodyStrong: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(AppTheme.typography.caption.fontSize, FontWeight.SemiBold)
    val small: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(AppTheme.typography.captionSmall.fontSize)
    val button: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(AppTheme.typography.caption.fontSize, FontWeight.SemiBold)
    val columnHead: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(
            AppTheme.typography.micro.fontSize,
            FontWeight.ExtraBold,
            tracking = 0.9.sp,
        )

    /** [size] in the theme's font; what is left out is inherited from where the text is drawn. */
    @Composable
    @ReadOnlyComposable
    private fun style(
        size: TextUnit,
        weight: FontWeight? = null,
        tracking: TextUnit = TextUnit.Unspecified,
    ) = TextStyle(
        fontFamily = AppTheme.typography.body.fontFamily,
        fontSize = size,
        fontWeight = weight,
        letterSpacing = tracking,
    )
}

/** Control heights and the row height the whole table is built on. */
object LibraryMetrics {
    val control = 32.dp
    val toolbarControl = 36.dp
    val rowHeight = 38.dp
    val headerHeight = 32.dp
}

@Composable
internal fun Hairline() {
    Box(
        Modifier.fillMaxWidth()
            .height(1.dp)
            .background(AppTheme.colors.onSurface.copy(alpha = HAIRLINE_ALPHA)),
    )
}
