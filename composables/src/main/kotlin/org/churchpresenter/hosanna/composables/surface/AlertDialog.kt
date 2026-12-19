package org.churchpresenter.hosanna.composables.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import org.churchpresenter.hosanna.composables.defaults.AlertDialogDefaults
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ElevationLevel
import org.churchpresenter.theme.elevationShadow

/**
 * A question or notice over the window, answered by one of its buttons.
 *
 * @param onDismissRequest called on Escape or a press outside.
 * @param confirmButton the button that goes ahead, at the end of the row.
 * @param modifier applied to the dialog's panel.
 * @param dismissButton the button that backs out, before [confirmButton].
 * @param title the heading.
 * @param text the body under the heading.
 * @param icon a picture above the heading, which centers both.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val type = AppTheme.typography
    val shape = AppTheme.shapes.xl
    Dialog(onDismissRequest = onDismissRequest) {
        Panel(
            modifier = modifier
                .widthIn(min = AlertDialogDefaults.MinWidth, max = AlertDialogDefaults.MaxWidth)
                .elevationShadow(ElevationLevel.Level3, shape, AppTheme.elevation),
            shape = shape,
            color = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
        ) {
            Column(Modifier.padding(AlertDialogDefaults.Padding)) {
                val centered = Modifier.align(Alignment.CenterHorizontally)
                if (icon != null) {
                    CompositionLocalProvider(LocalContentColor provides colors.secondary) {
                        Box(centered.padding(bottom = AlertDialogDefaults.Gap)) { icon() }
                    }
                }
                if (title != null) {
                    CompositionLocalProvider(LocalTextStyle provides type.headline) {
                        val place = if (icon != null) centered else Modifier
                        Box(place.padding(bottom = AlertDialogDefaults.Gap)) { title() }
                    }
                }
                if (text != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides colors.onSurfaceVariant,
                        LocalTextStyle provides type.body,
                    ) {
                        Box(
                            Modifier
                                .weight(1f, fill = false)
                                .padding(bottom = AlertDialogDefaults.Padding),
                        ) { text() }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AlertDialogDefaults.ButtonGap, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(AlertDialogDefaults.ButtonGap),
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}
