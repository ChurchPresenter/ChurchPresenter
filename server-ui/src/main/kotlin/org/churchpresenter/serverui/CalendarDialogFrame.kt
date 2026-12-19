package org.churchpresenter.serverui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.ui.semantics.contentDescription
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.calendar_computer_code_expiry
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20

@Composable
internal fun StepDots(step: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        listOf(1, 2).forEach { dot ->
            Box(
                Modifier.size(width = 18.dp, height = 5.dp).background(
                    if (dot <= step) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                    AppTheme.shapes.badge,
                ),
            )
        }
    }
}

/** A small tinted button inside a field: Paste, Open file. */
@Composable
internal fun TokenButton(text: String, onClick: () -> Unit) {
    StandardButton(text = text, onClick = onClick, hierarchy = ButtonHierarchy.Tertiary)
}

/** A dialog's top: its chip, title and subtitle, and [trailing] at the right. */
@Composable
internal fun DialogHeader(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = spacing20, end = spacing20, top = spacing20),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        IconChip(icon, tint, size = 36.dp, iconSize = 18.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.title, fontWeight = FontWeight.Bold)
            DimText(subtitle)
        }
        trailing()
    }
}

@Composable
internal fun DialogBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = spacing20, end = spacing20, top = spacing16),
        verticalArrangement = Arrangement.spacedBy(spacing10),
        content = content,
    )
}

/** A rule, then the dialog's buttons at the right. */
@Composable
internal fun DialogFooter(content: @Composable RowScope.() -> Unit) {
    Spacer(Modifier.height(18.dp))
    HorizontalDivider(color = AppTheme.colors.outlineVariant)
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing20, end = spacing20, top = spacing12, bottom = spacing16,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing08, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Draws a calendar dialog in place instead of in a window of its own -- for a test, which has no
 * screen to open one on. The app never sets it.
 */
internal val LocalCalendarDialogInPlace = staticCompositionLocalOf { false }

/**
 * The window both dialogs share, over the main one in the app's theme. It takes the height its
 * content needs, measured each time that changes -- a step that adds a line grows the window.
 */
@Composable
internal fun CalendarDialog(
    title: String,
    onDismiss: () -> Unit,
    width: Dp = CALENDAR_DIALOG_WIDTH,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalCalendarDialogInPlace.current) {
        Column(content = content)
        return
    }
    val isDark = AppTheme.colors.background.luminance() < DARK_LUMINANCE
    val mainWindowState = LocalMainWindowState.current
    val state = rememberCenteredDialogState(mainWindowState, width, INITIAL_HEIGHT)
    OwnedDialogWindow(onCloseRequest = onDismiss, state = state, title = title, resizable = false) {
        val density = LocalDensity.current
        AppWindowRoot(theme = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
            Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.surfaceContainer) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .onSizeChanged { measured ->
                            val insets = window.insets
                            val chrome = (insets.top + insets.bottom).takeIf { it > 0 } ?: TITLE_BAR_FALLBACK
                            val wanted = with(density) { measured.height.toDp() } + chrome.dp
                            if (wanted != state.size.height) state.size = DpSize(width, wanted)
                        },
                    content = content,
                )
            }
        }
    }
}

private val CALENDAR_DIALOG_WIDTH = 460.dp
private val INITIAL_HEIGHT = 440.dp
private const val TITLE_BAR_FALLBACK = 28
private const val DARK_LUMINANCE = 0.5f

/**
 * A dialog's one filled button. Disabled, it is a solid gray block rather than the raised key at
 * 40%, which all but vanished into the dialog's background.
 */
@Composable
internal fun DialogPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    StandardButton(text = text, onClick = onClick, enabled = enabled)
}

@Composable
internal fun ExpiryChip() {
    val warning = AppTheme.colors.warning
    Row(
        modifier = Modifier
            .background(warning.copy(alpha = CHIP_WASH_ALPHA), CircleShape)
            .padding(horizontal = spacing08, vertical = spacing02),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = warning, modifier = Modifier.size(11.dp))
        Text(
            stringResource(Res.string.calendar_computer_code_expiry),
            style = AppTheme.typography.captionSmall,
            fontWeight = FontWeight.Bold,
            color = warning,
        )
    }
}

@Composable
internal fun RowScope.WideKey(text: String, icon: ImageVector, onClick: () -> Unit) {
    StandardButton(
        text = text,
        onClick = onClick,
        modifier = Modifier.weight(1f),
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
        icon = rememberVectorPainter(icon),
    )
}
private const val CHIP_WASH_ALPHA = 0.16f
